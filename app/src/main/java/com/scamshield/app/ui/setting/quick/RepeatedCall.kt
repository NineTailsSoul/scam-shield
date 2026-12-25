package com.scamshield.app.ui.setting.quick

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.scamshield.app.G
import com.scamshield.app.R
import com.scamshield.app.ui.M
import com.scamshield.app.ui.setting.LabeledRow
import com.scamshield.app.ui.widgets.ColumnSpaced
import com.scamshield.app.ui.widgets.GreyIcon20
import com.scamshield.app.ui.widgets.NumberInputBox
import com.scamshield.app.ui.widgets.PopupDialog
import com.scamshield.app.ui.widgets.Str
import com.scamshield.app.ui.widgets.StrokeButton
import com.scamshield.app.ui.widgets.SwitchBox
import com.scamshield.app.util.Permission
import com.scamshield.app.util.PermissionWrapper
import com.scamshield.app.util.spf

@Composable
fun RepeatedCall() {
    val ctx = LocalContext.current
    val C = G.palette
    val spf = spf.RepeatedCall(ctx)

    var isEnabled by remember { mutableStateOf(spf.isEnabled && Permission.callLog.isGranted) }
    var times by remember { mutableIntStateOf(spf.times) }
    var inXMin by remember { mutableIntStateOf(spf.maxInterval) }
    var minInterval by remember { mutableIntStateOf(spf.minInterval) }

    val popupTrigger = rememberSaveable { mutableStateOf(false) }

    PopupDialog(
        trigger = popupTrigger,
        content = {
            ColumnSpaced(
                space = 10,
                modifier = M.widthIn(max = 280.dp),
            ) {
                // Max Interval
                NumberInputBox(
                    intValue = inXMin,
                    onValueChange = { newValue, hasError ->
                        if (!hasError) {
                            inXMin = newValue!!
                            spf.maxInterval = newValue
                        }
                    },
                    labelId = R.string.max_interval_min,
                    leadingIconId = R.drawable.ic_duration,
                )

                // Min Interval
                NumberInputBox(
                    intValue = minInterval,
                    onValueChange = { newValue, hasError ->
                        if (!hasError) {
                            minInterval = newValue!!
                            spf.minInterval = newValue
                        }
                    },
                    labelId = R.string.min_interval_sec,
                    leadingIconId = R.drawable.ic_duration,
                )

                // Repeat Times
                NumberInputBox(
                    intValue = times,
                    onValueChange = { newValue, hasError ->
                        if (!hasError) {
                            times = newValue!!
                            spf.times = newValue
                        }
                    },
                    labelId = R.string.repeat_times,
                    leadingIconId = R.drawable.ic_repeat,
                )
            }
        }
    )

    LabeledRow(
        R.string.repeated_call,
        helpTooltip = Str(R.string.help_repeated_call),
        content = {
            if (isEnabled && Permission.callLog.isGranted) {
                val label = if (times == 1) {
                    "$inXMin ${Str(R.string.min)}"
                } else {
                    "$times / $inXMin ${Str(R.string.min)}"
                }
                StrokeButton(
                    label = label,
                    color = C.textGrey,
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
                            //  for frequent international travellers.
                            PermissionWrapper(Permission.phoneState, isOptional = true),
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
fun RepeatedCallSummary() {
    val ctx = LocalContext.current
    val C = G.palette
    val spf = spf.RepeatedCall(ctx)

    val isEnabled by remember { mutableStateOf(spf.isEnabled && Permission.callLog.isGranted) }
    if (isEnabled) {
        val times by remember { mutableIntStateOf(spf.times) }
        val inXMin by remember { mutableIntStateOf(spf.maxInterval) }

        val label = if (times == 1) {
            "$inXMin ${Str(R.string.min)}"
        } else {
            "$times / $inXMin ${Str(R.string.min)}"
        }
        StrokeButton(
            label = label,
            icon = { GreyIcon20(R.drawable.ic_multi_call) },
            color = C.textGrey,
            enabled = false,
        )
    }
}