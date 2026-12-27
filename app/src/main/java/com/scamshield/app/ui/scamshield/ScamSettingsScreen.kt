package com.scamshield.app.ui.scamshield

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scamshield.app.service.audio.AudioTestState
import com.scamshield.app.ui.setting.AudioDebugDialog
import com.scamshield.app.util.spf

@Composable
fun ScamSettingsScreen(
    onOpenPermissions: () -> Unit,
) {
    val ctx = LocalContext.current
    val spfGlobal = remember { spf.Global(ctx) }

    var autoProtect by remember { mutableStateOf(spfGlobal.isAutoProtectOnPickup) }
    var rootMode by remember { mutableStateOf(spfGlobal.isRootMode) }
    var selectedLang by remember { mutableStateOf(spfGlobal.aiLanguage) }
    var isHindiUi by remember { mutableStateOf(AppUiLang.isHindi.value) }
    var themeMode by remember { mutableStateOf(AppThemeMode.fromPref(spfGlobal.uiPalette)) }
    val systemDark = isSystemInDarkTheme()
    val audioDebugTrigger = rememberSaveable { mutableStateOf(false) }

    AudioDebugDialog(audioDebugTrigger)

    val languages = listOf(
        "English / Hindi / Hinglish",
        "Hindi",
        "English",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScamColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Settings",
            color = ScamColors.TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )

        // Call Protection Mode
        SettingsCard(title = "Call Protection") {
            SettingsToggleRow(
                title = "Auto-start AI on pickup",
                subtitle = if (autoProtect) "Starts AI automatically when you answer" else "Asks you each time on pickup",
                checked = autoProtect,
                onCheckedChange = {
                    autoProtect = it
                    spfGlobal.isAutoProtectOnPickup = it
                }
            )
            SettingsToggleRow(
                title = "Root Mode",
                subtitle = "Reads internal call audio without speakerphone (falls back to speaker if ROM blocks it)",
                checked = rootMode,
                onCheckedChange = {
                    rootMode = it
                    spfGlobal.isRootMode = it
                    AudioTestState.setRootMode(it)
                }
            )
        }

        // Appearance (System / Light / Dark)
        SettingsCard(title = AppUiLang.t("Appearance", "दिखावट")) {
            val themeChoices = listOf(
                AppThemeMode.SYSTEM to AppUiLang.t("System (Automatic)", "सिस्टम (ऑटोमैटिक)"),
                AppThemeMode.LIGHT to AppUiLang.t("Light (Warm Paper)", "लाइट"),
                AppThemeMode.DARK to AppUiLang.t("Dark (Monochrome)", "डार्क"),
            )
            themeChoices.forEach { (choice, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            themeMode = choice
                            spfGlobal.uiPalette = choice.name
                            ScamThemeState.setMode(choice, systemDark)
                        }
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = themeMode == choice,
                        onClick = {
                            themeMode = choice
                            spfGlobal.uiPalette = choice.name
                            ScamThemeState.setMode(choice, systemDark)
                        },
                        colors = RadioButtonDefaults.colors(selectedColor = ScamColors.MonoAccent)
                    )
                    Text(
                        text = label,
                        color = ScamColors.TextPrimary,
                        fontSize = 15.sp
                    )
                }
            }
        }

        // App UI Language
        SettingsCard(title = AppUiLang.t("App Language", "ऐप की भाषा")) {
            SettingsToggleRow(
                title = "हिन्दी (Hindi UI)",
                subtitle = if (isHindiUi) "ऐप हिन्दी में दिखेगा" else "Switch main labels to Hindi",
                checked = isHindiUi,
                onCheckedChange = {
                    isHindiUi = it
                    AppUiLang.isHindi.value = it
                    spfGlobal.language = if (it) "hi" else "en"
                }
            )
        }

        // AI Language
        SettingsCard(title = AppUiLang.t("AI Call Language", "AI कॉल भाषा")) {
            languages.forEach { lang ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            selectedLang = lang
                            spfGlobal.aiLanguage = lang
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selectedLang == lang,
                        onClick = {
                            selectedLang = lang
                            spfGlobal.aiLanguage = lang
                        },
                        colors = RadioButtonDefaults.colors(selectedColor = ScamColors.BlueSafe)
                    )
                    Text(
                        text = lang,
                        color = ScamColors.TextPrimary,
                        fontSize = 15.sp
                    )
                }
            }
        }

        // Tools & Permissions
        SettingsCard(title = "Setup & Testing") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenPermissions,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Permissions", color = ScamColors.BlueSafe)
                }
                OutlinedButton(
                    onClick = { audioDebugTrigger.value = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Audio / AI Debug", color = ScamColors.AccentTeal)
                }
            }
        }

        // About & Credits
        SettingsCard(title = "About") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ScamShieldLogo(size = 34.dp)
                Column {
                    Text(
                        text = "Scam Shield v1.0.0",
                        color = ScamColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Created by Aryan (aka NineTailsSoul)",
                        color = ScamColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            OutlinedButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/NineTailsSoul")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    ctx.startActivity(intent)
                },
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(
                    text = "GitHub: @NineTailsSoul",
                    color = ScamColors.MonoAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.size(2.dp))
            Text(
                text = "Built on SpamBlocker core (MIT License, Copyright (c) 2024 aj3423). Call audio and transcripts are never saved.",
                color = ScamColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = ScamColors.SurfaceCard,
        animationSpec = tween(300),
        label = "settingsCardBg"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(1.dp, ScamColors.BorderSubtle, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            color = ScamColors.BlueSafe,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        content()
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = ScamColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = ScamColors.TextSecondary,
                fontSize = 13.sp,
                lineHeight = 17.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ScamColors.OnMonoAccent,
                checkedTrackColor = ScamColors.MonoAccent,
            )
        )
    }
}
