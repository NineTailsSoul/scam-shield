package com.scamshield.app

import com.scamshield.app.service.ai.ScamReportRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ScamReportRepositoryTest {

    @Test
    fun `single report never marks number as fraud`() {
        assertFalse(ScamReportRepository.isCommunityFraud(0))
        assertFalse(ScamReportRepository.isCommunityFraud(1))
        assertFalse(ScamReportRepository.isCommunityFraud(2))
        assertTrue(ScamReportRepository.isCommunityFraud(3))
    }

    @Test
    fun `normalizePhoneKey hashes digits consistently and hides raw number`() {
        val key1 = ScamReportRepository.normalizePhoneKey("+91 98765-43210")
        val key2 = ScamReportRepository.normalizePhoneKey("919876543210")
        assertEquals(key1, key2)
        assertEquals(64, key1.length)
        assertFalse(key1.contains("9876543210"))
    }
}
