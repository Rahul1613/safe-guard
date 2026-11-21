package com.safeguard.app.domain.fakecall

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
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
 * Audio and vibration engine for simulated incoming fake calls.
 *
 * Requirements (Spec Section 2.9):
 * - Rings with system default ringtone and vibration.
 * - Once answered, plays synthesized conversational voice audio track so the user can
 *   hold the device to ear and convincingly pretend to have a live phone conversation.
 */
@Singleton
class FakeCallAudioPlayer @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

    private var ringtone: Ringtone? = null
    private var voiceTrack: AudioTrack? = null
    private var vibrationJob: Job? = null
    private var voiceLoopJob: Job? = null

    @Synchronized
    fun startRinging() {
        stopAll()
        Log.i(TAG, "Starting fake call ringing and vibration")

        // 1. Play default phone ringtone
        runCatching {
            val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(context, ringtoneUri)?.apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    isLooping = true
                }
                play()
            }
        }.onFailure { e ->
            Log.w(TAG, "Could not play system ringtone: ${e.message}")
        }

        // 2. Realistic incoming call vibration pattern (1s on, 1s off)
        vibrationJob = scope.launch {
            val pattern = longArrayOf(0, 1000, 1000)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, 0)
            }
        }
    }

    @Synchronized
    fun startVoicePlayback() {
        stopRingingOnly()
        Log.i(TAG, "Starting simulated voice conversation playback")

        voiceLoopJob = scope.launch {
            try {
                voiceTrack = buildConversationalAudioTrack()
                voiceTrack?.play()
            } catch (e: Exception) {
                Log.w(TAG, "Error playing simulated voice audio: ${e.message}")
            }
        }
    }

    @Synchronized
    fun stopAll() {
        stopRingingOnly()
        voiceLoopJob?.cancel()
        voiceLoopJob = null

        try {
            voiceTrack?.stop()
            voiceTrack?.release()
        } catch (e: Exception) {
            // Ignored
        } finally {
            voiceTrack = null
        }
    }

    private fun stopRingingOnly() {
        try {
            if (ringtone?.isPlaying == true) {
                ringtone?.stop()
            }
            ringtone = null
        } catch (e: Exception) {
            // Ignored
        }

        vibrationJob?.cancel()
        vibrationJob = null
        vibrator?.cancel()
    }

    /**
     * Synthesizes conversational phone speech simulation cadence.
     * Generates a 4-second looping pattern of speech-frequency formant tones (200-800 Hz)
     * with pauses to sound like a person speaking on the other end of the line.
     */
    private fun buildConversationalAudioTrack(): AudioTrack {
        val sampleRate = 16000
        val durationSeconds = 4.0
        val numSamples = (durationSeconds * sampleRate).toInt()
        val pcmData = ShortArray(numSamples)

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            // Natural speech cadence with conversational pauses (speaking during 0-1.2s and 2.0-3.4s)
            val isSpeaking = (t in 0.2..1.2) || (t in 1.8..3.2)
            if (isSpeaking) {
                // Formant pitch simulation around 300Hz and 650Hz
                val wave1 = sin(2.0 * PI * 320.0 * t)
                val wave2 = sin(2.0 * PI * 680.0 * t)
                val amplitude = (0.5 * (wave1 + wave2) * Short.MAX_VALUE * 0.45).toInt()
                pcmData[i] = amplitude.toShort()
            } else {
                pcmData[i] = 0
            }
        }

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val format = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(numSamples * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(pcmData, 0, numSamples)
        track.setLoopPoints(0, numSamples, -1)
        return track
    }

    companion object {
        private const val TAG = "FakeCallAudioPlayer"
    }
}
