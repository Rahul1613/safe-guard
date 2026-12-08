package com.safeguard.app.domain.alert

import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.telephony.TelephonyManager
import com.safeguard.app.data.local.security.PermissionManager
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

data class DeviceStatusReport(
    val isGpsAvailable: Boolean,
    val isSmsCapable: Boolean,
    val simStateDescription: String,
    val isSimReady: Boolean,
    val isBatteryOptimizationIgnored: Boolean,
    val isAccessibilityActive: Boolean,
    val missingPermissions: List<String>,
    val totalContactsCount: Int,
    val verifiedContactsCount: Int,
    val readinessPercentage: Int,
    val lastTestTimestamp: Long = 0L
)

data class SelfCheckStatus(
    val isProtectionHealthy: Boolean,
    val missingPermissions: List<String>,
    val isAccessibilityMissing: Boolean,
    val isBatteryOptimizationActive: Boolean,
    val hasNoContacts: Boolean,
    val deviceReport: DeviceStatusReport? = null
)

@Singleton
class SystemSelfCheck @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissionManager: PermissionManager,
    private val contactRepository: ContactRepository,
    private val settingsRepository: SettingsRepository
) {
    suspend fun performCheck(): SelfCheckStatus {
        val missingPerms = mutableListOf<String>()

        if (!permissionManager.isSmsPermissionGranted()) missingPerms.add("SMS")
        if (!permissionManager.isCallPermissionGranted()) missingPerms.add("Phone Calls")
        if (!permissionManager.isFineLocationGranted()) missingPerms.add("Location")
        if (!permissionManager.isBackgroundLocationGranted()) missingPerms.add("Background Location")
        if (!permissionManager.isNotificationPermissionGranted()) missingPerms.add("Notifications")

        val accessibilityActive = permissionManager.isAccessibilityServiceEnabled()
        val accessibilityMissing = !accessibilityActive
        val batteryOptIgnored = permissionManager.isIgnoringBatteryOptimizations()
        val batteryOptMissing = !batteryOptIgnored

        val allContacts = contactRepository.getAllContacts()
        val totalContacts = allContacts.size
        val verifiedContacts = allContacts.count { it.isVerified }
        val noContacts = totalContacts == 0

        // Hardware & system status
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val isGpsAvailable = locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true

        val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val simState = telephonyManager?.simState ?: TelephonyManager.SIM_STATE_UNKNOWN
        val isSimReady = simState == TelephonyManager.SIM_STATE_READY
        val simDesc = when (simState) {
            TelephonyManager.SIM_STATE_READY -> "SIM Ready"
            TelephonyManager.SIM_STATE_ABSENT -> "No SIM Inserted"
            TelephonyManager.SIM_STATE_PIN_REQUIRED,
            TelephonyManager.SIM_STATE_PUK_REQUIRED,
            TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "SIM Locked"
            else -> "SIM Inactive/Unknown"
        }

        val hasTelephonyFeature = context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        val isSmsCapable = hasTelephonyFeature && permissionManager.isSmsPermissionGranted()

        // Calculate 0-100% readiness score
        var score = 0
        if (isGpsAvailable) score += 15
        if (permissionManager.isFineLocationGranted()) score += 15
        if (isSmsCapable) score += 20
        if (permissionManager.isCallPermissionGranted()) score += 15
        if (batteryOptIgnored) score += 15
        if (accessibilityActive) score += 10
        if (totalContacts > 0) score += 5
        if (verifiedContacts > 0) score += 5

        val currentSettings = settingsRepository.settingsFlow.first()

        val report = DeviceStatusReport(
            isGpsAvailable = isGpsAvailable,
            isSmsCapable = isSmsCapable,
            simStateDescription = simDesc,
            isSimReady = isSimReady,
            isBatteryOptimizationIgnored = batteryOptIgnored,
            isAccessibilityActive = accessibilityActive,
            missingPermissions = missingPerms,
            totalContactsCount = totalContacts,
            verifiedContactsCount = verifiedContacts,
            readinessPercentage = score.coerceIn(0, 100),
            lastTestTimestamp = currentSettings.lastSelfTestTimestamp
        )

        val healthy = missingPerms.isEmpty() &&
                !accessibilityMissing &&
                !batteryOptMissing &&
                !noContacts

        return SelfCheckStatus(
            isProtectionHealthy = healthy,
            missingPermissions = missingPerms,
            isAccessibilityMissing = accessibilityMissing,
            isBatteryOptimizationActive = batteryOptMissing,
            hasNoContacts = noContacts,
            deviceReport = report
        )
    }
}
