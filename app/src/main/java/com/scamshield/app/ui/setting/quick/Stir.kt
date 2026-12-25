package com.scamshield.app.ui.setting.quick

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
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
import com.scamshield.app.ui.widgets.Button
import com.scamshield.app.ui.widgets.PopupDialog
import com.scamshield.app.ui.widgets.PriorityBox
import com.scamshield.app.ui.widgets.PriorityLabel
import com.scamshield.app.ui.widgets.ResIcon
import com.scamshield.app.ui.widgets.ResIcon18
import com.scamshield.app.ui.widgets.RowVCenterSpaced
import com.scamshield.app.ui.widgets.Str
import com.scamshield.app.ui.widgets.SwitchBox
import com.scamshield.app.util.spf

@Composable
fun StirSummaryIcons(
    includeUnverified: Boolean,
    priority: Int,
) {
    val C = G.palette
    RowVCenterSpaced(6) {
        ResIcon18(R.drawable.ic_incognito, color = C.error)
        if (includeUnverified) {
            ResIcon(
                R.drawable.ic_question,
                modifier = M.size(16.dp),
                color = C.error
            )
        }
        if (priority != 0) {
            PriorityLabel(priority)
        }
    }
}

@Composable
fun Stir() {
    val ctx = LocalContext.current
    val spf = spf.Stir(ctx)

    var isEnabled by remember { mutableStateOf(spf.isEnabled) }
    var includeUnverified by remember { mutableStateOf(spf.isIncludeUnverified) }
    var priority by remember { mutableIntStateOf(spf.priority) }

    val popupTrigger = rememberSaveable { mutableStateOf(false) }

    PopupDialog(
        trigger = popupTrigger,
        content = {
            Column {
                LabeledRow(labelId = R.string.stir_include_unverified) {
                    SwitchBox(checked = includeUnverified, onCheckedChange = { isTurningOn ->
                        includeUnverified = isTurningOn
                        spf.isIncludeUnverified = isTurningOn
                    })
                }
                PriorityBox(priority) { newValue, hasError ->
                    if (!hasError) {
                        priority = newValue!!
                        spf.priority = newValue
                    }
                }
            }
        }
    )

    LabeledRow(
        R.string.stir_attestation,
        helpTooltip = Str(R.string.help_stir),
        content = {
            if (isEnabled) {
                Button(
                    content = {
                        StirSummaryIcons(priority = priority, includeUnverified = includeUnverified)
                    },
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
fun StirSummary() {
    val ctx = LocalContext.current
    val spf = spf.Stir(ctx)

    val isEnabled by remember { mutableStateOf(spf.isEnabled) }
    if (isEnabled) {
        val includeUnverified by remember { mutableStateOf(spf.isIncludeUnverified) }
        val priority by remember { mutableIntStateOf(spf.priority) }

        Button(
            enabled = false,
            content = {
                StirSummaryIcons(priority = priority, includeUnverified = includeUnverified)
            },
        )
    }
}