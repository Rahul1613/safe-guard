package com.safeguard.app.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeguard.app.data.local.security.PermissionManager
import com.safeguard.app.domain.alert.SelfCheckStatus
import com.safeguard.app.domain.alert.SystemSelfCheck
import com.safeguard.app.domain.checkin.CheckInScheduler
import com.safeguard.app.domain.fakecall.FakeCallScheduler
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.domain.model.Settings
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import com.safeguard.app.domain.saferoute.SafeRouteManager
import com.safeguard.app.domain.saferoute.SafeRouteSession
import com.safeguard.app.domain.trigger.TriggerManager
import com.safeguard.app.domain.trigger.TriggerSource
import com.safeguard.app.service.GuardForegroundService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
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
    val lastTriggerFired: String? = null,
    val isFakeCallDialogVisible: Boolean = false,
    val isCheckInDialogVisible: Boolean = false,
    val isSafeRouteDialogVisible: Boolean = false
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissionManager: PermissionManager,
    private val systemSelfCheck: SystemSelfCheck,
    private val contactRepository: ContactRepository,
    private val settingsRepository: SettingsRepository,
    private val triggerManager: TriggerManager,
    private val fakeCallScheduler: FakeCallScheduler,
    private val checkInScheduler: CheckInScheduler,
    private val safeRouteManager: SafeRouteManager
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

        viewModelScope.launch {
            triggerManager.triggerEvents.collect { fired ->
                _uiState.value = _uiState.value.copy(
                    lastTriggerFired = "${fired.level} Triggered via ${fired.source}"
                )
            }
        }
    }

    fun refreshProtectionStatus() {
        viewModelScope.launch {
            val status = systemSelfCheck.performCheck()
            val active = permissionManager.isFullProtectionActive() && !status.hasNoContacts
            _uiState.value = _uiState.value.copy(
                selfCheckStatus = status,
                isProtectionActive = active
            )

            if (active) {
                try {
                    GuardForegroundService.startService(context)
                } catch (e: Exception) {
                    // Ignored on background start restrictions
                }
            }
        }
    }

    fun onSosTapped() {
        triggerManager.triggerDirect(
            level = AlertLevel.LEVEL_1,
            source = TriggerSource.IN_APP
        )
    }

    fun onSosHeld() {
        triggerManager.triggerDirect(
            level = AlertLevel.LEVEL_2,
            source = TriggerSource.IN_APP
        )
    }

    fun clearTriggerFeedback() {
        _uiState.value = _uiState.value.copy(lastTriggerFired = null)
    }

    fun showFakeCallDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(isFakeCallDialogVisible = show)
    }

    fun showCheckInDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(isCheckInDialogVisible = show)
    }

    fun triggerFakeCall(delaySeconds: Int, callerName: String = "Dad", callerPhone: String = "+91 98765 43210") {
        fakeCallScheduler.scheduleCall(delaySeconds, callerName, callerPhone)
        _uiState.value = _uiState.value.copy(isFakeCallDialogVisible = false)
    }

    val safeRouteSession: StateFlow<SafeRouteSession> = safeRouteManager.routeSession

    fun scheduleCheckIn(minutes: Int) {
        checkInScheduler.scheduleCheckIn(minutes)
        _uiState.value = _uiState.value.copy(isCheckInDialogVisible = false)
    }

    fun showSafeRouteDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(isSafeRouteDialogVisible = show)
    }

    fun startSafeRoute(destination: String, etaMinutes: Int) {
        viewModelScope.launch {
            safeRouteManager.startJourney(destination, etaMinutes)
            _uiState.value = _uiState.value.copy(isSafeRouteDialogVisible = false)
        }
    }

    fun confirmSafeRouteArrival() {
        viewModelScope.launch {
            safeRouteManager.confirmArrival()
        }
    }

    fun cancelSafeRoute() {
        safeRouteManager.cancelJourney()
    }
}
