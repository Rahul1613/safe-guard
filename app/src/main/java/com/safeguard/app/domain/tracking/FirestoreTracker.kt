package com.safeguard.app.domain.tracking

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Service that publishes live GPS updates and telemetry to Firebase Firestore (Spark Plan).
 *
 * Requirements (Spec Section 2.7):
 * - Publishes document to sessions/{token}
 * - Zero external paid APIs; uses Firestore REST API / HTTPS.
 * - Non-blocking: errors or network drops are caught gracefully without impeding SMS or phone calls.
 */
@Singleton
class FirestoreTracker @Inject constructor() {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /**
     * Publishes or updates live tracking coordinates and device telemetry.
     */
    suspend fun publishUpdate(
        projectId: String = DEFAULT_PROJECT_ID,
        session: LiveTrackingSession
    ): Boolean = withContext(Dispatchers.IO) {
        val url = "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents/sessions/${session.token}"

        val jsonBody = buildFirestoreDocumentJson(session)
        val request = Request.Builder()
            .url(url)
            .patch(jsonBody.toRequestBody(jsonMediaType))
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Log.d(TAG, "Successfully published live location update for token: ${session.token}")
                    true
                } else {
                    Log.w(TAG, "Firestore update responded with code ${response.code}: ${response.message}")
                    false
                }
            }
        }.getOrElse { e ->
            Log.w(TAG, "Could not sync live tracking to Firestore (offline or unconfigured): ${e.message}")
            false
        }
    }

    /**
     * Marks the session as ended in Firestore.
     */
    suspend fun endSession(
        projectId: String = DEFAULT_PROJECT_ID,
        token: String
    ): Boolean = withContext(Dispatchers.IO) {
        val url = "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents/sessions/$token?updateMask.fieldPaths=status"

        val jsonBody = """
            {
              "fields": {
                "status": { "stringValue": "ended" }
              }
            }
        """.trimIndent()

        val request = Request.Builder()
            .url(url)
            .patch(jsonBody.toRequestBody(jsonMediaType))
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        }.getOrElse { false }
    }

    private fun buildFirestoreDocumentJson(session: LiveTrackingSession): String {
        val uid = session.ownerUid ?: "anonymous_${session.token.take(8)}"
        val isoTimestamp = java.time.format.DateTimeFormatter.ISO_INSTANT.format(java.time.Instant.ofEpochMilli(session.updatedAt))
        return """
            {
              "fields": {
                "lat": { "doubleValue": ${session.lat} },
                "lng": { "doubleValue": ${session.lng} },
                "accuracy": { "doubleValue": ${session.accuracy} },
                "speed": { "doubleValue": ${session.speed} },
                "battery": { "integerValue": "${session.battery}" },
                "level": { "integerValue": "${session.level}" },
                "status": { "stringValue": "${session.status}" },
                "userName": { "stringValue": "${escapeJson(session.userName)}" },
                "startedAt": { "integerValue": "${session.startedAt}" },
                "updatedAt": { "timestampValue": "$isoTimestamp" },
                "ownerUid": { "stringValue": "$uid" }
              }
            }
        """.trimIndent()
    }

    private fun escapeJson(input: String): String {
        return input.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
    }

    companion object {
        private const val TAG = "FirestoreTracker"
        const val DEFAULT_PROJECT_ID = "safeguard-app"
    }
}
