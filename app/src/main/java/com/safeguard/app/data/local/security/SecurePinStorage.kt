package com.safeguard.app.data.local.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

interface PinStorage {
    fun getSalt(): String?
    fun saveSalt(saltBase64: String)
    fun getRealPinHash(): String?
    fun saveRealPinHash(hashBase64: String)
    fun getDuressPinHash(): String?
    fun saveDuressPinHash(hashBase64: String)
    fun isPinConfigured(): Boolean
    fun getFailedAttempts(): Int = 0
    fun saveFailedAttempts(count: Int) {}
    fun getLockoutUntil(): Long = 0L
    fun saveLockoutUntil(timestampMs: Long) {}
    fun clear()
}

@Singleton
class SecurePinStorage @Inject constructor(
    @ApplicationContext private val context: Context
) : PinStorage {

    private val prefs: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "safeguard_secure_pin_store_enc",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            Log.e(TAG, "EncryptedSharedPreferences unavailable, falling back to private prefs: ${e.message}")
            context.getSharedPreferences("safeguard_secure_pin_store", Context.MODE_PRIVATE)
        }
    }

    override fun getSalt(): String? = prefs.getString(KEY_SALT, null)

    override fun saveSalt(saltBase64: String) {
        prefs.edit().putString(KEY_SALT, saltBase64).commit()
    }

    override fun getRealPinHash(): String? = prefs.getString(KEY_REAL_HASH, null)

    override fun saveRealPinHash(hashBase64: String) {
        prefs.edit().putString(KEY_REAL_HASH, hashBase64).commit()
    }

    override fun getDuressPinHash(): String? = prefs.getString(KEY_DURESS_HASH, null)

    override fun saveDuressPinHash(hashBase64: String) {
        prefs.edit().putString(KEY_DURESS_HASH, hashBase64).commit()
    }

    override fun isPinConfigured(): Boolean {
        return getSalt() != null && getRealPinHash() != null && getDuressPinHash() != null
    }

    override fun getFailedAttempts(): Int = prefs.getInt(KEY_FAILED_ATTEMPTS, 0)

    override fun saveFailedAttempts(count: Int) {
        prefs.edit().putInt(KEY_FAILED_ATTEMPTS, count).commit()
    }

    override fun getLockoutUntil(): Long = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)

    override fun saveLockoutUntil(timestampMs: Long) {
        prefs.edit().putLong(KEY_LOCKOUT_UNTIL, timestampMs).commit()
    }

    override fun clear() {
        prefs.edit().clear().commit()
    }

    companion object {
        private const val TAG = "SecurePinStorage"
        private const val KEY_SALT = "pin_salt_b64"
        private const val KEY_REAL_HASH = "pin_real_hash_b64"
        private const val KEY_DURESS_HASH = "pin_duress_hash_b64"
        private const val KEY_FAILED_ATTEMPTS = "pin_failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "pin_lockout_until"
    }
}
