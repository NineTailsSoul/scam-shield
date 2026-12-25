package com.scamshield.app.service.checker

import android.content.Context
import android.telecom.Connection
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.serialization.Serializable
import com.scamshield.app.G
import com.scamshield.app.R
import com.scamshield.app.db.HistoryRecord
import com.scamshield.app.db.Notification.Channel
import com.scamshield.app.db.Notification.ChannelTable
import com.scamshield.app.def.Def
import com.scamshield.app.def.Def.DEFAULT_HANG_UP_DELAY
import com.scamshield.app.def.Def.RESULT_ALLOWED_BY_ANSWERED
import com.scamshield.app.def.Def.RESULT_ALLOWED_BY_CONTACT
import com.scamshield.app.def.Def.RESULT_ALLOWED_BY_DEFAULT
import com.scamshield.app.def.Def.RESULT_ALLOWED_BY_DIALED
import com.scamshield.app.def.Def.RESULT_ALLOWED_BY_EMERGENCY_CALL
import com.scamshield.app.def.Def.RESULT_ALLOWED_BY_EMERGENCY_SITUATION
import com.scamshield.app.def.Def.RESULT_ALLOWED_BY_OFF_TIME
import com.scamshield.app.def.Def.RESULT_ALLOWED_BY_REPEATED
import com.scamshield.app.def.Def.RESULT_ALLOWED_BY_STIR
import com.scamshield.app.def.Def.RESULT_BLOCKED_BY_NON_CONTACT
import com.scamshield.app.def.Def.RESULT_BLOCKED_BY_SPAM_DB
import com.scamshield.app.def.Def.RESULT_BLOCKED_BY_STIR
import com.scamshield.app.ui.M
import com.scamshield.app.ui.widgets.GreyText
import com.scamshield.app.util.Notification.ShowType
import com.scamshield.app.util.Notification.missingChannel
import com.scamshield.app.util.spf

@Composable
fun ExtraInfoWithDivider(text: AnnotatedString, maxLines: Int) {
    val C = G.palette

    if (text.isNotEmpty() && maxLines > 0) {
        Column {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = C.disabled,
                modifier = M.padding(top = 4.dp, bottom = 4.dp)
            )
            Text(
                text = text,
                color = C.textGrey,
                fontSize = 16.sp,
                lineHeight = 18.sp,
                overflow = TextOverflow.Ellipsis,
                maxLines = maxLines
            )
        }
    }
}

interface ICheckResult {
    val byType: Int

    fun resultReasonStr(ctx: Context): String

    @Composable
    fun ResultReason(expanded: Boolean) {
        GreyText(
            text = resultReasonStr(LocalContext.current),
            fontSize = 16.sp,
            maxLines = if (expanded) 3 else 1,
        )
    }

    @Composable
    fun ExpandedContent(forType: Int, record: HistoryRecord) {
        // Call-only mode; no SMS content or external API reporting
    }

    fun shouldBlock(): Boolean {
        return Def.isBlocked(byType)
    }

    fun hangUpDelay(ctx: Context): Int {
        return spf.BlockType(ctx).delay.toIntOrNull() ?: DEFAULT_HANG_UP_DELAY
    }

    fun reasonToDb(): String {
        return ""
    }

    fun getBlockType(ctx: Context): Int {
        return spf.BlockType(ctx).type
    }

    fun getNotificationChannel(ctx: Context, showType: ShowType): Channel {
        val spf = spf.Notification(ctx)

        val channelId = when (showType) {
            ShowType.SPAM_CALL -> spf.spamCallChannelId
            ShowType.SPAM_SMS -> spf.spamSmsChannelId
            ShowType.VALID_SMS -> spf.validSmsChannelId
        }

        return ChannelTable.findByChannelId(ctx, channelId)
            ?: missingChannel()
    }
}

@Serializable
class ByDefault(
    override val byType: Int = RESULT_ALLOWED_BY_DEFAULT,
) : ICheckResult {
    override fun resultReasonStr(ctx: Context): String {
        return ctx.getString(R.string.passed_by_default)
    }
}

@Serializable
class ByEmergencyCall(
    override val byType: Int = RESULT_ALLOWED_BY_EMERGENCY_CALL,
) : ICheckResult {
    override fun resultReasonStr(ctx: Context): String {
        return ctx.getString(R.string.emergency_call)
    }
}

@Serializable
class ByEmergencySituation(
    override val byType: Int = RESULT_ALLOWED_BY_EMERGENCY_SITUATION,
) : ICheckResult {
    override fun resultReasonStr(ctx: Context): String {
        return ctx.getString(R.string.emergency_situation)
    }
}

@Serializable
class ByContact(
    override val byType: Int = RESULT_ALLOWED_BY_CONTACT,
    private val contactName: String? = null,
) : ICheckResult {
    override fun reasonToDb(): String {
        return contactName ?: ""
    }

    override fun resultReasonStr(ctx: Context): String {
        return ctx.getString(R.string.contact)
    }
}

@Serializable
class ByNonContact(
    override val byType: Int = RESULT_BLOCKED_BY_NON_CONTACT,
) : ICheckResult {
    override fun resultReasonStr(ctx: Context): String {
        return ctx.getString(R.string.non_contact)
    }
}

@Serializable
class ByRepeatedCall(
    override val byType: Int = RESULT_ALLOWED_BY_REPEATED,
) : ICheckResult {
    override fun resultReasonStr(ctx: Context): String {
        return ctx.getString(R.string.repeated_call)
    }
}

@Serializable
class ByDialedNumber(
    override val byType: Int = RESULT_ALLOWED_BY_DIALED,
) : ICheckResult {
    override fun resultReasonStr(ctx: Context): String {
        return ctx.getString(R.string.dialed_number)
    }
}

@Serializable
class ByAnsweredNumber(
    override val byType: Int = RESULT_ALLOWED_BY_ANSWERED,
) : ICheckResult {
    override fun resultReasonStr(ctx: Context): String {
        return ctx.getString(R.string.answered_number)
    }
}

@Serializable
class ByOffTime(
    override val byType: Int = RESULT_ALLOWED_BY_OFF_TIME,
) : ICheckResult {
    override fun resultReasonStr(ctx: Context): String {
        return ctx.getString(R.string.off_time)
    }
}

@Serializable
class BySpamDb(
    val matchedNumber: String,
    override val byType: Int = RESULT_BLOCKED_BY_SPAM_DB,
) : ICheckResult {
    override fun resultReasonStr(ctx: Context): String {
        return ctx.getString(R.string.database)
    }

    override fun reasonToDb(): String {
        return matchedNumber
    }
}

@Serializable
class BySTIR(
    override val byType: Int,
    private val stirResult: Int,
) : ICheckResult {
    override fun reasonToDb(): String {
        return stirResult.toString()
    }

    override fun resultReasonStr(ctx: Context): String =
        describeStatus(ctx, stirResult)

    companion object {
        fun describeStatus(ctx: Context, stirResult: Int): String {
            return when (stirResult) {
                Connection.VERIFICATION_STATUS_NOT_VERIFIED -> "${ctx.getString(R.string.stir_attestation)} ${
                    ctx.getString(R.string.unverified)
                }"
                Connection.VERIFICATION_STATUS_PASSED -> "${ctx.getString(R.string.stir_attestation)} ${
                    ctx.getString(R.string.valid)
                }"
                Connection.VERIFICATION_STATUS_FAILED -> "${ctx.getString(R.string.stir_attestation)} ${
                    ctx.getString(R.string.spoof)
                }"
                else -> ctx.getString(R.string.stir_attestation)
            }
        }
    }
}

fun parseCheckResultFromDb(ctx: Context, result: Int, reason: String): ICheckResult {
    return when (result) {
        RESULT_ALLOWED_BY_EMERGENCY_CALL -> ByEmergencyCall()
        RESULT_ALLOWED_BY_EMERGENCY_SITUATION -> ByEmergencySituation()
        RESULT_ALLOWED_BY_CONTACT -> ByContact(contactName = reason)
        RESULT_BLOCKED_BY_NON_CONTACT -> ByNonContact()
        RESULT_ALLOWED_BY_STIR, RESULT_BLOCKED_BY_STIR -> BySTIR(result, reason.toIntOrNull() ?: 0)
        RESULT_ALLOWED_BY_REPEATED -> ByRepeatedCall()
        RESULT_ALLOWED_BY_DIALED -> ByDialedNumber()
        RESULT_ALLOWED_BY_ANSWERED -> ByAnsweredNumber()
        RESULT_ALLOWED_BY_OFF_TIME -> ByOffTime()
        RESULT_BLOCKED_BY_SPAM_DB -> BySpamDb(matchedNumber = reason)
        else -> ByDefault(result)
    }
}
