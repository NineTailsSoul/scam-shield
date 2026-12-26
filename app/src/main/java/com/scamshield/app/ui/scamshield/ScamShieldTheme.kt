package com.scamshield.app.ui.scamshield

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Monochromatic dark palette (Graphite / Zinc) with semantic alert accents.
 */
object ScamColors {
    val Background = Color(0xFF09090B)
    val SurfaceCard = Color(0xFF131316)
    val SurfaceElevated = Color(0xFF1C1C21)
    val BorderSubtle = Color(0xFF27272E)

    val TextPrimary = Color(0xFFF4F4F5)
    val TextSecondary = Color(0xFFA1A1AA)

    // Monochromatic primary + semantic states
    val MonoAccent = Color(0xFFE4E4E7)     // Clean monochrome highlight
    val BlueSafe = Color(0xFF94A3B8)       // Calm slate (no scam signs yet)
    val OrangeDelivery = Color(0xFFF59E0B) // Delivery / Service call
    val RedDanger = Color(0xFFEF4444)      // Likely fraud
    val GreyUnknown = Color(0xFF71717A)    // Cannot hear / No internet
    val AccentTeal = Color(0xFFE4E4E7)     // Monochrome silver accent
    val WarningAmber = Color(0xFFF59E0B)
}

private val ScamDarkScheme = darkColorScheme(
    primary = ScamColors.MonoAccent,
    secondary = ScamColors.BlueSafe,
    background = ScamColors.Background,
    surface = ScamColors.SurfaceCard,
    surfaceVariant = ScamColors.SurfaceElevated,
    onPrimary = Color(0xFF09090B),
    onSecondary = Color(0xFF09090B),
    onBackground = ScamColors.TextPrimary,
    onSurface = ScamColors.TextPrimary,
    onSurfaceVariant = ScamColors.TextSecondary,
    error = ScamColors.RedDanger,
)

@Composable
fun ScamShieldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ScamDarkScheme,
        content = content
    )
}
