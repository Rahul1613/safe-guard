package com.safeguard.app.ui.safewalk

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeguard.app.domain.pin.PinManager
import com.safeguard.app.domain.pin.PinVerifyResult
import com.safeguard.app.domain.safewalk.SafeWalkEngine
import com.safeguard.app.domain.safewalk.SafeWalkState
import com.safeguard.app.service.SafeWalkService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SafeWalkUiState(
    val walkState: SafeWalkState = SafeWalkState.Idle,
    val selectedMinutes: Int = 15,
    val enteredPin: String = "",
    val pinError: String? = null,
    val isPinDialogVisible: Boolean = false
)

@HiltViewModel
class SafeWalkViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val safeWalkEngine: SafeWalkEngine,
    private val pinManager: PinManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(SafeWalkUiState())
    val uiState: StateFlow<SafeWalkUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            safeWalkEngine.walkState.collect { state ->
                val autoShowPin = state is SafeWalkState.Challenge
                _uiState.value = _uiState.value.copy(
                    walkState = state,
                    isPinDialogVisible = _uiState.value.isPinDialogVisible || autoShowPin
                )
            }
        }
    }

    fun selectDuration(minutes: Int) {
        _uiState.value = _uiState.value.copy(selectedMinutes = minutes)
    }

    fun startSafeWalk() {
        SafeWalkService.start(context, _uiState.value.selectedMinutes)
    }

    fun stopSafeWalk() {
        SafeWalkService.stop(context)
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
        if (current.length < 6) {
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
            _uiState.value = _uiState.value.copy(enteredPin = current.dropLast(1), pinError = null)
        }
    }

    fun onPinClear() {
        _uiState.value = _uiState.value.copy(enteredPin = "", pinError = null)
    }

    private fun verifyPin(pin: String) {
        handlePinResult(pin, pinManager.verifyPin(pin))
    }

    private fun handlePinResult(pin: String, result: PinVerifyResult) {
        when (result) {
            is PinVerifyResult.SuccessReal -> {
                safeWalkEngine.onPinVerified(isDuress = false)
                SafeWalkService.stop(context)
                _uiState.value = _uiState.value.copy(
                    isPinDialogVisible = false,
                    enteredPin = "",
                    pinError = null
                )
            }

            is PinVerifyResult.SuccessDuress -> {
                safeWalkEngine.onPinVerified(isDuress = true)
                SafeWalkService.stop(context)
                _uiState.value = _uiState.value.copy(
                    isPinDialogVisible = false,
                    enteredPin = "",
                    pinError = null
                )
            }

            is PinVerifyResult.Incorrect -> {
                if (pin.length >= 4) {
                    _uiState.value = _uiState.value.copy(
                        enteredPin = "",
                        pinError = "Incorrect PIN (${result.attemptsRemaining} tries left)"
                    )
                }
            }

            is PinVerifyResult.LockedOut -> {
                _uiState.value = _uiState.value.copy(
                    enteredPin = "",
                    pinError = "Locked out for ${result.remainingSeconds}s"
                )
            }

            is PinVerifyResult.PinNotSet -> {
                safeWalkEngine.onPinVerified(isDuress = false)
                SafeWalkService.stop(context)
                _uiState.value = _uiState.value.copy(isPinDialogVisible = false)
            }
        }
    }
}
