package com.safeguard.app.data.repository

import com.safeguard.app.data.local.preferences.SettingsDataStore
import com.safeguard.app.domain.model.Settings
import com.safeguard.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val settingsDataStore: SettingsDataStore
) : SettingsRepository {

    override val settingsFlow: Flow<Settings> = settingsDataStore.settingsFlow

    override suspend fun updateSettings(settings: Settings) {
        settingsDataStore.updateSettings(settings)
    }

    override suspend fun updatePresetMessages(presetL1: String, presetL2: String) {
        settingsDataStore.updatePresetMessages(presetL1, presetL2)
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        settingsDataStore.setOnboardingCompleted(completed)
    }
}
