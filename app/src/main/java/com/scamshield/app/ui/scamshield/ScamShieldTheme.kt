package com.scamshield.app.ui.scamshield

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object ScamColors {
    val Background = Color(0xFF0B0F17)
    val SurfaceCard = Color(0xFF141B29)
    val SurfaceElevated = Color(0xFF1D273B)
    val BorderSubtle = Color(0xFF28344B)

    val TextPrimary = Color(0xFFF3F6FC)
    val TextSecondary = Color(0xFF9AA7BD)

    val BlueSafe = Color(0xFF1E88E5)
    val RedDanger = Color(0xFFE53935)
    val GreyUnknown = Color(0xFF6E7785)
    val AccentTeal = Color(0xFF26A69A)
    val WarningAmber = Color(0xFFFFB300)
}

private val ScamDarkScheme = darkColorScheme(
    primary = ScamColors.BlueSafe,
    secondary = ScamColors.AccentTeal,
    background = ScamColors.Background,
    surface = ScamColors.SurfaceCard,
    surfaceVariant = ScamColors.SurfaceElevated,
    onPrimary = Color.White,
    onSecondary = Color.White,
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
