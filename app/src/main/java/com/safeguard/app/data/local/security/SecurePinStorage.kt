package com.safeguard.app.data.local.security

import android.content.Context
import android.content.SharedPreferences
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
    fun clear()
}

@Singleton
class SecurePinStorage @Inject constructor(
    @ApplicationContext private val context: Context
) : PinStorage {

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences("safeguard_secure_pin_store", Context.MODE_PRIVATE)
    }

    override fun getSalt(): String? = prefs.getString(KEY_SALT, null)

    override fun saveSalt(saltBase64: String) {
        prefs.edit().putString(KEY_SALT, saltBase64).apply()
    }

    override fun getRealPinHash(): String? = prefs.getString(KEY_REAL_HASH, null)

    override fun saveRealPinHash(hashBase64: String) {
        prefs.edit().putString(KEY_REAL_HASH, hashBase64).apply()
    }

    override fun getDuressPinHash(): String? = prefs.getString(KEY_DURESS_HASH, null)

    override fun saveDuressPinHash(hashBase64: String) {
        prefs.edit().putString(KEY_DURESS_HASH, hashBase64).apply()
    }

    override fun isPinConfigured(): Boolean {
        return getSalt() != null && getRealPinHash() != null && getDuressPinHash() != null
    }

    override fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val KEY_SALT = "pin_salt_b64"
        private const val KEY_REAL_HASH = "pin_real_hash_b64"
        private const val KEY_DURESS_HASH = "pin_duress_hash_b64"
    }
}
