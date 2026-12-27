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
            ScamRiskLevel.UNKNOWN -> "Cannot hear / No internet"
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
        if (current.risk == ScamRiskLevel.HIGH && newAssessment.isConnected) {
            if (newAssessment.risk != ScamRiskLevel.HIGH) {
                // Caller tried to talk their way out or switch story -> raise fraud signal count!
                _assessment.value = current.copy(
                    fraudSignals = current.fraudSignals + 1,
                    reason = "${current.reason} (Story changed to ${newAssessment.risk.name.lowercase()})".take(140)
                )
                return
            } else {
                // Additional fraud signal detected -> increment confirmation count
                _assessment.value = newAssessment.copy(
                    fraudSignals = current.fraudSignals + 1
                )
                return
            }
        }
        _assessment.value = newAssessment
    }

    fun markDisconnected(reason: String = "No internet or AI connection lost") {
        _assessment.value = ScamAssessment(
            risk = ScamRiskLevel.UNKNOWN,
            reason = reason,
            questionToAsk = "",
            isConnected = false,
            fraudSignals = 0,
        )
    }

    fun reset() {
        _assessment.value = ScamAssessment(
            risk = ScamRiskLevel.UNKNOWN,
            reason = "Waiting for call",
            questionToAsk = "",
            isConnected = false,
            fraudSignals = 0,
        )
    }
}
