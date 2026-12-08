package com.safeguard.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeguard.app.domain.alert.sender.GoogleDriveSender
import com.safeguard.app.domain.alert.sender.SmsSender
import com.safeguard.app.domain.alert.sender.TelegramSender
import com.safeguard.app.domain.model.Contact
import com.safeguard.app.domain.model.DeliveryStatus
import com.safeguard.app.domain.model.Settings
import com.safeguard.app.domain.model.WhatsAppMode
import com.safeguard.app.domain.pin.PinManager
import com.safeguard.app.domain.pin.PinVerifyResult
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
    private val contactRepository: ContactRepository,
    private val telegramSender: TelegramSender,
    private val googleDriveSender: GoogleDriveSender,
    private val smsSender: SmsSender,
    private val pinManager: PinManager,
    private val evidenceCoordinator: com.safeguard.app.domain.evidence.EvidenceCoordinator,
    private val crashDetectionEngine: com.safeguard.app.domain.sensor.CrashAndFallDetectionEngine,
    private val medicalRepository: com.safeguard.app.data.local.medical.EmergencyMedicalRepository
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

    val contacts: StateFlow<List<Contact>> = contactRepository.getAllContactsFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun addContact(name: String, phone: String, telegramChatId: String?): Boolean {
        if (name.isBlank() || phone.isBlank()) return false
        viewModelScope.launch {
            val count = contactRepository.getContactCount()
            val contact = Contact(
                name = name.trim(),
                phone = phone.trim(),
                priority = count + 1,
                telegramChatId = telegramChatId?.trim()?.ifBlank { null }
            )
            contactRepository.saveContact(contact)
        }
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
            val success = smsSender.sendDirectTestSms(
                phone = contact.phone,
                messageText = msg,
                simSubId = settings.value.simSubId
            )
            onResult(success)
        }
    }

    fun updateSimSubId(subId: Int) {
        viewModelScope.launch {
            settingsRepository.updateSettings(settings.value.copy(simSubId = subId))
        }
    }

    fun isAppLockActive(): Boolean = pinManager.isPinConfigured()

    fun verifyAppLockPin(pin: String): Boolean {
        return pinManager.verifyPin(pin) is PinVerifyResult.SuccessReal
    }

    fun deleteContact(contact: Contact) {
        viewModelScope.launch {
            contactRepository.deleteContact(contact)
            val remaining = contactRepository.getAllContacts().sortedBy { it.priority }
            remaining.forEachIndexed { index, item ->
                if (item.priority != index + 1) {
                    contactRepository.updateContact(item.copy(priority = index + 1))
                }
            }
        }
    }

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

    fun updateTelegramBotToken(token: String) {
        viewModelScope.launch {
            settingsRepository.updateSettings(settings.value.copy(telegramBotToken = token.trim()))
        }
    }

    fun updateTelegramChatId(chatId: String) {
        viewModelScope.launch {
            settingsRepository.updateSettings(settings.value.copy(telegramChatId = chatId.trim()))
        }
    }

    fun sendTestTelegramMessage(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val currentSettings = settings.value
            val token = currentSettings.telegramBotToken.trim()
            val chatId = currentSettings.telegramChatId.trim()
            if (token.isBlank()) {
                onResult(false, "Bot Token is missing. Enter Bot Token first.")
                return@launch
            }
            if (chatId.isBlank()) {
                onResult(false, "Chat ID is missing. Enter Telegram Chat ID first.")
                return@launch
            }
            try {
                val res = telegramSender.sendTelegramAlert(
                    sessionId = 0L,
                    chatId = chatId,
                    messageText = "SafeGuard Test Alert: Telegram integration is working perfectly!"
                )
                if (res.status == DeliveryStatus.SENT) {
                    onResult(true, "Test alert sent to Telegram successfully!")
                } else {
                    onResult(false, res.error ?: "Telegram sending failed")
                }
            } catch (e: Exception) {
                onResult(false, e.message ?: "Unknown error")
            }
        }
    }

    fun toggleGoogleDrive(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateSettings(settings.value.copy(googleDriveEnabled = enabled))
        }
    }

    fun updateGoogleDriveUploadUrl(url: String) {
        viewModelScope.launch {
            settingsRepository.updateSettings(settings.value.copy(googleDriveUploadUrl = url.trim()))
        }
    }

    fun updateGoogleDriveFolderUrl(url: String) {
        viewModelScope.launch {
            settingsRepository.updateSettings(settings.value.copy(googleDriveFolderUrl = url.trim()))
        }
    }

    fun sendTestGoogleDriveUpload(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = googleDriveSender.testConnection(settings.value.googleDriveUploadUrl)
            onResult(result.first, result.second)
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

    val isCrashDetectionActive: StateFlow<Boolean> = crashDetectionEngine.isMonitoring

    val medicalProfile: StateFlow<com.safeguard.app.domain.model.EmergencyMedicalProfile> =
        medicalRepository.medicalProfileFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = com.safeguard.app.domain.model.EmergencyMedicalProfile()
        )

    fun toggleCrashDetection(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateSettings(settings.value.copy(crashDetectionEnabled = enabled))
        }
        if (enabled) crashDetectionEngine.startMonitoring() else crashDetectionEngine.stopMonitoring()
    }

    fun saveMedicalProfile(profile: com.safeguard.app.domain.model.EmergencyMedicalProfile) {
        viewModelScope.launch {
            medicalRepository.saveMedicalProfile(profile)
        }
    }

    fun clearAllEvidence(): Int {
        return evidenceCoordinator.clearAllEvidence()
    }
}
