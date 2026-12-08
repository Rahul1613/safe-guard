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

    @Volatile
    private var cachedIdToken: String? = null
    @Volatile
    private var cachedUid: String? = null
    @Volatile
    private var tokenExpiresAtMs: Long = 0L

    private fun ensureAnonymousAuth(): Pair<String, String>? {
        val now = System.currentTimeMillis()
        val existingToken = cachedIdToken
        val existingUid = cachedUid
        if (existingToken != null && existingUid != null && now < tokenExpiresAtMs - 60_000L) {
            return existingToken to existingUid
        }

        return runCatching {
            val authUrl = "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=${com.safeguard.app.BuildConfig.FIREBASE_API_KEY}"
            val req = Request.Builder()
                .url(authUrl)
                .post("{\"returnSecureToken\":true}".toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "Firebase Anonymous Auth failed: HTTP ${resp.code}")
                    return@runCatching null
                }
                val body = resp.body?.string() ?: return@runCatching null
                val json = org.json.JSONObject(body)
                val token = json.optString("idToken")
                val uid = json.optString("localId")
                val expiresInSec = json.optString("expiresIn", "3600").toLongOrNull() ?: 3600L
                if (token.isNotBlank() && uid.isNotBlank()) {
                    cachedIdToken = token
                    cachedUid = uid
                    tokenExpiresAtMs = now + (expiresInSec * 1000L)
                    token to uid
                } else null
            }
        }.getOrNull()
    }

    /**
     * Publishes or updates live tracking coordinates and device telemetry.
     */
    suspend fun publishUpdate(
        projectId: String = DEFAULT_PROJECT_ID,
        session: LiveTrackingSession
    ): Boolean = withContext(Dispatchers.IO) {
        val auth = ensureAnonymousAuth() ?: run {
            Log.w(TAG, "Skipping Firestore publish: Anonymous Auth unavailable (offline or disabled).")
            return@withContext false
        }
        val (idToken, uid) = auth
        val url = "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents/sessions/${session.token}"

        val jsonBody = buildFirestoreDocumentJson(session, uid)
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $idToken")
            .patch(jsonBody.toRequestBody(jsonMediaType))
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Log.d(TAG, "Successfully published live location update for token: ${session.token}")
                    true
                } else {
                    if (response.code == 401 || response.code == 403) {
                        cachedIdToken = null
                    }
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
        val auth = ensureAnonymousAuth() ?: return@withContext false
        val (idToken, _) = auth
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
            .addHeader("Authorization", "Bearer $idToken")
            .patch(jsonBody.toRequestBody(jsonMediaType))
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        }.getOrElse { false }
    }

    private fun buildFirestoreDocumentJson(session: LiveTrackingSession, authenticatedUid: String): String {
        val uid = escapeJson(authenticatedUid)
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
                "status": { "stringValue": "${escapeJson(session.status)}" },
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
        const val DEFAULT_PROJECT_ID = "safeguard-690f2"
    }
}
