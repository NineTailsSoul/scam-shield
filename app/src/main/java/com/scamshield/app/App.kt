package com.scamshield.app

import android.app.Application
import android.content.Context
import android.content.Intent
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.scamshield.app.ui.crash.CrashReportActivity
import com.scamshield.app.ui.history.reScheduleHistoryCleanup
import com.scamshield.app.ui.setting.quick.reScheduleSpamDBCleanup
import com.scamshield.app.util.Notification
import com.scamshield.app.util.Permission
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.system.exitProcess

class App : Application() {
    override fun onCreate() {
        super.onCreate()

        initFirebase()
        listenToConfigImport()
        listenToNewCall()
        listenToHistoryCleanup()

        Permission.init(this)
        Notification.ensureBuiltInChannels(this)
        G.initialize(this)
    }

    private fun initFirebase() {
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
            Firebase.appCheck.installAppCheckProviderFactory(
                if (BuildConfig.DEBUG) {
                    DebugAppCheckProviderFactory.getInstance()
                } else {
                    PlayIntegrityAppCheckProviderFactory.getInstance()
                }
            )
        } catch (_: Exception) {
        }
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            handleUncaughtException(thread, throwable)
        }
    }

    private fun handleUncaughtException(thread: Thread, throwable: Throwable) {
        throwable.printStackTrace()

        val intent = Intent(this, CrashReportActivity::class.java).apply {
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            putExtra("stackTrace", sw.toString())
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }

        startActivity(intent)

        android.os.Process.killProcess(android.os.Process.myPid())
        exitProcess(1)
    }

    private fun listenToConfigImport() {
        Events.configImported.listen {
            reScheduleHistoryCleanup(this)
            reScheduleSpamDBCleanup(this)
        }
    }

    private fun listenToNewCall() {
        val ctx = this
        Events.onNewCall.listen { recordId ->
            val record = G.callVM.table.findById(this, recordId as Long)
            if (record != null && G.callVM.isVisible(ctx, record)) {
                if (G.callVM.records.firstOrNull()?.id != record.id) {
                    G.callVM.records.add(0, record)
                }
            }
        }
    }

    private fun listenToHistoryCleanup() {
        Events.historyUpdated.listen {
            G.callVM.reload(this)
        }
    }
}
