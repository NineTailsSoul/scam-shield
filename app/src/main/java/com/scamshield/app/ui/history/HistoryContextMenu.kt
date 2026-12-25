package com.scamshield.app.ui.history

import android.annotation.SuppressLint
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.scamshield.app.Events
import com.scamshield.app.G
import com.scamshield.app.R
import com.scamshield.app.db.HistoryRecord
import com.scamshield.app.db.SpamTable
import com.scamshield.app.ui.M
import com.scamshield.app.ui.setting.TestDialog
import com.scamshield.app.ui.widgets.CustomItem
import com.scamshield.app.ui.widgets.DropdownWrapper
import com.scamshield.app.ui.widgets.GreyIcon20
import com.scamshield.app.ui.widgets.GreyLabel
import com.scamshield.app.ui.widgets.IMenuItem
import com.scamshield.app.ui.widgets.LabelItem
import com.scamshield.app.ui.widgets.PopupDialog
import com.scamshield.app.ui.widgets.ResIcon
import com.scamshield.app.ui.widgets.RowVCenterSpaced
import com.scamshield.app.ui.widgets.Str
import com.scamshield.app.ui.widgets.StrInputBox
import com.scamshield.app.util.Clipboard
import com.scamshield.app.util.Launcher
import com.scamshield.app.util.spf

@Composable
fun SearchOnlineConfigDialog(
    trigger: MutableState<Boolean>
) {
    PopupDialog(trigger) {
        val ctx = LocalContext.current
        val spf = spf.HistoryOptions(ctx)

        var url by retain { mutableStateOf(spf.searchOnlineUrl) }

        StrInputBox(
            text = url,
            label = { Text(Str(R.string.search_engine)) },
            helpTooltip = Str(R.string.tags_supported) + Str(R.string.raw_number_tag),
            onValueChange = {
                url = it
                spf.searchOnlineUrl = it
            },
            leadingIconId = R.drawable.ic_find,
            maxLines = 10,
        )
    }
}

@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun HistoryContextMenuWrapper(
    vm: HistoryViewModel,
    record: HistoryRecord,
    content: @Composable (MutableState<Boolean>) -> Unit,
) {
    val ctx = LocalContext.current
    val C = G.palette

    var menuExpanded by remember { mutableStateOf(false) }

    // Whether the number exists in spam database
    var numberInDb by remember { mutableStateOf(false) }
    // Context menu items
    var menuItems by remember { mutableStateOf(listOf<IMenuItem>())}

    val triggerSearchOnline = retain { mutableStateOf(false) }
    SearchOnlineConfigDialog(triggerSearchOnline)

    // Test
    val testTrigger = rememberSaveable { mutableStateOf(false) }
    TestDialog(testTrigger)

    // Refresh context menu items when it's being expanded
    LaunchedEffect(menuExpanded) {
        if (menuExpanded) { // don't do anything when not expanded, for better performance
            numberInDb = SpamTable.findByNumber(ctx, record.peer) != null

            // build context menu
            menuItems = listOf(
                // Test
                LabelItem(
                    label = ctx.getString(R.string.test),
                    leadingIcon = {
                        ResIcon(
                            R.drawable.ic_tube,
                            modifier = M.size(20.dp),
                            color = C.teal200
                        )
                    }
                ) {
                    G.testingVM.apply {
                        phone.value = record.peer
                    }
                    testTrigger.value = true
                },

                // Multi select
                LabelItem(
                    label = ctx.getString(R.string.multi_select),
                    leadingIcon = { GreyIcon20(R.drawable.ic_select) }
                ) {
                    vm.multiSelect.value = true
                    vm.selectedIds.clear()
                    vm.selectedIds.add(record.id)
                },

                // Add/Delete in spam database
                LabelItem(
                    label = ctx.getString(if (numberInDb) R.string.remove_from_db else R.string.add_to_db),
                    leadingIcon = {
                        ResIcon(
                            if (numberInDb) R.drawable.ic_db_delete else R.drawable.ic_db_add,
                            modifier = M.size(20.dp),
                            color = if (numberInDb) C.error else C.textGrey
                        )
                    }
                ) {
                    if (numberInDb) {
                        val spamRecord = SpamTable.findByNumber(ctx, record.peer)
                        if (spamRecord != null)
                            SpamTable.deleteById(ctx, spamRecord.id)
                    } else {
                        SpamTable.add(ctx, record.peer)
                    }
                    Events.spamDbUpdated.fire()
                },

                // Copy
                LabelItem(
                    label = ctx.getString(R.string.copy_number),
                    leadingIcon = { GreyIcon20(R.drawable.ic_copy) }
                ) {
                    Clipboard.copy(ctx, record.peer)
                },

                // Search Online
                CustomItem {
                    RowVCenterSpaced(
                        space = 10,
                        modifier = M.padding(horizontal = 0.dp)
                            .clickable {
                                val url = spf.HistoryOptions(ctx).searchOnlineUrl
                                    .replace("{raw_number}", record.peer)
                                Launcher.openUrl(ctx, url)
                                menuExpanded = false
                            }
                    ) {
                        GreyIcon20(R.drawable.ic_find)
                        GreyLabel(Str(R.string.search_online))
                        GreyIcon20(
                            iconId = R.drawable.ic_settings,
                            modifier = M.clickable {
                                triggerSearchOnline.value = true
                            }
                        )
                    }
                },

                // Filter
                LabelItem(
                    label = ctx.getString(R.string.filter),
                    leadingIcon = { GreyIcon20(R.drawable.ic_filter) }
                ) {
                    vm.searchEnabled.value = true
                }
            )
        }
    }

    DropdownWrapper(
        items = menuItems,
        content = { contextMenuExpanded ->
            // Refresh all menu items on expanding
            LaunchedEffect(contextMenuExpanded.value) {
                menuExpanded = contextMenuExpanded.value
            }
            content(contextMenuExpanded)
        }
    )
}
