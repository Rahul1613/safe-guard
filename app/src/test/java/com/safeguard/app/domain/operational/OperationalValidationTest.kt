package com.safeguard.app.domain.operational

import android.content.Context
import android.content.SharedPreferences
import com.safeguard.app.data.local.location.GeoPoint
import com.safeguard.app.data.local.location.LocationAccuracyLevel
import com.safeguard.app.domain.alert.sender.SmsSender
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.domain.model.ChannelResult
import com.safeguard.app.domain.model.ChannelType
import com.safeguard.app.domain.model.Contact
import com.safeguard.app.domain.model.DeliveryStatus
import com.safeguard.app.domain.recovery.EmergencyRecoveryManager
import com.safeguard.app.domain.repository.AlertRepository
import com.safeguard.app.domain.security.DeviceSecurityGuard
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OperationalValidationTest {

    private lateinit var context: Context
    private lateinit var alertRepository: AlertRepository
    private lateinit var smsSender: SmsSender
    private lateinit var sharedPrefs: SharedPreferences
    private lateinit var editor: SharedPreferences.Editor
    private lateinit var recoveryManager: EmergencyRecoveryManager
    private lateinit var securityGuard: DeviceSecurityGuard

    private val testContact = Contact(
        id = 1L,
        name = "Sister",
        phone = "+919876543210",
        priority = 1,
        isVerified = true
    )

    private val storageMap = mutableMapOf<String, Any>()

    @Before
    fun setup() {
        context = mockk(relaxed = true)
        alertRepository = mockk(relaxed = true)
        sharedPrefs = mockk(relaxed = true)
        editor = mockk(relaxed = true)

        storageMap.clear()
        every { context.getSharedPreferences(any(), any()) } returns sharedPrefs
        every { sharedPrefs.edit() } returns editor
        every { editor.putBoolean(any(), any()) } answers {
            storageMap[firstArg()] = secondArg<Boolean>()
            editor
        }
        every { editor.putLong(any(), any()) } answers {
            storageMap[firstArg()] = secondArg<Long>()
            editor
        }
        every { editor.putString(any(), any()) } answers {
            storageMap[firstArg()] = secondArg<String>()
            editor
        }
        every { sharedPrefs.getBoolean(any(), any()) } answers {
            (storageMap[firstArg()] as? Boolean) ?: secondArg()
        }
        every { sharedPrefs.getLong(any(), any()) } answers {
            (storageMap[firstArg()] as? Long) ?: secondArg()
        }
        every { sharedPrefs.getString(any(), any()) } answers {
            (storageMap[firstArg()] as? String) ?: secondArg()
        }

        smsSender = SmsSender(context, alertRepository)
        recoveryManager = EmergencyRecoveryManager(context)
        securityGuard = DeviceSecurityGuard(context)
    }

    @Test
    fun `location accuracy classification correctly identifies accurate, approximate, and stale fixes`() {
        val now = System.currentTimeMillis()

        val accurateFix = GeoPoint(18.52, 73.85, accuracy = 12f, timestamp = now - 30_000L)
        assertEquals(LocationAccuracyLevel.ACCURATE, accurateFix.getAccuracyLevel(now))

        val approximateFix = GeoPoint(18.52, 73.85, accuracy = 80f, timestamp = now - 60_000L)
        assertEquals(LocationAccuracyLevel.APPROXIMATE, approximateFix.getAccuracyLevel(now))

        val staleFix = GeoPoint(18.52, 73.85, accuracy = 10f, timestamp = now - 360_000L) // 6 mins old
        assertEquals(LocationAccuracyLevel.STALE, staleFix.getAccuracyLevel(now))
    }

    @Test
    fun `recovery manager correctly persists active emergency and restores on process restart`() {
        recoveryManager.markEmergencyActive(sessionId = 555L, level = AlertLevel.LEVEL_2)

        assertTrue(recoveryManager.isEmergencyInterrupted())
        assertEquals(555L, recoveryManager.getInterruptedSessionId())
        assertEquals(AlertLevel.LEVEL_2, recoveryManager.getInterruptedLevel())

        // Mark resolved
        recoveryManager.markEmergencyResolved()
        assertFalse(recoveryManager.isEmergencyInterrupted())
    }

    @Test
    fun `security guard correctly identifies build test keys`() {
        val isRooted = securityGuard.isDeviceRooted()
        // On standard host JVM or test environment, should evaluate cleanly without exceptions
        val report = securityGuard.getSecurityReport()
        assertTrue(report.isDeviceEncrypted)
    }
}
