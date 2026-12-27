package com.scamshield.app.ui.main

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.scamshield.app.G
import com.scamshield.app.ui.scamshield.AppUiLang
import com.scamshield.app.ui.scamshield.CyberHelpScreen
import com.scamshield.app.ui.scamshield.HomeScreen
import com.scamshield.app.ui.scamshield.OnboardingScreen
import com.scamshield.app.ui.scamshield.ScamColors
import com.scamshield.app.ui.scamshield.ScamSettingsScreen
import com.scamshield.app.ui.scamshield.ScamShieldTheme
import com.scamshield.app.ui.scamshield.ScamThemeState
import com.scamshield.app.util.spf

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val spfGlobal = spf.Global(this)
        AppUiLang.isHindi.value = (spfGlobal.language == "hi")
        ScamThemeState.applyPref(this, spfGlobal.uiPalette)

        setContent {
            ScamShieldTheme {
                val view = LocalView.current
                val isDark = ScamThemeState.palette.isDark
                SideEffect {
                    WindowCompat.getInsetsController(window, view)
                        .isAppearanceLightStatusBars = !isDark
                }

                G.permissionChain.Compose()

                var showOnboarding by rememberSaveable {
                    mutableStateOf(!spfGlobal.hasCompletedOnboarding)
                }
                var selectedTab by rememberSaveable { mutableIntStateOf(0) }
                val animatedBg by animateColorAsState(
                    targetValue = ScamColors.Background,
                    animationSpec = tween(350),
                    label = "rootBg"
                )
                val animatedBarBg by animateColorAsState(
                    targetValue = ScamColors.SurfaceCard,
                    animationSpec = tween(350),
                    label = "navBarBg"
                )

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = animatedBg
                ) {
                    AnimatedContent(
                        targetState = showOnboarding,
                        transitionSpec = {
                            fadeIn(tween(280)) togetherWith fadeOut(tween(220))
                        },
                        label = "onboardingTransition"
                    ) { onboarding ->
                        if (onboarding) {
                            Box(modifier = Modifier.systemBarsPadding()) {
                                OnboardingScreen(
                                    onContinue = {
                                        spfGlobal.hasCompletedOnboarding = true
                                        showOnboarding = false
                                    }
                                )
                            }
                        } else {
                            Scaffold(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .systemBarsPadding(),
                                containerColor = animatedBg,
                                bottomBar = {
                                    NavigationBar(
                                        containerColor = animatedBarBg,
                                    ) {
                                        NavigationBarItem(
                                            selected = selectedTab == 0,
                                            onClick = { selectedTab = 0 },
                                            icon = { Icon(Icons.Filled.Home, contentDescription = "Home") },
                                            label = { Text("Home") },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = ScamColors.MonoAccent,
                                                selectedTextColor = ScamColors.MonoAccent,
                                                unselectedIconColor = ScamColors.TextSecondary,
                                                unselectedTextColor = ScamColors.TextSecondary,
                                                indicatorColor = ScamColors.MonoAccent.copy(alpha = 0.14f)
                                            )
                                        )
                                        NavigationBarItem(
                                            selected = selectedTab == 1,
                                            onClick = { selectedTab = 1 },
                                            icon = { Icon(Icons.Filled.Security, contentDescription = "Cyber Help") },
                                            label = { Text("Cyber Help") },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = ScamColors.MonoAccent,
                                                selectedTextColor = ScamColors.MonoAccent,
                                                unselectedIconColor = ScamColors.TextSecondary,
                                                unselectedTextColor = ScamColors.TextSecondary,
                                                indicatorColor = ScamColors.MonoAccent.copy(alpha = 0.14f)
                                            )
                                        )
                                        NavigationBarItem(
                                            selected = selectedTab == 2,
                                            onClick = { selectedTab = 2 },
                                            icon = { Icon(Icons.Filled.Settings, contentDescription = "Settings") },
                                            label = { Text("Settings") },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = ScamColors.MonoAccent,
                                                selectedTextColor = ScamColors.MonoAccent,
                                                unselectedIconColor = ScamColors.TextSecondary,
                                                unselectedTextColor = ScamColors.TextSecondary,
                                                indicatorColor = ScamColors.MonoAccent.copy(alpha = 0.14f)
                                            )
                                        )
                                    }
                                }
                            ) { padding ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(padding)
                                ) {
                                    AnimatedContent(
                                        targetState = selectedTab,
                                        transitionSpec = {
                                            val dir = if (targetState > initialState) 1 else -1
                                            (slideInHorizontally(tween(240)) { it / 6 * dir } + fadeIn(tween(240))) togetherWith
                                                (slideOutHorizontally(tween(200)) { -it / 6 * dir } + fadeOut(tween(180)))
                                        },
                                        label = "tabSlideTransition"
                                    ) { tab ->
                                        when (tab) {
                                            0 -> HomeScreen(onOpenPermissions = { showOnboarding = true })
                                            1 -> CyberHelpScreen()
                                            else -> ScamSettingsScreen(onOpenPermissions = { showOnboarding = true })
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
