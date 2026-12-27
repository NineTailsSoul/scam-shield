package com.scamshield.app.ui.scamshield

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Custom theme-reactive Scam Shield brand mark (no old shield or telephone clichés).
 * Represents twin protective acoustic waves guarding an inner prism core.
 * Smoothly adapts between Warm Paper & Ink (Light) and Monochrome Dark.
 */
@Composable
fun ScamShieldLogo(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    isActivePulse: Boolean = false,
) {
    val isDark = ScamThemeState.palette.isDark

    val containerBg by animateColorAsState(
        targetValue = if (isDark) Color(0xFF18181D) else Color(0xFFECEAE2),
        animationSpec = tween(350),
        label = "logoBg"
    )
    val primaryStroke by animateColorAsState(
        targetValue = if (isDark) Color(0xFFF4F4F5) else Color(0xFF0F766E),
        animationSpec = tween(350),
        label = "logoPrimary"
    )
    val secondaryStroke by animateColorAsState(
        targetValue = if (isDark) Color(0xFF94A3B8) else Color(0xFF1C1917),
        animationSpec = tween(350),
        label = "logoSecondary"
    )

    val pulseTransition = rememberInfiniteTransition(label = "logoPulse")
    val waveScale by pulseTransition.animateFloat(
        initialValue = if (isActivePulse) 0.92f else 1f,
        targetValue = if (isActivePulse) 1.06f else 1f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "waveScale"
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f

        // Squircle backdrop
        drawRoundRect(
            color = containerBg,
            topLeft = Offset(0f, 0f),
            size = Size(w, h),
            cornerRadius = CornerRadius(w * 0.28f, h * 0.28f)
        )
        drawRoundRect(
            color = secondaryStroke.copy(alpha = 0.22f),
            topLeft = Offset(1f, 1f),
            size = Size(w - 2f, h - 2f),
            cornerRadius = CornerRadius(w * 0.28f, h * 0.28f),
            style = Stroke(width = w * 0.045f)
        )

        // Outer twin acoustic arcs (left & right sound guard)
        val arcRadius = w * 0.34f * waveScale
        val arcStroke = Stroke(width = w * 0.075f, cap = StrokeCap.Round)
        drawArc(
            color = secondaryStroke.copy(alpha = 0.72f),
            startAngle = 132f,
            sweepAngle = 96f,
            useCenter = false,
            topLeft = Offset(cx - arcRadius, cy - arcRadius),
            size = Size(arcRadius * 2f, arcRadius * 2f),
            style = arcStroke
        )
        drawArc(
            color = secondaryStroke.copy(alpha = 0.72f),
            startAngle = -48f,
            sweepAngle = 96f,
            useCenter = false,
            topLeft = Offset(cx - arcRadius, cy - arcRadius),
            size = Size(arcRadius * 2f, arcRadius * 2f),
            style = arcStroke
        )

        // Inner upright guardian prism diamond
        val prismPath = Path().apply {
            moveTo(cx, cy - h * 0.24f)
            lineTo(cx + w * 0.17f, cy)
            lineTo(cx, cy + h * 0.24f)
            lineTo(cx - w * 0.17f, cy)
            close()
        }
        drawPath(
            path = prismPath,
            color = primaryStroke
        )

        // Crisp inner core dot
        drawCircle(
            color = containerBg,
            radius = w * 0.06f,
            center = Offset(cx, cy)
        )
    }
}
