package com.scamshield.app.ui.setting.quick

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.scamshield.app.G
import com.scamshield.app.R
import com.scamshield.app.ui.setting.LabeledRow
import com.scamshield.app.ui.widgets.DurationButton
import com.scamshield.app.ui.widgets.GreyButton
import com.scamshield.app.ui.widgets.GreyIcon20
import com.scamshield.app.ui.widgets.PluralStr
import com.scamshield.app.ui.widgets.PopupDialog
import com.scamshield.app.ui.widgets.Str
import com.scamshield.app.ui.widgets.StrokeButton
import com.scamshield.app.ui.widgets.SwitchBox
import com.scamshield.app.util.Permission
import com.scamshield.app.util.PermissionWrapper
import com.scamshield.app.util.spf

@Composable
fun Dialed() {
    val ctx = LocalContext.current
    val spf = spf.Dialed(ctx)

    var isEnabled by remember { mutableStateOf(spf.isEnabled && Permission.callLog.isGranted) }
    var always by remember { mutableStateOf(spf.always) }
    var inXDay by remember { mutableIntStateOf(spf.days) }

    // popup
    val popupTrigger = rememberSaveable { mutableStateOf(false) }

    PopupDialog(
        trigger = popupTrigger,
        content = {
            // Duration
            LabeledRow(R.string.time_range) {
                DurationButton(
                    alwaysEnabled = always,
                    alwaysLabelId = R.string.all_time,
                    onEnableChange = { isOn ->
                        spf.always = isOn
                        always = isOn
                    },
                    duration = inXDay,
                    onDurationChange = { newValue, hasError ->
                        if (!hasError) {
                            inXDay = newValue!!
                            spf.days = newValue
                        }
                    },
                    durationLabelId = R.string.within_days,
                )
            }
        })

    // Balloon text
    val balloonTooltip by remember {
        derivedStateOf {
            ctx.getString(R.string.help_dialed)
                .format(inXDay)
        }
    }

    LabeledRow(
        R.string.dialed_number,
        helpTooltip = balloonTooltip,
        content = {
            if (isEnabled && Permission.callLog.isGranted) {
                GreyButton(
                    label = if (!always) {
                        PluralStr(inXDay, R.plurals.days)
                    } else {
                        Str(R.string.all_time)
                    }
                ) {
                    popupTrigger.value = true
                }
            }
            SwitchBox(isEnabled) { isTurningOn ->
                if (isTurningOn) {
                    G.permissionChain.ask(
                        ctx,
                        listOf(
                            PermissionWrapper(Permission.callLog),
                            // For matching different SIM country codes when using multiple SIM cards,
                            //  for frequent international travelers.
                            PermissionWrapper(Permission.phoneState, isOptional =  true),
                        )
                    ) { granted ->
                        if (granted) {
                            spf.isEnabled = true
                            isEnabled = true
                        }
                    }
                } else {
                    spf.isEnabled = false
                    isEnabled = false
                }
            }
        }
    )
}

@Composable
fun DialedSummary() {
    val ctx = LocalContext.current
    val spf = spf.Dialed(ctx)

    val isEnabled by remember { mutableStateOf(spf.isEnabled && Permission.callLog.isGranted) }
    if (isEnabled) {
        val always by remember { mutableStateOf(spf.always) }
        val inXDay by remember { mutableIntStateOf(spf.days) }

        StrokeButton(
            label = if (!always) {
                PluralStr(inXDay, R.plurals.days)
            } else {
                Str(R.string.all_time)
            },
            color = G.palette.textGrey,
            icon = { GreyIcon20(R.drawable.ic_call_out) },
            enabled = false,
        )
    }
}