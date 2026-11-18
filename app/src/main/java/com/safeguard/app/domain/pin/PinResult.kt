package com.safeguard.app.domain.pin

/**
 * Result returned upon verifying a PIN attempt.
 */
sealed class PinVerifyResult {
    object SuccessReal : PinVerifyResult()
    object SuccessDuress : PinVerifyResult()
    data class Incorrect(val attemptsRemaining: Int) : PinVerifyResult()
    data class LockedOut(val remainingSeconds: Long) : PinVerifyResult()
    object PinNotSet : PinVerifyResult()
}

/**
 * Result when setting or changing PINs.
 */
sealed class PinSetResult {
    object Success : PinSetResult()
    data class Error(val message: String) : PinSetResult()
}
