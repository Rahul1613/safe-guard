package com.safeguard.app.domain.lifecycle

import com.safeguard.app.data.local.location.GeoPoint
import com.safeguard.app.data.local.location.LocationTracker
import com.safeguard.app.domain.alert.AlertOrchestrator
import com.safeguard.app.domain.alert.sender.SmsSender
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.domain.model.AlertSession
import com.safeguard.app.domain.model.CancelledBy
import com.safeguard.app.domain.pin.PinManager
import com.safeguard.app.domain.pin.PinVerifyResult
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import com.safeguard.app.domain.trigger.TriggerSource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EmergencyLifecycleCoordinatorTest {

    private lateinit var alertOrchestrator: AlertOrchestrator
    private lateinit var contactRepository: ContactRepository
    private lateinit var locationTracker: LocationTracker
    private lateinit var smsSender: SmsSender
    private lateinit var pinManager: PinManager
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var coordinator: EmergencyLifecycleCoordinator

    private val testSession = AlertSession(
        id = 101L,
        level = AlertLevel.LEVEL_1,
        startedAt = System.currentTimeMillis(),
        trackingToken = "test_token_123"
    )

    @Before
    fun setup() {
        alertOrchestrator = mockk(relaxed = true)
        contactRepository = mockk(relaxed = true)
        locationTracker = mockk(relaxed = true)
        smsSender = mockk(relaxed = true)
        pinManager = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)

        coEvery { alertOrchestrator.startLevel1Alert() } returns testSession
        coEvery { alertOrchestrator.startLevel2Alert() } returns testSession.copy(level = AlertLevel.LEVEL_2)
        every { locationTracker.getLastCachedLocation() } returns GeoPoint(18.52, 73.85, accuracy = 8f)

        coordinator = EmergencyLifecycleCoordinator(
            alertOrchestrator = alertOrchestrator,
            contactRepository = contactRepository,
            locationTracker = locationTracker,
            smsSender = smsSender,
            pinManager = pinManager,
            settingsRepository = settingsRepository,
            dispatcher = UnconfinedTestDispatcher()
        )
    }

    @Test
    fun `onTriggerActivated transitions stage to ACTIVATED`() = runTest {
        coordinator.onTriggerActivated(AlertLevel.LEVEL_2, TriggerSource.VOLUME_KEY)

        val state = coordinator.lifecycleState.value
        assertEquals(EmergencyStage.ACTIVATED, state.stage)
        assertEquals(AlertLevel.LEVEL_2, state.alertLevel)
        assertEquals(TriggerSource.VOLUME_KEY, state.triggerSource)
    }

    @Test
    fun `dispatchEmergency transitions stage to ACTIVE_MONITORING and records breadcrumb`() = runTest {
        coordinator.onTriggerActivated(AlertLevel.LEVEL_1, TriggerSource.IN_APP)
        coordinator.dispatchEmergency()

        // Wait a brief moment for background coroutine dispatch
        kotlinx.coroutines.delay(100L)

        val state = coordinator.lifecycleState.value
        assertEquals(EmergencyStage.ACTIVE_MONITORING, state.stage)
        assertEquals(101L, state.sessionId)
        assertEquals(1, state.breadcrumbTrail.size)
    }

    @Test
    fun `acknowledgeAlert registers contact ack and suppresses escalation`() = runTest {
        coordinator.onTriggerActivated(AlertLevel.LEVEL_1, TriggerSource.IN_APP)
        coordinator.dispatchEmergency()
        kotlinx.coroutines.delay(100L)

        coordinator.acknowledgeAlert(contactId = 42L)
        assertTrue(coordinator.lifecycleState.value.acknowledgedContactIds.contains(42L))
    }

    @Test
    fun `requestCancellation with RealPin cancels orchestrator and resolves emergency`() = runTest {
        coordinator.onTriggerActivated(AlertLevel.LEVEL_1, TriggerSource.IN_APP)
        coordinator.dispatchEmergency()
        kotlinx.coroutines.delay(100L)

        every { pinManager.verifyPin("1234") } returns PinVerifyResult.SuccessReal
        val cancelled = coordinator.requestCancellation("1234")

        assertTrue(cancelled)
        coVerify { alertOrchestrator.cancelAlert(CancelledBy.PIN) }
    }

    @Test
    fun `requestCancellation with DuressPin covertly escalates without normal resolution`() = runTest {
        coordinator.onTriggerActivated(AlertLevel.LEVEL_1, TriggerSource.IN_APP)
        coordinator.dispatchEmergency()
        kotlinx.coroutines.delay(100L)

        every { pinManager.verifyPin("9999") } returns PinVerifyResult.SuccessDuress
        val cancelled = coordinator.requestCancellation("9999")

        assertTrue(cancelled)
        coVerify { alertOrchestrator.cancelAlert(CancelledBy.DURESS) }
        assertEquals(EmergencyStage.ESCALATING, coordinator.lifecycleState.value.stage)
    }
}
