package com.scamshield.app.ui.setting.quick

import androidx.compose.runtime.Composable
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
import com.scamshield.app.ui.widgets.GreyButton
import com.scamshield.app.ui.widgets.GreyIcon18
import com.scamshield.app.ui.widgets.Str
import com.scamshield.app.ui.widgets.StrokeButton
import com.scamshield.app.ui.widgets.SwitchBox
import com.scamshield.app.ui.widgets.TimeRangePicker
import com.scamshield.app.util.TimeUtils.timeRangeStr
import com.scamshield.app.util.spf

@Composable
fun OffTime() {
    val ctx = LocalContext.current
    val spf = spf.OffTime(ctx)

    var isEnabled by remember { mutableStateOf(spf.isEnabled) }

    val popupTrigger = rememberSaveable { mutableStateOf(false) }

    var sHour by remember { mutableIntStateOf(spf.startHour) }
    var sMin by remember { mutableIntStateOf(spf.startMin) }
    var eHour by remember { mutableIntStateOf(spf.endHour) }
    var eMin by remember { mutableIntStateOf(spf.endMin) }

    if (popupTrigger.value) {
        TimeRangePicker(
            trigger = popupTrigger,
            sHour, sMin, eHour, eMin,
        ) { sH, sM, eH, eM ->
            spf.startHour = sH
            spf.startMin = sM
            spf.endHour = eH
            spf.endMin = eM
            sHour = sH
            sMin = sM
            eHour = eH
            eMin = eM
        }
    }
    LabeledRow(
        R.string.off_time,
        helpTooltip = Str(R.string.help_off_time),
        content = {
            if (isEnabled) {
                GreyButton(
                    label = timeRangeStr(
                        ctx, sHour, sMin, eHour, eMin
                    ),
                ) {
                    popupTrigger.value = true
                }
            }
            SwitchBox(isEnabled) { isTurningOn ->
                spf.isEnabled = isTurningOn
                isEnabled = isTurningOn
            }
        }
    )
}

@Composable
fun OffTimeSummary() {
    val ctx = LocalContext.current
    val spf = spf.OffTime(ctx)

    val isEnabled by remember { mutableStateOf(spf.isEnabled) }
    if (isEnabled) {
        val sHour by remember { mutableIntStateOf(spf.startHour) }
        val sMin by remember { mutableIntStateOf(spf.startMin) }
        val eHour by remember { mutableIntStateOf(spf.endHour) }
        val eMin by remember { mutableIntStateOf(spf.endMin) }

        StrokeButton(
            label = timeRangeStr(
                ctx, sHour, sMin, eHour, eMin
            ),
            icon = { GreyIcon18(R.drawable.ic_yes) },
            color = G.palette.textGrey,
            enabled = false,
        )
    }
}