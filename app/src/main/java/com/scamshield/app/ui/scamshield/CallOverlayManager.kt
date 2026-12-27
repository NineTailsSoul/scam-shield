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
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.CloudOff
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OverlayMode {
    HIDDEN,
    EDGE_PILL,      // Minimal side button (Trusted contacts or after timer expires); tap anytime mid-call to start AI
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
 * Floating call overlay positioned cleanly below caller photo/name/number
 * (or collapsed to an unobtrusive right-edge pill).
 */
object CallOverlayManager {

    private var composeView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var windowManager: WindowManager? = null
    private var windowParams: WindowManager.LayoutParams? = null
    private var hasUserDragged = false

    private val overlayMode = MutableStateFlow(OverlayMode.HIDDEN)
    val overlayModeFlow: StateFlow<OverlayMode> = overlayMode.asStateFlow()

    private val callerNumber = MutableStateFlow("")
    val callerNumberFlow: StateFlow<String> = callerNumber.asStateFlow()

    private val currentLanguage = MutableStateFlow("English / Hindi / Hinglish")
    val currentLanguageFlow: StateFlow<String> = currentLanguage.asStateFlow()

    private val autoHideSeconds = MutableStateFlow(0)
    val autoHideSecondsFlow: StateFlow<Int> = autoHideSeconds.asStateFlow()

    @SuppressLint("ClickableViewAccessibility")
    fun show(ctx: Context, number: String, mode: OverlayMode) {
        if (!Permission.showOverlay.check(ctx)) return
        val appCtx = ctx.applicationContext
        val spfGlobal = spf.Global(appCtx)

        callerNumber.value = number.ifBlank { "Unknown caller" }
        overlayMode.value = mode
        currentLanguage.value = spfGlobal.aiLanguage
        autoHideSeconds.value = spfGlobal.popupAutoHideSeconds
        hasUserDragged = false

        if (composeView != null) {
            updateWindowPlacement(appCtx, isCompact = (mode == OverlayMode.EDGE_PILL))
            return
        }

        val wm = appCtx.getSystemService(WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        applyPlacement(appCtx, params, isCompact = (mode == OverlayMode.EDGE_PILL))
        windowParams = params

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
                        val dx = (event.rawX - touchX).toInt()
                        val dy = (event.rawY - touchY).toInt()
                        if (kotlin.math.abs(dx) > 10 || kotlin.math.abs(dy) > 10) {
                            hasUserDragged = true
                        }
                        params.x = if ((params.gravity and Gravity.END) == Gravity.END) {
                            initialX - dx
                        } else {
                            initialX + dx
                        }
                        params.y = initialY + dy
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
                        onCollapseToEdge = {
                            overlayMode.value = OverlayMode.EDGE_PILL
                        },
                        onDismiss = {
                            hide(appCtx)
                        },
                        onCutCall = {
                            cutCall(appCtx)
                        },
                        onCompactStateChanged = { isCompact ->
                            updateWindowPlacement(appCtx, isCompact)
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
            windowParams = null
            owner.onDestroy()
            lifecycleOwner = null
        }
    }

    private fun applyPlacement(ctx: Context, params: WindowManager.LayoutParams, isCompact: Boolean) {
        val screenHeight = ctx.resources.displayMetrics.heightPixels.coerceAtLeast(1280)
        if (isCompact) {
            params.gravity = Gravity.CENTER_VERTICAL or Gravity.END
            params.x = 16
            params.y = 80
        } else {
            params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            params.x = 0
            // Lower half below caller photo/name/number, above bottom end-call button
            params.y = (screenHeight * 0.50f).toInt()
        }
    }

    private fun updateWindowPlacement(ctx: Context, isCompact: Boolean) {
        val view = composeView ?: return
        val params = windowParams ?: return
        if (!hasUserDragged) {
            applyPlacement(ctx, params, isCompact)
            try {
                windowManager?.updateViewLayout(view, params)
            } catch (_: Exception) {
            }
        }
    }

    fun hide(ctx: Context) {
        overlayMode.value = OverlayMode.HIDDEN
        hasUserDragged = false
        val view = composeView ?: return
        try {
            windowManager?.removeView(view)
        } catch (_: Exception) {
        }
        composeView = null
        windowParams = null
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
    onCollapseToEdge: () -> Unit,
    onDismiss: () -> Unit,
    onCutCall: () -> Unit,
    onCompactStateChanged: (Boolean) -> Unit,
) {
    val mode by CallOverlayManager.overlayModeFlow.collectAsState()
    val number by CallOverlayManager.callerNumberFlow.collectAsState()
    val activeLang by CallOverlayManager.currentLanguageFlow.collectAsState()
    val timerTotalSec by CallOverlayManager.autoHideSecondsFlow.collectAsState()
    val assessment by ScamAnalyzerState.assessment.collectAsState()
    var minimized by remember { mutableStateOf(false) }
    var remainingSec by remember { mutableIntStateOf(0) }

    if (mode == OverlayMode.HIDDEN) return

    // Always surface popup if HIGH fraud is detected
    LaunchedEffect(assessment.risk) {
        if (assessment.risk == ScamRiskLevel.HIGH && minimized) {
            minimized = false
        }
    }

    // Reset minimized when explicitly returning to prompt/live from edge pill
    LaunchedEffect(mode) {
        if (mode == OverlayMode.PROMPT_PROTECT || mode == OverlayMode.LIVE_AI) {
            minimized = false
        }
    }

    val isCompact = mode == OverlayMode.EDGE_PILL || minimized
    LaunchedEffect(isCompact) {
        onCompactStateChanged(isCompact)
    }

    // Popup auto-hide countdown (never hides HIGH fraud alerts)
    LaunchedEffect(mode, minimized, timerTotalSec, assessment.risk) {
        if (timerTotalSec <= 0 || isCompact || mode == OverlayMode.PAUSED ||
            (mode == OverlayMode.LIVE_AI && assessment.risk == ScamRiskLevel.HIGH)
        ) {
            remainingSec = 0
            return@LaunchedEffect
        }
        remainingSec = timerTotalSec
        while (remainingSec > 0) {
            delay(1000L)
            remainingSec -= 1
        }
        if (mode == OverlayMode.PROMPT_PROTECT) {
            onCollapseToEdge()
        } else if (mode == OverlayMode.LIVE_AI && assessment.risk != ScamRiskLevel.HIGH) {
            minimized = true
        }
    }

    val targetRiskColor = when {
        mode == OverlayMode.EDGE_PILL -> ScamColors.MonoAccent
        mode == OverlayMode.PROMPT_PROTECT -> ScamColors.MonoAccent
        mode == OverlayMode.PAUSED -> ScamColors.GreyUnknown
        assessment.risk == ScamRiskLevel.LOW -> ScamColors.MonoAccent
        assessment.risk == ScamRiskLevel.DELIVERY -> ScamColors.OrangeDelivery
        assessment.risk == ScamRiskLevel.HIGH -> ScamColors.RedDanger
        else -> ScamColors.GreyUnknown
    }
    val riskColor by animateColorAsState(targetValue = targetRiskColor, label = "popupRiskColor")

    val (riskIcon, riskLabel) = when (assessment.risk) {
        ScamRiskLevel.LOW -> Icons.Filled.VerifiedUser to assessment.label
        ScamRiskLevel.DELIVERY -> Icons.Filled.LocalShipping to assessment.label
        ScamRiskLevel.HIGH -> Icons.Filled.Warning to assessment.label
        ScamRiskLevel.UNKNOWN -> Icons.Filled.CloudOff to assessment.label
    }

    val pulseTransition = rememberInfiniteTransition(label = "livePulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "pulseAlpha"
    )

    // Compact Edge Pill (trusted contacts, minimized, or timer expired)
    if (isCompact) {
        val pillLabel = when (mode) {
            OverlayMode.EDGE_PILL -> "AI"
            OverlayMode.PAUSED -> "Off"
            OverlayMode.LIVE_AI -> when (assessment.risk) {
                ScamRiskLevel.HIGH -> "FRAUD"
                ScamRiskLevel.DELIVERY -> "Parcel"
                ScamRiskLevel.LOW -> "Safe"
                ScamRiskLevel.UNKNOWN -> "AI"
            }
            else -> "AI"
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(ScamColors.SurfaceCard.copy(alpha = 0.94f))
                .border(1.5.dp, riskColor, RoundedCornerShape(24.dp))
                .clickable {
                    if (mode == OverlayMode.EDGE_PILL) {
                        onStartProtect()
                    } else {
                        minimized = false
                    }
                }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (mode == OverlayMode.LIVE_AI) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(pulseAlpha)
                        .clip(CircleShape)
                        .background(riskColor)
                )
            }
            Icon(
                imageVector = if (mode == OverlayMode.EDGE_PILL) Icons.Filled.Shield else riskIcon,
                contentDescription = "Scam Shield",
                tint = riskColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = pillLabel,
                color = riskColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        return
    }

    // Expanded Compact Card (positioned below caller photo/name/number)
    Column(
        modifier = Modifier
            .widthIn(min = 286.dp, max = 336.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(ScamColors.SurfaceCard.copy(alpha = 0.96f))
            .border(1.dp, riskColor.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Minimal Top Header Row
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
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = when (mode) {
                            OverlayMode.PROMPT_PROTECT -> "Scam Shield"
                            OverlayMode.PAUSED -> "AI Paused"
                            else -> riskLabel
                        },
                        color = riskColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (remainingSec > 0) "$number · ${remainingSec}s" else number,
                        color = ScamColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
            IconButton(
                onClick = { minimized = true },
                modifier = Modifier.size(26.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CloseFullscreen,
                    contentDescription = "Minimize to edge button",
                    tint = ScamColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        when (mode) {
            OverlayMode.PROMPT_PROTECT -> {
                Text(
                    text = "Check this call with live AI? (Auto-enables speaker unless Root Mode is on)",
                    color = ScamColors.TextPrimary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onCollapseToEdge,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Later", color = ScamColors.TextSecondary, fontSize = 12.sp)
                    }
                    Button(
                        onClick = onStartProtect,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ScamColors.MonoAccent)
                    ) {
                        Text("Protect", color = ScamColors.OnMonoAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            OverlayMode.PAUSED -> {
                Text(
                    text = "AI listening stopped. Your call is still active.",
                    color = ScamColors.TextSecondary,
                    fontSize = 12.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Hide", color = ScamColors.TextSecondary, fontSize = 12.sp)
                    }
                    Button(
                        onClick = onStartProtect,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ScamColors.MonoAccent)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ScamColors.OnMonoAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Resume", color = ScamColors.OnMonoAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                                color = if (selected) ScamColors.OnMonoAccent else ScamColors.TextSecondary,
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
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )

                // "Ask them this" question box
                if (assessment.questionToAsk.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ScamColors.SurfaceElevated)
                            .padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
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
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Always show in RED state
                if (assessment.risk == ScamRiskLevel.HIGH) {
                    Text(
                        text = "Do not share OTP, PIN or password.",
                        color = ScamColors.RedDanger,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(ScamColors.RedDanger.copy(alpha = 0.14f))
                            .padding(horizontal = 9.dp, vertical = 6.dp)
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
                            .height(40.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.MicOff, contentDescription = null, tint = ScamColors.TextSecondary, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Stop AI", color = ScamColors.TextPrimary, fontSize = 12.sp)
                    }
                    Button(
                        onClick = onCutCall,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ScamColors.RedDanger)
                    ) {
                        Icon(Icons.Filled.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Cut Call", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
