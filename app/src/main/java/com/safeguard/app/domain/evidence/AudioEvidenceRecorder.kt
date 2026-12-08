package com.safeguard.app.domain.evidence

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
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
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Records consecutive 30-second AAC audio clips during an active emergency,
 * encrypting each completed clip immediately into hardware-backed AES-256 storage.
 */
@Singleton
class AudioEvidenceRecorder(
    @ApplicationContext private val context: Context,
    private val encryptedStorage: EncryptedEvidenceStorage,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        encryptedStorage: EncryptedEvidenceStorage
    ) : this(context, encryptedStorage, Dispatchers.IO)

    var onEvidenceFileReady: ((File) -> Unit)? = null
    private val scope = CoroutineScope(dispatcher + SupervisorJob())
    private var recordingJob: Job? = null
    private var mediaRecorder: MediaRecorder? = null
    private var currentTempFile: File? = null

    val isRecording: Boolean get() = recordingJob?.isActive == true

    @Synchronized
    fun startRecording(maxClips: Int = 20) {
        if (isRecording) {
            Log.d(TAG, "Audio recording already in progress.")
            return
        }

        Log.i(TAG, "Starting consecutive 30s audio recording loop (limit=$maxClips).")
        recordingJob = scope.launch {
            var clipCount = 0
            while (isActive && clipCount < maxClips) {
                clipCount++
                val tempFile = File(context.cacheDir, "temp_audio_clip_${System.currentTimeMillis()}_$clipCount.m4a")
                currentTempFile = tempFile

                val started = startSingleClip(tempFile)
                if (!started) {
                    Log.w(TAG, "Failed to initialize MediaRecorder for clip #$clipCount. Waiting before retry.")
                    delay(3000L)
                    continue
                }

                try {
                    // Record for 30 seconds
                    delay(CLIP_DURATION_MS)
                } finally {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                        stopSingleClip()
                        // Encrypt completed clip into safe storage even if cancelled early
                        if (tempFile.exists() && tempFile.length() > 0) {
                            val targetName = "evidence_audio_${System.currentTimeMillis()}_clip$clipCount.m4a.enc"
                            val savedFile = encryptedStorage.encryptAndSave(tempFile, targetName)
                            tempFile.delete()
                            savedFile?.let { onEvidenceFileReady?.invoke(it) }
                        }
                    }
                }
            }
            Log.i(TAG, "Audio evidence recording session concluded ($clipCount clips processed).")
        }
    }

    @Synchronized
    fun stopRecording() {
        Log.i(TAG, "Stopping audio evidence recording.")
        recordingJob?.cancel()
        recordingJob = null
        stopSingleClip()
        currentTempFile = null
    }

    @Synchronized
    private fun startSingleClip(outputFile: File): Boolean {
        return try {
            if (outputFile.exists()) outputFile.delete()

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64000)
                setAudioSamplingRate(44100)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error starting MediaRecorder clip: ${e.message}", e)
            mediaRecorder?.release()
            mediaRecorder = null
            false
        }
    }

    private fun stopSingleClip() {
        mediaRecorder?.let { recorder ->
            try {
                recorder.stop()
            } catch (e: Exception) {
                // Occurs if stopped before audio frames were written
                Log.w(TAG, "MediaRecorder stop exception: ${e.message}")
            } finally {
                recorder.release()
                mediaRecorder = null
            }
        }
    }

    companion object {
        private const val TAG = "AudioEvidenceRecorder"
        private const val CLIP_DURATION_MS = 30_000L
    }
}
