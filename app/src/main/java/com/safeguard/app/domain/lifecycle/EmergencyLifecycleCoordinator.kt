package com.safeguard.app.domain.lifecycle

import android.util.Log
import com.safeguard.app.data.local.location.GeoPoint
import com.safeguard.app.data.local.location.LocationTracker
import com.safeguard.app.domain.alert.AlertOrchestrator
import com.safeguard.app.domain.alert.sender.SmsSender
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.domain.model.CancelledBy
import com.safeguard.app.domain.pin.PinManager
import com.safeguard.app.domain.pin.PinVerifyResult
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import com.safeguard.app.domain.trigger.TriggerSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

enum class EmergencyStage {
    IDLE,
    ACTIVATED,
    DISPATCHING,
    ACTIVE_MONITORING,
    ESCALATING,
    CANCELLING,
    RESOLVED
}

data class EmergencyLifecycleState(
    val stage: EmergencyStage = EmergencyStage.IDLE,
    val alertLevel: AlertLevel = AlertLevel.LEVEL_1,
    val triggerSource: TriggerSource = TriggerSource.IN_APP,
    val sessionId: Long = 0L,
    val startedAt: Long = 0L,
    val acknowledgedContactIds: Set<Long> = emptySet(),
    val currentEscalationPriority: Int = 1,
    val lastKnownLocation: GeoPoint? = null,
    val breadcrumbTrail: List<GeoPoint> = emptyList()
)

@Singleton
class EmergencyLifecycleCoordinator @Inject constructor(
    private val alertOrchestrator: AlertOrchestrator,
    private val contactRepository: ContactRepository,
    private val locationTracker: LocationTracker,
    private val smsSender: SmsSender,
    private val pinManager: PinManager,
    private val settingsRepository: SettingsRepository,
    private val dispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.IO
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    private val _lifecycleState = MutableStateFlow(EmergencyLifecycleState())
    val lifecycleState: StateFlow<EmergencyLifecycleState> = _lifecycleState.asStateFlow()

    private var escalationJob: Job? = null
    private val breadcrumbs = mutableListOf<GeoPoint>()

    /**
     * Stage 1: Activation
     * Initiated by intentional trigger (SOS Hold, Chord, Widget, Quick Tile, or SafeWalk).
     */
    fun onTriggerActivated(level: AlertLevel, source: TriggerSource) {
        val now = System.currentTimeMillis()
        breadcrumbs.clear()
        _lifecycleState.value = EmergencyLifecycleState(
            stage = EmergencyStage.ACTIVATED,
            alertLevel = level,
            triggerSource = source,
            startedAt = now
        )
        Log.i(TAG, "Emergency Lifecycle ACTIVATED via $source at Level $level")
    }

    /**
     * Stage 2: Dispatch
     * Dispatches priority emergency SMS, phone dialer sequence, and starts sensor capture.
     */
    fun dispatchEmergency() {
        val current = _lifecycleState.value
        if (current.stage != EmergencyStage.ACTIVATED && current.stage != EmergencyStage.IDLE) {
            Log.w(TAG, "Cannot dispatch from stage: ${current.stage}")
            return
        }

        _lifecycleState.value = current.copy(stage = EmergencyStage.DISPATCHING)
        scope.launch {
            try {
                val session = if (current.alertLevel == AlertLevel.LEVEL_2) {
                    alertOrchestrator.startLevel2Alert()
                } else {
                    alertOrchestrator.startLevel1Alert()
                }

                val initialLoc = locationTracker.getLastCachedLocation()
                if (initialLoc != null) {
                    breadcrumbs.add(initialLoc)
                }

                _lifecycleState.value = current.copy(
                    stage = EmergencyStage.ACTIVE_MONITORING,
                    sessionId = session.id,
                    lastKnownLocation = initialLoc,
                    breadcrumbTrail = breadcrumbs.toList()
                )

                // Start automated contact escalation watchdog
                startEscalationWatchdog()
            } catch (e: Exception) {
                Log.e(TAG, "Dispatch failed: ${e.message}", e)
            }
        }
    }

    /**
     * Records a location breadcrumb point during active emergency for journey recording.
     */
    fun recordLocationBreadcrumb(point: GeoPoint) {
        if (_lifecycleState.value.stage == EmergencyStage.ACTIVE_MONITORING ||
            _lifecycleState.value.stage == EmergencyStage.ESCALATING
        ) {
            breadcrumbs.add(point)
            _lifecycleState.value = _lifecycleState.value.copy(
                lastKnownLocation = point,
                breadcrumbTrail = breadcrumbs.toList()
            )
        }
    }

    /**
     * Stage 3: Acknowledgement
     * Triggered when a contact responds or marks alert as acknowledged.
     */
    fun acknowledgeAlert(contactId: Long) {
        val current = _lifecycleState.value
        val updatedAcks = current.acknowledgedContactIds + contactId
        _lifecycleState.value = current.copy(acknowledgedContactIds = updatedAcks)
        Log.i(TAG, "Alert acknowledged by contact $contactId. Stopping automatic escalation.")
        escalationJob?.cancel()
        escalationJob = null
    }

    /**
     * Stage 4: Escalation
     * If the primary emergency contact does not acknowledge within 3 minutes,
     * automatically escalates to contact #2, #3, etc.
     */
    private fun startEscalationWatchdog() {
        escalationJob?.cancel()
        escalationJob = scope.launch {
            delay(ESCALATION_TIMEOUT_MS) // 3 minutes timeout

            val current = _lifecycleState.value
            if (current.stage == EmergencyStage.ACTIVE_MONITORING && current.acknowledgedContactIds.isEmpty()) {
                val nextPriority = current.currentEscalationPriority + 1
                val allContacts = contactRepository.getAllContacts().sortedBy { it.priority }
                val nextContact = allContacts.firstOrNull { it.priority == nextPriority }

                if (nextContact != null) {
                    _lifecycleState.value = current.copy(
                        stage = EmergencyStage.ESCALATING,
                        currentEscalationPriority = nextPriority
                    )
                    Log.w(TAG, "Primary contact did not acknowledge! Escalating to #${nextContact.priority}: ${nextContact.name}")

                    val locUrl = current.lastKnownLocation?.toMapsUrl() ?: "Location unavailable"
                    val escalationMsg = "SafeGuard URGENT ESCALATION: Previous emergency contact did not respond. I need immediate assistance! Location: $locUrl"
                    smsSender.sendDirectTestSms(nextContact.phone, escalationMsg)
                }
            }
        }
    }

    /**
     * Stage 5: Cancellation & Verification
     * Verifies PIN.
     * - If Duress PIN: Silently escalates covertly to family/police.
     * - If Real PIN: Dispatches cancellation and transitions to RESOLVED.
     */
    suspend fun requestCancellation(pin: String): Boolean {
        _lifecycleState.value = _lifecycleState.value.copy(stage = EmergencyStage.CANCELLING)

        val verification = pinManager.verifyPin(pin)
        return when (verification) {
            is PinVerifyResult.SuccessReal -> {
                Log.i(TAG, "Real PIN verified. Safely resolving emergency.")
                escalationJob?.cancel()
                escalationJob = null
                alertOrchestrator.cancelAlert(CancelledBy.PIN)
                resolveEmergency()
                true
            }
            is PinVerifyResult.SuccessDuress -> {
                Log.w(TAG, "Duress PIN entered! Covertly escalating while simulating cancellation.")
                escalationJob?.cancel()
                escalationJob = null
                alertOrchestrator.cancelAlert(CancelledBy.DURESS)
                _lifecycleState.value = _lifecycleState.value.copy(stage = EmergencyStage.ESCALATING)
                true
            }
            else -> {
                Log.w(TAG, "Invalid PIN entered during emergency cancellation.")
                _lifecycleState.value = _lifecycleState.value.copy(stage = EmergencyStage.ACTIVE_MONITORING)
                false
            }
        }
    }

    /**
     * Stage 6: Resolution
     * Clean shutdown of sirens, recording, and reset of lifecycle state to IDLE.
     */
    fun resolveEmergency() {
        escalationJob?.cancel()
        escalationJob = null
        breadcrumbs.clear()
        _lifecycleState.value = EmergencyLifecycleState(stage = EmergencyStage.RESOLVED)
        Log.i(TAG, "Emergency Lifecycle RESOLVED. Returning to IDLE.")
        scope.launch {
            delay(2000L)
            _lifecycleState.value = EmergencyLifecycleState(stage = EmergencyStage.IDLE)
        }
    }

    companion object {
        private const val TAG = "EmergencyLifecycle"
        private const val ESCALATION_TIMEOUT_MS = 180_000L // 3 minutes before escalating to next contact
    }
}
