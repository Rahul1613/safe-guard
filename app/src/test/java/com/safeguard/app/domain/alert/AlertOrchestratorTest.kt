package com.safeguard.app.domain.alert

import com.safeguard.app.data.local.location.GeoPoint
import com.safeguard.app.data.local.location.LocationTracker
import com.safeguard.app.domain.alert.sender.SmsSender
import com.safeguard.app.domain.alert.sender.TelegramSender
import com.safeguard.app.domain.alert.sender.WhatsAppSender
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.domain.model.AlertSession
import com.safeguard.app.domain.model.CancelledBy
import com.safeguard.app.domain.model.ChannelResult
import com.safeguard.app.domain.model.ChannelType
import com.safeguard.app.domain.model.Contact
import com.safeguard.app.domain.model.DeliveryStatus
import com.safeguard.app.domain.model.Settings
import com.safeguard.app.domain.repository.AlertRepository
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AlertOrchestratorTest {

    private lateinit var contactRepository: ContactRepository
    private lateinit var alertRepository: AlertRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var locationTracker: LocationTracker
    private lateinit var smsSender: SmsSender
    private lateinit var whatsAppSender: WhatsAppSender
    private lateinit var telegramSender: TelegramSender
    private lateinit var orchestrator: AlertOrchestrator

    private val testContacts = listOf(
        Contact(id = 1, name = "Mom", phone = "+1111111111", priority = 1, telegramChatId = "12345"),
        Contact(id = 2, name = "Sister", phone = "+2222222222", priority = 2)
    )

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        contactRepository = mockk(relaxed = true)
        alertRepository = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)
        locationTracker = mockk(relaxed = true)
        smsSender = mockk(relaxed = true)
        whatsAppSender = mockk(relaxed = true)
        telegramSender = mockk(relaxed = true)

        coEvery { contactRepository.getAllContacts() } returns testContacts
        coEvery { settingsRepository.settingsFlow } returns flowOf(
            Settings(presetL1 = "I feel unsafe. Track me.", testMode = false)
        )
        coEvery { locationTracker.getHighAccuracyLocation(any()) } returns GeoPoint(28.6139, 77.2090)
        coEvery { alertRepository.createSession(any()) } returns 42L

        orchestrator = AlertOrchestrator(
            contactRepository = contactRepository,
            alertRepository = alertRepository,
            settingsRepository = settingsRepository,
            locationTracker = locationTracker,
            smsSender = smsSender,
            whatsAppSender = whatsAppSender,
            telegramSender = telegramSender,
            dispatcher = testDispatcher
        )
    }

    @Test
    fun `test startLevel1Alert creates session and dispatches multipart SMS with map links to all contacts`() = runTest(testDispatcher) {
        val session = orchestrator.startLevel1Alert(isDuress = false, enablePeriodicUpdates = false)

        assertEquals(42L, session.id)
        assertEquals(AlertLevel.LEVEL_1, session.level)
        assertNotNull(session.trackingToken)
        assertEquals(CancelledBy.NONE, session.cancelledBy)

        val capturedMessages = mutableListOf<String>()
        coVerify(atLeast = 1) {
            smsSender.sendEmergencySms(
                sessionId = 42L,
                contact = any(),
                messageText = capture(capturedMessages),
                simSubId = any(),
                isTestMode = any()
            )
        }

        assertTrue("SMS must include coordinates", capturedMessages.any { it.contains("28.6139,77.209") })
        assertTrue("SMS must include live tracking link", capturedMessages.any { it.contains("https://safeguard-app.web.app/t/") })
        assertTrue("SMS must include preset message", capturedMessages.any { it.contains("I feel unsafe. Track me.") })
    }

    @Test
    fun `test duress alert includes forced warning and sets cancelledBy to DURESS`() = runTest(testDispatcher) {
        val session = orchestrator.startLevel1Alert(isDuress = true, enablePeriodicUpdates = false)

        assertEquals(CancelledBy.DURESS, session.cancelledBy)

        val capturedMessages = mutableListOf<String>()
        coVerify(atLeast = 1) {
            smsSender.sendEmergencySms(
                sessionId = 42L,
                contact = any(),
                messageText = capture(capturedMessages),
                simSubId = any(),
                isTestMode = any()
            )
        }

        assertTrue(
            "Duress SMS must notify contacts user may be forced to cancel",
            capturedMessages.any { it.contains("Duress code used - she may be forced to cancel. Treat this as real danger.") }
        )
    }

    @Test
    fun `test cancelAlert marks session ended and updates repository`() = runTest(testDispatcher) {
        orchestrator.startLevel1Alert(isDuress = false, enablePeriodicUpdates = false)

        orchestrator.cancelAlert(CancelledBy.PIN)

        val sessionSlot = slot<AlertSession>()
        coVerify { alertRepository.updateSession(capture(sessionSlot)) }

        assertEquals(CancelledBy.PIN, sessionSlot.captured.cancelledBy)
        assertNotNull(sessionSlot.captured.endedAt)
    }
}
