package com.safeguard.app.ui.testmode

import android.content.Context
import com.safeguard.app.data.local.location.GeoPoint
import com.safeguard.app.data.local.location.LocationTracker
import com.safeguard.app.domain.model.Contact
import com.safeguard.app.domain.model.Settings
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EmergencyTestModeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var locationTracker: LocationTracker
    private lateinit var contactRepository: ContactRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var viewModel: EmergencyTestModeViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        context = mockk(relaxed = true)
        locationTracker = mockk(relaxed = true)
        contactRepository = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)

        every { settingsRepository.settingsFlow } returns flowOf(Settings())
        coEvery { settingsRepository.updateSettings(any()) } returns Unit
        coEvery { contactRepository.getAllContacts() } returns listOf(
            Contact(name = "Dad", phone = "+919876543210", priority = 1, isVerified = true)
        )
        coEvery { locationTracker.getHighAccuracyLocation(any()) } returns GeoPoint(18.52, 73.85, accuracy = 5f)

        viewModel = EmergencyTestModeViewModel(context, locationTracker, contactRepository, settingsRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `testTriggerRecognition marks trigger passed with feedback`() = runTest {
        viewModel.testTriggerRecognition()
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.state.value.triggerPassed)
    }

    @Test
    fun `testGpsAcquisition marks gps passed and captures coordinates`() = runTest {
        viewModel.testGpsAcquisition()
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.state.value.gpsPassed)
        assertTrue(viewModel.state.value.gpsDetails?.contains("18.52") == true)
    }

    @Test
    fun `testContactConfiguration validates contacts and verification status`() = runTest {
        viewModel.testContactConfiguration()
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.state.value.contactsPassed)
        assertTrue(viewModel.state.value.contactsDetails?.contains("1 contact") == true)
    }
}
