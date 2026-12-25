package com.scamshield.app.ui.setting.quick

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.VerticalDivider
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
import com.scamshield.app.ui.showSplitter
import com.scamshield.app.ui.widgets.AnimatedVisibleV
import com.scamshield.app.ui.widgets.GreyIcon16
import com.scamshield.app.ui.widgets.GreyIcon18
import com.scamshield.app.ui.widgets.PopupDialog
import com.scamshield.app.ui.widgets.PriorityBox
import com.scamshield.app.ui.widgets.PriorityLabel
import com.scamshield.app.ui.widgets.ResIcon
import com.scamshield.app.ui.widgets.RowVCenterSpaced
import com.scamshield.app.ui.widgets.Section
import com.scamshield.app.ui.widgets.Str
import com.scamshield.app.ui.widgets.StrokeButton
import com.scamshield.app.ui.widgets.SwitchBox
import com.scamshield.app.util.Permission
import com.scamshield.app.util.PermissionWrapper
import com.scamshield.app.util.spf

@Composable
fun ContactsButtonContent(
    isStrict: Boolean,
    priLenient: Int,
    priStrict: Int,
) {
    RowVCenterSpaced(6, M.showSplitter()) {
        // Contacts
        RowVCenterSpaced(2) {
            GreyIcon18(R.drawable.ic_contact_square)
            if (priLenient != 10) {
                PriorityLabel(priLenient)
            }
        }

        // Non Contacts
        if (isStrict) {
            // Vertical Divider
            VerticalDivider(thickness = 1.dp, color = G.palette.disabled)

            RowVCenterSpaced(2) {
                ResIcon(
                    R.drawable.ic_question,
                    modifier = M.size(16.dp),
                    color = G.palette.error
                )
                if (priStrict != 0) {
                    PriorityLabel(priStrict)
                }
            }
        }
    }
}

@Composable
fun Contacts() {
    val ctx = LocalContext.current
    val C = G.palette

    val spf = spf.Contact(ctx)

    var isEnabled by remember { mutableStateOf(spf.isEnabled && Permission.contacts.isGranted) }
    var isStrict by remember { mutableStateOf(spf.isStrict) }
    var priLenient by remember { mutableIntStateOf(spf.lenientPriority) }
    var priStrict by remember { mutableIntStateOf(spf.strictPriority) }

    val popupTrigger = rememberSaveable { mutableStateOf(false) }

    PopupDialog(
        trigger = popupTrigger,
        content = {
            Column {
                Section(
                    title = Str(R.string.contacts),
                    titleColor = C.success,
                    bgColor = C.background
                ) {
                    Column {
                        LabeledRow(R.string.allow) {
                            SwitchBox(isEnabled) { isTurningOn ->
                                spf.isEnabled = isTurningOn
                                isEnabled = isTurningOn
                            }
                        }

                        AnimatedVisibleV(isEnabled) {
                            PriorityBox(priLenient) { newValue, hasError ->
                                if (!hasError) {
                                    priLenient = newValue!!
                                    spf.lenientPriority = newValue
                                }
                            }
                        }
                    }
                }
                AnimatedVisibleV(isEnabled) {
                    Section(
                        title = Str(R.string.non_contacts),
                        titleColor = C.error,
                        bgColor = C.background
                    ) {
                        Column {
                            LabeledRow(R.string.block) {
                                SwitchBox(isStrict) { isTurningOn ->
                                    spf.isStrict = isTurningOn
                                    isStrict = isTurningOn
                                }
                            }

                            AnimatedVisibleV(isStrict) {
                                PriorityBox(priStrict) { newValue, hasError ->
                                    if (!hasError) {
                                        priStrict = newValue!!
                                        spf.strictPriority = newValue
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    )

    LabeledRow(
        R.string.contacts,
        helpTooltip = Str(R.string.help_contacts),
        content = {
            if (isEnabled) {
                StrokeButton(
                    color = C.textGrey,
                    icon = {
                        RowVCenterSpaced(6) {
                            // Contacts
                            RowVCenterSpaced(2) {
                                GreyIcon16(R.drawable.ic_contact_square)
                                if (priLenient != 10) {
                                    PriorityLabel(priLenient)
                                }
                            }

                            // Non Contacts
                            if (isStrict) {
                                // Vertical Divider
                                VerticalDivider(thickness = 1.dp, color = C.disabled)

                                RowVCenterSpaced(2) {
                                    ResIcon(
                                        R.drawable.ic_question,
                                        modifier = M.size(16.dp),
                                        color = C.error
                                    )
                                    if (priStrict != 0) {
                                        PriorityLabel(priStrict)
                                    }
                                }
                            }
                        }
                    }
                ) {
                    popupTrigger.value = true
                }
            }

            SwitchBox(isEnabled) { isTurningOn ->
                if (isTurningOn) {
                    G.permissionChain.ask(
                        ctx,
                        listOf(PermissionWrapper(Permission.contacts))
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
fun ContactsSummary() {
    val ctx = LocalContext.current
    val C = G.palette

    val spf = spf.Contact(ctx)

    var isEnabled by remember { mutableStateOf(spf.isEnabled && Permission.contacts.isGranted) }
    var isStrict by remember { mutableStateOf(spf.isStrict) }
    var priLenient by remember { mutableIntStateOf(spf.lenientPriority) }
    var priStrict by remember { mutableIntStateOf(spf.strictPriority) }

    if (isEnabled) {
        StrokeButton(
            color = C.textGrey,
            enabled = false,
            icon = {
                ContactsButtonContent(
                    priLenient = priLenient,
                    priStrict = priStrict,
                    isStrict = isStrict
                )
            }
        )
    }
}