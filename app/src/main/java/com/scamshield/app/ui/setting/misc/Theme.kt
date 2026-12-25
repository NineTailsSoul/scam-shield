package com.scamshield.app.ui.setting.misc

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.scamshield.app.G
import com.scamshield.app.R
import com.scamshield.app.ui.setting.LabeledRow
import com.scamshield.app.ui.widgets.ColorPickerButton
import com.scamshield.app.ui.widgets.FlowRowSpaced
import com.scamshield.app.ui.widgets.PopupDialog
import com.scamshield.app.ui.widgets.Str
import com.scamshield.app.ui.widgets.StrokeButton


@Composable
fun EditThemeDialog(trigger: MutableState<Boolean>) {
    PopupDialog(trigger, transparentBackground = true) {
        FlowRowSpaced(10, vSpace = 20) {
            G.palette.allColors.forEach { color ->

                ColorPickerButton(
                    color = color.state.value,
                    text = Str(color.labelId),
                    clearLabel = Str(R.string.reset),
                    clearColor = color.default
                ) { newColor ->
                    if (newColor == null)
                        color.reset()
                    else
                        color.update(newColor)
                }
            }
        }
    }
}

@Composable
fun Theme() {
    LabeledRow(R.string.theme) {
        val trigger = remember { mutableStateOf(false) }
        EditThemeDialog(trigger)

        StrokeButton(
            Str(R.string.customize),
            color = G.palette.infoBlue
        ) {
            trigger.value = true
        }
    }
}