package com.scamshield.app.service.ai

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ScamRiskLevel {
    LOW,      // MONOCHROME: no scam signs yet
    DELIVERY, // ORANGE: delivery / courier / service call
    HIGH,     // RED: likely fraud
    UNKNOWN,  // GREY: cannot hear / no internet / disconnected
}

data class ScamAssessment(
    val risk: ScamRiskLevel = ScamRiskLevel.UNKNOWN,
    val reason: String = "Connecting to AI...",
    val questionToAsk: String = "",
    val isConnected: Boolean = false,
    val fraudSignals: Int = 0,
) {
    val label: String
        get() = when (risk) {
            ScamRiskLevel.LOW -> "No scam signs yet"
            ScamRiskLevel.DELIVERY -> "Delivery / Service"
            ScamRiskLevel.HIGH -> when {
                fraudSignals >= 3 -> "Confirmed Fraud ($fraudSignals signals)"
                fraudSignals == 2 -> "Likely Fraud (2 signals)"
                else -> "Likely fraud"
            }
            ScamRiskLevel.UNKNOWN -> if (isConnected) "Listening..." else "Cannot hear / No internet"
        }

    val warningBanner: String?
        get() = if (risk == ScamRiskLevel.HIGH) {
            "Do not share OTP, PIN or password."
        } else {
            null
        }
}

object ScamAssessmentParser {
    fun parse(
        riskRaw: String?,
        reasonRaw: String?,
        questionRaw: String?,
        isConnected: Boolean = true,
    ): ScamAssessment {
        if (!isConnected) {
            return ScamAssessment(
                risk = ScamRiskLevel.UNKNOWN,
                reason = reasonRaw?.takeIf { it.isNotBlank() } ?: "Not connected to AI",
                questionToAsk = "",
                isConnected = false,
                fraudSignals = 0,
            )
        }
        val risk = when (riskRaw?.trim()?.lowercase()) {
            "low" -> ScamRiskLevel.LOW
            "delivery" -> ScamRiskLevel.DELIVERY
            "high" -> ScamRiskLevel.HIGH
            else -> ScamRiskLevel.UNKNOWN
        }
        val reason = reasonRaw?.trim().orEmpty().ifBlank {
            when (risk) {
                ScamRiskLevel.LOW -> "No scam signs yet"
                ScamRiskLevel.DELIVERY -> "Caller sounds like a delivery or service agent"
                ScamRiskLevel.HIGH -> "Suspicious scam pattern detected"
                ScamRiskLevel.UNKNOWN -> "Cannot hear clearly"
            }
        }
        return ScamAssessment(
            risk = risk,
            reason = reason,
            questionToAsk = questionRaw?.trim().orEmpty(),
            isConnected = true,
            fraudSignals = if (risk == ScamRiskLevel.HIGH) 1 else 0,
        )
    }
}

/**
 * In-memory live scam state for the active call.
 * - Latches HIGH risk and accumulates fraud signal count across the call.
 * - Never persists audio or transcripts.
 */
object ScamAnalyzerState {
    private const val REASON_HOLD_MS = 5_000L
    private const val QUESTION_HOLD_MS = 12_000L

    internal var nowMillis: () -> Long = { System.currentTimeMillis() }
    private var lastReasonChangeMillis = 0L
    private var lastQuestionChangeMillis = 0L

    private val _assessment = MutableStateFlow(
        ScamAssessment(
            risk = ScamRiskLevel.UNKNOWN,
            reason = "Waiting for call",
            isConnected = false,
        )
    )
    val assessment: StateFlow<ScamAssessment> = _assessment.asStateFlow()

    fun update(newAssessment: ScamAssessment) {
        val current = _assessment.value
        val now = nowMillis()

        // When HIGH risk is already latched, never downgrade on this call.
        if (current.risk == ScamRiskLevel.HIGH && newAssessment.isConnected) {
            if (newAssessment.risk != ScamRiskLevel.HIGH) {
                val riskTag = newAssessment.risk.name.lowercase()
                val marker = "Story changed to $riskTag"
                val alreadyNoted = current.reason.contains(marker)
                val updatedReason = if (alreadyNoted) {
                    current.reason
                } else {
                    lastReasonChangeMillis = now
                    "${current.reason} ($marker)".take(140)
                }
                _assessment.value = current.copy(
                    fraudSignals = if (alreadyNoted) current.fraudSignals else current.fraudSignals + 1,
                    reason = updatedReason,
                )
                return
            }

            // Hold HIGH reason/question steady for a few seconds so user can read clearly
            if (isSameTopic(current.reason, newAssessment.reason) || (now - lastReasonChangeMillis) < REASON_HOLD_MS) {
                return
            }

            // Genuinely new fraud tactic heard after cooldown -> raise signal count and update reason
            lastReasonChangeMillis = now
            val nextQuestion = if (current.questionToAsk.isBlank() || (now - lastQuestionChangeMillis) >= QUESTION_HOLD_MS) {
                if (newAssessment.questionToAsk.isNotBlank()) {
                    lastQuestionChangeMillis = now
                    newAssessment.questionToAsk
                } else {
                    current.questionToAsk
                }
            } else {
                current.questionToAsk
            }
            _assessment.value = newAssessment.copy(
                fraudSignals = current.fraudSignals + 1,
                questionToAsk = nextQuestion,
            )
            return
        }

        // Within same risk level: prevent reason & "Ask them this" from jumping every second.
        if (
            current.isConnected &&
            newAssessment.isConnected &&
            current.risk == newAssessment.risk &&
            current.risk != ScamRiskLevel.UNKNOWN
        ) {
            val topicChanged = !isSameTopic(current.reason, newAssessment.reason)
            val canUpdateReason = current.reason.isBlank() ||
                (topicChanged && (now - lastReasonChangeMillis) >= REASON_HOLD_MS)
            val canUpdateQuestion = current.questionToAsk.isBlank() ||
                (topicChanged && (now - lastQuestionChangeMillis) >= QUESTION_HOLD_MS)

            val nextReason = if (canUpdateReason && newAssessment.reason.isNotBlank()) {
                lastReasonChangeMillis = now
                newAssessment.reason
            } else {
                current.reason
            }
            val nextQuestion = if (canUpdateQuestion && newAssessment.questionToAsk.isNotBlank()) {
                lastQuestionChangeMillis = now
                newAssessment.questionToAsk
            } else {
                current.questionToAsk
            }

            _assessment.value = current.copy(
                reason = nextReason,
                questionToAsk = nextQuestion,
            )
            return
        }

        // Ignore brief "unknown" / "incomplete utterance" results when already connected with an active verdict.
        if (
            current.isConnected &&
            newAssessment.isConnected &&
            current.risk != ScamRiskLevel.UNKNOWN &&
            newAssessment.risk == ScamRiskLevel.UNKNOWN
        ) {
            return
        }

        // If still in initial UNKNOWN listening state, replace cryptic "Incomplete utterance" phrasing cleanly.
        if (
            current.isConnected &&
            newAssessment.isConnected &&
            current.risk == ScamRiskLevel.UNKNOWN &&
            newAssessment.risk == ScamRiskLevel.UNKNOWN &&
            (newAssessment.reason.contains("incomplete", ignoreCase = true) ||
                newAssessment.reason.contains("utterance", ignoreCase = true) ||
                newAssessment.reason.contains("अधूरा"))
        ) {
            _assessment.value = current.copy(reason = "Listening to call...")
            return
        }

        lastReasonChangeMillis = now
        lastQuestionChangeMillis = now
        _assessment.value = newAssessment
    }

    private fun isSameTopic(first: String, second: String): Boolean {
        val wordsA = tokenize(first)
        val wordsB = tokenize(second)
        if (wordsA.isEmpty() || wordsB.isEmpty()) return true
        val intersection = wordsA.intersect(wordsB).size
        val smaller = minOf(wordsA.size, wordsB.size)
        return intersection * 2 >= smaller
    }

    private fun tokenize(text: String): Set<String> {
        return text.lowercase()
            .replace(Regex("[^a-z0-9\\u0900-\\u097F\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 3 }
            .toSet()
    }

    fun markDisconnected(reason: String = "No internet or AI connection lost") {
        lastReasonChangeMillis = 0L
        lastQuestionChangeMillis = 0L
        _assessment.value = ScamAssessment(
            risk = ScamRiskLevel.UNKNOWN,
            reason = reason,
            questionToAsk = "",
            isConnected = false,
            fraudSignals = 0,
        )
    }

    fun reset() {
        lastReasonChangeMillis = 0L
        lastQuestionChangeMillis = 0L
        _assessment.value = ScamAssessment(
            risk = ScamRiskLevel.UNKNOWN,
            reason = "Waiting for call",
            questionToAsk = "",
            isConnected = false,
            fraudSignals = 0,
        )
    }
}
