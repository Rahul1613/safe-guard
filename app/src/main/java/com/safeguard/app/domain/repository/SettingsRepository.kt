package com.safeguard.app.domain.repository

import com.safeguard.app.domain.model.Settings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settingsFlow: Flow<Settings>
    suspend fun updateSettings(settings: Settings)
    suspend fun updatePresetMessages(presetL1: String, presetL2: String)
    suspend fun setOnboardingCompleted(completed: Boolean)
}
