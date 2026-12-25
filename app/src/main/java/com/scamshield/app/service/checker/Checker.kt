package com.scamshield.app.service.checker

import android.content.Context
import android.os.Build
import android.telecom.Call
import android.telecom.Connection
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import com.scamshield.app.G
import com.scamshield.app.R
import com.scamshield.app.db.CallTable
import com.scamshield.app.db.SpamTable
import com.scamshield.app.def.Def
import com.scamshield.app.ui.darken
import com.scamshield.app.util.A
import com.scamshield.app.util.Contacts
import com.scamshield.app.util.CountryCode
import com.scamshield.app.util.ILogger
import com.scamshield.app.util.Now
import com.scamshield.app.util.Permission
import com.scamshield.app.util.PhoneNumber
import com.scamshield.app.util.TimeUtils.isCurrentTimeWithinRange
import com.scamshield.app.util.Util
import com.scamshield.app.util.Util.getHistoryCallsByNumber
import com.scamshield.app.util.formatAnnotated
import com.scamshield.app.util.getSaveableOutput
import com.scamshield.app.util.spf

class CheckContext(
    var rawNumber: String,
    var cnap: String? = null,
    val callDetails: Call.Details? = null,
    val simSlot: Int?,
    val logger: ILogger? = null,
    val startTimeMillis: Long = System.currentTimeMillis(),
    val checkers: List<IChecker>,
    var anythingWrong: Boolean = false,
)

interface IChecker {
    fun priority(): Int
    fun check(cCtx: CheckContext): ICheckResult?
    fun desc(): AnnotatedString
    fun listType(): Boolean? = true
    fun isConfigEnabledForCall(): Boolean

    fun logChecking(ctx: Context, logger: ILogger?) {
        logger?.debug(
            buildAnnotatedString {
                appendInlineContent(id = "priority")
                append(
                    ctx.getString(R.string.checking_template_new)
                        .formatAnnotated(
                            if (priority() == Int.MAX_VALUE) {
                                ctx.getString(R.string.max).A(G.palette.priority)
                            } else {
                                priority().toString().A(G.palette.priority)
                            },
                            desc()
                        )
                )
            }
        )
    }
}

class Checker {

    class PassedByDefault(
        private val ctx: Context,
    ) : IChecker {
        override fun isConfigEnabledForCall() = true
        override fun desc() = ctx.getString(R.string.passed_by_default).A(G.palette.infoBlue)
        override fun priority(): Int = Int.MIN_VALUE

        override fun check(cCtx: CheckContext): ICheckResult {
            cCtx.logger?.success(ctx.getString(R.string.passed_by_default))
            return ByDefault()
        }
    }

    private class EmergencyCall(
        private val ctx: Context,
    ) : IChecker {
        override fun isConfigEnabledForCall() = true
        override fun desc() = ctx.getString(R.string.emergency_call).A(G.palette.infoBlue)
        override fun priority(): Int = Int.MAX_VALUE

        override fun check(cCtx: CheckContext): ICheckResult? {
            val C = G.palette
            val logger = cCtx.logger
            val callDetails = cCtx.callDetails

            logChecking(ctx, logger)

            if (callDetails == null) {
                logger?.debug(ctx.getString(R.string.skip_for_testing).A(C.disabled))
                return null
            }

            if (callDetails.hasProperty(Call.Details.PROPERTY_EMERGENCY_CALLBACK_MODE)
                || callDetails.hasProperty(Call.Details.PROPERTY_NETWORK_IDENTIFIED_EMERGENCY_CALL)
                || Util.isEmergencyNumber(ctx, cCtx.rawNumber)
            ) {
                logger?.success(
                    ctx.getString(R.string.allowed_by).formatAnnotated(desc())
                )
                return ByEmergencyCall()
            }
            return null
        }
    }

    private class EmergencySituation(
        private val ctx: Context,
    ) : IChecker {
        override fun isConfigEnabledForCall() = spf.EmergencySituation(ctx).isEnabled
        override fun desc() = ctx.getString(R.string.emergency_situation).A(G.palette.infoBlue)
        override fun priority(): Int = spf.EmergencySituation(ctx).priority

        override fun check(cCtx: CheckContext): ICheckResult? {
            val spf = spf.EmergencySituation(ctx)
            if (!spf.isEnabled) return null

            val logger = cCtx.logger
            logChecking(ctx, logger)

            val lastEccCallTime: Long = spf.timestamp
            val duration: Long = (spf.duration * 60 * 1000).toLong()
            if (lastEccCallTime + duration < System.currentTimeMillis()) {
                return null
            }

            logger?.success(
                ctx.getString(R.string.allowed_by).formatAnnotated(desc())
            )
            return ByEmergencySituation()
        }
    }

    private class STIR(
        private val ctx: Context,
    ) : IChecker {
        override fun isConfigEnabledForCall() = spf.Stir(ctx).isEnabled
        override fun listType() = false
        override fun desc() = ctx.getString(R.string.stir_attestation).A(G.palette.infoBlue)
        override fun priority(): Int = spf.Stir(ctx).priority

        override fun check(cCtx: CheckContext): ICheckResult? {
            val C = G.palette
            val logger = cCtx.logger
            val callDetails = cCtx.callDetails

            val spf = spf.Stir(ctx)
            if (!spf.isEnabled) return null

            logChecking(ctx, logger)

            if (Build.VERSION.SDK_INT < Def.ANDROID_11) {
                logger?.debug(ctx.getString(R.string.android_ver_lower_than_11))
                return null
            }

            if (callDetails == null) {
                logger?.debug(ctx.getString(R.string.skip_for_testing).A(C.disabled))
                return null
            }

            val includeUnverified = spf.isIncludeUnverified
            val stir = callDetails.callerNumberVerificationStatus
            val unverified = stir == Connection.VERIFICATION_STATUS_NOT_VERIFIED
            val fail = stir == Connection.VERIFICATION_STATUS_FAILED

            if (fail || (includeUnverified && unverified)) {
                val ret = BySTIR(Def.RESULT_BLOCKED_BY_STIR, stir)
                logger?.error(
                    ctx.getString(R.string.blocked_by_template).formatAnnotated(desc())
                            + ret.resultReasonStr(ctx).A()
                )
                return ret
            }

            logger?.debug(BySTIR.describeStatus(ctx, stir))
            return null
        }
    }

    private class SpamDB(
        private val ctx: Context,
    ) : IChecker {
        override fun isConfigEnabledForCall() = spf.SpamDB(ctx).isEnabled
        override fun listType() = false
        override fun desc() = ctx.getString(R.string.database).A(G.palette.infoBlue)
        override fun priority(): Int = spf.SpamDB(ctx).priority

        override fun check(cCtx: CheckContext): ICheckResult? {
            val rawNumber = cCtx.rawNumber
            val logger = cCtx.logger

            if (!isConfigEnabledForCall()) return null

            logChecking(ctx, logger)

            var record = SpamTable.findByNumber(ctx, rawNumber)
            if (record == null) {
                record = SpamTable.findByNumber(ctx, Util.clearNumber(rawNumber))
            }
            if (record == null) {
                val cc = CountryCode.current(ctx)
                cc?.let {
                    record = SpamTable.findByNumber(ctx, "$cc$rawNumber")
                    if (record == null) {
                        record = SpamTable.findByNumber(ctx, "+$cc$rawNumber")
                    }
                }
            }

            if (record != null) {
                logger?.error(
                    ctx.getString(R.string.blocked_by_template).formatAnnotated(desc())
                )
                return BySpamDb(matchedNumber = record.peer)
            }
            return null
        }
    }

    private class Contact(
        private val ctx: Context,
    ) : IChecker {
        override fun isConfigEnabledForCall() = spf.Contact(ctx).isEnabled
        override fun priority(): Int = spf.Contact(ctx).lenientPriority
        override fun desc() = ctx.getString(R.string.contact).A(G.palette.infoBlue)

        override fun check(cCtx: CheckContext): ICheckResult? {
            val rawNumber = cCtx.rawNumber
            val logger = cCtx.logger

            if (!isConfigEnabledForCall() || !Permission.contacts.isGranted) {
                return null
            }

            logChecking(ctx, logger)

            val contact = Contacts.findContactByRawNumber(ctx, rawNumber)
            if (contact != null) {
                logger?.success(
                    ctx.getString(R.string.allowed_by).formatAnnotated(desc())
                            + ": ${contact.name}".A()
                )
                return ByContact(Def.RESULT_ALLOWED_BY_CONTACT, contact.name)
            }
            return null
        }
    }

    private class NonContact(
        private val ctx: Context,
    ) : IChecker {
        override fun isConfigEnabledForCall(): Boolean {
            val spf = spf.Contact(ctx)
            return spf.isEnabled && spf.isStrict
        }
        override fun listType() = false
        override fun desc() = ctx.getString(R.string.non_contact).A(G.palette.infoBlue)
        override fun priority(): Int = spf.Contact(ctx).strictPriority

        override fun check(cCtx: CheckContext): ICheckResult? {
            val rawNumber = cCtx.rawNumber
            val logger = cCtx.logger

            if (!Permission.contacts.isGranted || !isConfigEnabledForCall()) {
                return null
            }

            logChecking(ctx, logger)

            val contact = Contacts.findContactByRawNumber(ctx, rawNumber)
            if (contact == null) {
                logger?.error(
                    ctx.getString(R.string.blocked_by_template).formatAnnotated(desc())
                )
                return ByNonContact()
            }
            return null
        }
    }

    private class RepeatedCall(
        private val ctx: Context,
    ) : IChecker {
        override fun isConfigEnabledForCall() = spf.RepeatedCall(ctx).isEnabled
        override fun priority(): Int = 10
        override fun desc() = ctx.getString(R.string.repeated_call).A(G.palette.infoBlue)

        override fun check(cCtx: CheckContext): ICheckResult? {
            val C = G.palette
            val rawNumber = cCtx.rawNumber
            val logger = cCtx.logger
            val isTesting = cCtx.callDetails == null

            val spf = spf.RepeatedCall(ctx)
            if (!spf.isEnabled || !Permission.callLog.isGranted) {
                return null
            }

            logChecking(ctx, logger)

            val times = spf.times
            val maxInterval = spf.maxInterval
            val minInterval = spf.minInterval * 1000L
            val durationMillis = maxInterval.toLong() * 60 * 1000
            val phoneNumber = PhoneNumber(ctx, rawNumber)

            val realCalls = getHistoryCallsByNumber(
                ctx, phoneNumber, Def.DIRECTION_INCOMING, durationMillis
            )
            val lastRealCallTime = realCalls.maxByOrNull { it.time }?.time ?: 0L
            var lastTestCallTime = 0L

            var nCalls = realCalls.size
            if (isTesting) {
                val testCalls = CallTable().getRepeatedRecordsWithinSeconds(
                    ctx, rawNumber, maxInterval * 60
                )
                lastTestCallTime = testCalls.maxByOrNull { it.time }?.time ?: 0L
                nCalls = maxOf(nCalls, testCalls.size)
            }

            if (minInterval > 0) {
                val lastCallTime = maxOf(lastRealCallTime, lastTestCallTime)
                val delta = Now.currentMillis() - lastCallTime
                if (delta < minInterval) {
                    logger?.debug(
                        ctx.getString(R.string.call_repeated_too_soon).formatAnnotated(
                            "$delta".A(C.error),
                            "$minInterval".A(C.infoBlue)
                        )
                    )
                    return null
                }
            }

            logger?.debug("${ctx.getString(R.string.call)}: $nCalls".A(C.textGrey.darken()))

            if (nCalls >= times) {
                logger?.success(
                    ctx.getString(R.string.allowed_by).formatAnnotated(desc())
                )
                return ByRepeatedCall()
            }
            return null
        }
    }

    private class Dialed(
        private val ctx: Context,
    ) : IChecker {
        override fun isConfigEnabledForCall() = spf.Dialed(ctx).isEnabled
        override fun priority(): Int = 10
        override fun desc() = ctx.getString(R.string.dialed_number).A(G.palette.infoBlue)

        override fun check(cCtx: CheckContext): ICheckResult? {
            val C = G.palette
            val rawNumber = cCtx.rawNumber
            val logger = cCtx.logger

            val spf = spf.Dialed(ctx)
            if (!spf.isEnabled) return null

            logChecking(ctx, logger)

            val always = spf.always
            val durationDays = spf.days
            val durationMillis = durationDays.toLong() * 24 * 3600 * 1000
            val phoneNumber = PhoneNumber(ctx, rawNumber)
            val nCalls = getHistoryCallsByNumber(
                ctx,
                phoneNumber,
                Def.DIRECTION_OUTGOING,
                withinMillis = if (always) null else durationMillis
            ).size

            logger?.debug("${ctx.getString(R.string.call)}: $nCalls".A(C.textGrey.darken()))

            if (nCalls > 0) {
                logger?.success(
                    ctx.getString(R.string.allowed_by).formatAnnotated(desc())
                )
                return ByDialedNumber()
            }
            return null
        }
    }

    private class Answered(
        private val ctx: Context,
    ) : IChecker {
        override fun isConfigEnabledForCall() = spf.Answered(ctx).isEnabled
        override fun priority(): Int = 10
        override fun desc() = ctx.getString(R.string.answered_number).A(G.palette.infoBlue)

        override fun check(cCtx: CheckContext): ICheckResult? {
            val C = G.palette
            val rawNumber = cCtx.rawNumber
            val logger = cCtx.logger

            val spf = spf.Answered(ctx)
            if (!spf.isEnabled) return null

            logChecking(ctx, logger)

            val minDuration = spf.minDuration
            val durationDays = spf.days
            val durationMillis = durationDays.toLong() * 24 * 3600 * 1000
            val phoneNumber = PhoneNumber(ctx, rawNumber)
            val nCalls = getHistoryCallsByNumber(
                ctx,
                phoneNumber,
                Def.DIRECTION_INCOMING,
                durationMillis
            ).filter {
                it.duration >= minDuration
            }.size

            logger?.debug("${ctx.getString(R.string.call)}: $nCalls".A(C.textGrey.darken()))

            if (nCalls > 0) {
                logger?.success(
                    ctx.getString(R.string.allowed_by).formatAnnotated(desc())
                )
                return ByAnsweredNumber()
            }
            return null
        }
    }

    private class OffTime(
        private val ctx: Context,
    ) : IChecker {
        override fun isConfigEnabledForCall() = spf.OffTime(ctx).isEnabled
        override fun priority(): Int = 10
        override fun desc() = ctx.getString(R.string.off_time).A(G.palette.infoBlue)

        override fun check(cCtx: CheckContext): ICheckResult? {
            val logger = cCtx.logger
            val spf = spf.OffTime(ctx)
            if (!spf.isEnabled) return null

            logChecking(ctx, logger)

            val stHour = spf.startHour
            val stMin = spf.startMin
            val etHour = spf.endHour
            val etMin = spf.endMin

            if (stHour == etHour && stMin == etMin) {
                logger?.debug(ctx.getString(R.string.entire_day))
                logger?.success(ctx.getString(R.string.allowed_by).formatAnnotated(desc()))
                return ByOffTime()
            }

            if (isCurrentTimeWithinRange(stHour, stMin, etHour, etMin)) {
                logger?.success(ctx.getString(R.string.allowed_by).formatAnnotated(desc()))
                return ByOffTime()
            }
            return null
        }
    }

    companion object {
        fun defaultCallCheckers(ctx: Context): List<IChecker> {
            return listOf(
                PassedByDefault(ctx),
                EmergencyCall(ctx),
                EmergencySituation(ctx),
                STIR(ctx),
                SpamDB(ctx),
                Contact(ctx),
                NonContact(ctx),
                RepeatedCall(ctx),
                Dialed(ctx),
                Answered(ctx),
                OffTime(ctx),
            )
        }

        fun checkCall(
            ctx: Context,
            rawNumber: String,
            cnap: String? = null,
            callDetails: Call.Details? = null,
            simSlot: Int? = null,
            logger: ILogger? = null,
            checkers: List<IChecker> = defaultCallCheckers(ctx),
        ): Triple<ICheckResult, String?, Boolean> {
            val cCtx = CheckContext(
                rawNumber = rawNumber,
                cnap = cnap,
                callDetails = callDetails,
                logger = logger,
                checkers = checkers,
                simSlot = simSlot,
            )

            val sortedCheckers = checkers.sortedByDescending { it.priority() }
            val result = sortedCheckers.firstNotNullOf { it.check(cCtx) }
            val fullScreeningLog = logger?.getSaveableOutput()?.serialize() ?: ""

            return Triple(result, fullScreeningLog, cCtx.anythingWrong)
        }
    }
}
