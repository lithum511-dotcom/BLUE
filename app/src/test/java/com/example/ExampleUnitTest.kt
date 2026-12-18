package com.example

import com.example.core.BlueChatStrings
import com.example.core.CountryCodeDirectory
import com.example.core.CountryDialCode
import com.example.core.SriLankaPhoneUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun internationalPhoneNormalization_handlesMultipleCountries() {
        val sriLanka = CountryCodeDirectory.sriLanka
        val usa = CountryDialCode("US", "United States", "1")
        val uk = CountryDialCode("GB", "United Kingdom", "44")
        val uae = CountryDialCode("AE", "United Arab Emirates", "971")
        val india = CountryDialCode("IN", "India", "91")

        assertEquals("+94771234567", CountryCodeDirectory.normalizeInternational(sriLanka, "077 123 4567"))
        assertEquals("+14155552671", CountryCodeDirectory.normalizeInternational(usa, "(415) 555-2671"))
        assertEquals("+447911123456", CountryCodeDirectory.normalizeInternational(uk, "07911 123456"))
        assertEquals("+971501234567", CountryCodeDirectory.normalizeInternational(uae, "050 123 4567"))
        assertEquals("+919876543210", CountryCodeDirectory.normalizeInternational(india, "9876543210"))
        assertEquals("+6591234567", CountryCodeDirectory.normalizeInternational(sriLanka, "+65 9123 4567"))
        assertNull(CountryCodeDirectory.normalizeInternational(sriLanka, "12"))
        assertNull(CountryCodeDirectory.normalizeInternational(usa, ""))
    }

    @Test
    fun countryDirectoryAndBilingualStrings_arePopulated() {
        assertTrue(CountryCodeDirectory.allCountries.size >= 150)
        assertEquals("LK", CountryCodeDirectory.allCountries.first().iso2)
        assertNotEquals(BlueChatStrings.get("en").loginButton, BlueChatStrings.get("si").loginButton)
        assertNotEquals(BlueChatStrings.get("en").sendOtpButton, BlueChatStrings.get("si").sendOtpButton)
    }
}
