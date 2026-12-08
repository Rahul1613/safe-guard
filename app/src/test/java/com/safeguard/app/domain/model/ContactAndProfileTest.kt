package com.safeguard.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactAndProfileTest {

    @Test
    fun `test Contact creation and telegramChatId association`() {
        val contact = Contact(
            id = 1L,
            name = "Emergency Family",
            phone = "9876543210",
            priority = 1,
            telegramChatId = "5551234"
        )

        assertEquals(1L, contact.id)
        assertEquals("Emergency Family", contact.name)
        assertEquals("9876543210", contact.phone)
        assertEquals(1, contact.priority)
        assertEquals("5551234", contact.telegramChatId)
    }

    @Test
    fun `test Indian phone number normalization logic for WhatsApp`() {
        fun normalizePhone(phone: String): String {
            var clean = phone.replace("+", "").replace(" ", "").replace("-", "")
            if (clean.length == 10 && clean.matches(Regex("^[6-9][0-9]{9}$"))) {
                clean = "91$clean"
            } else if (clean.length == 11 && clean.startsWith("0")) {
                clean = "91" + clean.substring(1)
            }
            return clean
        }

        assertEquals("919876543210", normalizePhone("9876543210"))
        assertEquals("919876543210", normalizePhone("+91 98765-43210"))
        assertEquals("919876543210", normalizePhone("09876543210"))
        assertEquals("14155552671", normalizePhone("+1-415-555-2671"))
    }

    @Test
    fun `test Settings default profile and customizable properties`() {
        val defaultSettings = Settings()
        assertEquals("User", defaultSettings.userName)
        assertEquals("en", defaultSettings.language)
        assertFalse(defaultSettings.silentMode)
        assertFalse(defaultSettings.testMode)
        assertFalse(defaultSettings.telegramEnabled)
        assertEquals("", defaultSettings.telegramBotToken)
        assertEquals("", defaultSettings.telegramChatId)

        val updatedSettings = defaultSettings.copy(
            userName = "Priya Sharma",
            language = "mr",
            telegramEnabled = true,
            telegramBotToken = "12345:TOKEN",
            telegramChatId = "987654",
            presetL1 = "Custom Alert L1",
            presetL2 = "Custom Alert L2"
        )

        assertEquals("Priya Sharma", updatedSettings.userName)
        assertEquals("mr", updatedSettings.language)
        assertTrue(updatedSettings.telegramEnabled)
        assertEquals("12345:TOKEN", updatedSettings.telegramBotToken)
        assertEquals("987654", updatedSettings.telegramChatId)
        assertEquals("Custom Alert L1", updatedSettings.presetL1)
        assertEquals("Custom Alert L2", updatedSettings.presetL2)
    }
}
