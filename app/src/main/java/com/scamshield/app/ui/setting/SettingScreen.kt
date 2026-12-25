package com.scamshield.app.ui.setting

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scamshield.app.G
import com.scamshield.app.R
import com.scamshield.app.ui.M
import com.scamshield.app.ui.setting.misc.About
import com.scamshield.app.ui.setting.misc.FAQ
import com.scamshield.app.ui.setting.misc.Language
import com.scamshield.app.ui.setting.misc.Theme
import com.scamshield.app.ui.setting.misc.VersionSummary
import com.scamshield.app.ui.setting.quick.Answered
import com.scamshield.app.ui.setting.quick.AnsweredSummary
import com.scamshield.app.ui.setting.quick.BlockType
import com.scamshield.app.ui.setting.quick.BlockTypeSummary
import com.scamshield.app.ui.setting.quick.CallerID
import com.scamshield.app.ui.setting.quick.CallerIDSummary
import com.scamshield.app.ui.setting.quick.Contacts
import com.scamshield.app.ui.setting.quick.ContactsSummary
import com.scamshield.app.ui.setting.quick.Dialed
import com.scamshield.app.ui.setting.quick.DialedSummary
import com.scamshield.app.ui.setting.quick.EmergencySituation
import com.scamshield.app.ui.setting.quick.EmergencySituationSummary
import com.scamshield.app.ui.setting.quick.Notification
import com.scamshield.app.ui.setting.quick.NotificationSummary
import com.scamshield.app.ui.setting.quick.OffTime
import com.scamshield.app.ui.setting.quick.OffTimeSummary
import com.scamshield.app.ui.setting.quick.RepeatedCall
import com.scamshield.app.ui.setting.quick.RepeatedCallSummary
import com.scamshield.app.ui.setting.quick.SpamDB
import com.scamshield.app.ui.setting.quick.SpamDBSummary
import com.scamshield.app.ui.setting.quick.Stir
import com.scamshield.app.ui.setting.quick.StirSummary
import com.scamshield.app.ui.slightDiff
import com.scamshield.app.ui.theme.White
import com.scamshield.app.ui.widgets.BalloonQuestionMark
import com.scamshield.app.ui.widgets.Fab
import com.scamshield.app.ui.widgets.FabWrapper
import com.scamshield.app.ui.widgets.FlowRowSpaced
import com.scamshield.app.ui.widgets.GreyIcon16
import com.scamshield.app.ui.widgets.NormalColumnScrollbar
import com.scamshield.app.ui.widgets.RowVCenter
import com.scamshield.app.ui.widgets.RowVCenterSpaced
import com.scamshield.app.ui.widgets.Section
import com.scamshield.app.ui.widgets.Str
import com.scamshield.app.ui.widgets.StrokeButton
import com.scamshield.app.util.Lambda
import com.scamshield.app.util.Util.isFreshInstall
import com.scamshield.app.util.spf

const val SettingRowMinHeight = 40

@Composable
fun SettingScreen() {
    val C = G.palette
    val ctx = LocalContext.current

    val testingTrigger = rememberSaveable { mutableStateOf(false) }
    TestDialog(testingTrigger)

    val audioDebugTrigger = rememberSaveable { mutableStateOf(false) }
    AudioDebugDialog(audioDebugTrigger)

    val scrollState = rememberScrollState()
    val bottomReached by remember {
        derivedStateOf {
            scrollState.maxValue > 0 && scrollState.value == scrollState.maxValue
        }
    }

    val spfSections = spf.SettingSections(ctx)
    val spfGlobal = spf.Global(ctx)

    var alsoShowTestButtonLabel by remember {
        mutableStateOf(
            isFreshInstall(ctx) && !spfGlobal.isTestIconClicked
        )
    }

    FabWrapper(
        fabRow = { positionModifier ->
            Fab(
                visible = !bottomReached,
                text = if (alsoShowTestButtonLabel) Str(R.string.title_rule_testing) else null,
                iconId = R.drawable.ic_tube,
                iconColor = White,
                bgColor = C.teal200,
                modifier = positionModifier
            ) {
                testingTrigger.value = true
                spfGlobal.isTestIconClicked = true
                alsoShowTestButtonLabel = false
            }
        }
    ) {
        NormalColumnScrollbar(state = scrollState) {
            Column(
                modifier = M
                    .verticalScroll(scrollState)
                    .padding(top = 8.dp)
            ) {
                SettingRow(modifier = M.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    StrokeButton(
                        label = "Audio Test (Phase 2)",
                        color = C.teal200,
                    ) {
                        audioDebugTrigger.value = true
                    }
                }

                GloballyEnabled()

                Section(
                    title = Str(R.string.quick_settings),
                    horizontalPadding = 8,
                    isCollapsed = remember { mutableStateOf(spfSections.isQuickSettingsCollapsed) },
                    onToggle = {
                        spfSections.isQuickSettingsCollapsed = it
                    },
                    content = {
                        Column {
                            Contacts()
                            Stir()
                            SpamDB()
                            RepeatedCall()
                            Dialed()
                            Answered()
                            OffTime()
                            EmergencySituation()

                            HorizontalDivider(thickness = 1.dp, color = G.palette.background.slightDiff())

                            BlockType()
                            Notification()
                            CallerID()
                        }
                    },
                    contentCollapsed = {
                        FlowRowSpaced(4) {
                            ContactsSummary()
                            StirSummary()
                            SpamDBSummary()
                            RepeatedCallSummary()
                            DialedSummary()
                            AnsweredSummary()
                            OffTimeSummary()
                            EmergencySituationSummary()

                            HorizontalDivider(modifier = M.padding(vertical = 3.dp), thickness = 1.dp, color = G.palette.background.slightDiff())

                            BlockTypeSummary()
                            NotificationSummary()
                            CallerIDSummary()
                        }
                    }
                )

                Section(
                    title = Str(R.string.miscellaneous),
                    horizontalPadding = 8,
                    isCollapsed = remember { mutableStateOf(spfSections.isMiscCollapsed) },
                    onToggle = {
                        spfSections.isMiscCollapsed = it
                    },
                    content = {
                        Column {
                            Language()
                            Theme()
                            SettingRow {
                                RowVCenterSpaced(8) {
                                    FAQ()
                                    About()
                                }
                            }
                        }
                    },
                    contentCollapsed = {
                        VersionSummary()
                    }
                )
            }
        }
    }
}

@Composable
fun SettingRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    RowVCenter(
        modifier = modifier
            .heightIn(min = SettingRowMinHeight.dp)
            .padding(vertical = 2.dp)
    ) {
        content()
    }
}

@Composable
fun SettingLabel(
    labelId: Int,
    modifier: Modifier = Modifier,
    color: Color? = null,
) {
    Text(
        text = stringResource(id = labelId),
        modifier = modifier,
        maxLines = 1,
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        color = color ?: G.palette.infoBlue,
    )
}

@Composable
fun LabeledRow(
    labelId: Int?,
    modifier: Modifier = Modifier,
    color: Color? = null,
    paddingHorizontal: Int = 0,
    helpTooltip: String? = null,
    isCollapsed: Boolean? = false,
    toggleCollapse: Lambda? = null,
    content: @Composable RowScope.() -> Unit,
) {
    SettingRow(
        modifier = modifier
            .clickable {
                if (toggleCollapse != null)
                    toggleCollapse()
            }
            .padding(horizontal = paddingHorizontal.dp),
    ) {
        RowVCenterSpaced(
            space = 2,
            modifier = M.wrapContentWidth()
        ) {
            if (labelId != null) {
                SettingLabel(
                    labelId,
                    color = color
                )
            }

            if (isCollapsed == true) {
                GreyIcon16(
                    iconId = R.drawable.ic_dropdown_arrow,
                )
            }

            helpTooltip?.let {
                BalloonQuestionMark(it)
            }

            RowVCenter(
                modifier = M.weight(1f),
                horizontalArrangement = Arrangement.End,
            ) {
                content()
            }
        }
    }
}
