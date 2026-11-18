package com.safeguard.app.domain.model

/**
 * Domain model representing an active or completed emergency alert session.
 */
data class AlertSession(
    val id: Long = 0,
    val level: AlertLevel,
    val startedAt: Long,
    val endedAt: Long? = null,
    val trackingToken: String,
    val cancelledBy: CancelledBy = CancelledBy.NONE
)

/**
 * Result log for a single message or call dispatched through an emergency channel.
 */
data class ChannelResult(
    val id: Long = 0,
    val sessionId: Long,
    val channel: ChannelType,
    val contactId: Long? = null,
    val status: DeliveryStatus,
    val error: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)
