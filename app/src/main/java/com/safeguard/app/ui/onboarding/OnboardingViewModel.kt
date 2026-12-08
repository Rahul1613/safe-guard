package com.safeguard.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeguard.app.domain.model.Contact
import com.safeguard.app.domain.pin.PinManager
import com.safeguard.app.domain.pin.PinSetResult
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val currentStep: Int = 0,
    val presetL1: String = "I am travelling and feel unsafe. Please track me.",
    val presetL2: String = "EMERGENCY! I need help right now.",
    val realPin: String = "",
    val realPinConfirm: String = "",
    val duressPin: String = "",
    val duressPinConfirm: String = "",
    val errorMessage: String? = null,
    val isCompleted: Boolean = false
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val contactRepository: ContactRepository,
    private val settingsRepository: SettingsRepository,
    private val pinManager: PinManager,
    private val smsSender: com.safeguard.app.domain.alert.sender.SmsSender
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    val contacts: StateFlow<List<Contact>> = contactRepository.getAllContactsFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                _uiState.value = _uiState.value.copy(
                    presetL1 = settings.presetL1,
                    presetL2 = settings.presetL2
                )
            }
        }
    }

    fun nextStep(): Boolean {
        val current = _uiState.value.currentStep
        clearError()

        when (current) {
            2 -> {
                // Must have at least 1 contact
                if (contacts.value.isEmpty()) {
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Please add at least 1 emergency contact."
                    )
                    return false
                }
            }
            3 -> {
                // Presets must not be empty
                if (_uiState.value.presetL1.isBlank() || _uiState.value.presetL2.isBlank()) {
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Preset messages cannot be empty."
                    )
                    return false
                }
                viewModelScope.launch {
                    settingsRepository.updatePresetMessages(
                        _uiState.value.presetL1.trim(),
                        _uiState.value.presetL2.trim()
                    )
                }
            }
            4 -> {
                // Validate and save PINs
                val state = _uiState.value
                if (state.realPin != state.realPinConfirm) {
                    _uiState.value = state.copy(errorMessage = "Real PIN and confirmation do not match.")
                    return false
                }
                if (state.duressPin != state.duressPinConfirm) {
                    _uiState.value = state.copy(errorMessage = "Duress PIN and confirmation do not match.")
                    return false
                }

                val setResult = pinManager.setPins(state.realPin, state.duressPin)
                if (setResult is PinSetResult.Error) {
                    _uiState.value = state.copy(errorMessage = setResult.message)
                    return false
                }
            }
            7 -> {
                // Final step (Self-test) completes onboarding
                viewModelScope.launch {
                    settingsRepository.setOnboardingCompleted(true)
                    _uiState.value = _uiState.value.copy(isCompleted = true)
                }
                return true
            }
        }

        if (current < 7) {
            _uiState.value = _uiState.value.copy(currentStep = current + 1)
            return true
        }
        return false
    }

    fun previousStep() {
        clearError()
        val current = _uiState.value.currentStep
        if (current > 0) {
            _uiState.value = _uiState.value.copy(currentStep = current - 1)
        }
    }

    fun addContact(name: String, phone: String, telegramChatId: String?): Boolean {
        if (name.isBlank() || phone.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Name and phone cannot be blank.")
            return false
        }
        if (contacts.value.size >= 5) {
            _uiState.value = _uiState.value.copy(errorMessage = "Maximum 5 contacts allowed.")
            return false
        }

        val newPriority = contacts.value.size + 1
        val contact = Contact(
            name = name.trim(),
            phone = phone.trim(),
            priority = newPriority,
            telegramChatId = telegramChatId?.takeIf { it.isNotBlank() }?.trim()
        )

        viewModelScope.launch {
            contactRepository.saveContact(contact)
        }
        clearError()
        return true
    }

    fun updateContact(contact: Contact) {
        viewModelScope.launch {
            contactRepository.updateContact(contact)
        }
    }

    fun setContactVerified(contact: Contact, isVerified: Boolean) {
        viewModelScope.launch {
            contactRepository.setContactVerified(contact.id, isVerified)
        }
    }

    fun sendVerificationTestAlert(contact: Contact, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val msg = "SafeGuard Verification: Hi ${contact.name}, this is a test alert to verify your emergency contact number. Please reply to confirm reception."
            val currentSettings = settingsRepository.settingsFlow.first()
            val success = smsSender.sendDirectTestSms(
                phone = contact.phone,
                messageText = msg,
                simSubId = currentSettings.simSubId
            )
            onResult(success)
        }
    }

    fun deleteContact(contact: Contact) {
        viewModelScope.launch {
            contactRepository.deleteContact(contact)
            // Re-sequence remaining priorities
            val remaining = contactRepository.getAllContacts().sortedBy { it.priority }
            remaining.forEachIndexed { index, item ->
                if (item.priority != index + 1) {
                    contactRepository.updateContact(item.copy(priority = index + 1))
                }
            }
        }
    }

    fun updatePresetL1(text: String) {
        _uiState.value = _uiState.value.copy(presetL1 = text)
    }

    fun updatePresetL2(text: String) {
        _uiState.value = _uiState.value.copy(presetL2 = text)
    }

    fun updateRealPin(pin: String) {
        if (pin.length <= 6 && pin.all { it.isDigit() }) {
            _uiState.value = _uiState.value.copy(realPin = pin)
        }
    }

    fun updateRealPinConfirm(pin: String) {
        if (pin.length <= 6 && pin.all { it.isDigit() }) {
            _uiState.value = _uiState.value.copy(realPinConfirm = pin)
        }
    }

    fun updateDuressPin(pin: String) {
        if (pin.length <= 6 && pin.all { it.isDigit() }) {
            _uiState.value = _uiState.value.copy(duressPin = pin)
        }
    }

    fun updateDuressPinConfirm(pin: String) {
        if (pin.length <= 6 && pin.all { it.isDigit() }) {
            _uiState.value = _uiState.value.copy(duressPinConfirm = pin)
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }
}
