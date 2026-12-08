package com.safeguard.app.domain.model

/**
 * Emergency contact entity representing a trusted person to notify during an alert.
 *
 * @param id Unique identifier in the local database.
 * @param name Display name of the contact.
 * @param phone Phone number for SMS and emergency voice calls.
 * @param priority Priority order (1 = highest priority, dialed first).
 * @param telegramChatId Optional Telegram chat ID for automated Telegram bot alerts.
 * @param createdAt Epoch timestamp when the contact was added.
 */
data class Contact(
    val id: Long = 0,
    val name: String,
    val phone: String,
    val priority: Int,
    val telegramChatId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val isVerified: Boolean = false
)
