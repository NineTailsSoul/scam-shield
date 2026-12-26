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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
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
 * Floating Compose overlay shown on top of the active call screen.
 * - Shows BLUE / RED / GREY live risk status with icon + label
 * - Shows one "Ask them this" question
 * - Always shows "Do not share OTP, PIN or password." in RED state
 * - Big "Cut call" button (never cuts automatically)
 */
object CallOverlayManager {

    private var composeView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var windowManager: WindowManager? = null

    private val overlayMode = MutableStateFlow(OverlayMode.HIDDEN)
    val overlayModeFlow: StateFlow<OverlayMode> = overlayMode.asStateFlow()

    private val callerNumber = MutableStateFlow("")
    val callerNumberFlow: StateFlow<String> = callerNumber.asStateFlow()

    @SuppressLint("ClickableViewAccessibility")
    fun show(ctx: Context, number: String, mode: OverlayMode) {
        if (!Permission.showOverlay.check(ctx)) return
        callerNumber.value = number.ifBlank { "Unknown caller" }
        overlayMode.value = mode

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
                                rootMode = rootMode
                            )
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
    onDismiss: () -> Unit,
    onCutCall: () -> Unit,
) {
    val mode by CallOverlayManager.overlayModeFlow.collectAsState()
    val number by CallOverlayManager.callerNumberFlow.collectAsState()
    val assessment by ScamAnalyzerState.assessment.collectAsState()
    var minimized by remember { mutableStateOf(false) }

    if (mode == OverlayMode.HIDDEN) return

    val targetRiskColor = when {
        mode == OverlayMode.PROMPT_PROTECT -> ScamColors.BlueSafe
        assessment.risk == ScamRiskLevel.LOW -> ScamColors.BlueSafe
        assessment.risk == ScamRiskLevel.HIGH -> ScamColors.RedDanger
        else -> ScamColors.GreyUnknown
    }
    val riskColor by animateColorAsState(targetValue = targetRiskColor, label = "popupRiskColor")

    val (riskIcon, riskLabel) = when (assessment.risk) {
        ScamRiskLevel.LOW -> Icons.Filled.VerifiedUser to "No scam signs yet"
        ScamRiskLevel.HIGH -> Icons.Filled.Warning to "Likely fraud"
        ScamRiskLevel.UNKNOWN -> Icons.Filled.CloudOff to "Cannot hear / No internet"
    }

    Column(
        modifier = Modifier
            .widthIn(min = 300.dp, max = 350.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(ScamColors.Background.copy(alpha = 0.96f))
            .border(2.dp, riskColor, RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Bar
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
                Icon(
                    imageVector = if (mode == OverlayMode.PROMPT_PROTECT) Icons.Filled.Shield else riskIcon,
                    contentDescription = riskLabel,
                    tint = riskColor,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(
                        text = if (mode == OverlayMode.PROMPT_PROTECT) "Scam Shield" else riskLabel,
                        color = riskColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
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

        if (!minimized) {
            if (mode == OverlayMode.PROMPT_PROTECT) {
                Text(
                    text = "Turn on AI fraud protection for this call? (Speaker will turn on unless Root Mode is active.)",
                    color = ScamColors.TextPrimary,
                    fontSize = 14.sp,
                    lineHeight = 19.sp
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
                        colors = ButtonDefaults.buttonColors(containerColor = ScamColors.BlueSafe)
                    ) {
                        Text("Protect Call", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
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
                            color = ScamColors.AccentTeal,
                            fontSize = 12.sp,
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
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ScamColors.RedDanger.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }

                // Big Cut Call button (never automatic)
                Button(
                    onClick = onCutCall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ScamColors.RedDanger)
                ) {
                    Icon(Icons.Filled.CallEnd, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = "Cut Call",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
