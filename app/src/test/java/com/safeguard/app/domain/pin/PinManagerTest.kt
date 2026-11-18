package com.safeguard.app.domain.pin

import com.safeguard.app.data.local.security.PinStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PinManagerTest {

    private class FakePinStorage : PinStorage {
        private var storedSalt: String? = null
        private var storedRealHash: String? = null
        private var storedDuressHash: String? = null

        override fun getSalt(): String? = storedSalt
        override fun saveSalt(saltBase64: String) { storedSalt = saltBase64 }
        override fun getRealPinHash(): String? = storedRealHash
        override fun saveRealPinHash(hashBase64: String) { storedRealHash = hashBase64 }
        override fun getDuressPinHash(): String? = storedDuressHash
        override fun saveDuressPinHash(hashBase64: String) { storedDuressHash = hashBase64 }
        override fun isPinConfigured(): Boolean = storedSalt != null && storedRealHash != null && storedDuressHash != null
        override fun clear() {
            storedSalt = null
            storedRealHash = null
            storedDuressHash = null
        }
    }

    private lateinit var fakeStorage: FakePinStorage
    private var currentTime = 1000000L
    private lateinit var pinManager: PinManager

    @Before
    fun setup() {
        fakeStorage = FakePinStorage()
        currentTime = 1000000L
        pinManager = PinManager(
            storage = fakeStorage,
            timeProvider = { currentTime }
        )
    }

    @Test
    fun `test pin validation requires 4-6 digits and different pins`() {
        // Too short
        val shortRes = pinManager.setPins("123", "4567")
        assertTrue(shortRes is PinSetResult.Error)

        // Too long
        val longRes = pinManager.setPins("1234567", "4567")
        assertTrue(longRes is PinSetResult.Error)

        // Non-digits
        val charRes = pinManager.setPins("123a", "4567")
        assertTrue(charRes is PinSetResult.Error)

        // Same pins
        val sameRes = pinManager.setPins("1234", "1234")
        assertTrue(sameRes is PinSetResult.Error)

        // Valid pins
        val validRes = pinManager.setPins("1234", "5678")
        assertTrue(validRes is PinSetResult.Success)
        assertTrue(pinManager.isPinConfigured())
    }

    @Test
    fun `test verify pin distinguishes real and duress pin`() {
        pinManager.setPins("1234", "9876")

        // Verify Real PIN
        val realRes = pinManager.verifyPin("1234")
        assertTrue(realRes is PinVerifyResult.SuccessReal)

        // Verify Duress PIN
        val duressRes = pinManager.verifyPin("9876")
        assertTrue(duressRes is PinVerifyResult.SuccessDuress)
    }

    @Test
    fun `test wrong pin decrements remaining attempts`() {
        pinManager.setPins("1234", "9876")

        val res1 = pinManager.verifyPin("0000")
        assertTrue(res1 is PinVerifyResult.Incorrect)
        assertEquals(4, (res1 as PinVerifyResult.Incorrect).attemptsRemaining)

        val res2 = pinManager.verifyPin("1111")
        assertTrue(res2 is PinVerifyResult.Incorrect)
        assertEquals(3, (res2 as PinVerifyResult.Incorrect).attemptsRemaining)
    }

    @Test
    fun `test 5 wrong attempts triggers 30-second lockout and expires after duration`() {
        pinManager.setPins("1234", "9876")

        // 4 failed attempts
        repeat(4) {
            val res = pinManager.verifyPin("0000")
            assertTrue(res is PinVerifyResult.Incorrect)
        }

        // 5th failed attempt -> lockout
        val lockoutRes = pinManager.verifyPin("0000")
        assertTrue(lockoutRes is PinVerifyResult.LockedOut)
        assertEquals(30L, (lockoutRes as PinVerifyResult.LockedOut).remainingSeconds)

        // Subsequent attempt at +10s is still locked out
        currentTime += 10_000L
        val stillLocked = pinManager.verifyPin("1234") // Even correct pin is rejected during lockout
        assertTrue(stillLocked is PinVerifyResult.LockedOut)
        assertEquals(20L, (stillLocked as PinVerifyResult.LockedOut).remainingSeconds)

        // Advance beyond 30s lockout
        currentTime += 21_000L
        val successAfterLockout = pinManager.verifyPin("1234")
        assertTrue(successAfterLockout is PinVerifyResult.SuccessReal)
    }

    @Test
    fun `test successful pin resets failed attempt counter`() {
        pinManager.setPins("1234", "9876")

        // 3 failed attempts
        repeat(3) {
            pinManager.verifyPin("0000")
        }

        // 1 success
        val successRes = pinManager.verifyPin("1234")
        assertTrue(successRes is PinVerifyResult.SuccessReal)

        // Next wrong attempt should have 4 attempts remaining (counter reset)
        val nextWrong = pinManager.verifyPin("0000")
        assertTrue(nextWrong is PinVerifyResult.Incorrect)
        assertEquals(4, (nextWrong as PinVerifyResult.Incorrect).attemptsRemaining)
    }
}
