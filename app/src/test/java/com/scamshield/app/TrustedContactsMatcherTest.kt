package com.scamshield.app

import com.scamshield.app.db.TrustedContact
import com.scamshield.app.db.TrustedContactsStore
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TrustedContactsMatcherTest {

    @Test
    fun `normalizeKey matches last 10 digits across country code formats`() {
        assertEquals("9876543210", TrustedContactsStore.normalizeKey("+91 98765-43210"))
        assertEquals("9876543210", TrustedContactsStore.normalizeKey("09876543210"))
        assertEquals("9876543210", TrustedContactsStore.normalizeKey("9876543210"))
    }

    @Test
    fun `matchesAny identifies saved trusted contacts regardless of formatting`() {
        val trusted = listOf(
            TrustedContact(key = "9876543210", name = "Mom", number = "+91 98765 43210")
        )
        assertTrue(TrustedContactsStore.matchesAny(trusted, "9876543210"))
        assertTrue(TrustedContactsStore.matchesAny(trusted, "09876543210"))
        assertFalse(TrustedContactsStore.matchesAny(trusted, "9999999999"))
        assertFalse(TrustedContactsStore.matchesAny(trusted, "12"))
    }
}
