package com.scamshield.app.ui.setting

import android.annotation.SuppressLint
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.buildAnnotatedString
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import com.scamshield.app.G
import com.scamshield.app.R
import com.scamshield.app.def.Def.ANDROID_12
import com.scamshield.app.service.CallScreeningService
import com.scamshield.app.ui.priorityInlineMap
import com.scamshield.app.ui.widgets.AnimatedVisibleV
import com.scamshield.app.ui.widgets.BalloonQuestionMark
import com.scamshield.app.ui.widgets.FloatingWindow
import com.scamshield.app.ui.widgets.GreyLabel
import com.scamshield.app.ui.widgets.PopupDialog
import com.scamshield.app.ui.widgets.PopupSize
import com.scamshield.app.ui.widgets.RowVCenter
import com.scamshield.app.ui.widgets.SimPicker
import com.scamshield.app.ui.widgets.Str
import com.scamshield.app.ui.widgets.StrInputBox
import com.scamshield.app.ui.widgets.StrokeButton
import com.scamshield.app.ui.widgets.SwitchBox
import com.scamshield.app.util.A
import com.scamshield.app.util.Clipboard
import com.scamshield.app.util.JetpackTextLogger
import com.scamshield.app.util.MultiLogger
import com.scamshield.app.util.Permission
import com.scamshield.app.util.PermissionWrapper
import com.scamshield.app.util.SaveableLogger
import com.scamshield.app.util.Util
import com.scamshield.app.util.spf

class TestingViewModel {
    val phone = mutableStateOf("")
    val simSlot = mutableStateOf<Int?>(null)
    val showCallerID = mutableStateOf(false)
}

@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun TestDialog(
    trigger: MutableState<Boolean>,
) {
    val ctx = LocalContext.current
    val C = G.palette
    val coroutine = rememberCoroutineScope()
    val logStr = remember { mutableStateOf(buildAnnotatedString {}) }

    val logTrigger = rememberSaveable { mutableStateOf(false) }
    PopupDialog(
        trigger = logTrigger,
        popupSize = PopupSize(maxWidthPercentage = 0.9f, minWidthDp = 320, maxWidthDp = 1200),
        buttons = if (logStr.value.text.length > 3000) {
            {
                StrokeButton(Str(R.string.copy), color = C.teal200) {
                    Clipboard.copy(ctx, logStr.value.text)
                }
            }
        } else {
            null
        }
    ) {
        Text(
            text = logStr.value,
            color = C.textGrey,
            inlineContent = priorityInlineMap()
        )
    }

    fun clearPreviousResult() {
        logStr.value = buildAnnotatedString { }
    }

    val vm = G.testingVM

    PopupDialog(
        trigger = trigger,
        popupSize = PopupSize(maxWidthPercentage = 0.8f, minWidthDp = 340, maxWidthDp = 500),
        onDismiss = {
            if (spf.CallerID(ctx).isEnabled) {
                FloatingWindow.hide(ctx)
            }
        },
        title = {
            RowVCenter {
                GreyLabel(Str(R.string.title_rule_testing))
                BalloonQuestionMark(Str(R.string.help_test_rules))
            }
        },
        buttons = {
            StrokeButton(label = Str(R.string.test), color = C.teal200) {
                clearPreviousResult()
                logTrigger.value = true

                val multiLogger = MultiLogger(
                    listOf(
                        JetpackTextLogger(logStr),
                        SaveableLogger()
                    )
                )

                coroutine.launch(IO) {
                    CallScreeningService.processCall(
                        ctx,
                        rawNumber = vm.phone.value,
                        simSlot = vm.simSlot.value,
                        callDetails = null,
                        cnap = null,
                        isTest = true,
                        logger = multiLogger,
                        showCallerId = vm.showCallerID.value
                    )
                }
            }
        },
        content = {
            Column {
                LabeledRow(
                    labelId = R.string.sim_card,
                    color = if (Build.VERSION.SDK_INT < ANDROID_12) C.disabled else null,
                    helpTooltip = Str(R.string.help_test_sim_card)
                ) {
                    SimPicker(vm.simSlot)
                }

                AnimatedVisibleV(spf.CallerID(ctx).isEnabled) {
                    LabeledRow(
                        labelId = R.string.caller_id
                    ) {
                        SwitchBox(vm.showCallerID.value) { isTurningOn ->
                            if (isTurningOn) {
                                G.permissionChain.ask(
                                    ctx,
                                    listOf(
                                        PermissionWrapper(Permission.showOverlay),
                                        PermissionWrapper(Permission.phoneState),
                                    )
                                ) { granted ->
                                    if (granted) {
                                        vm.showCallerID.value = true
                                    }
                                }
                            } else {
                                vm.showCallerID.value = false
                            }
                        }
                    }
                }

                val geoLocation = remember(vm.phone.value) {
                    Util.numberGeoLocation(ctx, vm.phone.value)
                }
                val carrier = remember(vm.phone.value) {
                    Util.numberCarrier(ctx, vm.phone.value)
                }

                StrInputBox(
                    text = vm.phone.value,
                    label = { GreyLabel(Str(R.string.phone_number)) },
                    leadingIconId = R.drawable.ic_call,
                    onValueChange = {
                        vm.phone.value = it
                        clearPreviousResult()
                    },
                    supportingText = listOfNotNull(
                        geoLocation?.let {
                            Str(R.string.label_value_pair).format(
                                Str(R.string.geolocation), geoLocation
                            )
                        },
                        carrier?.let {
                            Str(R.string.label_value_pair).format(
                                Str(R.string.carrier), carrier
                            )
                        }
                    ).takeIf { it.isNotEmpty() }?.joinToString("\n")?.A(C.textGrey),
                )

                if (!G.callEnabled.value) {
                    Text(
                        text = Str(R.string.call_screening_not_enabled),
                        color = C.warning,
                    )
                }
            }
        }
    )
}
