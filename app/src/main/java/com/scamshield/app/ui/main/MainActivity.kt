package com.scamshield.app.ui.main

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
        ScamThemeState.setPalette(spfGlobal.uiPalette)

        setContent {
            ScamShieldTheme {
                WindowCompat.getInsetsController(window, LocalView.current)
                    .isAppearanceLightStatusBars = !ScamThemeState.palette.isDark

                G.permissionChain.Compose()

                var showOnboarding by rememberSaveable {
                    mutableStateOf(!spfGlobal.hasCompletedOnboarding)
                }
                var selectedTab by rememberSaveable { mutableIntStateOf(0) }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = ScamColors.Background
                ) {
                    if (showOnboarding) {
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
                            containerColor = ScamColors.Background,
                            bottomBar = {
                                NavigationBar(
                                    containerColor = ScamColors.SurfaceCard,
                                ) {
                                    NavigationBarItem(
                                        selected = selectedTab == 0,
                                        onClick = { selectedTab = 0 },
                                        icon = { Icon(Icons.Filled.Home, contentDescription = "Home") },
                                        label = { Text("Home") },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = ScamColors.BlueSafe,
                                            selectedTextColor = ScamColors.BlueSafe,
                                            unselectedIconColor = ScamColors.TextSecondary,
                                            unselectedTextColor = ScamColors.TextSecondary,
                                            indicatorColor = ScamColors.BlueSafe.copy(alpha = 0.16f)
                                        )
                                    )
                                    NavigationBarItem(
                                        selected = selectedTab == 1,
                                        onClick = { selectedTab = 1 },
                                        icon = { Icon(Icons.Filled.Security, contentDescription = "Cyber Help") },
                                        label = { Text("Cyber Help") },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = ScamColors.RedDanger,
                                            selectedTextColor = ScamColors.RedDanger,
                                            unselectedIconColor = ScamColors.TextSecondary,
                                            unselectedTextColor = ScamColors.TextSecondary,
                                            indicatorColor = ScamColors.RedDanger.copy(alpha = 0.16f)
                                        )
                                    )
                                    NavigationBarItem(
                                        selected = selectedTab == 2,
                                        onClick = { selectedTab = 2 },
                                        icon = { Icon(Icons.Filled.Settings, contentDescription = "Settings") },
                                        label = { Text("Settings") },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = ScamColors.AccentTeal,
                                            selectedTextColor = ScamColors.AccentTeal,
                                            unselectedIconColor = ScamColors.TextSecondary,
                                            unselectedTextColor = ScamColors.TextSecondary,
                                            indicatorColor = ScamColors.AccentTeal.copy(alpha = 0.16f)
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
                                when (selectedTab) {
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
