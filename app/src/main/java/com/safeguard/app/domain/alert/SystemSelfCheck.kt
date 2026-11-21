package com.safeguard.app.domain.alert

import com.safeguard.app.data.local.security.PermissionManager
import com.safeguard.app.domain.repository.ContactRepository
import javax.inject.Inject
import javax.inject.Singleton

data class SelfCheckStatus(
    val isProtectionHealthy: Boolean,
    val missingPermissions: List<String>,
    val isAccessibilityMissing: Boolean,
    val isBatteryOptimizationActive: Boolean,
    val hasNoContacts: Boolean
)

@Singleton
class SystemSelfCheck @Inject constructor(
    private val permissionManager: PermissionManager,
    private val contactRepository: ContactRepository
) {
    suspend fun performCheck(): SelfCheckStatus {
        val missingPerms = mutableListOf<String>()

        if (!permissionManager.isSmsPermissionGranted()) missingPerms.add("SMS")
        if (!permissionManager.isCallPermissionGranted()) missingPerms.add("Phone Calls")
        if (!permissionManager.isFineLocationGranted()) missingPerms.add("Location")
        if (!permissionManager.isBackgroundLocationGranted()) missingPerms.add("Background Location")
        if (!permissionManager.isNotificationPermissionGranted()) missingPerms.add("Notifications")

        val accessibilityMissing = !permissionManager.isAccessibilityServiceEnabled()
        val batteryOptMissing = !permissionManager.isIgnoringBatteryOptimizations()
        val noContacts = contactRepository.getContactCount() == 0

        val healthy = missingPerms.isEmpty() &&
                !accessibilityMissing &&
                !batteryOptMissing &&
                !noContacts

        return SelfCheckStatus(
            isProtectionHealthy = healthy,
            missingPermissions = missingPerms,
            isAccessibilityMissing = accessibilityMissing,
            isBatteryOptimizationActive = batteryOptMissing,
            hasNoContacts = noContacts
        )
    }
}
