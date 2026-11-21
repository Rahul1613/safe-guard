package com.safeguard.app.domain.alert

import android.util.Log
import com.safeguard.app.data.local.battery.BatteryTracker
import com.safeguard.app.data.local.location.GeoPoint
import com.safeguard.app.data.local.location.LocationTracker
import com.safeguard.app.domain.alert.call.CallOrchestrator
import com.safeguard.app.domain.alert.media.FlashlightStrober
import com.safeguard.app.domain.alert.media.SirenPlayer
import com.safeguard.app.domain.alert.sender.SmsSender
import com.safeguard.app.domain.alert.sender.TelegramSender
import com.safeguard.app.domain.alert.sender.WhatsAppSender
import com.safeguard.app.domain.evidence.EvidenceCoordinator
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.domain.model.AlertSession
import com.safeguard.app.domain.model.CancelledBy
import com.safeguard.app.domain.model.Settings
import com.safeguard.app.domain.repository.AlertRepository
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import com.safeguard.app.domain.tracking.FirestoreTracker
import com.safeguard.app.domain.tracking.LiveTrackingSession
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlertOrchestrator(
    private val contactRepository: ContactRepository,
    private val alertRepository: AlertRepository,
    private val settingsRepository: SettingsRepository,
    private val locationTracker: LocationTracker,
    private val smsSender: SmsSender,
    private val whatsAppSender: WhatsAppSender,
    private val telegramSender: TelegramSender,
    private val sirenPlayer: SirenPlayer? = null,
    private val flashlightStrober: FlashlightStrober? = null,
    private val callOrchestrator: CallOrchestrator? = null,
    private val batteryTracker: BatteryTracker? = null,
    private val firestoreTracker: FirestoreTracker? = null,
    private val evidenceCoordinator: EvidenceCoordinator? = null,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    @Inject
    constructor(
        contactRepository: ContactRepository,
        alertRepository: AlertRepository,
        settingsRepository: SettingsRepository,
        locationTracker: LocationTracker,
        smsSender: SmsSender,
        whatsAppSender: WhatsAppSender,
        telegramSender: TelegramSender,
        sirenPlayer: SirenPlayer,
        flashlightStrober: FlashlightStrober,
        callOrchestrator: CallOrchestrator,
        batteryTracker: BatteryTracker,
        firestoreTracker: FirestoreTracker,
        evidenceCoordinator: EvidenceCoordinator
    ) : this(
        contactRepository = contactRepository,
        alertRepository = alertRepository,
        settingsRepository = settingsRepository,
        locationTracker = locationTracker,
        smsSender = smsSender,
        whatsAppSender = whatsAppSender,
        telegramSender = telegramSender,
        sirenPlayer = sirenPlayer,
        flashlightStrober = flashlightStrober,
        callOrchestrator = callOrchestrator,
        batteryTracker = batteryTracker,
        firestoreTracker = firestoreTracker,
        evidenceCoordinator = evidenceCoordinator,
        dispatcher = Dispatchers.IO
    )

    private val scope = CoroutineScope(dispatcher + SupervisorJob())
    private var activeSession: AlertSession? = null
    private var periodicJob: Job? = null

    val currentSession: AlertSession? get() = activeSession

    /**
     * Dispatches a Level 1 alert across all configured channels.
     * Every channel executes in its own independent coroutine so one failure
     * cannot block another.
     */
    suspend fun startLevel1Alert(
        isDuress: Boolean = false,
        enablePeriodicUpdates: Boolean = true
    ): AlertSession = withContext(dispatcher) {
        val trackingToken = generateTrackingToken()
        val session = AlertSession(
            level = AlertLevel.LEVEL_1,
            startedAt = System.currentTimeMillis(),
            trackingToken = trackingToken,
            cancelledBy = if (isDuress) CancelledBy.DURESS else CancelledBy.NONE
        )
        val sessionId = alertRepository.createSession(session)
        val persistedSession = session.copy(id = sessionId)
        activeSession = persistedSession

        evidenceCoordinator?.startEvidenceCapture()
        dispatchAlertChannels(persistedSession, isDuress, enablePeriodicUpdates, isLevel2 = false)

        persistedSession
    }

    /**
     * Dispatches a Level 2 Danger alert:
     * - Immediate loud siren at 100% STREAM_ALARM volume.
     * - Flashlight strobe.
     * - Sequential auto-call sequence.
     * - High-priority SMS with live tracking to all contacts.
     * - WhatsApp & Telegram alerts.
     */
    suspend fun startLevel2Alert(
        isDuress: Boolean = false,
        enablePeriodicUpdates: Boolean = true
    ): AlertSession = withContext(dispatcher) {
        val trackingToken = activeSession?.trackingToken ?: generateTrackingToken()
        val session = AlertSession(
            id = activeSession?.id ?: 0L,
            level = AlertLevel.LEVEL_2,
            startedAt = activeSession?.startedAt ?: System.currentTimeMillis(),
            trackingToken = trackingToken,
            cancelledBy = if (isDuress) CancelledBy.DURESS else CancelledBy.NONE
        )

        val sessionId = if (session.id == 0L) {
            alertRepository.createSession(session)
        } else {
            alertRepository.updateSession(session)
            session.id
        }

        val persistedSession = session.copy(id = sessionId)
        activeSession = persistedSession

        val settings = settingsRepository.settingsFlow.first()
        val contacts = contactRepository.getAllContacts().sortedBy { it.priority }

        // Start siren & strobe immediately (unless in test mode or duress)
        if (!settings.testMode && !isDuress) {
            sirenPlayer?.startSiren()
            flashlightStrober?.startStrobe()
        }

        // Start auto-call sequence (unless duress)
        if (!isDuress) {
            callOrchestrator?.startSequence(contacts, isTestMode = settings.testMode)
        }

        evidenceCoordinator?.startEvidenceCapture()
        dispatchAlertChannels(persistedSession, isDuress, enablePeriodicUpdates, isLevel2 = true)

        persistedSession
    }

    /**
     * Dispatches Fast Call (4 presses) directly to emergency contacts / family members.
     */
    suspend fun startFastCall(isTestMode: Boolean = false) = withContext(dispatcher) {
        val settings = settingsRepository.settingsFlow.first()
        val contacts = contactRepository.getAllContacts().sortedBy { it.priority }
        Log.i(TAG, "Starting Fast Call (4 presses) to ${contacts.size} emergency contacts")
        if (contacts.isNotEmpty()) {
            callOrchestrator?.startSequence(contacts, isTestMode = isTestMode || settings.testMode)
        }
    }

    private suspend fun dispatchAlertChannels(
        session: AlertSession,
        isDuress: Boolean,
        enablePeriodicUpdates: Boolean,
        isLevel2: Boolean
    ) {
        val settings = settingsRepository.settingsFlow.first()
        val contacts = contactRepository.getAllContacts().sortedBy { it.priority }

        // 1. Fetch high-accuracy location with 8s timeout and last-known fallback
        val location = locationTracker.getHighAccuracyLocation(8000L)
        val mapsUrl = location?.toMapsUrl() ?: "https://maps.google.com"
        val trackingUrl = "https://safeguard-app.web.app/t/${session.trackingToken}"

        // Publish live telemetry to Firestore
        if (location != null) {
            val batteryLevel = batteryTracker?.getBatteryPercentage() ?: 100
            val liveSession = LiveTrackingSession(
                token = session.trackingToken,
                lat = location.latitude,
                lng = location.longitude,
                accuracy = location.accuracy ?: 15f,
                speed = location.speed ?: 0f,
                battery = batteryLevel,
                level = if (isLevel2) 2 else 1,
                status = "active",
                userName = settings.userName.ifBlank { "User" },
                startedAt = session.startedAt,
                updatedAt = System.currentTimeMillis()
            )
            scope.launch {
                firestoreTracker?.publishUpdate(session = liveSession)
            }
        }

        val messageBody = if (isDuress) {
            "Duress code used - she may be forced to cancel. Treat this as real danger.\nEMERGENCY! I need help right now.\nLive Location: $mapsUrl\nLive Tracking: $trackingUrl"
        } else if (isLevel2) {
            "${settings.presetL2}\nLive Location: $mapsUrl\nLive Tracking: $trackingUrl"
        } else {
            "${settings.presetL1}\nLive Location: $mapsUrl\nLive Tracking: $trackingUrl"
        }

        // 2. Dispatch simultaneously across all channels (isolated coroutines)
        coroutineScope {
            // SMS Channel to every contact
            contacts.forEach { contact ->
                launch {
                    runCatching {
                        smsSender.sendEmergencySms(
                            sessionId = session.id,
                            contact = contact,
                            messageText = messageBody,
                            simSubId = settings.simSubId,
                            isTestMode = settings.testMode
                        )
                    }.onFailure { e ->
                        Log.w(TAG, "SMS channel exception for ${contact.phone}: ${e.message}")
                    }
                }
            }

            // WhatsApp Channel to primary contact (#1)
            contacts.firstOrNull()?.let { primaryContact ->
                launch {
                    runCatching {
                        whatsAppSender.sendWhatsAppAlert(
                            sessionId = session.id,
                            contact = primaryContact,
                            messageText = messageBody
                        )
                    }.onFailure { e ->
                        Log.w(TAG, "WhatsApp channel exception: ${e.message}")
                    }
                }
            }

            // Telegram Channel if chat IDs are present
            contacts.forEach { contact ->
                contact.telegramChatId?.let { chatId ->
                    launch {
                        runCatching {
                            telegramSender.sendTelegramAlert(
                                sessionId = session.id,
                                chatId = chatId,
                                messageText = messageBody,
                                latitude = location?.latitude,
                                longitude = location?.longitude
                            )
                        }.onFailure { e ->
                            Log.w(TAG, "Telegram channel exception: ${e.message}")
                        }
                    }
                }
            }
        }

        // 3. Periodic fresh updates loop (every 2 minutes fresh SMS, 15s location)
        if (enablePeriodicUpdates) {
            startPeriodicUpdateLoop(session, contacts, settings)
        }
    }

    private fun startPeriodicUpdateLoop(
        session: AlertSession,
        contacts: List<com.safeguard.app.domain.model.Contact>,
        settings: Settings
    ) {
        periodicJob?.cancel()
        periodicJob = scope.launch {
            var counter = 0
            while (isActive && activeSession?.id == session.id && activeSession?.endedAt == null) {
                delay(15000L) // 15 seconds
                counter++

                val freshLoc = locationTracker.getHighAccuracyLocation(5000L)

                // Sync live location and battery to Firestore every 15s
                if (freshLoc != null) {
                    val batteryLevel = batteryTracker?.getBatteryPercentage() ?: 100
                    val liveSession = LiveTrackingSession(
                        token = session.trackingToken,
                        lat = freshLoc.latitude,
                        lng = freshLoc.longitude,
                        accuracy = freshLoc.accuracy ?: 15f,
                        speed = freshLoc.speed ?: 0f,
                        battery = batteryLevel,
                        level = if (session.level == AlertLevel.LEVEL_2) 2 else 1,
                        status = "active",
                        userName = settings.userName.ifBlank { "User" },
                        startedAt = session.startedAt,
                        updatedAt = System.currentTimeMillis()
                    )
                    launch {
                        firestoreTracker?.publishUpdate(session = liveSession)
                    }
                }

                // Every 2 minutes (8 * 15s) send fresh SMS update
                if (counter % 8 == 0 && freshLoc != null) {
                    val updateMsg = "SafeGuard Update: Current location: ${freshLoc.toMapsUrl()}"
                    contacts.forEach { contact ->
                        launch {
                            runCatching {
                                smsSender.sendEmergencySms(
                                    sessionId = session.id,
                                    contact = contact,
                                    messageText = updateMsg,
                                    simSubId = settings.simSubId,
                                    isTestMode = settings.testMode
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    suspend fun cancelAlert(cancelledBy: CancelledBy) = withContext(dispatcher) {
        // Always stop loud siren, strobe, and call sequence immediately
        sirenPlayer?.stopSiren()
        flashlightStrober?.stopStrobe()
        callOrchestrator?.stopSequence()

        val current = activeSession ?: return@withContext
        val settings = settingsRepository.settingsFlow.first()
        val contacts = contactRepository.getAllContacts().sortedBy { it.priority }

        if (cancelledBy == CancelledBy.DURESS) {
            // Duress cancellation: UI & siren stop to fake cancel, but covert SMS is sent
            // and silent background tracking continues.
            Log.w(TAG, "Duress PIN entered! Silently continuing covert tracking.")
            val duressWarning = "Duress code used - she may be forced to cancel. Treat this as real danger."
            contacts.forEach { contact ->
                launch {
                    runCatching {
                        smsSender.sendEmergencySms(
                            sessionId = current.id,
                            contact = contact,
                            messageText = duressWarning,
                            simSubId = settings.simSubId,
                            isTestMode = settings.testMode
                        )
                    }
                }
            }
            val duressSession = current.copy(cancelledBy = CancelledBy.DURESS)
            alertRepository.updateSession(duressSession)
            activeSession = duressSession
        } else {
            // Normal PIN cancellation: stop periodic updates, notify contacts user is safe
            periodicJob?.cancel()
            periodicJob = null
            evidenceCoordinator?.stopEvidenceCapture()

            // Mark session as ended in Firestore
            launch {
                firestoreTracker?.endSession(token = current.trackingToken)
            }

            val safeMessage = "SafeGuard: I am safe now. The emergency alert has been cancelled."
            contacts.forEach { contact ->
                launch {
                    runCatching {
                        smsSender.sendEmergencySms(
                            sessionId = current.id,
                            contact = contact,
                            messageText = safeMessage,
                            simSubId = settings.simSubId,
                            isTestMode = settings.testMode
                        )
                    }
                }
            }

            val endedSession = current.copy(
                endedAt = System.currentTimeMillis(),
                cancelledBy = cancelledBy
            )
            alertRepository.updateSession(endedSession)
            activeSession = null
            Log.i(TAG, "Alert session ${endedSession.id} ended by $cancelledBy")
        }
    }

    private fun generateTrackingToken(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    companion object {
        private const val TAG = "AlertOrchestrator"
    }
}
