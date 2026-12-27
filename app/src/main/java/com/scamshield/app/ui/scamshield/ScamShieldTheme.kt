package com.scamshield.app.ui.scamshield

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.scamshield.app.util.spf

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromPref(name: String?): AppThemeMode = when (name) {
            AppPaletteId.MONO_DARK.name, DARK.name -> DARK
            AppPaletteId.WARM_PAPER_LIGHT.name, LIGHT.name -> LIGHT
            else -> SYSTEM
        }
    }
}

enum class AppPaletteId {
    WARM_PAPER_LIGHT,
    MONO_DARK,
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
        return if (name == AppPaletteId.MONO_DARK.name) MonoDark else WarmPaperLight
    }
}

object ScamThemeState {
    var mode by mutableStateOf(AppThemeMode.SYSTEM)
    var palette by mutableStateOf(ScamPalettes.WarmPaperLight)

    fun setMode(newMode: AppThemeMode, systemDark: Boolean) {
        mode = newMode
        val dark = when (newMode) {
            AppThemeMode.SYSTEM -> systemDark
            AppThemeMode.LIGHT -> false
            AppThemeMode.DARK -> true
        }
        palette = if (dark) ScamPalettes.MonoDark else ScamPalettes.WarmPaperLight
    }

    fun applyPref(ctx: Context, prefValue: String) {
        val parsed = AppThemeMode.fromPref(prefValue)
        val systemDark =
            (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        setMode(parsed, systemDark)
    }
}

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
    val ctx = LocalContext.current
    val spfGlobal = remember(ctx) { spf.Global(ctx) }
    val systemDark = isSystemInDarkTheme()
    val desiredMode = AppThemeMode.fromPref(spfGlobal.uiPalette)
    val expectedDark = when (desiredMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    if (ScamThemeState.mode != desiredMode || ScamThemeState.palette.isDark != expectedDark) {
        ScamThemeState.setMode(desiredMode, systemDark)
    }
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
