package com.scamshield.app

import com.scamshield.app.service.ai.ScamAnalyzerState
import com.scamshield.app.service.ai.ScamAssessmentParser
import com.scamshield.app.service.ai.ScamRiskLevel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ScamAssessmentParserTest {

    @Test
    fun `disconnected session always returns UNKNOWN never LOW`() {
        val result = ScamAssessmentParser.parse(
            riskRaw = "low",
            reasonRaw = "No scam signs yet",
            questionRaw = "Ask name",
            isConnected = false
        )
        assertEquals(ScamRiskLevel.UNKNOWN, result.risk)
        assertEquals("Cannot hear / No internet", result.label)
        assertEquals("", result.questionToAsk)
        assertNull(result.warningBanner)
    }

    @Test
    fun `connected unknown state displays Listening instead of offline error`() {
        val result = ScamAssessmentParser.parse(
            riskRaw = "unknown",
            reasonRaw = "Listening to call...",
            questionRaw = "",
            isConnected = true
        )
        assertEquals(ScamRiskLevel.UNKNOWN, result.risk)
        assertEquals("Listening...", result.label)
    }

    @Test
    fun `high risk always includes OTP warning banner`() {
        val result = ScamAssessmentParser.parse(
            riskRaw = "HIGH",
            reasonRaw = "Asking for OTP",
            questionRaw = "Hang up and call bank",
            isConnected = true
        )
        assertEquals(ScamRiskLevel.HIGH, result.risk)
        assertEquals("Do not share OTP, PIN or password.", result.warningBanner)
    }

    @Test
    fun `delivery risk parses to DELIVERY orange state`() {
        val result = ScamAssessmentParser.parse(
            riskRaw = "delivery",
            reasonRaw = "Courier parcel call",
            questionRaw = "Ask order item name",
            isConnected = true
        )
        assertEquals(ScamRiskLevel.DELIVERY, result.risk)
        assertEquals("Delivery / Service", result.label)
        assertNull(result.warningBanner)
    }

    @Test
    fun `state transitions markDisconnected always sets UNKNOWN`() {
        ScamAnalyzerState.update(
            ScamAssessmentParser.parse("low", "Normal call", "Ask name", isConnected = true)
        )
        assertEquals(ScamRiskLevel.LOW, ScamAnalyzerState.assessment.value.risk)

        ScamAnalyzerState.markDisconnected("No internet")
        assertEquals(ScamRiskLevel.UNKNOWN, ScamAnalyzerState.assessment.value.risk)
        ScamAnalyzerState.reset()
    }

    @Test
    fun `high risk stays locked and cannot downgrade to low or delivery`() {
        ScamAnalyzerState.reset()
        ScamAnalyzerState.update(
            ScamAssessmentParser.parse("high", "Asked for OTP", "Hang up", isConnected = true)
        )
        assertEquals(ScamRiskLevel.HIGH, ScamAnalyzerState.assessment.value.risk)
        assertEquals(1, ScamAnalyzerState.assessment.value.fraudSignals)

        ScamAnalyzerState.update(
            ScamAssessmentParser.parse("low", "Gave branch name", "", isConnected = true)
        )
        assertEquals(ScamRiskLevel.HIGH, ScamAnalyzerState.assessment.value.risk)
        assertEquals(2, ScamAnalyzerState.assessment.value.fraudSignals)

        ScamAnalyzerState.update(
            ScamAssessmentParser.parse("delivery", "Claims delivery", "", isConnected = true)
        )
        assertEquals(ScamRiskLevel.HIGH, ScamAnalyzerState.assessment.value.risk)
        assertEquals(3, ScamAnalyzerState.assessment.value.fraudSignals)
        ScamAnalyzerState.reset()
    }

    @Test
    fun `questionToAsk and reason stay readable during cooldown then update on new topic or risk change`() {
        var fakeTime = 1_000L
        ScamAnalyzerState.nowMillis = { fakeTime }
        ScamAnalyzerState.reset()

        ScamAnalyzerState.update(
            ScamAssessmentParser.parse("low", "Caller greeting user", "Ask their full name", isConnected = true)
        )
        // 1 second later -> even if paraphrased differently, stays steady so user can read it
        fakeTime += 1_000L
        ScamAnalyzerState.update(
            ScamAssessmentParser.parse("low", "Normal friendly chat", "Ask why they called today", isConnected = true)
        )
        assertEquals("Ask their full name", ScamAnalyzerState.assessment.value.questionToAsk)
        assertEquals("Caller greeting user", ScamAnalyzerState.assessment.value.reason)

        // After 13 seconds, a genuinely new topic within LOW updates cleanly
        fakeTime += 13_000L
        ScamAnalyzerState.update(
            ScamAssessmentParser.parse("low", "Calling from SBI insurance office", "Ask which branch they work at", isConnected = true)
        )
        assertEquals("Ask which branch they work at", ScamAnalyzerState.assessment.value.questionToAsk)
        assertEquals("Calling from SBI insurance office", ScamAnalyzerState.assessment.value.reason)

        // Risk upgrade to HIGH ALWAYS updates immediately (0s delay)
        fakeTime += 500L
        ScamAnalyzerState.update(
            ScamAssessmentParser.parse("high", "Asking for bank OTP", "Hang up immediately", isConnected = true)
        )
        assertEquals(ScamRiskLevel.HIGH, ScamAnalyzerState.assessment.value.risk)
        assertEquals("Hang up immediately", ScamAnalyzerState.assessment.value.questionToAsk)
        assertEquals(1, ScamAnalyzerState.assessment.value.fraudSignals)

        // Rapid HIGH paraphrase 1s later stays stable
        fakeTime += 1_000L
        ScamAnalyzerState.update(
            ScamAssessmentParser.parse("high", "Demanding secret code now", "Refuse to share code", isConnected = true)
        )
        assertEquals("Hang up immediately", ScamAnalyzerState.assessment.value.questionToAsk)
        assertEquals(1, ScamAnalyzerState.assessment.value.fraudSignals)

        // Connected "Incomplete utterance" (UNKNOWN) must never erase an active verdict
        ScamAnalyzerState.update(
            ScamAssessmentParser.parse("unknown", "Incomplete utterance", "", isConnected = true)
        )
        assertEquals(ScamRiskLevel.HIGH, ScamAnalyzerState.assessment.value.risk)
        assertEquals("Hang up immediately", ScamAnalyzerState.assessment.value.questionToAsk)

        ScamAnalyzerState.nowMillis = { System.currentTimeMillis() }
        ScamAnalyzerState.reset()
    }
}
