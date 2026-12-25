package com.scamshield.app.ui.setting.quick

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.scamshield.app.G
import com.scamshield.app.R
import com.scamshield.app.def.Def
import com.scamshield.app.def.Def.DEFAULT_HANG_UP_DELAY
import com.scamshield.app.ui.setting.LabeledRow
import com.scamshield.app.ui.widgets.Button
import com.scamshield.app.ui.widgets.ComboBox
import com.scamshield.app.ui.widgets.GreyIcon18
import com.scamshield.app.ui.widgets.GreyIcon20
import com.scamshield.app.ui.widgets.GreyLabel
import com.scamshield.app.ui.widgets.LabelItem
import com.scamshield.app.ui.widgets.NumberInputBox
import com.scamshield.app.ui.widgets.PopupDialog
import com.scamshield.app.ui.widgets.RowVCenterSpaced
import com.scamshield.app.ui.widgets.Str
import com.scamshield.app.ui.widgets.StrokeButton
import com.scamshield.app.util.Permission
import com.scamshield.app.util.PermissionWrapper
import com.scamshield.app.util.spf

@Composable
fun ConfigHangUp(
    trigger: MutableState<Boolean>,
    delay: MutableIntState,
) {
    PopupDialog(
        trigger = trigger,
        content = {
            NumberInputBox(
                intValue = delay.intValue,
                onValueChange = { newValue, hasError ->
                    if (!hasError && newValue != null) {
                        delay.intValue = newValue
                    }
                },
                labelId = R.string.delay,
                leadingIconId = R.drawable.ic_duration,
                helpTooltipId = R.string.help_hang_up_delay
            )
        })
}

@Composable
fun BlockType() {
    val ctx = LocalContext.current
    val spf = spf.BlockType(ctx)

    val selected = remember {
        mutableIntStateOf(spf.type)
    }

    val options = remember {
        val icons = listOf(
            R.drawable.ic_call_blocked,
            R.drawable.ic_call_miss,
            R.drawable.ic_hang,
        )
        ctx.resources.getStringArray(R.array.block_type_list).mapIndexed { index, label ->
            LabelItem(
                label = label,
                leadingIcon = { GreyIcon20(icons[index]) },
                onClick = {
                    when (index) {
                        0, 1 -> { // Reject, Silence
                            spf.type = index
                            selected.intValue = index
                        }

                        2 -> { // Hang Up

                            G.permissionChain.ask(
                                ctx,
                                listOf(
                                    PermissionWrapper(Permission.phoneState),
                                    PermissionWrapper(Permission.callLog), // needed by `intent.extras?.getString("incoming_number")`
                                    PermissionWrapper(Permission.answerCalls)
                                )
                            ) { granted ->
                                if (granted) {
                                    spf.type = index
                                    selected.intValue = index
                                } else {
                                    selected.intValue = spf.type
                                }
                            }
                        }
                    }
                }
            )
        }
    }



    LabeledRow(
        R.string.block_type,
        helpTooltip = Str(R.string.help_block_type),
        content = {
            val C = G.palette
            RowVCenterSpaced(4) {

                if (selected.intValue == Def.BLOCK_TYPE_ANSWER_AND_HANGUP) {
                    val delay = remember {
                        mutableIntStateOf(spf.delay.toIntOrNull() ?: DEFAULT_HANG_UP_DELAY)
                    }
                    LaunchedEffect(delay.intValue) {
                        spf.delay = delay.intValue.toString()
                    }

                    val popupTrigger = rememberSaveable { mutableStateOf(false) }
                    ConfigHangUp(popupTrigger, delay)

                    StrokeButton(
                        label = "${delay.intValue} ${Str(R.string.seconds_short)}",
                        color = C.textGrey,
                    ) {
                        popupTrigger.value = true
                    }
                }

                ComboBox(
                    options,
                    selected.intValue,
                )
            }
        }
    )
}

@Composable
fun BlockTypeSummary() {
    val ctx = LocalContext.current
    val spf = spf.BlockType(ctx)
    val C = G.palette

    val selected = remember {
        spf.type
    }

    val icons = remember {
        listOf(
            R.drawable.ic_call_blocked,
            R.drawable.ic_call_miss,
            R.drawable.ic_hang,
        )
    }
    val labels = remember {
        ctx.resources.getStringArray(R.array.block_type_list)
    }

    RowVCenterSpaced(4) {
        Button(
            enabled = false,
            content = {
                RowVCenterSpaced(4) {
                    GreyIcon18(icons[selected])

                    GreyLabel(labels[selected])

                    if (selected == Def.BLOCK_TYPE_ANSWER_AND_HANGUP) {
                        val delay = remember {
                            spf.delay.toIntOrNull() ?: DEFAULT_HANG_UP_DELAY
                        }

                        GreyLabel("$delay ${Str(R.string.seconds_short)}")
                    }
                }
            }
        )
    }
}