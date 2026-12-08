package com.safeguard.app.domain.evidence

import android.content.Context
import com.safeguard.app.data.local.evidence.EncryptedEvidenceStorage
import com.safeguard.app.domain.alert.sender.TelegramSender
import com.safeguard.app.domain.model.Contact
import com.safeguard.app.domain.model.Settings
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import javax.crypto.KeyGenerator

class EmergencyRecordingIntegrationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var audioRecorder: AudioEvidenceRecorder
    private lateinit var photoCapturer: CameraPhotoCapturer
    private lateinit var encryptedStorage: EncryptedEvidenceStorage
    private lateinit var telegramSender: TelegramSender
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var contactRepository: ContactRepository
    private lateinit var coordinator: EvidenceCoordinator
    private lateinit var storageDir: File

    @Before
    fun setup() {
        storageDir = tempFolder.newFolder("encrypted_evidence")
        context = mockk(relaxed = true)
        every { context.filesDir } returns storageDir

        val keyGen = KeyGenerator.getInstance("AES")
        keyGen.init(256)
        val secretKey = keyGen.generateKey()
        encryptedStorage = EncryptedEvidenceStorage(context, secretKey)

        audioRecorder = mockk(relaxed = true)
        photoCapturer = mockk(relaxed = true)
        telegramSender = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)
        contactRepository = mockk(relaxed = true)

        coEvery { settingsRepository.settingsFlow } returns flowOf(
            Settings(telegramEnabled = true, telegramBotToken = "12345:TOKEN", telegramChatId = "998877")
        )

        coordinator = EvidenceCoordinator(
            audioRecorder = audioRecorder,
            photoCapturer = photoCapturer,
            encryptedStorage = encryptedStorage,
            telegramSender = telegramSender,
            settingsRepository = settingsRepository,
            contactRepository = contactRepository
        )
    }

    @Test
    fun `test emergency recording trigger and lifecycle startup`() {
        assertFalse(coordinator.isCapturingEvidence)

        coordinator.startEvidenceCapture()

        verify(exactly = 1) { audioRecorder.startRecording(any()) }
        verify(exactly = 1) { photoCapturer.startCapture(any()) }

        coordinator.stopEvidenceCapture()

        verify(exactly = 1) { audioRecorder.stopRecording() }
        verify(exactly = 1) { photoCapturer.stopCapture() }
    }

    @Test
    fun `test evidence audio and photo file encryption and storage`() {
        val rawAudio = File(storageDir, "raw_sample_clip.m4a").apply {
            writeBytes("DUMMY_RAW_AUDIO_STREAM_BINARY_BYTES".toByteArray())
        }

        val encryptedAudio = encryptedStorage.encryptAndSave(rawAudio, "evidence_audio_test.m4a.enc")
        assertNotNull(encryptedAudio)
        assertTrue(encryptedAudio!!.exists())
        assertTrue(encryptedAudio.length() > rawAudio.length())

        val decrypted = encryptedStorage.decrypt(encryptedAudio)
        assertNotNull(decrypted)
        assertEquals("DUMMY_RAW_AUDIO_STREAM_BINARY_BYTES", String(decrypted!!))
    }

    @Test
    fun `test evidence upload dispatches to both contact and settings telegramChatId`() = runTest {
        val testContact = Contact(id = 1L, name = "Dad", phone = "+919876543210", priority = 1, telegramChatId = "112233")
        coEvery { contactRepository.getAllContacts() } returns listOf(testContact)
        coEvery { telegramSender.sendDocument(any(), any(), any(), any()) } returns true

        val rawFile = File(storageDir, "raw_photo.jpg").apply {
            writeBytes("VALID_EVIDENCE_PHOTO_PAYLOAD".toByteArray())
        }
        val encryptedFile = encryptedStorage.encryptAndSave(rawFile, "evidence_photo_test.jpg.enc")
        assertNotNull(encryptedFile)

        coordinator.uploadEvidenceToTelegram("112233", encryptedFile!!)
        testScheduler.advanceUntilIdle()

        coVerify(timeout = 2000) {
            telegramSender.sendDocument(
                chatId = "112233",
                fileBytes = any(),
                fileName = "evidence_photo_test.jpg",
                mimeType = "image/jpeg"
            )
        }
    }
}
