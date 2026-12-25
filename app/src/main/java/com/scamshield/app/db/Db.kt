package com.scamshield.app.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.scamshield.app.util.Notification.ensureBuiltInChannels
import com.scamshield.app.util.Util.isFreshInstall
import com.scamshield.app.util.logi

class Db private constructor(
    val ctx: Context
) : SQLiteOpenHelper(ctx, DB_NAME, null, DB_VERSION) {

    companion object {
        const val DB_VERSION = 1
        const val DB_NAME = "scam_shield.db"

        const val COLUMN_ID = "id"
        const val COLUMN_SIM_SLOT = "sim_slot"
        const val COLUMN_IMPORTANCE = "importance"

        // ---- notification channel table ----
        const val TABLE_NOTIFICATION_CHANNEL = "notification_channel"
        const val COLUMN_CHANNEL_ID = "channel_id"
        const val COLUMN_ICON = "icon"
        const val COLUMN_ICON_COLOR = "icon_color"
        const val COLUMN_GROUP = "grouping"
        const val COLUMN_MUTE = "mute"
        const val COLUMN_SOUND = "sound"
        const val COLUMN_LED = "led"
        const val COLUMN_LED_COLOR = "led_color"
        const val COLUMN_REPEAT = "repeat"
        const val COLUMN_REPEAT_INTERVAL = "repeat_interval"

        // ---- spam table ----
        const val TABLE_SPAM = "spam"
        const val COLUMN_REASON_EXTRA = "reason_extra"

        // ---- call table ----
        const val TABLE_CALL = "call"

        // ---- history columns ----
        const val COLUMN_PEER = "peer"
        const val COLUMN_CNAP = "cnap"
        const val COLUMN_TIME = "time"
        const val COLUMN_RESULT = "result"
        const val COLUMN_REASON = "reason"
        const val COLUMN_READ = "read"
        const val COLUMN_IS_TEST = "is_test"
        const val COLUMN_EXTRA_INFO = "extra_info"
        const val COLUMN_EXPANDED = "expanded"
        const val COLUMN_FULL_SCREENING_LOG = "full_screening_log"
        const val COLUMN_AUTO_REPORTING_LOG = "auto_reporting_log"
        const val COLUMN_ANYTHING_WRONG_SCREENING = "anything_wrong"
        const val COLUMN_ANYTHING_WRONG_REPORTING = "anything_wrong_reporting"

        @Volatile
        private var instance: Db? = null

        fun getInstance(context: Context): Db {
            return instance ?: synchronized(this) {
                instance ?: Db(context.applicationContext).also { instance = it }
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        // notification channel database
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS $TABLE_NOTIFICATION_CHANNEL (" +
                    "$COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "$COLUMN_CHANNEL_ID TEXT UNIQUE, " +
                    "$COLUMN_IMPORTANCE INTEGER, " +
                    "$COLUMN_MUTE INTEGER, " +
                    "$COLUMN_SOUND TEXT, " +
                    "$COLUMN_ICON TEXT, " +
                    "$COLUMN_ICON_COLOR INTEGER, " +
                    "$COLUMN_LED INTEGER, " +
                    "$COLUMN_LED_COLOR INTEGER, " +
                    "$COLUMN_REPEAT INTEGER, " +
                    "$COLUMN_REPEAT_INTERVAL INTEGER, " +
                    "$COLUMN_GROUP TEXT " +
                    ")"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_channel_id ON $TABLE_NOTIFICATION_CHANNEL($COLUMN_CHANNEL_ID)")

        if (isFreshInstall(ctx)) {
            ensureBuiltInChannels(ctx, db)
        }

        // spam database
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS $TABLE_SPAM (" +
                    "$COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "$COLUMN_PEER TEXT UNIQUE, " +
                    "$COLUMN_REASON INTEGER, " +
                    "$COLUMN_REASON_EXTRA TEXT, " +
                    "$COLUMN_TIME INTEGER " +
                    ")"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_peer ON $TABLE_SPAM($COLUMN_PEER)")

        // call history
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS $TABLE_CALL (" +
                    "$COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "$COLUMN_PEER TEXT, " +
                    "$COLUMN_CNAP TEXT, " +
                    "$COLUMN_TIME INTEGER, " +
                    "$COLUMN_RESULT INTEGER, " +
                    "$COLUMN_SIM_SLOT INTEGER, " +
                    "$COLUMN_REASON LONG, " +
                    "$COLUMN_READ INTEGER, " +
                    "$COLUMN_IS_TEST INTEGER, " +
                    "$COLUMN_EXTRA_INFO TEXT, " +
                    "$COLUMN_EXPANDED INTEGER, " +
                    "$COLUMN_FULL_SCREENING_LOG TEXT, " +
                    "$COLUMN_AUTO_REPORTING_LOG TEXT, " +
                    "$COLUMN_ANYTHING_WRONG_SCREENING INTEGER, " +
                    "$COLUMN_ANYTHING_WRONG_REPORTING INTEGER " +
                    ")"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        logi("upgrading db $oldVersion -> $newVersion")
    }
}
