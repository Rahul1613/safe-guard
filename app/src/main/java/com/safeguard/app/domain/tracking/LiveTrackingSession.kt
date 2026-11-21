package com.safeguard.app.domain.tracking

/**
 * Data payload published to Firebase Firestore for the live web tracking client.
 *
 * Requirements (Spec Section 2.7):
 * - sessions/{token}
 * - lat, lng, accuracy, speed, battery, level (1 or 2), status ('active' | 'ended'),
 *   updatedAt, userName, startedAt, ownerUid.
 */
data class LiveTrackingSession(
    val token: String,
    val lat: Double,
    val lng: Double,
    val accuracy: Float,
    val speed: Float,
    val battery: Int,
    val level: Int,
    val status: String,
    val userName: String,
    val startedAt: Long,
    val updatedAt: Long,
    val ownerUid: String? = null
)
