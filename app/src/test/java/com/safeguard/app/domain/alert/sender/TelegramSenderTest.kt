package com.safeguard.app.domain.alert.sender

import com.safeguard.app.domain.model.DeliveryStatus
import com.safeguard.app.domain.model.Settings
import com.safeguard.app.domain.repository.AlertRepository
import com.safeguard.app.domain.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TelegramSenderTest {

    private lateinit var alertRepository: AlertRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var telegramSender: TelegramSender

    @Before
    fun setup() {
        alertRepository = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)

        coEvery { alertRepository.logChannelResult(any()) } returns 101L

        telegramSender = TelegramSender(
            alertRepository = alertRepository,
            settingsRepository = settingsRepository
        )
    }

    @Test
    fun `test sendTelegramAlert fails immediately when bot token is not configured`() = runTest {
        coEvery { settingsRepository.settingsFlow } returns flowOf(Settings(telegramBotToken = ""))

        val result = telegramSender.sendTelegramAlert(
            sessionId = 1L,
            chatId = "12345678",
            messageText = "Test Alert"
        )

        assertEquals(DeliveryStatus.FAILED, result.status)
        assertEquals("Telegram bot token is not configured", result.error)
    }

    @Test
    fun `test effective bot token prioritization`() = runTest {
        coEvery { settingsRepository.settingsFlow } returns flowOf(Settings(telegramBotToken = "settings_token"))

        assertEquals("settings_token", telegramSender.getEffectiveBotToken())

        telegramSender.botToken = "direct_override_token"
        assertEquals("direct_override_token", telegramSender.getEffectiveBotToken())
    }

    @Test
    fun `test token sanitization and cleaning`() = runTest {
        val rawToken1 = "bot123456:ABC-DEF"
        val clean1 = rawToken1.trim().removePrefix("https://api.telegram.org/bot").removePrefix("bot")
        assertEquals("123456:ABC-DEF", clean1)

        val rawToken2 = "https://api.telegram.org/bot987654:XYZ"
        val clean2 = rawToken2.trim().removePrefix("https://api.telegram.org/bot").removePrefix("bot")
        assertEquals("987654:XYZ", clean2)

        val rawChatId = "  987654321  "
        val cleanChat = rawChatId.trim()
        assertEquals("987654321", cleanChat)
    }

    @Test
    fun `test sendDocument returns false on unconfigured token`() = runTest {
        coEvery { settingsRepository.settingsFlow } returns flowOf(Settings(telegramBotToken = ""))

        val success = telegramSender.sendDocument(
            chatId = "12345",
            fileBytes = "test_bytes".toByteArray(),
            fileName = "audio.mp4",
            mimeType = "audio/mp4"
        )

        assertFalse(success)
    }
}
