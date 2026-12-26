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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.scamshield.app.G
import com.scamshield.app.service.CallAccessibilityService
import com.scamshield.app.service.CallAudioService
import com.scamshield.app.service.ai.ScamAnalyzerState
import com.scamshield.app.service.ai.ScamRiskLevel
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
    val activeSource by AudioTestState.activeSource.collectAsState()
    val soundLevel by AudioTestState.soundLevel.collectAsState()
    val statusMessage by AudioTestState.statusMessage.collectAsState()
    val speakerOn by AudioTestState.speakerOn.collectAsState()
    val selectedMode by AudioTestState.selectedMode.collectAsState()
    val assessment by ScamAnalyzerState.assessment.collectAsState()

    var micGranted by remember { mutableStateOf(Permission.recordAudio.isGranted) }
    var phoneStateGranted by remember { mutableStateOf(Permission.phoneState.isGranted) }
    var a11yEnabled by remember { mutableStateOf(CallAccessibilityService.isEnabled(ctx)) }
    var autoStartOnCall by remember { mutableStateOf(spf.Global(ctx).isAudioTestAutoStart) }
    var rootMode by remember { mutableStateOf(spf.Global(ctx).isRootMode) }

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
                text = "Audio & Live AI Test",
                color = C.infoBlue,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        },
        content = {
            ColumnSpaced(12) {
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

                Row(
                    modifier = M.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Auto-protect on call pickup",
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

                Row(
                    modifier = M.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Root Mode (internal call audio, no speaker)",
                        color = C.textGrey,
                        fontSize = 14.sp,
                        modifier = M.weight(1f).padding(end = 8.dp)
                    )
                    SwitchBox(checked = rootMode) { checked ->
                        spf.Global(ctx).isRootMode = checked
                        rootMode = checked
                        AudioTestState.setRootMode(checked)
                    }
                }

                Text(
                    text = "Mic Fallback Source:",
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
                        }
                    }
                }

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

                // Live AI Assessment Card
                val riskColor = when (assessment.risk) {
                    ScamRiskLevel.LOW -> Color(0xFF94A3B8)
                    ScamRiskLevel.DELIVERY -> Color(0xFFF59E0B)
                    ScamRiskLevel.HIGH -> Color(0xFFEF4444)
                    ScamRiskLevel.UNKNOWN -> Color(0xFF71717A)
                }
                Column(
                    modifier = M
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(riskColor.copy(alpha = 0.2f))
                        .padding(12.dp)
                ) {
                    Text(
                        text = assessment.label,
                        color = riskColor,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = M.height(4.dp))
                    Text(
                        text = assessment.reason,
                        color = C.textGrey,
                        fontSize = 14.sp,
                    )
                    if (assessment.questionToAsk.isNotBlank()) {
                        Spacer(modifier = M.height(6.dp))
                        Text(
                            text = "Ask them: ${assessment.questionToAsk}",
                            color = C.infoBlue,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    assessment.warningBanner?.let { warn ->
                        Spacer(modifier = M.height(6.dp))
                        Text(
                            text = warn,
                            color = Color(0xFFE53935),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                RowVCenterSpaced(8) {
                    StrokeButton(
                        label = "Mic Only",
                        color = C.teal200,
                    ) {
                        G.permissionChain.ask(ctx, listOf(PermissionWrapper(Permission.recordAudio))) { ok ->
                            if (ok) {
                                CallAudioService.startAudio(ctx, selectedMode, speakerOn = !rootMode, rootMode = rootMode)
                            }
                        }
                    }
                    StrokeButton(
                        label = "Live AI",
                        color = C.infoBlue,
                    ) {
                        G.permissionChain.ask(ctx, listOf(PermissionWrapper(Permission.recordAudio))) { ok ->
                            if (ok) {
                                CallAudioService.startAiProtection(ctx, selectedMode, rootMode = rootMode)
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

                if (isListening && !rootMode) {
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
