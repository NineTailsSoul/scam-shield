package com.scamshield.app.ui.setting

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.scamshield.app.G
import com.scamshield.app.service.CallAccessibilityService
import com.scamshield.app.service.CallAudioService
import com.scamshield.app.service.audio.AudioSourceMode
import com.scamshield.app.service.audio.AudioTestState
import com.scamshield.app.ui.M
import com.scamshield.app.ui.widgets.ColumnSpaced
import com.scamshield.app.ui.widgets.GreyText
import com.scamshield.app.ui.widgets.PopupDialog
import com.scamshield.app.ui.widgets.PopupSize
import com.scamshield.app.ui.widgets.RowVCenterSpaced
import com.scamshield.app.ui.widgets.StrokeButton
import com.scamshield.app.ui.widgets.SwitchBox
import com.scamshield.app.util.Permission
import com.scamshield.app.util.PermissionWrapper
import com.scamshield.app.util.spf
import kotlin.math.roundToInt

@Composable
fun AudioDebugDialog(trigger: MutableState<Boolean>) {
    val ctx = LocalContext.current
    val C = G.palette

    val isListening by AudioTestState.isListening.collectAsState()
    val isTranscriptMode by AudioTestState.isTranscriptMode.collectAsState()
    val activeSource by AudioTestState.activeSource.collectAsState()
    val soundLevel by AudioTestState.soundLevel.collectAsState()
    val liveTranscript by AudioTestState.liveTranscript.collectAsState()
    val statusMessage by AudioTestState.statusMessage.collectAsState()
    val speakerOn by AudioTestState.speakerOn.collectAsState()
    val selectedMode by AudioTestState.selectedMode.collectAsState()

    var micGranted by remember { mutableStateOf(Permission.recordAudio.isGranted) }
    var phoneStateGranted by remember { mutableStateOf(Permission.phoneState.isGranted) }
    var a11yEnabled by remember { mutableStateOf(CallAccessibilityService.isEnabled(ctx)) }
    var autoStartOnCall by remember { mutableStateOf(spf.Global(ctx).isAudioTestAutoStart) }

    LifecycleResumeEffect(Unit) {
        micGranted = Permission.recordAudio.check(ctx)
        Permission.recordAudio.isGranted = micGranted
        phoneStateGranted = Permission.phoneState.check(ctx)
        Permission.phoneState.isGranted = phoneStateGranted
        a11yEnabled = CallAccessibilityService.isEnabled(ctx)
        onPauseOrDispose {}
    }

    val animatedLevel by animateFloatAsState(targetValue = soundLevel, label = "soundLevel")

    PopupDialog(
        trigger = trigger,
        popupSize = PopupSize(maxWidthPercentage = 0.94f, minWidthDp = 320, maxWidthDp = 600),
        title = {
            Text(
                text = "Phase 2: Call Audio Test",
                color = C.infoBlue,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        },
        content = {
            ColumnSpaced(12) {
                // 1. Setup status
                RowVCenterSpaced(8) {
                    StrokeButton(
                        label = if (micGranted) "Mic: OK" else "Grant Mic",
                        color = if (micGranted) C.success else C.warning,
                    ) {
                        G.permissionChain.ask(ctx, listOf(PermissionWrapper(Permission.recordAudio))) { ok ->
                            micGranted = ok
                        }
                    }
                    StrokeButton(
                        label = if (phoneStateGranted) "Phone: OK" else "Grant Phone",
                        color = if (phoneStateGranted) C.success else C.warning,
                    ) {
                        G.permissionChain.ask(ctx, listOf(PermissionWrapper(Permission.phoneState))) { ok ->
                            phoneStateGranted = ok
                        }
                    }
                }

                RowVCenterSpaced(8) {
                    StrokeButton(
                        label = if (a11yEnabled) "Accessibility: ON" else "Enable Accessibility",
                        color = if (a11yEnabled) C.success else C.warning,
                    ) {
                        ctx.startActivity(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        )
                    }
                }

                // Auto-start during call
                Row(
                    modifier = M.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Auto-listen on call pickup (speaker ON)",
                        color = C.textGrey,
                        fontSize = 14.sp,
                        modifier = M.weight(1f).padding(end = 8.dp)
                    )
                    SwitchBox(checked = autoStartOnCall) { checked ->
                        if (checked) {
                            G.permissionChain.ask(
                                ctx,
                                listOf(
                                    PermissionWrapper(Permission.recordAudio),
                                    PermissionWrapper(Permission.phoneState),
                                )
                            ) { ok ->
                                if (ok) {
                                    spf.Global(ctx).isAudioTestAutoStart = true
                                    autoStartOnCall = true
                                }
                            }
                        } else {
                            spf.Global(ctx).isAudioTestAutoStart = false
                            autoStartOnCall = false
                        }
                    }
                }

                // 2. Audio source mode selector
                Text(
                    text = "Audio Source:",
                    color = C.infoBlue,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                RowVCenterSpaced(6) {
                    AudioSourceMode.entries.forEach { mode ->
                        val label = when (mode) {
                            AudioSourceMode.AUTO -> "Auto"
                            AudioSourceMode.VOICE_RECOGNITION -> "VOICE_REC"
                            AudioSourceMode.UNPROCESSED -> "UNPROC"
                        }
                        val isSel = selectedMode == mode
                        StrokeButton(
                            label = label,
                            color = if (isSel) C.teal200 else C.disabled,
                        ) {
                            AudioTestState.setSelectedMode(mode)
                            if (isListening && !isTranscriptMode) {
                                CallAudioService.startAudio(ctx, mode, speakerOn = speakerOn)
                            }
                        }
                    }
                }

                // 3. Sound level bar
                ColumnSpaced(4) {
                    Row(
                        modifier = M.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Source: $activeSource",
                            color = C.textGrey,
                            fontSize = 13.sp,
                        )
                        Text(
                            text = "${(animatedLevel * 100).roundToInt()}%",
                            color = if (animatedLevel > 0.15f) C.success else C.textGrey,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = M
                            .fillMaxWidth()
                            .height(18.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(C.disabled.copy(alpha = 0.25f))
                    ) {
                        Box(
                            modifier = M
                                .fillMaxWidth(animatedLevel.coerceIn(0.02f, 1f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    when {
                                        animatedLevel > 0.6f -> C.warning
                                        animatedLevel > 0.12f -> C.success
                                        else -> C.infoBlue
                                    }
                                )
                        )
                    }
                    GreyText("Status: $statusMessage")
                }

                // 4. Live transcript box (RAM only, never saved)
                Column(
                    modifier = M
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(C.disabled.copy(alpha = 0.15f))
                        .padding(12.dp)
                ) {
                    Text(
                        text = "Live Transcript (RAM only):",
                        color = C.infoBlue,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = M.height(4.dp))
                    Text(
                        text = liveTranscript.ifBlank { "Tap 'Live Transcript' below and speak, or test during a call on speaker." },
                        color = C.textGrey,
                        fontSize = 15.sp,
                    )
                }

                // 5. Controls
                RowVCenterSpaced(8) {
                    StrokeButton(
                        label = "Mic Level",
                        color = C.teal200,
                    ) {
                        G.permissionChain.ask(ctx, listOf(PermissionWrapper(Permission.recordAudio))) { ok ->
                            if (ok) {
                                CallAudioService.startAudio(ctx, selectedMode, speakerOn = true)
                            }
                        }
                    }
                    StrokeButton(
                        label = "Live Transcript",
                        color = C.infoBlue,
                    ) {
                        G.permissionChain.ask(ctx, listOf(PermissionWrapper(Permission.recordAudio))) { ok ->
                            if (ok) {
                                CallAudioService.startTranscript(ctx, speakerOn = true)
                            }
                        }
                    }
                    if (isListening) {
                        StrokeButton(
                            label = "Stop",
                            color = C.error,
                        ) {
                            CallAudioService.stop(ctx)
                        }
                    }
                }

                if (isListening) {
                    StrokeButton(
                        label = if (speakerOn) "Speaker: ON (tap to turn OFF)" else "Speaker: OFF (tap to turn ON)",
                        color = if (speakerOn) C.success else C.warning,
                    ) {
                        CallAudioService.setSpeaker(ctx, !speakerOn)
                    }
                }
            }
        }
    )
}
