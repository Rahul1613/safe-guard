package com.safeguard.app.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.safeguard.app.domain.model.Settings
import com.safeguard.app.domain.model.WhatsAppMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "safeguard_settings")

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object PreferencesKeys {
        val PRESET_L1 = stringPreferencesKey("preset_l1")
        val PRESET_L2 = stringPreferencesKey("preset_l2")
        val WINDOW_MS = longPreferencesKey("window_ms")
        val SHAKE_ENABLED = booleanPreferencesKey("shake_enabled")
        val CRASH_DETECTION_ENABLED = booleanPreferencesKey("crash_detection_enabled")
        val SIM_SUB_ID = intPreferencesKey("sim_sub_id")
        val WHATSAPP_MODE = stringPreferencesKey("whatsapp_mode")
        val TELEGRAM_ENABLED = booleanPreferencesKey("telegram_enabled")
        val TELEGRAM_BOT_TOKEN = stringPreferencesKey("telegram_bot_token")
        val TELEGRAM_CHAT_ID = stringPreferencesKey("telegram_chat_id")
        val GOOGLE_DRIVE_ENABLED = booleanPreferencesKey("google_drive_enabled")
        val GOOGLE_DRIVE_UPLOAD_URL = stringPreferencesKey("google_drive_upload_url")
        val GOOGLE_DRIVE_FOLDER_URL = stringPreferencesKey("google_drive_folder_url")
        val TRACKING_ENABLED = booleanPreferencesKey("tracking_enabled")
        val LOW_BATTERY_PERCENT = intPreferencesKey("low_battery_percent")
        val SAFE_NOTIFY_ON_CANCEL = booleanPreferencesKey("safe_notify_on_cancel")
        val LANGUAGE = stringPreferencesKey("language")
        val USER_NAME = stringPreferencesKey("user_name")
        val SILENT_MODE = booleanPreferencesKey("silent_mode")
        val IS_ONBOARDING_COMPLETED = booleanPreferencesKey("is_onboarding_completed")
        val TEST_MODE = booleanPreferencesKey("test_mode")
        val LAST_SELF_TEST_TIMESTAMP = longPreferencesKey("last_self_test_timestamp")
    }

    val settingsFlow: Flow<Settings> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            Settings(
                presetL1 = preferences[PreferencesKeys.PRESET_L1] ?: "I am travelling and feel unsafe. Please track me.",
                presetL2 = preferences[PreferencesKeys.PRESET_L2] ?: "EMERGENCY! I need help right now.",
                windowMs = preferences[PreferencesKeys.WINDOW_MS] ?: 1500L,
                shakeEnabled = preferences[PreferencesKeys.SHAKE_ENABLED] ?: false,
                crashDetectionEnabled = preferences[PreferencesKeys.CRASH_DETECTION_ENABLED] ?: false,
                simSubId = preferences[PreferencesKeys.SIM_SUB_ID] ?: -1,
                whatsappMode = preferences[PreferencesKeys.WHATSAPP_MODE]?.let {
                    runCatching { WhatsAppMode.valueOf(it) }.getOrDefault(WhatsAppMode.MANUAL)
                } ?: WhatsAppMode.MANUAL,
                telegramEnabled = preferences[PreferencesKeys.TELEGRAM_ENABLED] ?: false,
                telegramBotToken = preferences[PreferencesKeys.TELEGRAM_BOT_TOKEN] ?: "",
                telegramChatId = preferences[PreferencesKeys.TELEGRAM_CHAT_ID] ?: "",
                googleDriveEnabled = preferences[PreferencesKeys.GOOGLE_DRIVE_ENABLED] ?: false,
                googleDriveUploadUrl = preferences[PreferencesKeys.GOOGLE_DRIVE_UPLOAD_URL] ?: "",
                googleDriveFolderUrl = preferences[PreferencesKeys.GOOGLE_DRIVE_FOLDER_URL] ?: "",
                trackingEnabled = preferences[PreferencesKeys.TRACKING_ENABLED] ?: true,
                lowBatteryPercent = preferences[PreferencesKeys.LOW_BATTERY_PERCENT] ?: 5,
                safeNotifyOnCancel = preferences[PreferencesKeys.SAFE_NOTIFY_ON_CANCEL] ?: true,
                language = preferences[PreferencesKeys.LANGUAGE] ?: "en",
                userName = preferences[PreferencesKeys.USER_NAME] ?: "User",
                silentMode = preferences[PreferencesKeys.SILENT_MODE] ?: false,
                isOnboardingCompleted = preferences[PreferencesKeys.IS_ONBOARDING_COMPLETED] ?: false,
                testMode = preferences[PreferencesKeys.TEST_MODE] ?: false,
                lastSelfTestTimestamp = preferences[PreferencesKeys.LAST_SELF_TEST_TIMESTAMP] ?: 0L
            )
        }

    suspend fun updateSettings(settings: Settings) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.PRESET_L1] = settings.presetL1
            preferences[PreferencesKeys.PRESET_L2] = settings.presetL2
            preferences[PreferencesKeys.WINDOW_MS] = settings.windowMs
            preferences[PreferencesKeys.SHAKE_ENABLED] = settings.shakeEnabled
            preferences[PreferencesKeys.CRASH_DETECTION_ENABLED] = settings.crashDetectionEnabled
            preferences[PreferencesKeys.SIM_SUB_ID] = settings.simSubId
            preferences[PreferencesKeys.WHATSAPP_MODE] = settings.whatsappMode.name
            preferences[PreferencesKeys.TELEGRAM_ENABLED] = settings.telegramEnabled
            preferences[PreferencesKeys.TELEGRAM_BOT_TOKEN] = settings.telegramBotToken
            preferences[PreferencesKeys.TELEGRAM_CHAT_ID] = settings.telegramChatId
            preferences[PreferencesKeys.GOOGLE_DRIVE_ENABLED] = settings.googleDriveEnabled
            preferences[PreferencesKeys.GOOGLE_DRIVE_UPLOAD_URL] = settings.googleDriveUploadUrl
            preferences[PreferencesKeys.GOOGLE_DRIVE_FOLDER_URL] = settings.googleDriveFolderUrl
            preferences[PreferencesKeys.TRACKING_ENABLED] = settings.trackingEnabled
            preferences[PreferencesKeys.LOW_BATTERY_PERCENT] = settings.lowBatteryPercent
            preferences[PreferencesKeys.SAFE_NOTIFY_ON_CANCEL] = settings.safeNotifyOnCancel
            preferences[PreferencesKeys.LANGUAGE] = settings.language
            preferences[PreferencesKeys.USER_NAME] = settings.userName
            preferences[PreferencesKeys.SILENT_MODE] = settings.silentMode
            preferences[PreferencesKeys.IS_ONBOARDING_COMPLETED] = settings.isOnboardingCompleted
            preferences[PreferencesKeys.TEST_MODE] = settings.testMode
            preferences[PreferencesKeys.LAST_SELF_TEST_TIMESTAMP] = settings.lastSelfTestTimestamp
        }
    }

    suspend fun updatePresetMessages(presetL1: String, presetL2: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.PRESET_L1] = presetL1
            preferences[PreferencesKeys.PRESET_L2] = presetL2
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.IS_ONBOARDING_COMPLETED] = completed
        }
    }
}
