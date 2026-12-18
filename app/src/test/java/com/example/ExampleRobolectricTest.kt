package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.CryptoUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun `backup encryption round trips plaintext`() {
        val sample = """{"version":1,"conversations":[{"title":"Colombo Chat"}]}"""
        val encrypted = CryptoUtils.encryptBackup(sample, "secret1234")
        val decrypted = CryptoUtils.decryptBackup(encrypted, "secret1234")
        assertEquals(sample, decrypted)
    }
}
