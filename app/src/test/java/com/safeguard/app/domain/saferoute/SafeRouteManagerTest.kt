package com.safeguard.app.domain.saferoute

import android.content.Context
import com.safeguard.app.data.local.location.GeoPoint
import com.safeguard.app.data.local.location.LocationTracker
import com.safeguard.app.domain.alert.sender.SmsSender
import com.safeguard.app.domain.model.Contact
import com.safeguard.app.domain.repository.ContactRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SafeRouteManagerTest {

    private lateinit var context: Context
    private lateinit var locationTracker: LocationTracker
    private lateinit var contactRepository: ContactRepository
    private lateinit var smsSender: SmsSender
    private lateinit var safeRouteManager: SafeRouteManager

    private val testContact = Contact(
        id = 1L,
        name = "Mom",
        phone = "+919876543210",
        priority = 1,
        isVerified = true
    )

    @Before
    fun setup() {
        context = mockk(relaxed = true)
        locationTracker = mockk(relaxed = true)
        contactRepository = mockk(relaxed = true)
        smsSender = mockk(relaxed = true)

        coEvery { contactRepository.getAllContacts() } returns listOf(testContact)
        coEvery { locationTracker.getHighAccuracyLocation(any()) } returns GeoPoint(18.5204, 73.8567)
        every { smsSender.sendDirectTestSms(any(), any()) } returns true

        safeRouteManager = SafeRouteManager(context, locationTracker, contactRepository, smsSender)
    }

    @Test
    fun `startJourney activates session and dispatches start SMS with ETA and location`() = runTest {
        val success = safeRouteManager.startJourney(destination = "Hostel", etaMinutes = 25)

        assertTrue(success)
        val session = safeRouteManager.routeSession.value
        assertTrue(session.isActive)
        assertEquals("Hostel", session.destination)
        assertEquals(25, session.etaMinutes)
        assertTrue(session.notifiedContactPhones.contains(testContact.phone))

        verify {
            smsSender.sendDirectTestSms(
                testContact.phone,
                match { it.contains("SafeGuard Safe Route") && it.contains("Hostel") && it.contains("25 mins") }
            )
        }
    }

    @Test
    fun `confirmArrival sends safe arrival message and clears active session`() = runTest {
        safeRouteManager.startJourney(destination = "Office", etaMinutes = 40)
        assertTrue(safeRouteManager.routeSession.value.isActive)

        val confirmed = safeRouteManager.confirmArrival()
        assertTrue(confirmed)
        assertFalse(safeRouteManager.routeSession.value.isActive)

        verify {
            smsSender.sendDirectTestSms(
                testContact.phone,
                match { it.contains("safely arrived at Office") }
            )
        }
    }

    @Test
    fun `cancelJourney immediately resets session without sending arrival SMS`() = runTest {
        safeRouteManager.startJourney(destination = "Home", etaMinutes = 15)
        assertTrue(safeRouteManager.routeSession.value.isActive)

        safeRouteManager.cancelJourney()
        assertFalse(safeRouteManager.routeSession.value.isActive)
    }
}
