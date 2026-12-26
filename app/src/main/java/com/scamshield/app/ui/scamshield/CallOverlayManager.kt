package com.scamshield.app.ui.scamshield

import android.annotation.SuppressLint
import android.content.Context
import android.content.Context.TELECOM_SERVICE
import android.content.Context.WINDOW_SERVICE
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.telecom.TelecomManager
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.scamshield.app.service.CallAudioService
import com.scamshield.app.service.ai.ScamAnalyzerState
import com.scamshield.app.service.ai.ScamRiskLevel
import com.scamshield.app.service.audio.AudioTestState
import com.scamshield.app.util.Permission
import com.scamshield.app.util.spf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OverlayMode {
    HIDDEN,
    PROMPT_PROTECT,
    LIVE_AI,
    PAUSED,
}

private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    fun onCreate() {
        savedStateController.performRestore(Bundle())
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }
}

/**
 * Minimal monochromatic floating overlay shown on top of the active call screen.
 * - Supports Stop AI mid-call without hanging up
 * - Supports instant Hindi / English / Hinglish switching
 * - Supports Blue/Silver (Low), Orange (Delivery), Red (High), Grey (Unknown)
 */
object CallOverlayManager {

    private var composeView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var windowManager: WindowManager? = null

    private val overlayMode = MutableStateFlow(OverlayMode.HIDDEN)
    val overlayModeFlow: StateFlow<OverlayMode> = overlayMode.asStateFlow()

    private val callerNumber = MutableStateFlow("")
    val callerNumberFlow: StateFlow<String> = callerNumber.asStateFlow()

    private val currentLanguage = MutableStateFlow("English / Hindi / Hinglish")
    val currentLanguageFlow: StateFlow<String> = currentLanguage.asStateFlow()

    @SuppressLint("ClickableViewAccessibility")
    fun show(ctx: Context, number: String, mode: OverlayMode) {
        if (!Permission.showOverlay.check(ctx)) return
        callerNumber.value = number.ifBlank { "Unknown caller" }
        overlayMode.value = mode
        currentLanguage.value = spf.Global(ctx).aiLanguage

        if (composeView != null) return

        val appCtx = ctx.applicationContext
        val wm = appCtx.getSystemService(WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = 140
        }

        val owner = OverlayLifecycleOwner().apply { onCreate() }
        lifecycleOwner = owner

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f

        val view = ComposeView(appCtx).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = initialX + (event.rawX - touchX).toInt()
                        params.y = initialY + (event.rawY - touchY).toInt()
                        try {
                            wm.updateViewLayout(this, params)
                        } catch (_: Exception) {
                        }
                    }
                }
                false
            }
            setContent {
                ScamShieldTheme {
                    CallPopupOverlayContent(
                        onStartProtect = {
                            overlayMode.value = OverlayMode.LIVE_AI
                            val rootMode = spf.Global(appCtx).isRootMode
                            CallAudioService.startAiProtection(
                                appCtx,
                                mode = AudioTestState.selectedMode.value,
                                rootMode = rootMode,
                                number = callerNumber.value
                            )
                        },
                        onPauseAi = {
                            overlayMode.value = OverlayMode.PAUSED
                            CallAudioService.pauseAiMidCall(appCtx)
                        },
                        onSwitchLang = { lang ->
                            currentLanguage.value = lang
                            CallAudioService.switchLanguage(appCtx, lang)
                        },
                        onDismiss = {
                            hide(appCtx)
                        },
                        onCutCall = {
                            cutCall(appCtx)
                        }
                    )
                }
            }
        }

        composeView = view
        try {
            wm.addView(view, params)
        } catch (_: Exception) {
            composeView = null
            owner.onDestroy()
            lifecycleOwner = null
        }
    }

    fun hide(ctx: Context) {
        overlayMode.value = OverlayMode.HIDDEN
        val view = composeView ?: return
        try {
            windowManager?.removeView(view)
        } catch (_: Exception) {
        }
        composeView = null
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
    }

    @SuppressLint("MissingPermission")
    private fun cutCall(ctx: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val tm = ctx.getSystemService(TELECOM_SERVICE) as TelecomManager
                @Suppress("DEPRECATION")
                tm.endCall()
            }
        } catch (_: Exception) {
        }
    }
}

@Composable
private fun CallPopupOverlayContent(
    onStartProtect: () -> Unit,
    onPauseAi: () -> Unit,
    onSwitchLang: (String) -> Unit,
    onDismiss: () -> Unit,
    onCutCall: () -> Unit,
) {
    val mode by CallOverlayManager.overlayModeFlow.collectAsState()
    val number by CallOverlayManager.callerNumberFlow.collectAsState()
    val activeLang by CallOverlayManager.currentLanguageFlow.collectAsState()
    val assessment by ScamAnalyzerState.assessment.collectAsState()
    var minimized by remember { mutableStateOf(false) }

    if (mode == OverlayMode.HIDDEN) return

    val targetRiskColor = when {
        mode == OverlayMode.PROMPT_PROTECT -> ScamColors.MonoAccent
        mode == OverlayMode.PAUSED -> ScamColors.GreyUnknown
        assessment.risk == ScamRiskLevel.LOW -> ScamColors.MonoAccent
        assessment.risk == ScamRiskLevel.DELIVERY -> ScamColors.OrangeDelivery
        assessment.risk == ScamRiskLevel.HIGH -> ScamColors.RedDanger
        else -> ScamColors.GreyUnknown
    }
    val riskColor by animateColorAsState(targetValue = targetRiskColor, label = "popupRiskColor")

    val (riskIcon, riskLabel) = when (assessment.risk) {
        ScamRiskLevel.LOW -> Icons.Filled.VerifiedUser to "No scam signs yet"
        ScamRiskLevel.DELIVERY -> Icons.Filled.LocalShipping to "Delivery / Service"
        ScamRiskLevel.HIGH -> Icons.Filled.Warning to "Likely fraud"
        ScamRiskLevel.UNKNOWN -> Icons.Filled.CloudOff to "Cannot hear / No internet"
    }

    val pulseTransition = rememberInfiniteTransition(label = "livePulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "pulseAlpha"
    )

    Column(
        modifier = Modifier
            .widthIn(min = 300.dp, max = 350.dp)
            .animateContentSize()
            .clip(RoundedCornerShape(18.dp))
            .background(ScamColors.SurfaceCard.copy(alpha = 0.97f))
            .border(1.dp, riskColor.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Minimal Monochrome Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (mode == OverlayMode.LIVE_AI) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .alpha(pulseAlpha)
                            .clip(CircleShape)
                            .background(riskColor)
                    )
                }
                Icon(
                    imageVector = when (mode) {
                        OverlayMode.PROMPT_PROTECT -> Icons.Filled.Shield
                        OverlayMode.PAUSED -> Icons.Filled.MicOff
                        else -> riskIcon
                    },
                    contentDescription = riskLabel,
                    tint = riskColor,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = when (mode) {
                            OverlayMode.PROMPT_PROTECT -> "Scam Shield"
                            OverlayMode.PAUSED -> "AI Paused"
                            else -> riskLabel
                        },
                        color = riskColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = number,
                        color = ScamColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
            IconButton(
                onClick = { minimized = !minimized },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = if (minimized) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                    contentDescription = "Minimize",
                    tint = ScamColors.TextSecondary
                )
            }
        }

        AnimatedVisibility(visible = !minimized) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (mode) {
                    OverlayMode.PROMPT_PROTECT -> {
                        Text(
                            text = "Start AI call protection? (Speaker turns on unless Root Mode is active.)",
                            color = ScamColors.TextPrimary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Dismiss", color = ScamColors.TextSecondary)
                            }
                            Button(
                                onClick = onStartProtect,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ScamColors.MonoAccent)
                            ) {
                                Text("Protect", color = ScamColors.Background, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    OverlayMode.PAUSED -> {
                        Text(
                            text = "AI listening stopped. Your call is still active.",
                            color = ScamColors.TextSecondary,
                            fontSize = 13.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Hide", color = ScamColors.TextSecondary)
                            }
                            Button(
                                onClick = onStartProtect,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ScamColors.MonoAccent)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ScamColors.Background, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Resume", color = ScamColors.Background, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    else -> {
                        // In-popup Language Toggle (EN | हिं | Mix)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "AI Lang:",
                                color = ScamColors.TextSecondary,
                                fontSize = 11.sp
                            )
                            val chips = listOf(
                                "English" to "EN",
                                "Hindi" to "हिं",
                                "English / Hindi / Hinglish" to "Mix"
                            )
                            chips.forEach { (full, short) ->
                                val selected = activeLang == full
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) ScamColors.MonoAccent else ScamColors.SurfaceElevated)
                                        .clickable { onSwitchLang(full) }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = short,
                                        color = if (selected) ScamColors.Background else ScamColors.TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        // Reason
                        Text(
                            text = assessment.reason,
                            color = ScamColors.TextPrimary,
                            fontSize = 14.sp,
                            lineHeight = 19.sp
                        )

                        // "Ask them this" question box
                        if (assessment.questionToAsk.isNotBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ScamColors.SurfaceElevated)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Ask them this:",
                                    color = ScamColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = assessment.questionToAsk,
                                    color = ScamColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        // Always show in RED state
                        if (assessment.risk == ScamRiskLevel.HIGH) {
                            Text(
                                text = "Do not share OTP, PIN or password.",
                                color = ScamColors.RedDanger,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ScamColors.RedDanger.copy(alpha = 0.14f))
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }

                        // Stop AI (keep call) + Cut Call
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onPauseAi,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.MicOff, contentDescription = null, tint = ScamColors.TextSecondary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Stop AI", color = ScamColors.TextPrimary, fontSize = 13.sp)
                            }
                            Button(
                                onClick = onCutCall,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ScamColors.RedDanger)
                            ) {
                                Icon(Icons.Filled.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Cut Call", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
