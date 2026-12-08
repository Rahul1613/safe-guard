package com.safeguard.app.ui.alert

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeguard.app.domain.alert.AlertOrchestrator
import com.safeguard.app.domain.model.AlertSession
import com.safeguard.app.domain.model.CancelledBy
import com.safeguard.app.domain.model.ChannelResult
import com.safeguard.app.domain.pin.PinManager
import com.safeguard.app.domain.pin.PinVerifyResult
import com.safeguard.app.domain.repository.AlertRepository
import com.safeguard.app.service.AlertForegroundService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class CountdownState {
    data class CountingDown(val secondsLeft: Int) : CountdownState()
    object AlertDispatched : CountdownState()
    object CancelledReal : CountdownState()
    object FakeCancelledDuress : CountdownState()
}

@HiltViewModel
class AlertViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val alertOrchestrator: AlertOrchestrator,
    private val pinManager: PinManager,
    private val alertRepository: AlertRepository
) : ViewModel() {

    companion object {
        const val COUNTDOWN_SECONDS = 12
    }

    private val _countdownState = MutableStateFlow<CountdownState>(CountdownState.CountingDown(COUNTDOWN_SECONDS))
    val countdownState: StateFlow<CountdownState> = _countdownState.asStateFlow()

    private val _pinInput = MutableStateFlow("")
    val pinInput: StateFlow<String> = _pinInput.asStateFlow()

    private val _pinError = MutableStateFlow<String?>(null)
    val pinError: StateFlow<String?> = _pinError.asStateFlow()

    private val _showStopPinPad = MutableStateFlow(false)
    val showStopPinPad: StateFlow<Boolean> = _showStopPinPad.asStateFlow()

    private var countdownJob: Job? = null

    // Alert Logs observable
    val allSessions: StateFlow<List<AlertSession>> = alertRepository.getAllSessionsFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allChannelResults: StateFlow<List<ChannelResult>> = alertRepository.getAllResultsFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private var countdownStarted = false

    fun ensureCountdownStarted() {
        if (countdownStarted) return
        countdownStarted = true
        if (alertOrchestrator.currentSession != null) {
            _countdownState.value = CountdownState.AlertDispatched
            return
        }
        startCountdown()
    }

    private fun startCountdown() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (i in COUNTDOWN_SECONDS downTo 1) {
                _countdownState.value = CountdownState.CountingDown(i)
                delay(1000L)
            }
            dispatchNow()
        }
    }

    fun dispatchNow() {
        countdownJob?.cancel()
        _pinInput.value = ""
        _pinError.value = null
        _showStopPinPad.value = false
        _countdownState.value = CountdownState.AlertDispatched
        if (alertOrchestrator.currentSession == null) {
            viewModelScope.launch {
                alertOrchestrator.startLevel1Alert(isDuress = false)
            }
        }
    }

    fun openStopPinPad() {
        _pinInput.value = ""
        _pinError.value = null
        _showStopPinPad.value = true
    }

    fun closeStopPinPad() {
        _pinInput.value = ""
        _pinError.value = null
        _showStopPinPad.value = false
    }

    fun onPinDigit(digit: Char) {
        if (_pinInput.value.length < 6) {
            _pinInput.value += digit
            val len = _pinInput.value.length
            if (len in 4..5) {
                val silent = pinManager.checkPinSilently(_pinInput.value)
                if (silent != null) {
                    handlePinResult(silent)
                }
            } else if (len == 6) {
                verifyCurrentPin()
            }
        }
    }

    fun submitPin() {
        if (_pinInput.value.length >= 4) {
            verifyCurrentPin()
        }
    }

    fun onPinBackspace() {
        if (_pinInput.value.isNotEmpty()) {
            _pinInput.value = _pinInput.value.dropLast(1)
            _pinError.value = null
        }
    }

    private fun verifyCurrentPin() {
        handlePinResult(pinManager.verifyPin(_pinInput.value))
    }

    private fun handlePinResult(result: PinVerifyResult) {
        when (result) {
            is PinVerifyResult.SuccessReal -> {
                countdownJob?.cancel()
                _countdownState.value = CountdownState.CancelledReal
                AlertForegroundService.stopAlert(context, CancelledBy.PIN)
                viewModelScope.launch {
                    alertOrchestrator.cancelAlert(CancelledBy.PIN)
                }
            }
            is PinVerifyResult.SuccessDuress -> {
                countdownJob?.cancel()
                // Looks identical to cancel in UI, but secretly initiates silent alert
                _countdownState.value = CountdownState.FakeCancelledDuress
                AlertForegroundService.stopAlert(context, CancelledBy.DURESS)
                viewModelScope.launch {
                    if (alertOrchestrator.currentSession == null) {
                        alertOrchestrator.startLevel1Alert(isDuress = true)
                    } else {
                        alertOrchestrator.cancelAlert(CancelledBy.DURESS)
                    }
                }
            }
            is PinVerifyResult.Incorrect -> {
                _pinError.value = "Incorrect PIN (${result.attemptsRemaining} tries left)"
                _pinInput.value = ""
            }
            is PinVerifyResult.LockedOut -> {
                _pinError.value = "Locked out for ${result.remainingSeconds}s"
                _pinInput.value = ""
            }
            is PinVerifyResult.PinNotSet -> {
                // If not set, allow cancel for safety
                countdownJob?.cancel()
                _countdownState.value = CountdownState.CancelledReal
                AlertForegroundService.stopAlert(context, CancelledBy.PIN)
                viewModelScope.launch {
                    alertOrchestrator.cancelAlert(CancelledBy.PIN)
                }
            }
        }
    }
}
