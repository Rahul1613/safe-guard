package com.safeguard.app.domain.security

import android.content.Context
import android.os.Build
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class DeviceSecurityReport(
    val isRooted: Boolean,
    val rootEvidence: String?,
    val isDeviceEncrypted: Boolean = true
)

@Singleton
class DeviceSecurityGuard @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val knownRootPaths = listOf(
        "/system/app/Superuser.apk",
        "/sbin/su",
        "/system/bin/su",
        "/system/xbin/su",
        "/data/local/xbin/su",
        "/data/local/bin/su",
        "/system/sd/xbin/su",
        "/system/bin/failsafe/su",
        "/data/local/su"
    )

    fun checkBuildTags(): Boolean {
        val buildTags = Build.TAGS
        return buildTags != null && buildTags.contains("test-keys")
    }

    fun checkRootBinaries(): String? {
        for (path in knownRootPaths) {
            try {
                val file = File(path)
                if (file.exists()) {
                    return "Found binary at $path"
                }
            } catch (e: Exception) {
                // SecurityException on restricted SELinux environments
            }
        }
        return null
    }

    fun isDeviceRooted(): Boolean {
        val binaryEvidence = checkRootBinaries()
        val buildTagsRooted = checkBuildTags()
        val isRooted = binaryEvidence != null || buildTagsRooted
        if (isRooted) {
            Log.w(TAG, "Device security warning: Root indicators detected (Binary: $binaryEvidence, Test-Keys: $buildTagsRooted)")
        }
        return isRooted
    }

    fun getSecurityReport(): DeviceSecurityReport {
        val binary = checkRootBinaries()
        val tags = checkBuildTags()
        val isRooted = binary != null || tags
        val evidence = when {
            binary != null -> binary
            tags -> "Build test-keys detected"
            else -> null
        }
        return DeviceSecurityReport(
            isRooted = isRooted,
            rootEvidence = evidence,
            isDeviceEncrypted = true
        )
    }

    companion object {
        private const val TAG = "DeviceSecurityGuard"
    }
}
