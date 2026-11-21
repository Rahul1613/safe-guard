package com.safeguard.app.domain.evidence

import android.util.Log
import com.safeguard.app.data.local.evidence.EncryptedEvidenceStorage
import com.safeguard.app.domain.alert.sender.TelegramSender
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
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    @Inject
    constructor(
        audioRecorder: AudioEvidenceRecorder,
        photoCapturer: CameraPhotoCapturer,
        encryptedStorage: EncryptedEvidenceStorage,
        telegramSender: TelegramSender,
        settingsRepository: SettingsRepository
    ) : this(
        audioRecorder,
        photoCapturer,
        encryptedStorage,
        telegramSender,
        settingsRepository,
        Dispatchers.IO
    )
    private val scope = CoroutineScope(dispatcher + SupervisorJob())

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
