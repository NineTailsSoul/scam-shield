package com.scamshield.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.scamshield.app.R
import com.scamshield.app.db.ScamHistoryStore
import com.scamshield.app.service.ai.GeminiLiveAnalyzer
import com.scamshield.app.service.ai.ScamAnalyzerState
import com.scamshield.app.service.audio.AudioCaptureManager
import com.scamshield.app.service.audio.AudioSourceMode
import com.scamshield.app.service.audio.AudioTestState
import com.scamshield.app.ui.main.MainActivity
import com.scamshield.app.ui.scamshield.CallResultActivity
import com.scamshield.app.util.spf

class CallAudioService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val captureManager = AudioCaptureManager()
    private val geminiAnalyzer = GeminiLiveAnalyzer()
    private var speakerRetryJob: Job? = null
    private var activeNumber: String = ""
    private var aiProtectionUsed: Boolean = false

    companion object {
        private const val CHANNEL_ID = "scam_shield_call_audio"
        private const val NOTIF_ID = 9401

        const val ACTION_PRECONNECT_AI = "com.scamshield.app.action.PRECONNECT_AI"
        const val ACTION_START_AUDIO = "com.scamshield.app.action.START_AUDIO"
        const val ACTION_START_AI = "com.scamshield.app.action.START_AI"
        const val ACTION_PAUSE_AI = "com.scamshield.app.action.PAUSE_AI"
        const val ACTION_SWITCH_LANGUAGE = "com.scamshield.app.action.SWITCH_LANGUAGE"
        const val ACTION_STOP_AUDIO = "com.scamshield.app.action.STOP_AUDIO"
        const val ACTION_SET_SPEAKER = "com.scamshield.app.action.SET_SPEAKER"
        const val EXTRA_SOURCE_MODE = "source_mode"
        const val EXTRA_SPEAKER_ON = "speaker_on"
        const val EXTRA_ROOT_MODE = "root_mode"
        const val EXTRA_CALL_NUMBER = "call_number"
        const val EXTRA_LANGUAGE = "language"

        @Volatile
        var isServiceRunning: Boolean = false
            private set

        fun preConnectAi(ctx: Context, number: String = "") {
            val intent = Intent(ctx, CallAudioService::class.java).apply {
                action = ACTION_PRECONNECT_AI
                putExtra(EXTRA_CALL_NUMBER, number)
            }
            ctx.startForegroundService(intent)
        }

        fun startAudio(
            ctx: Context,
            mode: AudioSourceMode = AudioSourceMode.AUTO,
            speakerOn: Boolean = true,
            rootMode: Boolean = spf.Global(ctx).isRootMode,
        ) {
            val intent = Intent(ctx, CallAudioService::class.java).apply {
                action = ACTION_START_AUDIO
                putExtra(EXTRA_SOURCE_MODE, mode.name)
                putExtra(EXTRA_SPEAKER_ON, speakerOn)
                putExtra(EXTRA_ROOT_MODE, rootMode)
            }
            ctx.startForegroundService(intent)
        }

        fun startAiProtection(
            ctx: Context,
            mode: AudioSourceMode = AudioSourceMode.AUTO,
            rootMode: Boolean = spf.Global(ctx).isRootMode,
            number: String = "",
        ) {
            val intent = Intent(ctx, CallAudioService::class.java).apply {
                action = ACTION_START_AI
                putExtra(EXTRA_SOURCE_MODE, mode.name)
                putExtra(EXTRA_ROOT_MODE, rootMode)
                putExtra(EXTRA_CALL_NUMBER, number)
            }
            ctx.startForegroundService(intent)
        }

        fun setSpeaker(ctx: Context, on: Boolean) {
            val intent = Intent(ctx, CallAudioService::class.java).apply {
                action = ACTION_SET_SPEAKER
                putExtra(EXTRA_SPEAKER_ON, on)
            }
            ctx.startService(intent)
        }

        fun pauseAiMidCall(ctx: Context) {
            val intent = Intent(ctx, CallAudioService::class.java).apply {
                action = ACTION_PAUSE_AI
            }
            ctx.startService(intent)
        }

        fun switchLanguage(ctx: Context, language: String) {
            val intent = Intent(ctx, CallAudioService::class.java).apply {
                action = ACTION_SWITCH_LANGUAGE
                putExtra(EXTRA_LANGUAGE, language)
            }
            ctx.startService(intent)
        }

        fun stop(ctx: Context) {
            if (!isServiceRunning) return
            val intent = Intent(ctx, CallAudioService::class.java).apply {
                action = ACTION_STOP_AUDIO
            }
            ctx.startService(intent)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PRECONNECT_AI -> {
                startAsForeground()
                val num = intent.getStringExtra(EXTRA_CALL_NUMBER).orEmpty()
                if (num.isNotBlank()) activeNumber = num
                val lang = spf.Global(this).aiLanguage
                geminiAnalyzer.start(serviceScope, languageHint = lang)
            }
            ACTION_START_AUDIO -> {
                startAsForeground()
                val modeName = intent.getStringExtra(EXTRA_SOURCE_MODE)
                val mode = AudioSourceMode.entries.firstOrNull { it.name == modeName } ?: AudioSourceMode.AUTO
                val rootMode = intent.getBooleanExtra(EXTRA_ROOT_MODE, false)
                val speaker = intent.getBooleanExtra(EXTRA_SPEAKER_ON, !rootMode)

                AudioTestState.setSelectedMode(mode)
                AudioTestState.setRootMode(rootMode)

                if (speaker && !rootMode) {
                    enableSpeakerWithRetry()
                } else {
                    setSpeakerphone(false)
                }

                captureManager.onAudioChunk = null
                captureManager.onMicSilenced = null
                captureManager.onFallbackToSpeaker = {
                    enableSpeakerWithRetry()
                }
                captureManager.start(serviceScope, mode, rootMode = rootMode)
            }
            ACTION_START_AI -> {
                startAsForeground()
                val num = intent.getStringExtra(EXTRA_CALL_NUMBER).orEmpty()
                if (num.isNotBlank()) activeNumber = num
                aiProtectionUsed = true

                val modeName = intent.getStringExtra(EXTRA_SOURCE_MODE)
                val mode = AudioSourceMode.entries.firstOrNull { it.name == modeName } ?: AudioSourceMode.AUTO
                val rootMode = intent.getBooleanExtra(EXTRA_ROOT_MODE, false)

                AudioTestState.setSelectedMode(mode)
                AudioTestState.setRootMode(rootMode)

                if (!rootMode) {
                    enableSpeakerWithRetry()
                } else {
                    setSpeakerphone(false)
                }

                val lang = spf.Global(this).aiLanguage
                geminiAnalyzer.start(serviceScope, languageHint = lang)
                captureManager.onFallbackToSpeaker = {
                    enableSpeakerWithRetry()
                }
                captureManager.onMicSilenced = {
                    val msg = if (!CallAccessibilityService.isRunning(this)) {
                        "Phone muted call mic: turn Accessibility OFF->ON & Autostart ON"
                    } else {
                        "Phone blocked call mic on this device (speaker/ROM limit)"
                    }
                    ScamAnalyzerState.markDisconnected(msg)
                }
                captureManager.onAudioChunk = { bytes, len ->
                    geminiAnalyzer.sendAudioChunk(serviceScope, bytes, len)
                }
                captureManager.start(serviceScope, mode, rootMode = rootMode)
            }
            ACTION_PAUSE_AI -> {
                speakerRetryJob?.cancel()
                captureManager.onAudioChunk = null
                captureManager.onMicSilenced = null
                captureManager.stop()
                geminiAnalyzer.stop()
                ScamAnalyzerState.markDisconnected("AI paused by you")
            }
            ACTION_SWITCH_LANGUAGE -> {
                val lang = intent.getStringExtra(EXTRA_LANGUAGE) ?: spf.Global(this).aiLanguage
                spf.Global(this).aiLanguage = lang
                geminiAnalyzer.stop()
                geminiAnalyzer.start(serviceScope, languageHint = lang)
            }
            ACTION_SET_SPEAKER -> {
                speakerRetryJob?.cancel()
                val speaker = intent.getBooleanExtra(EXTRA_SPEAKER_ON, false)
                setSpeakerphone(speaker)
            }
            ACTION_STOP_AUDIO -> {
                stopAllAndFinish(showSummary = true)
            }
        }
        return START_NOT_STICKY
    }

    private fun enableSpeakerWithRetry() {
        speakerRetryJob?.cancel()
        speakerRetryJob = serviceScope.launch {
            setSpeakerphone(true)
            delay(600)
            setSpeakerphone(true)
            delay(1000)
            setSpeakerphone(true)
        }
    }

    private fun startAsForeground() {
        isServiceRunning = true
        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Call Audio Protection",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle("Scam Shield")
            .setContentText("Protecting active call")
            .setOngoing(true)
            .setContentIntent(openIntent)
            .build()
    }

    @Suppress("DEPRECATION")
    private fun setSpeakerphone(on: Boolean) {
        val am = getSystemService(AudioManager::class.java) ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (on) {
                    val speaker = am.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    }
                    if (speaker != null) {
                        am.setCommunicationDevice(speaker)
                    } else {
                        am.isSpeakerphoneOn = true
                    }
                } else {
                    am.clearCommunicationDevice()
                    am.isSpeakerphoneOn = false
                }
            } else {
                am.isSpeakerphoneOn = on
            }
            AudioTestState.setSpeakerOn(on)
        } catch (_: Exception) {
        }
    }

    private fun stopAllAndFinish(showSummary: Boolean) {
        val finalAssessment = ScamAnalyzerState.assessment.value
        val wasProtected = aiProtectionUsed
        val number = activeNumber

        speakerRetryJob?.cancel()
        captureManager.onAudioChunk = null
        captureManager.onMicSilenced = null
        captureManager.stop()
        geminiAnalyzer.stop()
        setSpeakerphone(false)
        AudioTestState.resetAudio()

        aiProtectionUsed = false
        activeNumber = ""
        isServiceRunning = false

        if (showSummary && wasProtected && number.isNotBlank()) {
            ScamHistoryStore.add(this, number, finalAssessment.risk, finalAssessment.reason)
            CallResultActivity.launch(this, number, finalAssessment.risk, finalAssessment.reason)
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        isServiceRunning = false
        speakerRetryJob?.cancel()
        captureManager.onAudioChunk = null
        captureManager.onMicSilenced = null
        captureManager.stop()
        geminiAnalyzer.stop()
        setSpeakerphone(false)
        AudioTestState.resetAudio()
        serviceScope.cancel()
        super.onDestroy()
    }
}
