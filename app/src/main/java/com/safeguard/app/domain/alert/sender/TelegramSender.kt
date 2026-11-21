package com.safeguard.app.domain.alert.sender

import android.util.Log
import com.safeguard.app.domain.model.ChannelResult
import com.safeguard.app.domain.model.ChannelType
import com.safeguard.app.domain.model.DeliveryStatus
import com.safeguard.app.domain.repository.AlertRepository
import com.safeguard.app.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TelegramSender @Inject constructor(
    private val alertRepository: AlertRepository,
    private val settingsRepository: SettingsRepository? = null
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    // Configured token (can be injected via BuildConfig or Settings)
    var botToken: String? = null

    suspend fun getEffectiveBotToken(): String? {
        if (!botToken.isNullOrBlank()) return botToken
        return settingsRepository?.settingsFlow?.first()?.telegramBotToken?.ifBlank { null }
    }

    suspend fun sendTelegramAlert(
        sessionId: Long,
        chatId: String,
        messageText: String,
        latitude: Double? = null,
        longitude: Double? = null
    ): ChannelResult = withContext(Dispatchers.IO) {
        val initialResult = ChannelResult(
            sessionId = sessionId,
            channel = ChannelType.TELEGRAM,
            status = DeliveryStatus.QUEUED
        )
        val resultId = alertRepository.logChannelResult(initialResult)

        val token = getEffectiveBotToken()
        if (token.isNullOrBlank()) {
            val skippedResult = initialResult.copy(
                id = resultId,
                status = DeliveryStatus.FAILED,
                error = "Telegram bot token is not configured"
            )
            alertRepository.updateChannelResult(skippedResult)
            return@withContext skippedResult
        }

        try {
            // 1. Send Message
            val messageUrl = "https://api.telegram.org/bot$token/sendMessage"
            val formBody = FormBody.Builder()
                .add("chat_id", chatId)
                .add("text", messageText)
                .add("parse_mode", "HTML")
                .build()

            val request = Request.Builder()
                .url(messageUrl)
                .post(formBody)
                .build()

            val response = httpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                val errBody = response.body?.string()
                throw Exception("HTTP ${response.code}: $errBody")
            }

            // 2. If coordinates are available, send location as well
            if (latitude != null && longitude != null) {
                val locUrl = "https://api.telegram.org/bot$token/sendLocation"
                val locBody = FormBody.Builder()
                    .add("chat_id", chatId)
                    .add("latitude", latitude.toString())
                    .add("longitude", longitude.toString())
                    .build()

                val locRequest = Request.Builder().url(locUrl).post(locBody).build()
                httpClient.newCall(locRequest).execute()
            }

            Log.i(TAG, "Telegram alert dispatched successfully to chat $chatId")
            val successResult = initialResult.copy(id = resultId, status = DeliveryStatus.SENT)
            alertRepository.updateChannelResult(successResult)
            successResult
        } catch (e: Exception) {
            Log.w(TAG, "Telegram dispatch failed: ${e.message}")
            val failedResult = initialResult.copy(
                id = resultId,
                status = DeliveryStatus.FAILED,
                error = e.message
            )
            alertRepository.updateChannelResult(failedResult)
            failedResult
        }
    }

    suspend fun sendDocument(
        chatId: String,
        fileBytes: ByteArray,
        fileName: String,
        mimeType: String
    ): Boolean = withContext(Dispatchers.IO) {
        val token = getEffectiveBotToken() ?: return@withContext false
        try {
            val url = "https://api.telegram.org/bot$token/sendDocument"
            val requestBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", chatId)
                .addFormDataPart(
                    "document",
                    fileName,
                    fileBytes.toRequestBody(mimeType.toMediaTypeOrNull())
                )
                .build()

            val request = Request.Builder().url(url).post(requestBody).build()
            val response = httpClient.newCall(request).execute()
            response.isSuccessful
        } catch (e: Exception) {
            Log.w(TAG, "Failed to upload document to Telegram: ${e.message}")
            false
        }
    }

    companion object {
        private const val TAG = "TelegramSender"
    }
}
