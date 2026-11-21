package com.safeguard.app.domain.evidence

import com.safeguard.app.data.local.evidence.EncryptedEvidenceStorage
import com.safeguard.app.domain.alert.sender.TelegramSender
import com.safeguard.app.domain.repository.SettingsRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class EvidenceCoordinatorTest {

    private lateinit var audioRecorder: AudioEvidenceRecorder
    private lateinit var photoCapturer: CameraPhotoCapturer
    private lateinit var encryptedStorage: EncryptedEvidenceStorage
    private lateinit var telegramSender: TelegramSender
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var coordinator: EvidenceCoordinator

    @Before
    fun setup() {
        audioRecorder = mockk(relaxed = true)
        photoCapturer = mockk(relaxed = true)
        encryptedStorage = mockk(relaxed = true)
        telegramSender = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)

        coordinator = EvidenceCoordinator(
            audioRecorder = audioRecorder,
            photoCapturer = photoCapturer,
            encryptedStorage = encryptedStorage,
            telegramSender = telegramSender,
            settingsRepository = settingsRepository
        )
    }

    @Test
    fun `startEvidenceCapture triggers both audio and photo capturers`() {
        coordinator.startEvidenceCapture()

        verify(exactly = 1) { audioRecorder.startRecording(any()) }
        verify(exactly = 1) { photoCapturer.startCapture(any()) }
    }

    @Test
    fun `stopEvidenceCapture terminates both capturers`() {
        coordinator.stopEvidenceCapture()

        verify(exactly = 1) { audioRecorder.stopRecording() }
        verify(exactly = 1) { photoCapturer.stopCapture() }
    }

    @Test
    fun `isCapturingEvidence reflects underlying state`() {
        every { audioRecorder.isRecording } returns false
        every { photoCapturer.isCapturing } returns false
        assertFalse(coordinator.isCapturingEvidence)

        every { audioRecorder.isRecording } returns true
        assertTrue(coordinator.isCapturingEvidence)

        every { audioRecorder.isRecording } returns false
        every { photoCapturer.isCapturing } returns true
        assertTrue(coordinator.isCapturingEvidence)
    }
}
