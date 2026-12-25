package com.scamshield.app

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.scamshield.app.db.Notification.Channel
import com.scamshield.app.db.Notification.ChannelTable
import com.scamshield.app.ui.history.CallViewModel
import com.scamshield.app.ui.history.HistoryOptions.showHistoryBlocked
import com.scamshield.app.ui.history.HistoryOptions.showHistoryPassed
import com.scamshield.app.ui.setting.TestingViewModel
import com.scamshield.app.ui.widgets.BottomBarViewModel
import com.scamshield.app.util.Notification.syncSystemChannels
import com.scamshield.app.util.Permission
import com.scamshield.app.util.PermissionChain
import com.scamshield.app.util.spf
import com.scamshield.app.util.spf.Palette

@Immutable
object G {
    val globallyEnabled: MutableState<Boolean> = mutableStateOf(false)
    val callEnabled: MutableState<Boolean> = mutableStateOf(false)

    val notificationChannels: SnapshotStateList<Channel> = mutableStateListOf()
    lateinit var palette: Palette

    val callVM: CallViewModel = CallViewModel()

    lateinit var bottomBarVM: BottomBarViewModel

    val testingVM: TestingViewModel = TestingViewModel()

    val permissionChain = PermissionChain()

    fun initialize(ctx: Context) {
        run {
            val spf = spf.Global(ctx)
            globallyEnabled.value = spf.isGloballyEnabled
            callEnabled.value = spf.isCallEnabled && Permission.callScreening.isGranted
            palette = Palette(ctx)
        }

        run {
            val spf = spf.HistoryOptions(ctx)
            showHistoryPassed.value = spf.showPassed
            showHistoryBlocked.value = spf.showBlocked
        }

        run {
            syncSystemChannels(ctx)
            notificationChannels.clear()
            notificationChannels.addAll(ChannelTable.listAll(ctx))
        }
    }
}
