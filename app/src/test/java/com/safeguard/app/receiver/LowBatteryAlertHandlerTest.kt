package com.safeguard.app.receiver

import android.content.Context
import com.safeguard.app.R
import com.safeguard.app.data.local.location.GeoPoint
import com.safeguard.app.data.local.location.LocationTracker
import com.safeguard.app.domain.alert.sender.SmsSender
import com.safeguard.app.domain.model.Contact
import com.safeguard.app.domain.model.Settings
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LowBatteryAlertHandlerTest {

    private lateinit var contactRepository: ContactRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var locationTracker: LocationTracker
    private lateinit var smsSender: SmsSender
    private lateinit var context: Context
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var handler: LowBatteryAlertHandler

    private val testContacts = listOf(
        Contact(id = 1, name = "Mom", phone = "+919876543210", priority = 1),
        Contact(id = 2, name = "Dad", phone = "+919876543211", priority = 2)
    )

    @Before
    fun setup() {
        contactRepository = mockk()
        settingsRepository = mockk()
        locationTracker = mockk()
        smsSender = mockk(relaxed = true)
        context = mockk(relaxed = true)

        every { context.getString(R.string.low_battery_sms_template, any(), any()) } returns "SafeGuard Alert: Low Battery. Location: https://maps.google.com"

        coEvery { settingsRepository.settingsFlow } returns flowOf(Settings(lowBatteryPercent = 5))
        coEvery { contactRepository.getAllContacts() } returns testContacts
        coEvery { locationTracker.getHighAccuracyLocation(any()) } returns GeoPoint(
            latitude = 19.0760,
            longitude = 72.8777,
            accuracy = 10f,
            speed = 0f,
            timestamp = System.currentTimeMillis()
        )

        handler = LowBatteryAlertHandler(
            contactRepository = contactRepository,
            settingsRepository = settingsRepository,
            locationTracker = locationTracker,
            smsSender = smsSender,
            dispatcher = testDispatcher
        )
    }

    @Test
    fun `battery at 5 percent triggers emergency SMS to all contacts`() = runTest(testDispatcher) {
        handler.checkBatteryLevel(context, 5)
        advanceUntilIdle()

        coVerify(exactly = 1) {
            smsSender.sendEmergencySms(
                sessionId = 0L,
                contact = testContacts[0],
                messageText = any(),
                simSubId = -1,
                isTestMode = false
            )
        }
        coVerify(exactly = 1) {
            smsSender.sendEmergencySms(
                sessionId = 0L,
                contact = testContacts[1],
                messageText = any(),
                simSubId = -1,
                isTestMode = false
            )
        }
    }

    @Test
    fun `battery dropping further suppresses duplicate alerts in same discharge cycle`() = runTest(testDispatcher) {
        handler.checkBatteryLevel(context, 5)
        advanceUntilIdle()

        // Battery drops to 4%, then 3%
        handler.checkBatteryLevel(context, 4)
        advanceUntilIdle()
        handler.checkBatteryLevel(context, 3)
        advanceUntilIdle()

        // Should still only have been sent once per contact
        coVerify(exactly = 1) {
            smsSender.sendEmergencySms(
                sessionId = 0L,
                contact = testContacts[0],
                messageText = any(),
                simSubId = -1,
                isTestMode = false
            )
        }
    }

    @Test
    fun `charging above 15 percent resets trigger cycle`() = runTest(testDispatcher) {
        // Trigger at 5%
        handler.checkBatteryLevel(context, 5)
        advanceUntilIdle()

        // Phone plugged in, reaches 20% (> 15% reset threshold)
        handler.checkBatteryLevel(context, 20)
        advanceUntilIdle()

        // Phone unplugged and discharges back down to 5%
        handler.checkBatteryLevel(context, 5)
        advanceUntilIdle()

        // Should have fired twice in total
        coVerify(exactly = 2) {
            smsSender.sendEmergencySms(
                sessionId = 0L,
                contact = testContacts[0],
                messageText = any(),
                simSubId = -1,
                isTestMode = false
            )
        }
    }

    @Test
    fun `battery above threshold does not trigger alert`() = runTest(testDispatcher) {
        handler.checkBatteryLevel(context, 10)
        advanceUntilIdle()

        coVerify(exactly = 0) {
            smsSender.sendEmergencySms(any(), any(), any(), any(), any())
        }
    }
}
