package com.example

import com.example.core.SriLankaPhoneUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun sriLankaPhoneNormalization_handlesAllFormats() {
        assertEquals("+94771234567", SriLankaPhoneUtils.normalizePhone("077 123 4567"))
        assertEquals("+94771234567", SriLankaPhoneUtils.normalizePhone("771234567"))
        assertEquals("+94771234567", SriLankaPhoneUtils.normalizePhone("+94 77-123-4567"))
        assertEquals("+94771234567", SriLankaPhoneUtils.normalizePhone("94771234567"))
        assertNull(SriLankaPhoneUtils.normalizePhone("12345"))
    }

    @Test
    fun sriLankaPhoneHash_isDeterministic() {
        val h1 = SriLankaPhoneUtils.hashPhone("+94771234567")
        val h2 = SriLankaPhoneUtils.hashPhone("+94771234567")
        val h3 = SriLankaPhoneUtils.hashPhone("+94711234567")
        assertEquals(64, h1.length)
        assertEquals(h1, h2)
        assertNotEquals(h1, h3)
    }
}
