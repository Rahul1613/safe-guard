package com.safeguard.app.domain.alert.media

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Emergency Flashlight Strobe controller.
 *
 * Requirements (Spec Section 2.4):
 * - Toggles camera flash via CameraManager.setTorchMode at rapid strobe frequency.
 * - Alerts bystanders visually in dark environments.
 * - Handles camera availability gracefully without crashing on flashless devices or emulators.
 */
@Singleton
class FlashlightStrober @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private var strobeJob: Job? = null
    @Volatile
    private var isStrobeRunning = false

    val isStrobing: Boolean get() = isStrobeRunning

    @Synchronized
    fun startStrobe() {
        if (isStrobeRunning) return
        val camManager = cameraManager ?: return
        val flashCameraId = findFlashCameraId(camManager) ?: run {
            Log.w(TAG, "No camera with flash unit detected on this device")
            return
        }

        isStrobeRunning = true
        Log.i(TAG, "Starting flashlight strobe on camera $flashCameraId")

        strobeJob?.cancel()
        strobeJob = scope.launch {
            var torchOn = false
            try {
                while (isActive && isStrobeRunning) {
                    torchOn = !torchOn
                    runCatching {
                        camManager.setTorchMode(flashCameraId, torchOn)
                    }.onFailure { e ->
                        Log.w(TAG, "Failed to toggle torch mode: ${e.message}")
                    }
                    delay(150L) // Rapid high-visibility strobe
                }
            } finally {
                // Ensure torch is turned off upon exit
                runCatching {
                    camManager.setTorchMode(flashCameraId, false)
                }
            }
        }
    }

    @Synchronized
    fun stopStrobe() {
        if (!isStrobeRunning) return
        Log.i(TAG, "Stopping flashlight strobe")
        isStrobeRunning = false

        strobeJob?.cancel()
        strobeJob = null

        cameraManager?.let { camManager ->
            val flashId = findFlashCameraId(camManager) ?: return
            runCatching {
                camManager.setTorchMode(flashId, false)
            }
        }
    }

    private fun findFlashCameraId(manager: CameraManager): String? {
        return runCatching {
            for (id in manager.cameraIdList) {
                val characteristics = manager.getCameraCharacteristics(id)
                val hasFlash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = characteristics.get(CameraCharacteristics.LENS_FACING)
                if (hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    return id
                }
            }
            // Fallback: any camera with flash
            for (id in manager.cameraIdList) {
                val characteristics = manager.getCameraCharacteristics(id)
                if (characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true) {
                    return id
                }
            }
            null
        }.getOrNull()
    }

    companion object {
        private const val TAG = "FlashlightStrober"
    }
}
