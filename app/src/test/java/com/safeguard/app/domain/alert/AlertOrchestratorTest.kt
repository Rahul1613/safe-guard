package com.safeguard.app.domain.alert

import com.safeguard.app.data.local.battery.BatteryTracker
import com.safeguard.app.data.local.location.GeoPoint
import com.safeguard.app.data.local.location.LocationTracker
import com.safeguard.app.domain.alert.call.CallOrchestrator
import com.safeguard.app.domain.alert.media.FlashlightStrober
import com.safeguard.app.domain.alert.media.SirenPlayer
import com.safeguard.app.domain.alert.sender.SmsSender
import com.safeguard.app.domain.alert.sender.TelegramSender
import com.safeguard.app.domain.alert.sender.WhatsAppSender
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.domain.model.AlertSession
import com.safeguard.app.domain.model.CancelledBy
import com.safeguard.app.domain.model.Contact
import com.safeguard.app.domain.model.Settings
import com.safeguard.app.domain.repository.AlertRepository
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import com.safeguard.app.domain.tracking.FirestoreTracker
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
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
    private lateinit var sirenPlayer: SirenPlayer
    private lateinit var flashlightStrober: FlashlightStrober
    private lateinit var callOrchestrator: CallOrchestrator
    private lateinit var batteryTracker: BatteryTracker
    private lateinit var firestoreTracker: FirestoreTracker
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
        sirenPlayer = mockk(relaxed = true)
        flashlightStrober = mockk(relaxed = true)
        callOrchestrator = mockk(relaxed = true)
        batteryTracker = mockk(relaxed = true)
        firestoreTracker = mockk(relaxed = true)

        coEvery { contactRepository.getAllContacts() } returns testContacts
        coEvery { batteryTracker.getBatteryPercentage() } returns 88
        coEvery { settingsRepository.settingsFlow } returns flowOf(
            Settings(
                presetL1 = "I feel unsafe. Track me.",
                presetL2 = "EMERGENCY! I need help right now.",
                userName = "Priya",
                testMode = false
            )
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
            sirenPlayer = sirenPlayer,
            flashlightStrober = flashlightStrober,
            callOrchestrator = callOrchestrator,
            batteryTracker = batteryTracker,
            firestoreTracker = firestoreTracker,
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
        assertTrue("SMS must include live tracking link", capturedMessages.any { it.contains("https://safeguard-690f2.web.app/t/") })
        assertTrue("SMS must include preset message", capturedMessages.any { it.contains("I feel unsafe. Track me.") })

        // Live telemetry published to Firestore
        coVerify { firestoreTracker.publishUpdate(session = match { it.token == session.trackingToken && it.userName == "Priya" && it.battery == 88 }) }
    }

    @Test
    fun `test startLevel2Alert starts siren, flashlight strobe, auto-call sequence and dispatches emergency SMS`() = runTest(testDispatcher) {
        val session = orchestrator.startLevel2Alert(isDuress = false, enablePeriodicUpdates = false)

        assertEquals(42L, session.id)
        assertEquals(AlertLevel.LEVEL_2, session.level)

        // Verify hardware actuators are started
        verify { sirenPlayer.startSiren() }
        verify { flashlightStrober.startStrobe() }
        verify { callOrchestrator.startSequence(testContacts, isTestMode = false) }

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

        assertTrue("Level 2 SMS must contain emergency preset", capturedMessages.any { it.contains("EMERGENCY! I need help right now.") })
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
    fun `test cancelAlert with Real PIN stops siren, strobe, calls and sends safe SMS`() = runTest(testDispatcher) {
        orchestrator.startLevel2Alert(isDuress = false, enablePeriodicUpdates = false)

        orchestrator.cancelAlert(CancelledBy.PIN)

        // Actuators must be stopped
        verify { sirenPlayer.stopSiren() }
        verify { flashlightStrober.stopStrobe() }
        verify { callOrchestrator.stopSequence() }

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

        assertTrue("Safe SMS must notify contacts user is safe", capturedMessages.any { it.contains("I am safe now") })

        val sessionSlot = slot<AlertSession>()
        coVerify { alertRepository.updateSession(capture(sessionSlot)) }
        assertEquals(CancelledBy.PIN, sessionSlot.captured.cancelledBy)
        assertNotNull(sessionSlot.captured.endedAt)

        // Session ended in Firestore
        coVerify { firestoreTracker.endSession(token = any()) }
    }

    @Test
    fun `test cancelAlert with Duress PIN stops siren and strobe but sends covert duress SMS`() = runTest(testDispatcher) {
        orchestrator.startLevel2Alert(isDuress = false, enablePeriodicUpdates = false)

        orchestrator.cancelAlert(CancelledBy.DURESS)

        verify { sirenPlayer.stopSiren() }
        verify { flashlightStrober.stopStrobe() }
        verify { callOrchestrator.stopSequence() }

        // Duress cancellation must NOT mark session as ended in Firestore so tracking continues covertly
        coVerify(exactly = 0) { firestoreTracker.endSession(token = any()) }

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
            "Covert SMS must inform contacts duress code was used",
            capturedMessages.any { it.contains("Duress code used - she may be forced to cancel") }
        )

        val sessionSlot = slot<AlertSession>()
        coVerify { alertRepository.updateSession(capture(sessionSlot)) }
        assertEquals(CancelledBy.DURESS, sessionSlot.captured.cancelledBy)
    }
}
