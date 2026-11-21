package com.safeguard.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeguard.app.domain.model.Settings
import com.safeguard.app.domain.model.WhatsAppMode
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val contactRepository: ContactRepository
) : ViewModel() {

    val settings: StateFlow<Settings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = Settings()
        )

    val contactsCount: StateFlow<Int> = contactRepository.getContactCountFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    fun updateWindowMs(ms: Long) {
        viewModelScope.launch {
            settingsRepository.updateSettings(settings.value.copy(windowMs = ms))
        }
    }

    fun toggleShake(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateSettings(settings.value.copy(shakeEnabled = enabled))
        }
    }

    fun updateWhatsAppMode(mode: WhatsAppMode) {
        viewModelScope.launch {
            settingsRepository.updateSettings(settings.value.copy(whatsappMode = mode))
        }
    }

    fun toggleTracking(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateSettings(settings.value.copy(trackingEnabled = enabled))
        }
    }

    fun toggleTelegram(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateSettings(settings.value.copy(telegramEnabled = enabled))
        }
    }

    fun toggleTestMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateSettings(settings.value.copy(testMode = enabled))
        }
    }

    fun toggleSilentMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateSettings(settings.value.copy(silentMode = enabled))
        }
    }

    fun updateLanguage(lang: String) {
        viewModelScope.launch {
            settingsRepository.updateSettings(settings.value.copy(language = lang))
        }
    }
}
