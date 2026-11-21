package com.safeguard.app.domain.alert

import android.util.Log
import com.safeguard.app.data.local.location.GeoPoint
import com.safeguard.app.data.local.location.LocationTracker
import com.safeguard.app.domain.alert.sender.SmsSender
import com.safeguard.app.domain.alert.sender.TelegramSender
import com.safeguard.app.domain.alert.sender.WhatsAppSender
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.domain.model.AlertSession
import com.safeguard.app.domain.model.CancelledBy
import com.safeguard.app.domain.model.Settings
import com.safeguard.app.domain.repository.AlertRepository
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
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
    private val dispatcher: CoroutineDispatcher
) {
    @Inject
    constructor(
        contactRepository: ContactRepository,
        alertRepository: AlertRepository,
        settingsRepository: SettingsRepository,
        locationTracker: LocationTracker,
        smsSender: SmsSender,
        whatsAppSender: WhatsAppSender,
        telegramSender: TelegramSender
    ) : this(
        contactRepository,
        alertRepository,
        settingsRepository,
        locationTracker,
        smsSender,
        whatsAppSender,
        telegramSender,
        Dispatchers.IO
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

        dispatchAlertChannels(persistedSession, isDuress, enablePeriodicUpdates)

        persistedSession
    }

    private suspend fun dispatchAlertChannels(
        session: AlertSession,
        isDuress: Boolean,
        enablePeriodicUpdates: Boolean
    ) {
        val settings = settingsRepository.settingsFlow.first()
        val contacts = contactRepository.getAllContacts().sortedBy { it.priority }

        // 1. Fetch high-accuracy location with 8s timeout and last-known fallback
        val location = locationTracker.getHighAccuracyLocation(8000L)
        val mapsUrl = location?.toMapsUrl() ?: "https://maps.google.com"
        val trackingUrl = "https://safeguard-app.web.app/t/${session.trackingToken}"

        val messageBody = if (isDuress) {
            "Duress code used - she may be forced to cancel. Treat this as real danger.\nLive Location: $mapsUrl\nLive Tracking: $trackingUrl"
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

    suspend fun cancelAlert(cancelledBy: CancelledBy) {
        periodicJob?.cancel()
        periodicJob = null
        val current = activeSession ?: return
        val endedSession = current.copy(
            endedAt = System.currentTimeMillis(),
            cancelledBy = cancelledBy
        )
        alertRepository.updateSession(endedSession)
        activeSession = null
        Log.i(TAG, "Alert session ${endedSession.id} ended by $cancelledBy")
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
