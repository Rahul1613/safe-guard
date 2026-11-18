package com.safeguard.app.domain.pin

import com.safeguard.app.data.local.security.PinStorage
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton
import java.util.Base64

@Singleton
class PinManager(
    private val storage: PinStorage,
    private val timeProvider: () -> Long
) {

    @Inject
    constructor(storage: PinStorage) : this(
        storage = storage,
        timeProvider = { System.currentTimeMillis() }
    )

    private var failedAttempts = 0
    private var lockoutUntilTimestamp = 0L

    fun isPinConfigured(): Boolean = storage.isPinConfigured()

    fun setPins(realPin: String, duressPin: String): PinSetResult {
        if (realPin.length !in 4..6 || !realPin.all { it.isDigit() }) {
            return PinSetResult.Error("Real PIN must be 4 to 6 digits")
        }
        if (duressPin.length !in 4..6 || !duressPin.all { it.isDigit() }) {
            return PinSetResult.Error("Duress PIN must be 4 to 6 digits")
        }
        if (realPin == duressPin) {
            return PinSetResult.Error("Duress PIN must be different from Real PIN")
        }

        val saltBytes = ByteArray(SALT_BYTES_LENGTH).apply {
            SecureRandom().nextBytes(this)
        }
        val saltBase64 = encodeBase64(saltBytes)

        val realHash = hashPin(realPin, saltBytes)
        val duressHash = hashPin(duressPin, saltBytes)

        storage.saveSalt(saltBase64)
        storage.saveRealPinHash(encodeBase64(realHash))
        storage.saveDuressPinHash(encodeBase64(duressHash))

        resetAttempts()
        return PinSetResult.Success
    }

    fun verifyPin(inputPin: String): PinVerifyResult {
        val now = timeProvider()
        if (now < lockoutUntilTimestamp) {
            val remainingSec = ((lockoutUntilTimestamp - now) + 999) / 1000
            return PinVerifyResult.LockedOut(remainingSec)
        }

        val saltBase64 = storage.getSalt()
        val realHashBase64 = storage.getRealPinHash()
        val duressHashBase64 = storage.getDuressPinHash()

        if (saltBase64 == null || realHashBase64 == null || duressHashBase64 == null) {
            return PinVerifyResult.PinNotSet
        }

        val saltBytes = decodeBase64(saltBase64)
        val inputHash = hashPin(inputPin, saltBytes)
        val realHash = decodeBase64(realHashBase64)
        val duressHash = decodeBase64(duressHashBase64)

        if (constantTimeEquals(inputHash, realHash)) {
            resetAttempts()
            return PinVerifyResult.SuccessReal
        }

        if (constantTimeEquals(inputHash, duressHash)) {
            resetAttempts()
            return PinVerifyResult.SuccessDuress
        }

        failedAttempts++
        if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
            lockoutUntilTimestamp = now + LOCKOUT_DURATION_MS
            val remainingSec = LOCKOUT_DURATION_MS / 1000
            return PinVerifyResult.LockedOut(remainingSec)
        }

        val attemptsRemaining = MAX_FAILED_ATTEMPTS - failedAttempts
        return PinVerifyResult.Incorrect(attemptsRemaining)
    }

    fun getRemainingLockoutSeconds(): Long {
        val now = timeProvider()
        return if (now < lockoutUntilTimestamp) {
            ((lockoutUntilTimestamp - now) + 999) / 1000
        } else {
            0L
        }
    }

    fun resetAttempts() {
        failedAttempts = 0
        lockoutUntilTimestamp = 0L
    }

    fun clearPins() {
        storage.clear()
        resetAttempts()
    }

    private fun hashPin(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
        return factory.generateSecret(spec).encoded
    }

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        return MessageDigest.isEqual(a, b)
    }

    private fun encodeBase64(bytes: ByteArray): String {
        return Base64.getEncoder().encodeToString(bytes)
    }

    private fun decodeBase64(str: String): ByteArray {
        return Base64.getDecoder().decode(str)
    }

    companion object {
        const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
        const val PBKDF2_ITERATIONS = 100_000
        const val KEY_LENGTH_BITS = 256
        const val SALT_BYTES_LENGTH = 32
        const val MAX_FAILED_ATTEMPTS = 5
        const val LOCKOUT_DURATION_MS = 30_000L
    }
}
