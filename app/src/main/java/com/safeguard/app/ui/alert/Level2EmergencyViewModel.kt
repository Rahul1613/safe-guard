package com.safeguard.app.ui.alert

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeguard.app.domain.pin.PinManager
import com.safeguard.app.domain.pin.PinVerifyResult
import com.safeguard.app.domain.alert.AlertOrchestrator
import com.safeguard.app.domain.alert.call.CallOrchestrator
import com.safeguard.app.domain.alert.call.CallSequenceState
import com.safeguard.app.domain.alert.media.FlashlightStrober
import com.safeguard.app.domain.alert.media.SirenPlayer
import com.safeguard.app.domain.model.CancelledBy
import com.safeguard.app.service.AlertForegroundService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class Level2UiState(
    val isSirenPlaying: Boolean = true,
    val isStrobeRunning: Boolean = true,
    val callState: CallSequenceState = CallSequenceState.Idle,
    val enteredPin: String = "",
    val pinError: String? = null,
    val attemptsRemaining: Int = 5,
    val lockoutSeconds: Int = 0,
    val isCancelled: Boolean = false,
    val isPinDialogVisible: Boolean = false
)

@HiltViewModel
class Level2EmergencyViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val alertOrchestrator: AlertOrchestrator,
    private val pinManager: PinManager,
    private val callOrchestrator: CallOrchestrator,
    private val sirenPlayer: SirenPlayer,
    private val flashlightStrober: FlashlightStrober
) : ViewModel() {

    private val _uiState = MutableStateFlow(Level2UiState())
    val uiState: StateFlow<Level2UiState> = _uiState.asStateFlow()

    private var lockoutJob: Job? = null

    init {
        // Collect call progress
        viewModelScope.launch {
            callOrchestrator.callState.collect { state ->
                _uiState.value = _uiState.value.copy(callState = state)
            }
        }

        // Periodic state check for siren and strobe
        viewModelScope.launch {
            while (true) {
                _uiState.value = _uiState.value.copy(
                    isSirenPlaying = sirenPlayer.isPlaying,
                    isStrobeRunning = flashlightStrober.isStrobing
                )
                delay(500L)
            }
        }
    }

    fun showPinDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(
            isPinDialogVisible = show,
            enteredPin = "",
            pinError = null
        )
    }

    fun onPinDigit(digit: Char) {
        val current = _uiState.value.enteredPin
        if (current.length < 6 && _uiState.value.lockoutSeconds == 0) {
            val updated = current + digit
            _uiState.value = _uiState.value.copy(enteredPin = updated, pinError = null)
            if (updated.length in 4..5) {
                val silent = pinManager.checkPinSilently(updated)
                if (silent != null) {
                    handlePinResult(updated, silent)
                }
            } else if (updated.length == 6) {
                verifyPin(updated)
            }
        }
    }

    fun onPinBackspace() {
        val current = _uiState.value.enteredPin
        if (current.isNotEmpty()) {
            _uiState.value = _uiState.value.copy(
                enteredPin = current.dropLast(1),
                pinError = null
            )
        }
    }

    fun onPinClear() {
        _uiState.value = _uiState.value.copy(enteredPin = "", pinError = null)
    }

    private fun verifyPin(pin: String) {
        if (_uiState.value.lockoutSeconds > 0) return
        handlePinResult(pin, pinManager.verifyPin(pin))
    }

    private fun handlePinResult(pin: String, result: PinVerifyResult) {
        when (result) {
            is PinVerifyResult.SuccessReal -> {
                Log.i(TAG, "Real PIN validated for Level 2 cancellation.")
                viewModelScope.launch {
                    AlertForegroundService.stopAlert(context, CancelledBy.PIN)
                    alertOrchestrator.cancelAlert(CancelledBy.PIN)
                    _uiState.value = _uiState.value.copy(
                        isCancelled = true,
                        isPinDialogVisible = false,
                        enteredPin = "",
                        pinError = null
                    )
                }
            }

            is PinVerifyResult.SuccessDuress -> {
                Log.i(TAG, "Duress PIN validated for Level 2 cancellation. Triggering covert tracking.")
                viewModelScope.launch {
                    AlertForegroundService.stopAlert(context, CancelledBy.DURESS)
                    alertOrchestrator.cancelAlert(CancelledBy.DURESS)
                    _uiState.value = _uiState.value.copy(
                        isCancelled = true,
                        isPinDialogVisible = false,
                        enteredPin = "",
                        pinError = null
                    )
                }
            }

            is PinVerifyResult.Incorrect -> {
                if (pin.length >= 4) {
                    val remaining = result.attemptsRemaining
                    if (remaining <= 0) {
                        startLockout(30)
                    } else {
                        _uiState.value = _uiState.value.copy(
                            enteredPin = "",
                            attemptsRemaining = remaining,
                            pinError = "Incorrect PIN. $remaining attempt(s) remaining."
                        )
                    }
                }
            }

            is PinVerifyResult.LockedOut -> {
                startLockout(result.remainingSeconds.toInt())
            }

            is PinVerifyResult.PinNotSet -> {
                // If no PIN set, allow direct emergency cancellation
                viewModelScope.launch {
                    AlertForegroundService.stopAlert(context, CancelledBy.PIN)
                    alertOrchestrator.cancelAlert(CancelledBy.PIN)
                    _uiState.value = _uiState.value.copy(isCancelled = true, isPinDialogVisible = false)
                }
            }
        }
    }

    private fun startLockout(seconds: Int) {
        lockoutJob?.cancel()
        lockoutJob = viewModelScope.launch {
            var s = seconds
            while (s > 0) {
                _uiState.value = _uiState.value.copy(
                    lockoutSeconds = s,
                    enteredPin = "",
                    pinError = "Too many attempts. Locked out for ${s}s."
                )
                delay(1000L)
                s--
            }
            _uiState.value = _uiState.value.copy(
                lockoutSeconds = 0,
                attemptsRemaining = 5,
                pinError = null
            )
        }
    }

    fun dialHelpline(number: String) {
        try {
            val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$number")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(dialIntent)
        }
    }

    companion object {
        private const val TAG = "Level2EmergencyVM"
    }
}
