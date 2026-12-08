package com.safeguard.app.domain.alert

import android.content.Context
import com.safeguard.app.data.local.security.PermissionManager
import com.safeguard.app.domain.model.Contact
import com.safeguard.app.domain.model.Settings
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SystemSelfCheckTest {

    private lateinit var context: Context
    private lateinit var permissionManager: PermissionManager
    private lateinit var contactRepository: ContactRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var systemSelfCheck: SystemSelfCheck

    @Before
    fun setup() {
        context = mockk(relaxed = true)
        permissionManager = mockk(relaxed = true)
        contactRepository = mockk(relaxed = true)
        coEvery { contactRepository.getAllContacts() } returns listOf(
            Contact(name = "Dad", phone = "123", priority = 1, isVerified = true)
        )
        settingsRepository = mockk(relaxed = true)
        every { settingsRepository.settingsFlow } returns flowOf(Settings())
        systemSelfCheck = SystemSelfCheck(context, permissionManager, contactRepository, settingsRepository)
    }

    @Test
    fun `test healthy when all permissions granted and contacts exist`() = runTest {
        every { permissionManager.isSmsPermissionGranted() } returns true
        every { permissionManager.isCallPermissionGranted() } returns true
        every { permissionManager.isFineLocationGranted() } returns true
        every { permissionManager.isBackgroundLocationGranted() } returns true
        every { permissionManager.isNotificationPermissionGranted() } returns true
        every { permissionManager.isAccessibilityServiceEnabled() } returns true
        every { permissionManager.isIgnoringBatteryOptimizations() } returns true
        coEvery { contactRepository.getContactCount() } returns 2

        val result = systemSelfCheck.performCheck()

        assertTrue(result.isProtectionHealthy)
        assertTrue(result.missingPermissions.isEmpty())
        assertFalse(result.isAccessibilityMissing)
        assertFalse(result.isBatteryOptimizationActive)
        assertFalse(result.hasNoContacts)
    }

    @Test
    fun `test unhealthy when sms permission missing`() = runTest {
        every { permissionManager.isSmsPermissionGranted() } returns false
        every { permissionManager.isCallPermissionGranted() } returns true
        every { permissionManager.isFineLocationGranted() } returns true
        every { permissionManager.isBackgroundLocationGranted() } returns true
        every { permissionManager.isNotificationPermissionGranted() } returns true
        every { permissionManager.isAccessibilityServiceEnabled() } returns true
        every { permissionManager.isIgnoringBatteryOptimizations() } returns true
        coEvery { contactRepository.getContactCount() } returns 1

        val result = systemSelfCheck.performCheck()

        assertFalse(result.isProtectionHealthy)
        assertTrue(result.missingPermissions.contains("SMS"))
    }

    @Test
    fun `test unhealthy when no contacts configured`() = runTest {
        every { permissionManager.isSmsPermissionGranted() } returns true
        every { permissionManager.isCallPermissionGranted() } returns true
        every { permissionManager.isFineLocationGranted() } returns true
        every { permissionManager.isBackgroundLocationGranted() } returns true
        every { permissionManager.isNotificationPermissionGranted() } returns true
        every { permissionManager.isAccessibilityServiceEnabled() } returns true
        every { permissionManager.isIgnoringBatteryOptimizations() } returns true
        coEvery { contactRepository.getContactCount() } returns 0
        coEvery { contactRepository.getAllContacts() } returns emptyList()

        val result = systemSelfCheck.performCheck()

        assertFalse(result.isProtectionHealthy)
        assertTrue(result.hasNoContacts)
    }

    @Test
    fun `test unhealthy when accessibility service disabled`() = runTest {
        every { permissionManager.isSmsPermissionGranted() } returns true
        every { permissionManager.isCallPermissionGranted() } returns true
        every { permissionManager.isFineLocationGranted() } returns true
        every { permissionManager.isBackgroundLocationGranted() } returns true
        every { permissionManager.isNotificationPermissionGranted() } returns true
        every { permissionManager.isAccessibilityServiceEnabled() } returns false
        every { permissionManager.isIgnoringBatteryOptimizations() } returns true
        coEvery { contactRepository.getContactCount() } returns 1

        val result = systemSelfCheck.performCheck()

        assertFalse(result.isProtectionHealthy)
        assertTrue(result.isAccessibilityMissing)
    }
}
