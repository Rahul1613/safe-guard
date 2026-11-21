package com.safeguard.app.domain.model

/**
 * Domain model representing user-configurable application preferences.
 */
data class Settings(
    val presetL1: String = "I am travelling and feel unsafe. Please track me.",
    val presetL2: String = "EMERGENCY! I need help right now.",
    val windowMs: Long = 1500L,
    val shakeEnabled: Boolean = false,
    val simSubId: Int = -1,
    val whatsappMode: WhatsAppMode = WhatsAppMode.MANUAL,
    val telegramEnabled: Boolean = false,
    val telegramBotToken: String = "",
    val trackingEnabled: Boolean = true,
    val lowBatteryPercent: Int = 5,
    val safeNotifyOnCancel: Boolean = true,
    val language: String = "en",
    val userName: String = "User",
    val silentMode: Boolean = false,
    val isOnboardingCompleted: Boolean = false,
    val testMode: Boolean = false
)
