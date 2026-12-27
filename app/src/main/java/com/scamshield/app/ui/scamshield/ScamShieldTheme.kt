package com.scamshield.app.ui.scamshield

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

enum class AppPaletteId(val displayName: String) {
    CRISP_MONO_LIGHT("1. Crisp Monochrome Light"),
    WARM_PAPER_LIGHT("2. Warm Paper & Ink"),
    COOL_SLATE_LIGHT("3. Cool Slate & Navy"),
    MONO_DARK("4. Monochrome Dark"),
}

data class ScamPalette(
    val id: AppPaletteId,
    val isDark: Boolean,
    val background: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val monoAccent: Color,
    val onMonoAccent: Color,
    val blueSafe: Color,
    val orangeDelivery: Color,
    val redDanger: Color,
    val greyUnknown: Color,
)

object ScamPalettes {
    val CrispMonoLight = ScamPalette(
        id = AppPaletteId.CRISP_MONO_LIGHT,
        isDark = false,
        background = Color(0xFFFAFAFA),
        surfaceCard = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFF4F4F5),
        borderSubtle = Color(0xFFE4E4E7),
        textPrimary = Color(0xFF111827),
        textSecondary = Color(0xFF6B7280),
        monoAccent = Color(0xFF18181B),
        onMonoAccent = Color(0xFFFFFFFF),
        blueSafe = Color(0xFF334155),
        orangeDelivery = Color(0xFFD97706),
        redDanger = Color(0xFFDC2626),
        greyUnknown = Color(0xFF6B7280),
    )

    val WarmPaperLight = ScamPalette(
        id = AppPaletteId.WARM_PAPER_LIGHT,
        isDark = false,
        background = Color(0xFFF7F6F2),
        surfaceCard = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFF0EFE9),
        borderSubtle = Color(0xFFE5E2DC),
        textPrimary = Color(0xFF1C1917),
        textSecondary = Color(0xFF78716C),
        monoAccent = Color(0xFF0F766E),
        onMonoAccent = Color(0xFFFFFFFF),
        blueSafe = Color(0xFF0F766E),
        orangeDelivery = Color(0xFFD97706),
        redDanger = Color(0xFFDC2626),
        greyUnknown = Color(0xFF78716C),
    )

    val CoolSlateLight = ScamPalette(
        id = AppPaletteId.COOL_SLATE_LIGHT,
        isDark = false,
        background = Color(0xFFF4F6F9),
        surfaceCard = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFEBF0F5),
        borderSubtle = Color(0xFFE2E8F0),
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF64748B),
        monoAccent = Color(0xFF1E293B),
        onMonoAccent = Color(0xFFFFFFFF),
        blueSafe = Color(0xFF1E293B),
        orangeDelivery = Color(0xFFD97706),
        redDanger = Color(0xFFDC2626),
        greyUnknown = Color(0xFF64748B),
    )

    val MonoDark = ScamPalette(
        id = AppPaletteId.MONO_DARK,
        isDark = true,
        background = Color(0xFF09090B),
        surfaceCard = Color(0xFF131316),
        surfaceElevated = Color(0xFF1C1C21),
        borderSubtle = Color(0xFF27272E),
        textPrimary = Color(0xFFF4F4F5),
        textSecondary = Color(0xFFA1A1AA),
        monoAccent = Color(0xFFE4E4E7),
        onMonoAccent = Color(0xFF09090B),
        blueSafe = Color(0xFF94A3B8),
        orangeDelivery = Color(0xFFF59E0B),
        redDanger = Color(0xFFEF4444),
        greyUnknown = Color(0xFF71717A),
    )

    fun byId(name: String): ScamPalette {
        return when (AppPaletteId.entries.firstOrNull { it.name == name }) {
            AppPaletteId.WARM_PAPER_LIGHT -> WarmPaperLight
            AppPaletteId.COOL_SLATE_LIGHT -> CoolSlateLight
            AppPaletteId.MONO_DARK -> MonoDark
            else -> CrispMonoLight
        }
    }
}

object ScamThemeState {
    var palette by mutableStateOf(ScamPalettes.CrispMonoLight)

    fun setPalette(name: String) {
        palette = ScamPalettes.byId(name)
    }
}

/**
 * Reactive color accessors backed by ScamThemeState.palette.
 */
object ScamColors {
    val Background: Color get() = ScamThemeState.palette.background
    val SurfaceCard: Color get() = ScamThemeState.palette.surfaceCard
    val SurfaceElevated: Color get() = ScamThemeState.palette.surfaceElevated
    val BorderSubtle: Color get() = ScamThemeState.palette.borderSubtle

    val TextPrimary: Color get() = ScamThemeState.palette.textPrimary
    val TextSecondary: Color get() = ScamThemeState.palette.textSecondary

    val MonoAccent: Color get() = ScamThemeState.palette.monoAccent
    val OnMonoAccent: Color get() = ScamThemeState.palette.onMonoAccent
    val BlueSafe: Color get() = ScamThemeState.palette.blueSafe
    val OrangeDelivery: Color get() = ScamThemeState.palette.orangeDelivery
    val RedDanger: Color get() = ScamThemeState.palette.redDanger
    val GreyUnknown: Color get() = ScamThemeState.palette.greyUnknown
    val AccentTeal: Color get() = ScamThemeState.palette.monoAccent
    val WarningAmber: Color get() = ScamThemeState.palette.orangeDelivery
}

@Composable
fun ScamShieldTheme(content: @Composable () -> Unit) {
    val p = ScamThemeState.palette
    val scheme = if (p.isDark) {
        darkColorScheme(
            primary = p.monoAccent,
            secondary = p.blueSafe,
            background = p.background,
            surface = p.surfaceCard,
            surfaceVariant = p.surfaceElevated,
            onPrimary = p.onMonoAccent,
            onSecondary = p.onMonoAccent,
            onBackground = p.textPrimary,
            onSurface = p.textPrimary,
            onSurfaceVariant = p.textSecondary,
            error = p.redDanger,
        )
    } else {
        lightColorScheme(
            primary = p.monoAccent,
            secondary = p.blueSafe,
            background = p.background,
            surface = p.surfaceCard,
            surfaceVariant = p.surfaceElevated,
            onPrimary = p.onMonoAccent,
            onSecondary = p.onMonoAccent,
            onBackground = p.textPrimary,
            onSurface = p.textPrimary,
            onSurfaceVariant = p.textSecondary,
            error = p.redDanger,
        )
    }
    MaterialTheme(
        colorScheme = scheme,
        content = content
    )
}
