package com.safeguard.app.domain.alert.call

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import com.safeguard.app.domain.model.Contact
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

sealed class CallSequenceState {
    object Idle : CallSequenceState()
    data class Dialing(val contact: Contact, val attempt: Int, val pass: Int) : CallSequenceState()
    data class Connected(val contact: Contact, val durationSeconds: Int) : CallSequenceState()
    data class Answered(val contact: Contact, val totalDurationSeconds: Int) : CallSequenceState()
    object Completed : CallSequenceState()
    object Cancelled : CallSequenceState()
}

/**
 * Sequential emergency phone call orchestrator.
 *
 * Requirements (Spec Section 2.4 & 2.6):
 * - Dials Contact #1 via Intent.ACTION_CALL with CALL_PHONE permission.
 * - Monitors call duration via TelephonyCallback (API 31+) or PhoneStateListener (< API 31).
 * - Enables device speakerphone (AudioManager.isSpeakerphoneOn / setCommunicationDevice).
 * - If call ends under 20 seconds (unanswered, rejected, busy), moves to Contact #2, then #3.
 * - Loops emergency contacts up to 2 passes total.
 * - Sequence terminates when a call lasts >= 20 seconds or user cancels alert with PIN.
 */
@Singleton
class CallOrchestrator @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _callState = MutableStateFlow<CallSequenceState>(CallSequenceState.Idle)
    val callState: StateFlow<CallSequenceState> = _callState.asStateFlow()

    private var activeContacts: List<Contact> = emptyList()
    private var currentContactIndex = 0
    private var currentPass = 1
    private var isSequenceRunning = false

    private var offhookStartTime = 0L
    private var lastCallState = TelephonyManager.CALL_STATE_IDLE
    private var durationMonitorJob: Job? = null
    private var dialingJob: Job? = null

    // Telephony listener references
    private var modernCallback: Any? = null
    @Suppress("DEPRECATION")
    private var legacyListener: PhoneStateListener? = null

    @Synchronized
    fun startSequence(contacts: List<Contact>, isTestMode: Boolean = false) {
        if (isSequenceRunning) return
        val validContacts = contacts.filter { it.phone.isNotBlank() }.sortedBy { it.priority }
        if (validContacts.isEmpty()) {
            Log.w(TAG, "No valid emergency contacts to call")
            _callState.value = CallSequenceState.Completed
            return
        }

        activeContacts = validContacts
        currentContactIndex = 0
        currentPass = 1
        isSequenceRunning = true
        Log.i(TAG, "Starting Level 2 auto-call sequence for ${activeContacts.size} contacts (testMode=$isTestMode)")

        registerTelephonyStateListener()

        if (isTestMode) {
            // In test mode simulate call progress without actual phone dial
            runTestModeSimulation()
        } else {
            dialNextContact()
        }
    }

    @Synchronized
    fun stopSequence() {
        if (!isSequenceRunning) return
        Log.i(TAG, "Stopping emergency call sequence")
        isSequenceRunning = false

        dialingJob?.cancel()
        dialingJob = null
        durationMonitorJob?.cancel()
        durationMonitorJob = null

        unregisterTelephonyStateListener()
        disableSpeakerphone()
        _callState.value = CallSequenceState.Cancelled
    }

    private fun dialNextContact() {
        if (!isSequenceRunning) return

        if (currentContactIndex >= activeContacts.size) {
            if (currentPass < MAX_PASSES) {
                currentPass++
                currentContactIndex = 0
                Log.i(TAG, "Starting pass $currentPass of auto-call sequence")
            } else {
                Log.i(TAG, "Auto-call sequence completed without 20s answered call")
                isSequenceRunning = false
                unregisterTelephonyStateListener()
                disableSpeakerphone()
                _callState.value = CallSequenceState.Completed
                return
            }
        }

        val contact = activeContacts[currentContactIndex]
        _callState.value = CallSequenceState.Dialing(contact, currentContactIndex + 1, currentPass)

        dialingJob?.cancel()
        dialingJob = scope.launch {
            Log.i(TAG, "Placing emergency call to ${contact.name} (${contact.phone})")
            enableSpeakerphone()

            try {
                val callIntent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${contact.phone}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(callIntent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to launch call intent for ${contact.phone}: ${e.message}")
                // Advance to next contact after short pause
                delay(2000L)
                currentContactIndex++
                dialNextContact()
            }
        }
    }

    private fun handleCallStateChanged(state: Int) {
        val previousState = lastCallState
        lastCallState = state

        if (!isSequenceRunning) return

        when (state) {
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                Log.i(TAG, "Call is OFFHOOK (active/connecting)")
                offhookStartTime = System.currentTimeMillis()
                val currentContact = activeContacts.getOrNull(currentContactIndex)
                if (currentContact != null) {
                    startDurationTimer(currentContact)
                }
            }

            TelephonyManager.CALL_STATE_IDLE -> {
                durationMonitorJob?.cancel()
                durationMonitorJob = null

                if (previousState == TelephonyManager.CALL_STATE_OFFHOOK) {
                    val durationMs = System.currentTimeMillis() - offhookStartTime
                    val durationSec = (durationMs / 1000).toInt()
                    val contact = activeContacts.getOrNull(currentContactIndex)

                    Log.i(TAG, "Call to ${contact?.name} ended. Duration: ${durationSec}s")

                    if (durationMs >= CALL_ANSWERED_THRESHOLD_MS && contact != null) {
                        Log.i(TAG, "Call answered and lasted >= 20s! Auto-call sequence successful.")
                        _callState.value = CallSequenceState.Answered(contact, durationSec)
                        isSequenceRunning = false
                        unregisterTelephonyStateListener()
                        disableSpeakerphone()
                    } else {
                        // Call was rejected, unanswered, or lasted under 20s -> advance
                        dialingJob?.cancel()
                        dialingJob = scope.launch {
                            delay(2500L) // Brief pause before dialing next
                            if (isSequenceRunning) {
                                currentContactIndex++
                                dialNextContact()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun startDurationTimer(contact: Contact) {
        durationMonitorJob?.cancel()
        durationMonitorJob = scope.launch {
            while (isActive && isSequenceRunning) {
                val sec = ((System.currentTimeMillis() - offhookStartTime) / 1000).toInt()
                _callState.value = CallSequenceState.Connected(contact, sec)
                delay(1000L)
            }
        }
    }

    private fun enableSpeakerphone() {
        val am = audioManager ?: return
        try {
            am.mode = AudioManager.MODE_IN_CALL
            am.isSpeakerphoneOn = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val speakerDevice = am.availableCommunicationDevices.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                }
                if (speakerDevice != null) {
                    am.setCommunicationDevice(speakerDevice)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to enable speakerphone: ${e.message}")
        }
    }

    private fun disableSpeakerphone() {
        val am = audioManager ?: return
        try {
            am.isSpeakerphoneOn = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            }
            am.mode = AudioManager.MODE_NORMAL
        } catch (e: Exception) {
            Log.w(TAG, "Failed to reset speakerphone: ${e.message}")
        }
    }

    private fun registerTelephonyStateListener() {
        val tm = telephonyManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) {
                        handleCallStateChanged(state)
                    }
                }
                modernCallback = callback
                tm.registerTelephonyCallback(context.mainExecutor, callback)
            } else {
                @Suppress("DEPRECATION")
                val listener = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                        handleCallStateChanged(state)
                    }
                }
                legacyListener = listener
                @Suppress("DEPRECATION")
                tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing READ_PHONE_STATE permission to listen to call states: ${e.message}")
        } catch (e: Exception) {
            Log.w(TAG, "Error registering telephony state listener: ${e.message}")
        }
    }

    private fun unregisterTelephonyStateListener() {
        val tm = telephonyManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (modernCallback as? TelephonyCallback)?.let {
                    tm.unregisterTelephonyCallback(it)
                }
                modernCallback = null
            } else {
                @Suppress("DEPRECATION")
                legacyListener?.let {
                    tm.listen(it, PhoneStateListener.LISTEN_NONE)
                }
                legacyListener = null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error unregistering telephony listener: ${e.message}")
        }
    }

    private fun runTestModeSimulation() {
        dialingJob = scope.launch {
            for (contact in activeContacts) {
                _callState.value = CallSequenceState.Dialing(contact, 1, 1)
                delay(1500L)
                _callState.value = CallSequenceState.Connected(contact, 1)
                delay(1500L)
            }
            _callState.value = CallSequenceState.Completed
            isSequenceRunning = false
            unregisterTelephonyStateListener()
        }
    }

    companion object {
        private const val TAG = "CallOrchestrator"
        private const val CALL_ANSWERED_THRESHOLD_MS = 20_000L // 20 seconds
        private const val MAX_PASSES = 2
    }
}
