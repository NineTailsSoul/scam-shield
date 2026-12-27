package com.scamshield.app.ui.scamshield

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.scamshield.app.R

/**
 * Theme-reactive Scam Shield brand logo (switches cleanly between light & dark PNG assets
 * with smooth crossfade and optional gentle active pulse).
 */
@Composable
fun ScamShieldLogo(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    isActivePulse: Boolean = false,
) {
    val isDark = ScamThemeState.palette.isDark

    val pulseTransition = rememberInfiniteTransition(label = "logoPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = if (isActivePulse) 0.97f else 1f,
        targetValue = if (isActivePulse) 1.04f else 1f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "pulseScale"
    )

    val shape = RoundedCornerShape(size * 0.26f)

    Crossfade(
        targetState = isDark,
        animationSpec = tween(350),
        modifier = modifier
            .size(size)
            .scale(pulseScale)
            .clip(shape)
            .border(1.dp, ScamColors.BorderSubtle, shape),
        label = "logoThemeCrossfade"
    ) { dark ->
        Image(
            painter = painterResource(
                id = if (dark) R.drawable.scam_logo_dark else R.drawable.scam_logo_light
            ),
            contentDescription = "Scam Shield Logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}
