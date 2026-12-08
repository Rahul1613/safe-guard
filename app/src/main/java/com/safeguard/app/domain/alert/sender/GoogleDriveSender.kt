package com.safeguard.app.domain.alert.sender

import android.util.Base64
import android.util.Log
import com.safeguard.app.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Dispatches encrypted emergency evidence (audio clips and photos) directly to a user's
 * Google Drive folder via a lightweight Google Apps Script Webhook / Web App endpoint.
 */
@Singleton
class GoogleDriveSender(
    private val settingsRepository: SettingsRepository? = null,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    @Inject
    constructor(settingsRepository: SettingsRepository) : this(
        settingsRepository = settingsRepository,
        httpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    )
    var customUploadUrl: String? = null

    suspend fun getEffectiveUploadUrl(): String? {
        if (!customUploadUrl.isNullOrBlank()) return customUploadUrl
        return settingsRepository?.settingsFlow?.first()?.googleDriveUploadUrl?.ifBlank { null }
    }

    /**
     * Uploads an evidence file (audio .m4a or photo .jpg) to Google Drive.
     * Returns true if Google Drive acknowledged receipt and created the file.
     */
    suspend fun uploadEvidence(
        fileBytes: ByteArray,
        fileName: String,
        mimeType: String
    ): Boolean = withContext(Dispatchers.IO) {
        val uploadUrl = getEffectiveUploadUrl()
        if (uploadUrl.isNullOrBlank()) {
            Log.w(TAG, "Google Drive upload skipped: No upload URL configured.")
            return@withContext false
        }

        try {
            val base64Data = Base64.encodeToString(fileBytes, Base64.NO_WRAP)
            val jsonPayload = JSONObject().apply {
                put("filename", fileName)
                put("mimetype", mimeType)
                put("data", base64Data)
            }.toString()

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = jsonPayload.toRequestBody(mediaType)

            val cleanUrl = uploadUrl.trim()
            if (!cleanUrl.startsWith("https://", ignoreCase = true)) {
                Log.e(TAG, "Refusing insecure Google Drive upload URL (HTTPS required)")
                return@withContext false
            }

            val request = Request.Builder()
                .url(cleanUrl)
                .post(requestBody)
                .build()

            httpClient.newCall(request).execute().use { response ->
                val contentType = response.header("Content-Type") ?: ""
                val responseBody = response.body?.string() ?: ""
                val isHtmlErrorPage = contentType.contains("text/html", ignoreCase = true) ||
                    responseBody.trimStart().startsWith("<!DOCTYPE", ignoreCase = true) ||
                    responseBody.trimStart().startsWith("<html", ignoreCase = true)

                if (response.isSuccessful && !isHtmlErrorPage) {
                    Log.i(TAG, "Google Drive upload successful for $fileName. Response: $responseBody")
                    true
                } else {
                    Log.e(TAG, "Google Drive upload failed (HTTP ${response.code}, html=$isHtmlErrorPage): ${responseBody.take(200)}")
                    false
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception uploading evidence to Google Drive: ${e.message}", e)
            false
        }
    }

    /**
     * Sends a small test document to verify that the Google Drive webhook is valid and working.
     */
    suspend fun testConnection(targetUrl: String? = null): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val url = targetUrl?.ifBlank { null } ?: getEffectiveUploadUrl()
        if (url.isNullOrBlank()) {
            return@withContext Pair(false, "Google Drive upload URL is missing. Please enter the script URL.")
        }

        try {
            val testBytes = "SafeGuard Emergency Alert Test File - Google Drive Integration Active".toByteArray()
            val base64Data = Base64.encodeToString(testBytes, Base64.NO_WRAP)
            val jsonPayload = JSONObject().apply {
                put("filename", "safeguard_test_connection.txt")
                put("mimetype", "text/plain")
                put("data", base64Data)
            }.toString()

            val cleanUrl = url.trim()
            if (!cleanUrl.startsWith("https://", ignoreCase = true)) {
                return@withContext Pair(false, "Google Drive webhook URL must start with https://")
            }

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val request = Request.Builder()
                .url(cleanUrl)
                .post(jsonPayload.toRequestBody(mediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val contentType = response.header("Content-Type") ?: ""
                val body = response.body?.string() ?: ""
                val isHtmlErrorPage = contentType.contains("text/html", ignoreCase = true) ||
                    body.trimStart().startsWith("<!DOCTYPE", ignoreCase = true) ||
                    body.trimStart().startsWith("<html", ignoreCase = true)

                if (response.isSuccessful && !isHtmlErrorPage) {
                    Pair(true, "Google Drive connected successfully! Test file uploaded to your folder.")
                } else if (isHtmlErrorPage) {
                    Pair(false, "Google Apps Script returned an HTML login/error page. Ensure script deployment access is set to 'Anyone'.")
                } else {
                    Pair(false, "Google Drive error (HTTP ${response.code}): ${body.take(200)}")
                }
            }
        } catch (e: Exception) {
            Pair(false, "Connection error: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "GoogleDriveSender"
    }
}
