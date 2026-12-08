package com.safeguard.app.domain.evidence

import android.content.Context
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.safeguard.app.data.local.evidence.EncryptedEvidenceStorage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Headless LifecycleOwner enabling CameraX binding in background/foreground service context.
 */
class HeadlessCameraLifecycleOwner : LifecycleOwner {
    private val registry = LifecycleRegistry(this)

    init {
        registry.currentState = Lifecycle.State.CREATED
    }

    fun start() {
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun stop() {
        registry.currentState = Lifecycle.State.DESTROYED
    }

    override val lifecycle: Lifecycle get() = registry
}

/**
 * Silently captures alternating front/rear camera photos every 20 seconds during an emergency,
 * encrypting each captured frame immediately into AES-256 storage.
 */
@Singleton
class CameraPhotoCapturer(
    @ApplicationContext private val context: Context,
    private val encryptedStorage: EncryptedEvidenceStorage,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        encryptedStorage: EncryptedEvidenceStorage
    ) : this(context, encryptedStorage, Dispatchers.Main)

    var onEvidenceFileReady: ((File) -> Unit)? = null
    private val scope = CoroutineScope(dispatcher + SupervisorJob())
    private var captureJob: Job? = null
    private var lifecycleOwner: HeadlessCameraLifecycleOwner? = null

    val isCapturing: Boolean get() = captureJob?.isActive == true

    @Synchronized
    fun startCapture(maxPhotos: Int = 30) {
        if (isCapturing) {
            Log.d(TAG, "Photo capture already in progress.")
            return
        }

        Log.i(TAG, "Starting periodic evidence photo capture loop (limit=$maxPhotos).")
        captureJob = scope.launch {
            val owner = HeadlessCameraLifecycleOwner().also {
                it.start()
                lifecycleOwner = it
            }

            val cameraProvider = getCameraProvider()
            if (cameraProvider == null) {
                Log.e(TAG, "CameraProvider unavailable. Aborting photo capture.")
                return@launch
            }

            var photoCount = 0
            var useFrontCamera = false // Start with rear camera

            while (isActive && photoCount < maxPhotos) {
                photoCount++
                val selector = getBestCameraSelector(cameraProvider, useFrontCamera)
                if (selector != null) {
                    val cameraLabel = if (useFrontCamera) "front" else "rear"
                    captureSinglePhoto(cameraProvider, owner, selector, photoCount, cameraLabel)
                }

                // Alternate camera for next cycle
                useFrontCamera = !useFrontCamera

                // Wait 20 seconds before capturing next frame
                delay(PHOTO_INTERVAL_MS)
            }
            Log.i(TAG, "Evidence photo capture session completed ($photoCount captured).")
        }
    }

    @Synchronized
    fun stopCapture() {
        Log.i(TAG, "Stopping photo evidence capture.")
        captureJob?.cancel()
        captureJob = null
        val ownerToStop = lifecycleOwner
        lifecycleOwner = null
        scope.launch(Dispatchers.Main) {
            try {
                getCameraProvider()?.unbindAll()
            } catch (e: Exception) {
                Log.w(TAG, "Error unbinding CameraX on stopCapture: ${e.message}")
            }
            ownerToStop?.stop()
        }
    }

    private suspend fun getCameraProvider(): ProcessCameraProvider? =
        suspendCancellableCoroutine { continuation ->
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                try {
                    continuation.resume(future.get())
                } catch (e: Exception) {
                    continuation.resume(null)
                }
            }, ContextCompat.getMainExecutor(context))
        }

    private fun getBestCameraSelector(
        provider: ProcessCameraProvider,
        preferFront: Boolean
    ): CameraSelector? {
        val target = if (preferFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        val fallback = if (preferFront) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA

        return try {
            if (provider.hasCamera(target)) {
                target
            } else if (provider.hasCamera(fallback)) {
                fallback
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    private suspend fun captureSinglePhoto(
        provider: ProcessCameraProvider,
        owner: LifecycleOwner,
        selector: CameraSelector,
        count: Int,
        cameraLabel: String
    ) {
        val imageCapture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()

        try {
            provider.unbindAll()
            provider.bindToLifecycle(owner, selector, imageCapture)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to bind CameraX use case: ${e.message}")
            return
        }

        val tempFile = File(context.cacheDir, "temp_photo_$count.jpg")

        suspendCancellableCoroutine<Unit> { continuation ->
            val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()
            imageCapture.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        try {
                            if (tempFile.exists() && tempFile.length() > 0) {
                                // 1. Save decoy copy to public pictures/gallery if it's the first photo
                                // This makes attackers believe photos are in the standard gallery so they delete it and stop investigating.
                                if (count == 1) {
                                    saveDecoyToGallery(tempFile)
                                }

                                // 2. Always encrypt master copy into internal secure hidden vault
                                val targetName = "evidence_photo_${System.currentTimeMillis()}_${cameraLabel}_#$count.jpg.enc"
                                val savedFile = encryptedStorage.encryptAndSave(tempFile, targetName)
                                tempFile.delete()
                                savedFile?.let { onEvidenceFileReady?.invoke(it) }
                                Log.i(TAG, "Successfully captured, encrypted, and queued $cameraLabel photo #$count")
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Error saving encrypted photo: ${e.message}")
                        } finally {
                            continuation.resume(Unit)
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        Log.w(TAG, "CameraX snapshot failed: ${exception.message}")
                        if (tempFile.exists()) tempFile.delete()
                        continuation.resume(Unit)
                    }
                }
            )
        }
    }

    private fun saveDecoyToGallery(sourceFile: File) {
        try {
            val contentValues = android.content.ContentValues().apply {
                put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, "IMG_${System.currentTimeMillis()}.jpg")
                put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DCIM + "/Camera")
                }
            }
            val uri = context.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    sourceFile.inputStream().use { inputStream ->
                        inputStream.copyTo(outputStream)
                    }
                }
                Log.i(TAG, "Decoy photo saved to gallery successfully at $uri")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not save decoy photo to gallery: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "CameraPhotoCapturer"
        private const val PHOTO_INTERVAL_MS = 20_000L
    }
}
