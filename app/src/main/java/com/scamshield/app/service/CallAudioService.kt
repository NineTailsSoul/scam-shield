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
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import com.scamshield.app.R
import com.scamshield.app.service.audio.AudioCaptureManager
import com.scamshield.app.service.audio.AudioSourceMode
import com.scamshield.app.service.audio.AudioTestState
import com.scamshield.app.ui.main.MainActivity

class CallAudioService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val captureManager = AudioCaptureManager()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var transcriptActive = false

    companion object {
        private const val CHANNEL_ID = "scam_shield_call_audio"
        private const val NOTIF_ID = 9401

        const val ACTION_START_AUDIO = "com.scamshield.app.action.START_AUDIO"
        const val ACTION_START_TRANSCRIPT = "com.scamshield.app.action.START_TRANSCRIPT"
        const val ACTION_STOP_AUDIO = "com.scamshield.app.action.STOP_AUDIO"
        const val ACTION_SET_SPEAKER = "com.scamshield.app.action.SET_SPEAKER"
        const val EXTRA_SOURCE_MODE = "source_mode"
        const val EXTRA_SPEAKER_ON = "speaker_on"

        fun startAudio(ctx: Context, mode: AudioSourceMode = AudioSourceMode.AUTO, speakerOn: Boolean = true) {
            val intent = Intent(ctx, CallAudioService::class.java).apply {
                action = ACTION_START_AUDIO
                putExtra(EXTRA_SOURCE_MODE, mode.name)
                putExtra(EXTRA_SPEAKER_ON, speakerOn)
            }
            ctx.startForegroundService(intent)
        }

        fun startTranscript(ctx: Context, speakerOn: Boolean = true) {
            val intent = Intent(ctx, CallAudioService::class.java).apply {
                action = ACTION_START_TRANSCRIPT
                putExtra(EXTRA_SPEAKER_ON, speakerOn)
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

        fun stop(ctx: Context) {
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
            ACTION_START_AUDIO -> {
                startAsForeground()
                val modeName = intent.getStringExtra(EXTRA_SOURCE_MODE)
                val mode = AudioSourceMode.entries.firstOrNull { it.name == modeName } ?: AudioSourceMode.AUTO
                AudioTestState.setSelectedMode(mode)
                val speaker = intent.getBooleanExtra(EXTRA_SPEAKER_ON, true)
                setSpeakerphone(speaker)
                stopSpeechRecognizer()
                AudioTestState.setTranscriptMode(false)
                captureManager.start(serviceScope, mode)
            }
            ACTION_START_TRANSCRIPT -> {
                startAsForeground()
                val speaker = intent.getBooleanExtra(EXTRA_SPEAKER_ON, true)
                setSpeakerphone(speaker)
                captureManager.stop()
                startSpeechRecognizer()
            }
            ACTION_SET_SPEAKER -> {
                val speaker = intent.getBooleanExtra(EXTRA_SPEAKER_ON, false)
                setSpeakerphone(speaker)
            }
            ACTION_STOP_AUDIO -> {
                stopAllAndFinish()
            }
        }
        return START_NOT_STICKY
    }

    private fun startAsForeground() {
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
            .setContentText("Listening to call audio on mic")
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

    private fun startSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            AudioTestState.setStatusMessage("SpeechRecognizer not available on this phone")
            return
        }
        transcriptActive = true
        AudioTestState.setTranscriptMode(true)
        AudioTestState.setListening(true)
        AudioTestState.setActiveSource("SpeechRecognizer")
        AudioTestState.setStatusMessage("Listening (Live Transcript)")
        launchSpeechRecognizerCycle()
    }

    private fun launchSpeechRecognizerCycle() {
        if (!transcriptActive) return
        mainHandler.post {
            if (!transcriptActive) return@post
            try {
                speechRecognizer?.destroy()
                val sr = SpeechRecognizer.createSpeechRecognizer(this)
                speechRecognizer = sr
                sr.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        AudioTestState.setSoundLevel(normalized)
                    }
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onError(error: Int) {
                        if (transcriptActive) {
                            mainHandler.postDelayed({ launchSpeechRecognizerCycle() }, 400)
                        }
                    }
                    override fun onResults(results: Bundle?) {
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (!text.isNullOrBlank()) {
                            AudioTestState.setLiveTranscript(text)
                        }
                        if (transcriptActive) {
                            mainHandler.postDelayed({ launchSpeechRecognizerCycle() }, 150)
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (!text.isNullOrBlank()) {
                            AudioTestState.setLiveTranscript(text)
                        }
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                }
                sr.startListening(intent)
            } catch (_: Exception) {
                AudioTestState.setStatusMessage("SpeechRecognizer error")
            }
        }
    }

    private fun stopSpeechRecognizer() {
        transcriptActive = false
        mainHandler.removeCallbacksAndMessages(null)
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    private fun stopAllAndFinish() {
        stopSpeechRecognizer()
        captureManager.stop()
        setSpeakerphone(false)
        AudioTestState.resetAudio()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopSpeechRecognizer()
        captureManager.stop()
        setSpeakerphone(false)
        AudioTestState.resetAudio()
        serviceScope.cancel()
        super.onDestroy()
    }
}
