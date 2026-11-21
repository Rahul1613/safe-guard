package com.safeguard.app.domain.model

/**
 * Severity level of an alert session.
 */
enum class AlertLevel {
    NONE,
    LEVEL_1,
    FAST_CALL,
    LEVEL_2
}

/**
 * Reason or authorization by which an alert session was terminated.
 */
enum class CancelledBy {
    NONE,
    PIN,
    DURESS,
    TIMEOUT
}

/**
 * Communication channel used to dispatch emergency telemetry and alerts.
 */
enum class ChannelType {
    SMS,
    WHATSAPP,
    TELEGRAM,
    CALL,
    TRACKING
}

/**
 * Delivery status for an alert channel dispatch.
 */
enum class DeliveryStatus {
    QUEUED,
    SENT,
    DELIVERED,
    FAILED
}

/**
 * WhatsApp integration mode.
 */
enum class WhatsAppMode {
    MANUAL,
    AUTO
}
