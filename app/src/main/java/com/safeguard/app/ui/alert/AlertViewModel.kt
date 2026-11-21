package com.safeguard.app.ui.alert

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeguard.app.domain.alert.AlertOrchestrator
import com.safeguard.app.domain.model.AlertSession
import com.safeguard.app.domain.model.CancelledBy
import com.safeguard.app.domain.model.ChannelResult
import com.safeguard.app.domain.pin.PinManager
import com.safeguard.app.domain.pin.PinVerifyResult
import com.safeguard.app.domain.repository.AlertRepository
import dagger.hilt.android.lifecycle.HiltViewModel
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
    private val alertOrchestrator: AlertOrchestrator,
    private val pinManager: PinManager,
    private val alertRepository: AlertRepository
) : ViewModel() {

    private val _countdownState = MutableStateFlow<CountdownState>(CountdownState.CountingDown(8))
    val countdownState: StateFlow<CountdownState> = _countdownState.asStateFlow()

    private val _pinInput = MutableStateFlow("")
    val pinInput: StateFlow<String> = _pinInput.asStateFlow()

    private val _pinError = MutableStateFlow<String?>(null)
    val pinError: StateFlow<String?> = _pinError.asStateFlow()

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

    init {
        startCountdown()
    }

    private fun startCountdown() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (i in 8 downTo 1) {
                _countdownState.value = CountdownState.CountingDown(i)
                delay(1000L)
            }
            // Expired -> Dispatch real Level 1 alert
            _countdownState.value = CountdownState.AlertDispatched
            alertOrchestrator.startLevel1Alert(isDuress = false)
        }
    }

    fun onPinDigit(digit: Char) {
        if (_pinInput.value.length < 6) {
            _pinInput.value += digit
            if (_pinInput.value.length >= 4) {
                verifyCurrentPin()
            }
        }
    }

    fun onPinBackspace() {
        if (_pinInput.value.isNotEmpty()) {
            _pinInput.value = _pinInput.value.dropLast(1)
            _pinError.value = null
        }
    }

    private fun verifyCurrentPin() {
        val result = pinManager.verifyPin(_pinInput.value)
        when (result) {
            is PinVerifyResult.SuccessReal -> {
                countdownJob?.cancel()
                _countdownState.value = CountdownState.CancelledReal
                viewModelScope.launch {
                    alertOrchestrator.cancelAlert(CancelledBy.PIN)
                }
            }
            is PinVerifyResult.SuccessDuress -> {
                countdownJob?.cancel()
                // Looks identical to cancel in UI, but secretly initiates silent alert
                _countdownState.value = CountdownState.FakeCancelledDuress
                viewModelScope.launch {
                    alertOrchestrator.startLevel1Alert(isDuress = true)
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
            }
        }
    }
}
