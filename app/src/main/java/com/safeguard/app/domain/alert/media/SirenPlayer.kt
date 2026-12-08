package com.safeguard.app.domain.alert.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.PowerManager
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
import kotlin.math.PI
import kotlin.math.sin

/**
 * High-decibel emergency siren player.
 *
 * Requirements (Spec Section 2.4):
 * - STREAM_ALARM audio stream, volume forced to 100%.
 * - Loops emergency siren continuously holding partial WAKE_LOCK.
 * - Listens for / actively prevents volume changes by re-forcing to max if an attacker attempts to quiet it.
 * - Silences ONLY with Real PIN or Duress PIN.
 * - 100% offline synthesized dual-tone sweeping siren; zero missing file dependencies.
 */
@Singleton
class SirenPlayer @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    private var audioTrack: AudioTrack? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var volumeEnforcerJob: Job? = null
    @Volatile
    private var isSirenActive = false

    val isPlaying: Boolean get() = isSirenActive

    @Synchronized
    fun startSiren() {
        if (isSirenActive) return
        isSirenActive = true
        Log.i(TAG, "Starting Level 2 emergency siren")

        acquireWakeLock()
        forceMaxAlarmVolume()

        try {
            audioTrack = buildSynthesizedSirenTrack()
            audioTrack?.play()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start AudioTrack siren: ${e.message}", e)
        }

        startVolumeEnforcerLoop()
    }

    @Synchronized
    fun stopSiren() {
        if (!isSirenActive) return
        Log.i(TAG, "Stopping emergency siren")
        isSirenActive = false

        volumeEnforcerJob?.cancel()
        volumeEnforcerJob = null

        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing siren AudioTrack: ${e.message}")
        } finally {
            audioTrack = null
        }

        releaseWakeLock()
    }

    private fun forceMaxAlarmVolume() {
        try {
            val am = audioManager ?: return
            val maxVolume = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            am.setStreamVolume(AudioManager.STREAM_ALARM, maxVolume, 0)
        } catch (e: Exception) {
            Log.w(TAG, "Could not force max alarm volume (DND/Security policy): ${e.message}")
        }
    }

    private fun startVolumeEnforcerLoop() {
        volumeEnforcerJob?.cancel()
        volumeEnforcerJob = scope.launch {
            while (isActive && isSirenActive) {
                delay(300L)
                forceMaxAlarmVolume()
            }
        }
    }

    private fun acquireWakeLock() {
        try {
            wakeLock = powerManager?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "SafeGuard:SirenWakeLock"
            )?.apply {
                setReferenceCounted(false)
                acquire(30 * 60 * 1000L) // 30 mins
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not acquire siren wake lock: ${e.message}")
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing siren wake lock: ${e.message}")
        }
    }

    /**
     * Synthesizes a continuous, ear-piercing sweeping siren (750 Hz to 1350 Hz)
     * at 44.1 kHz 16-bit PCM mono.
     */
    private fun buildSynthesizedSirenTrack(): AudioTrack {
        val sampleRate = 44100
        val durationSeconds = 1.2
        val numSamples = (durationSeconds * sampleRate).toInt()
        val pcmData = ShortArray(numSamples)

        var phase = 0.0
        val baseFreq = 750.0
        val sweepRange = 600.0

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            // Sinusoidal sweep from 750Hz to 1350Hz and back
            val currentFreq = baseFreq + sweepRange * 0.5 * (1.0 + sin(2.0 * PI * (1.0 / durationSeconds) * t))
            phase += 2.0 * PI * currentFreq / sampleRate
            if (phase > 2.0 * PI) phase -= 2.0 * PI

            // Generate clean sine wave scaled close to 16-bit max amplitude
            pcmData[i] = (sin(phase) * (Short.MAX_VALUE * 0.95)).toInt().toShort()
        }

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val format = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val bufferSizeBytes = numSamples * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(bufferSizeBytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(pcmData, 0, numSamples)
        // Infinite loop across the entire buffer
        track.setLoopPoints(0, numSamples, -1)

        return track
    }

    companion object {
        private const val TAG = "SirenPlayer"
    }
}
