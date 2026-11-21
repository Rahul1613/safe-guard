package com.safeguard.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeguard.app.data.local.security.PermissionManager
import com.safeguard.app.domain.alert.SelfCheckStatus
import com.safeguard.app.domain.alert.SystemSelfCheck
import com.safeguard.app.domain.model.Settings
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val selfCheckStatus: SelfCheckStatus? = null,
    val isProtectionActive: Boolean = false,
    val lastTriggerFired: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val permissionManager: PermissionManager,
    private val systemSelfCheck: SystemSelfCheck,
    private val contactRepository: ContactRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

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

    init {
        refreshProtectionStatus()
    }

    fun refreshProtectionStatus() {
        viewModelScope.launch {
            val status = systemSelfCheck.performCheck()
            val active = permissionManager.isFullProtectionActive() && !status.hasNoContacts
            _uiState.value = _uiState.value.copy(
                selfCheckStatus = status,
                isProtectionActive = active
            )
        }
    }

    fun onSosTapped() {
        _uiState.value = _uiState.value.copy(
            lastTriggerFired = "Level 1 (Discreet Alert) Triggered"
        )
    }

    fun onSosHeld() {
        _uiState.value = _uiState.value.copy(
            lastTriggerFired = "Level 2 (Emergency Danger) Triggered!"
        )
    }

    fun clearTriggerFeedback() {
        _uiState.value = _uiState.value.copy(lastTriggerFired = null)
    }
}
