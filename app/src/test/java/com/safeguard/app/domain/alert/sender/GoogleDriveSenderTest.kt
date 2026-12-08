package com.safeguard.app.domain.alert.sender

import com.safeguard.app.domain.model.Settings
import com.safeguard.app.domain.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GoogleDriveSenderTest {

    private lateinit var settingsRepository: SettingsRepository
    private lateinit var httpClient: OkHttpClient
    private lateinit var mockCall: Call
    private lateinit var googleDriveSender: GoogleDriveSender

    @Before
    fun setup() {
        settingsRepository = mockk(relaxed = true)
        httpClient = mockk(relaxed = true)
        mockCall = mockk(relaxed = true)

        googleDriveSender = GoogleDriveSender(
            settingsRepository = settingsRepository,
            httpClient = httpClient
        )
    }

    @Test
    fun `test uploadEvidence returns false when upload URL is not configured`() = runTest {
        coEvery { settingsRepository.settingsFlow } returns flowOf(Settings(googleDriveUploadUrl = ""))

        val success = googleDriveSender.uploadEvidence(
            fileBytes = "sample_audio_stream".toByteArray(),
            fileName = "evidence_audio_1.m4a",
            mimeType = "audio/mp4"
        )

        assertFalse(success)
    }

    @Test
    fun `test uploadEvidence succeeds on HTTP 200`() = runTest {
        coEvery { settingsRepository.settingsFlow } returns flowOf(
            Settings(googleDriveUploadUrl = "https://script.google.com/macros/s/TEST/exec")
        )

        val successResponse = Response.Builder()
            .request(Request.Builder().url("https://script.google.com/macros/s/TEST/exec").build())
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body("{\"status\":\"success\",\"fileId\":\"12345\"}".toResponseBody("application/json".toMediaTypeOrNull()))
            .build()

        coEvery { httpClient.newCall(any()) } returns mockCall
        coEvery { mockCall.execute() } returns successResponse

        val success = googleDriveSender.uploadEvidence(
            fileBytes = "sample_audio_stream".toByteArray(),
            fileName = "evidence_audio_1.m4a",
            mimeType = "audio/mp4"
        )

        assertTrue(success)
    }

    @Test
    fun `test testConnection returns error when URL is blank`() = runTest {
        coEvery { settingsRepository.settingsFlow } returns flowOf(Settings(googleDriveUploadUrl = ""))

        val (success, message) = googleDriveSender.testConnection("")

        assertFalse(success)
        assertTrue(message.contains("missing"))
    }

    @Test
    fun `test testConnection succeeds on HTTP 200`() = runTest {
        val successResponse = Response.Builder()
            .request(Request.Builder().url("https://script.google.com/macros/s/TEST/exec").build())
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body("{\"status\":\"success\"}".toResponseBody("application/json".toMediaTypeOrNull()))
            .build()

        coEvery { httpClient.newCall(any()) } returns mockCall
        coEvery { mockCall.execute() } returns successResponse

        val (success, message) = googleDriveSender.testConnection("https://script.google.com/macros/s/TEST/exec")

        assertTrue(success)
        assertTrue(message.contains("connected successfully"))
    }
}
