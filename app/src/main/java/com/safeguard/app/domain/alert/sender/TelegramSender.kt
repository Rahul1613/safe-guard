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

        val cleanToken = token.trim().removePrefix("https://api.telegram.org/bot").removePrefix("bot")
        val cleanChatId = chatId.trim()

        try {
            // 1. Send Message (plain text so URL params like '&' do not break entity parser)
            val messageUrl = "https://api.telegram.org/bot$cleanToken/sendMessage"
            val formBody = FormBody.Builder()
                .add("chat_id", cleanChatId)
                .add("text", messageText)
                .build()

            val request = Request.Builder()
                .url(messageUrl)
                .post(formBody)
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string() ?: ""
                    Log.e(TAG, "Telegram API error for chat $cleanChatId: HTTP ${response.code}: $errBody")
                    val friendlyError = when {
                        response.code == 403 || errBody.contains("bot can't initiate conversation", ignoreCase = true) ->
                            "Telegram bot cannot message you yet. Open your bot in Telegram and tap START first."
                        response.code == 400 && errBody.contains("chat not found", ignoreCase = true) ->
                            "Telegram chat ID not found. Verify Chat ID or open your bot and tap START."
                        response.code == 401 || response.code == 404 ->
                            "Invalid Telegram Bot Token. Please check your token from @BotFather."
                        else -> "Telegram HTTP ${response.code}: $errBody"
                    }
                    throw Exception(friendlyError)
                }
            }

            // 2. If coordinates are available, send location as well
            if (latitude != null && longitude != null) {
                val locUrl = "https://api.telegram.org/bot$cleanToken/sendLocation"
                val locBody = FormBody.Builder()
                    .add("chat_id", cleanChatId)
                    .add("latitude", latitude.toString())
                    .add("longitude", longitude.toString())
                    .build()

                val locRequest = Request.Builder().url(locUrl).post(locBody).build()
                httpClient.newCall(locRequest).execute().use { locResponse ->
                    if (!locResponse.isSuccessful) {
                        Log.w(TAG, "Telegram sendLocation failed: HTTP ${locResponse.code}")
                    }
                }
            }

            Log.i(TAG, "Telegram alert dispatched successfully to chat $cleanChatId")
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
        val rawToken = getEffectiveBotToken() ?: return@withContext false
        val cleanToken = rawToken.trim().removePrefix("https://api.telegram.org/bot").removePrefix("bot")
        val cleanChatId = chatId.trim()
        try {
            val url = "https://api.telegram.org/bot$cleanToken/sendDocument"
            val requestBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", cleanChatId)
                .addFormDataPart(
                    "document",
                    fileName,
                    fileBytes.toRequestBody(mimeType.toMediaTypeOrNull())
                )
                .build()

            val request = Request.Builder().url(url).post(requestBody).build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val err = response.body?.string()
                    Log.e(TAG, "Telegram sendDocument error: HTTP ${response.code}: $err")
                }
                response.isSuccessful
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to upload document to Telegram: ${e.message}")
            false
        }
    }

    companion object {
        private const val TAG = "TelegramSender"
    }
}
