package com.scamshield.app.service

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Context.TELECOM_SERVICE
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import com.scamshield.app.db.TrustedContactsStore
import com.scamshield.app.service.audio.AudioTestState
import com.scamshield.app.ui.scamshield.CallOverlayManager
import com.scamshield.app.ui.scamshield.OverlayMode
import com.scamshield.app.ui.widgets.FloatingWindow
import com.scamshield.app.util.Permission
import com.scamshield.app.util.Util
import com.scamshield.app.util.logi
import com.scamshield.app.util.spf

class CallStateReceiver : BroadcastReceiver() {
    companion object {
        @Volatile
        private var lastCallNumber: String = ""
    }

    private var handler: Handler = Handler(Looper.getMainLooper())

    // Don't block calls that are not marked to block in CallScreenService.
    private fun shouldBlock(ctx: Context, currNumber: String): Boolean {
        // `numToBlock` and `lastCalledTime` are set in CallScreeningService,
        //   they are only set when the call is blocked by "answer + hang up"
        val spf = spf.Temporary(ctx)

        // 1. Check if the number matches
        val numToBlock = spf.lastCallToBlock
        if (numToBlock != Util.clearNumber(currNumber)) {
            return false
        }

        // 2. Check if the time since the `lastCalledTime` is less than 5 seconds,
        //   answer the call and hang up
        val lastCalledTime = spf.lastCallTime
        val now = System.currentTimeMillis()
        val tolerance = 5000 // 5 seconds
        return (now - lastCalledTime) < tolerance
    }

    private fun extractNumber(intent: Intent) : String {
        return intent.extras?.getString("incoming_number") ?: ""
    }

    override fun onReceive(ctx: Context, intent: Intent) {

        if (intent.action == "android.intent.action.PHONE_STATE") {

            val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)

            when (state) {
                // This is triggered when it starts ringing
                TelephonyManager.EXTRA_STATE_RINGING -> {
                    logi("RINGING")

                    // 1. Blocked by "Answer+HangUp"?
                    val rawNumber = extractNumber(intent)
                    if (rawNumber.isNotBlank()) lastCallNumber = rawNumber
                    val currNumber = rawNumber.ifBlank { lastCallNumber }

                    val block = shouldBlock(ctx, currNumber)
                    if (block) {
                        answerCall(ctx)
                    } else if (
                        spf.Global(ctx).isGloballyEnabled &&
                        Permission.recordAudio.check(ctx) &&
                        !TrustedContactsStore.isTrusted(ctx, currNumber)
                    ) {
                        try {
                            CallAudioService.preConnectAi(ctx, currNumber)
                        } catch (_: Exception) {
                        }
                    }
                }

                // This is triggered when a call is answered(in call)
                TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                    logi("IN CALL")
                    AudioTestState.setInCall(true)

                    // 1. Dismiss the Caller ID window
                    if (spf.CallerID(ctx).isEnabled) {
                        FloatingWindow.hide(ctx)
                    }

                    // 2. Hang-up the call after "hang-up-delay" seconds
                    val rawNumber = extractNumber(intent)
                    if (rawNumber.isNotBlank()) lastCallNumber = rawNumber
                    val currNumber = rawNumber.ifBlank { lastCallNumber }

                    val block = shouldBlock(ctx, currNumber)
                    if (block) {
                        // Schedule a delayed hang-up task.
                        val delay = spf.Temporary(ctx).hangUpDelay.toLong() * 1000

                        handler.postDelayed({
                            endCall(ctx)
                        }, delay)
                    } else if (spf.Global(ctx).isGloballyEnabled && Permission.recordAudio.check(ctx)) {
                        val spfGlobal = spf.Global(ctx)
                        val isTrusted = TrustedContactsStore.isTrusted(ctx, currNumber)
                        if (isTrusted) {
                            // Trusted caller: keep screen clear, show only compact side button for optional mid-call AI start
                            CallOverlayManager.show(ctx, currNumber, OverlayMode.EDGE_PILL)
                        } else {
                            val autoStart = spfGlobal.isAutoProtectOnPickup || spfGlobal.isAudioTestAutoStart
                            if (autoStart) {
                                CallOverlayManager.show(ctx, currNumber, OverlayMode.LIVE_AI)
                                try {
                                    CallAudioService.startAiProtection(
                                        ctx,
                                        mode = AudioTestState.selectedMode.value,
                                        rootMode = spfGlobal.isRootMode,
                                        number = currNumber
                                    )
                                } catch (_: Exception) {
                                }
                            } else {
                                CallOverlayManager.show(ctx, currNumber, OverlayMode.PROMPT_PROTECT)
                            }
                        }
                    }
                }

                // This is triggered when any call ends
                TelephonyManager.EXTRA_STATE_IDLE -> {
                    logi("IDLE")
                    lastCallNumber = ""
                    AudioTestState.setInCall(false)
                    CallOverlayManager.hide(ctx)
                    try {
                        CallAudioService.stop(ctx)
                    } catch (_: Exception) {
                    }

                    // 1. Dismiss the Caller ID window
                    if (spf.CallerID(ctx).isEnabled) {
                        FloatingWindow.hide(ctx)
                    }

                    // 2. When the call ends before the hang-up delay, kill the hang-up task,
                    //  to prevent killing any following calls by mistake.
                    handler.removeCallbacksAndMessages(null)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun answerCall(ctx: Context) {
        val telMgr = ctx.getSystemService(TELECOM_SERVICE) as TelecomManager
        telMgr.acceptRingingCall()
        logi("answer call")
    }
    @SuppressLint("MissingPermission")
    private fun endCall(ctx: Context) {
        val telMgr = ctx.getSystemService(TELECOM_SERVICE) as TelecomManager
        telMgr.endCall()
        logi("end call")
    }
}