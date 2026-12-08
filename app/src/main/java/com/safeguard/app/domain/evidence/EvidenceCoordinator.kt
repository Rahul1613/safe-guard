package com.safeguard.app.domain.evidence

import android.util.Log
import com.safeguard.app.data.local.evidence.EncryptedEvidenceStorage
import com.safeguard.app.domain.alert.sender.GoogleDriveSender
import com.safeguard.app.domain.alert.sender.TelegramSender
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates audio clip recording and silent camera photo capture during
 * emergencies, with hardware-backed encryption and optional secure backup.
 */
@Singleton
class EvidenceCoordinator(
    private val audioRecorder: AudioEvidenceRecorder,
    private val photoCapturer: CameraPhotoCapturer,
    private val encryptedStorage: EncryptedEvidenceStorage,
    private val telegramSender: TelegramSender,
    private val settingsRepository: SettingsRepository,
    private val contactRepository: ContactRepository? = null,
    private val googleDriveSender: GoogleDriveSender? = null,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    @Inject
    constructor(
        audioRecorder: AudioEvidenceRecorder,
        photoCapturer: CameraPhotoCapturer,
        encryptedStorage: EncryptedEvidenceStorage,
        telegramSender: TelegramSender,
        settingsRepository: SettingsRepository,
        contactRepository: ContactRepository,
        googleDriveSender: GoogleDriveSender
    ) : this(
        audioRecorder,
        photoCapturer,
        encryptedStorage,
        telegramSender,
        settingsRepository,
        contactRepository,
        googleDriveSender,
        Dispatchers.IO
    )
    private val scope = CoroutineScope(dispatcher + SupervisorJob())

    init {
        photoCapturer.onEvidenceFileReady = { file ->
            autoDispatchEvidence(file)
        }
        audioRecorder.onEvidenceFileReady = { file ->
            autoDispatchEvidence(file)
        }
    }

    private fun autoDispatchEvidence(file: File) {
        scope.launch {
            val settings = settingsRepository.settingsFlow.first()
            if (!settings.telegramEnabled && !settings.googleDriveEnabled) return@launch

            val decryptedBytes = encryptedStorage.decrypt(file) ?: return@launch
            val isAudio = file.name.contains("audio")
            val mimeType = if (isAudio) "audio/mp4" else "image/jpeg"
            val cleanName = file.name.removeSuffix(".enc")

            // 1. Google Drive Upload
            if (settings.googleDriveEnabled && googleDriveSender != null) {
                launch {
                    val driveSuccess = googleDriveSender.uploadEvidence(
                        fileBytes = decryptedBytes,
                        fileName = cleanName,
                        mimeType = mimeType
                    )
                    Log.i(TAG, "Auto-uploaded evidence $cleanName to Google Drive: success=$driveSuccess")
                }
            }

            // 2. Telegram Upload
            if (settings.telegramEnabled) {
                val chatIds = (contactRepository?.getAllContacts()?.mapNotNull { it.telegramChatId } ?: emptyList()) +
                    listOfNotNull(settings.telegramChatId.takeIf { it.isNotBlank() })
                val targetChatIds = chatIds.distinct()
                if (targetChatIds.isNotEmpty()) {
                    targetChatIds.forEach { chatId ->
                        launch {
                            val sent = telegramSender.sendDocument(
                                chatId = chatId,
                                fileBytes = decryptedBytes,
                                fileName = cleanName,
                                mimeType = mimeType
                            )
                            Log.i(TAG, "Auto-sent evidence $cleanName to Telegram chat $chatId: success=$sent")
                        }
                    }
                }
            }
        }
    }

    val isCapturingEvidence: Boolean
        get() = audioRecorder.isRecording || photoCapturer.isCapturing

    fun startEvidenceCapture() {
        Log.i(TAG, "Initiating multi-modal evidence capture session (Audio + Photos).")
        audioRecorder.startRecording()
        photoCapturer.startCapture()
    }

    fun stopEvidenceCapture() {
        Log.i(TAG, "Terminating evidence capture session.")
        audioRecorder.stopRecording()
        photoCapturer.stopCapture()
    }

    fun getEvidenceFiles(): List<File> {
        return encryptedStorage.getAllEvidenceFiles()
    }

    fun decryptEvidence(file: File): ByteArray? {
        return encryptedStorage.decrypt(file)
    }

    fun deleteEvidenceFile(file: File): Boolean {
        return encryptedStorage.deleteEvidenceFile(file)
    }

    fun clearAllEvidence(): Int {
        return encryptedStorage.deleteAllEvidence()
    }

    fun uploadEvidenceToTelegram(chatId: String, encryptedFile: File) {
        scope.launch {
            val settings = settingsRepository.settingsFlow.first()
            if (!settings.telegramEnabled) return@launch

            val decryptedBytes = encryptedStorage.decrypt(encryptedFile) ?: return@launch
            val isAudio = encryptedFile.name.contains("audio")
            val mimeType = if (isAudio) "audio/mp4" else "image/jpeg"
            val cleanName = encryptedFile.name.removeSuffix(".enc")

            telegramSender.sendDocument(
                chatId = chatId,
                fileBytes = decryptedBytes,
                fileName = cleanName,
                mimeType = mimeType
            )
        }
    }

    companion object {
        private const val TAG = "EvidenceCoordinator"
    }
}
