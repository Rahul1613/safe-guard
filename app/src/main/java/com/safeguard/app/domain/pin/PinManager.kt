package com.safeguard.app.domain.pin

import com.safeguard.app.data.local.security.PinStorage
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton
import java.util.Base64

data class PinAuditEntry(
    val timestamp: Long = System.currentTimeMillis(),
    val event: String,
    val details: String = ""
)

@Singleton
class PinManager(
    private val storage: PinStorage,
    private val timeProvider: () -> Long
) {

    @Inject
    constructor(storage: PinStorage) : this(
        storage = storage,
        timeProvider = { android.os.SystemClock.elapsedRealtime() }
    )

    private var failedAttempts = storage.getFailedAttempts()
    private var lockoutUntilTimestamp = storage.getLockoutUntil()
    private val auditLogs = mutableListOf<PinAuditEntry>()

    @Synchronized
    fun getAuditLogs(): List<PinAuditEntry> = auditLogs.toList()

    fun isPinConfigured(): Boolean = storage.isPinConfigured()

    @Synchronized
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

    /**
     * Checks if [inputPin] matches Real or Duress PIN without incrementing failedAttempts
     * or clearing the input—used for 4-5 digit auto-check while typing up to 6 digits.
     */
    @Synchronized
    fun checkPinSilently(inputPin: String): PinVerifyResult? {
        val now = timeProvider()
        if (now < lockoutUntilTimestamp) {
            val remainingSec = ((lockoutUntilTimestamp - now) + 999) / 1000
            return PinVerifyResult.LockedOut(remainingSec)
        }
        val saltBase64 = storage.getSalt() ?: return PinVerifyResult.PinNotSet
        val realHashBase64 = storage.getRealPinHash() ?: return PinVerifyResult.PinNotSet
        val duressHashBase64 = storage.getDuressPinHash() ?: return PinVerifyResult.PinNotSet

        val saltBytes = decodeBase64(saltBase64) ?: return PinVerifyResult.PinNotSet
        val realHash = decodeBase64(realHashBase64) ?: return PinVerifyResult.PinNotSet
        val duressHash = decodeBase64(duressHashBase64) ?: return PinVerifyResult.PinNotSet
        val inputHash = hashPin(inputPin, saltBytes)

        if (constantTimeEquals(inputHash, realHash)) {
            resetAttempts()
            auditLogs.add(PinAuditEntry(event = "PIN_VERIFY_SUCCESS", details = "Real PIN verified"))
            return PinVerifyResult.SuccessReal
        }
        if (constantTimeEquals(inputHash, duressHash)) {
            resetAttempts()
            auditLogs.add(PinAuditEntry(event = "DURESS_TRIGGERED", details = "Duress PIN verified - emergency escalation"))
            return PinVerifyResult.SuccessDuress
        }
        return null
    }

    @Synchronized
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

        val saltBytes = decodeBase64(saltBase64) ?: return PinVerifyResult.PinNotSet
        val realHash = decodeBase64(realHashBase64) ?: return PinVerifyResult.PinNotSet
        val duressHash = decodeBase64(duressHashBase64) ?: return PinVerifyResult.PinNotSet
        val inputHash = hashPin(inputPin, saltBytes)

        if (constantTimeEquals(inputHash, realHash)) {
            resetAttempts()
            auditLogs.add(PinAuditEntry(event = "PIN_VERIFY_SUCCESS", details = "Real PIN verified"))
            return PinVerifyResult.SuccessReal
        }

        if (constantTimeEquals(inputHash, duressHash)) {
            resetAttempts()
            auditLogs.add(PinAuditEntry(event = "DURESS_TRIGGERED", details = "Duress PIN verified - emergency escalation"))
            return PinVerifyResult.SuccessDuress
        }

        failedAttempts++
        storage.saveFailedAttempts(failedAttempts)
        if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
            lockoutUntilTimestamp = now + LOCKOUT_DURATION_MS
            storage.saveLockoutUntil(lockoutUntilTimestamp)
            val remainingSec = LOCKOUT_DURATION_MS / 1000
            auditLogs.add(PinAuditEntry(event = "PIN_LOCKOUT_TRIGGERED", details = "Failed attempts exceeded. Locked out for $remainingSec s"))
            return PinVerifyResult.LockedOut(remainingSec)
        }

        val attemptsRemaining = MAX_FAILED_ATTEMPTS - failedAttempts
        auditLogs.add(PinAuditEntry(event = "PIN_INCORRECT", details = "$attemptsRemaining attempts remaining"))
        return PinVerifyResult.Incorrect(attemptsRemaining)
    }

    @Synchronized
    fun getRemainingLockoutSeconds(): Long {
        val now = timeProvider()
        return if (now < lockoutUntilTimestamp) {
            ((lockoutUntilTimestamp - now) + 999) / 1000
        } else {
            0L
        }
    }

    @Synchronized
    fun resetAttempts() {
        failedAttempts = 0
        lockoutUntilTimestamp = 0L
        storage.saveFailedAttempts(0)
        storage.saveLockoutUntil(0L)
    }

    @Synchronized
    fun clearPins() {
        storage.clear()
        resetAttempts()
    }

    private fun hashPin(pin: String, salt: ByteArray): ByteArray {
        val chars = pin.toCharArray()
        val spec = PBEKeySpec(chars, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        return MessageDigest.isEqual(a, b)
    }

    private fun encodeBase64(bytes: ByteArray): String {
        return Base64.getEncoder().encodeToString(bytes)
    }

    private fun decodeBase64(str: String): ByteArray? {
        return try {
            Base64.getDecoder().decode(str)
        } catch (e: IllegalArgumentException) {
            null
        }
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
