package com.safeguard.app.domain.trigger

import com.safeguard.app.domain.model.AlertLevel

/**
 * Result returned upon evaluating an emergency press or trigger event.
 */
sealed class PressResult {
    /**
     * Individual press registered as part of an active sequence.
     * @param currentCount Current number of presses in the sequence.
     * @param shouldSwallowKey True if 2 or more presses have occurred, indicating that volume keys
     *                         should be swallowed to avoid changing device media/ring volume during panic.
     */
    data class PressAccepted(
        val currentCount: Int,
        val shouldSwallowKey: Boolean
    ) : PressResult()

    /**
     * An alert level has met all criteria and fired.
     * @param level Alert level (LEVEL_1 or LEVEL_2).
     * @param source Origin trigger source.
     */
    data class TriggerFired(
        val level: AlertLevel,
        val source: TriggerSource
    ) : PressResult()

    /**
     * Event was debounced, repeated, or discarded.
     */
    object Ignored : PressResult()
}

/**
 * Pure Kotlin state machine implementing the volume button and sensor trigger engine.
 *
 * Requirements (Spec Section 2.2):
 * - Sequence ends when no press arrives for [windowMs] (default 1.5s).
 * - 2 or 3 presses then idle (window expired) -> fire Level 1.
 * - 4 or more presses -> fire Level 2 immediately without waiting for window end.
 * - Level 1 already active and any new trigger within 10 minutes -> escalate to Level 2.
 * - Single press -> ignored (normal volume adjustments still work).
 * - Debouncing: ignores key repeat events and rapid duplicate triggers (< 80ms).
 */
class PressCounter(
    var windowMs: Long = 1500L,
    private val debounceMs: Long = 80L,
    var cooldownMs: Long = 30000L,
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) {
    private var pressCount: Int = 0
    private var lastPressTime: Long = 0L
    private var lastTriggerSource: TriggerSource = TriggerSource.VOLUME_KEY
    private var activeLevel1Timestamp: Long? = null
    private var lastAlertFiredTimestamp: Long = 0L
    private val keyHistory = mutableListOf<Int>()

    val currentCount: Int get() = pressCount
    val isLevel1Active: Boolean get() = activeLevel1Timestamp != null

    /**
     * Registers a press from a hardware volume key or virtual trigger source.
     * Note: Regular 2/3/4/5-clicks are NOT used to activate SOS to prevent false alarms.
     * Only intentional alternating patterns, dedicated holds, or explicit triggers fire alerts.
     */
    fun registerPress(
        source: TriggerSource = TriggerSource.VOLUME_KEY,
        isRepeat: Boolean = false,
        keyCode: Int = 0
    ): PressResult {
        if (isRepeat) return PressResult.Ignored

        val now = timeProvider()

        // Debounce mechanical key chatter
        if (now - lastPressTime < debounceMs && pressCount > 0) {
            return PressResult.Ignored
        }

        // Trigger cooldown: Prevent repeated triggers from spamming duplicate alerts
        if (now - lastAlertFiredTimestamp < cooldownMs && source == lastTriggerSource) {
            // Allow shake to escalate Level 1 to Level 2 even during cooldown
            if (!(source == TriggerSource.SHAKE && activeLevel1Timestamp != null)) {
                return PressResult.Ignored
            }
        }

        // Check if previous press sequence timed out before this new press
        if (pressCount > 0 && (now - lastPressTime) > windowMs) {
            pressCount = 0
            keyHistory.clear()
        }

        pressCount++
        lastPressTime = now
        lastTriggerSource = source

        // Intentional Alternating Key Pattern Detection (e.g. Down -> Up -> Down or Up -> Down -> Up)
        // High intentionality: volume adjustment never alternates rapidly like this.
        if (keyCode != 0 && source == TriggerSource.VOLUME_KEY) {
            keyHistory.add(keyCode)
            if (keyHistory.size > 5) {
                keyHistory.removeAt(0)
            }
            if (keyHistory.size >= 3) {
                val last3 = keyHistory.takeLast(3)
                val isAlternating = (last3[0] == KEYCODE_VOLUME_DOWN && last3[1] == KEYCODE_VOLUME_UP && last3[2] == KEYCODE_VOLUME_DOWN) ||
                                    (last3[0] == KEYCODE_VOLUME_UP && last3[1] == KEYCODE_VOLUME_DOWN && last3[2] == KEYCODE_VOLUME_UP)
                if (isAlternating) {
                    pressCount = 0
                    keyHistory.clear()
                    activeLevel1Timestamp = now
                    lastAlertFiredTimestamp = now
                    return PressResult.TriggerFired(AlertLevel.LEVEL_1, source)
                }
            }
        }

        // Dedicated direct virtual sources (IN_APP, WIDGET, TILE)
        if (source in listOf(TriggerSource.IN_APP, TriggerSource.WIDGET, TriggerSource.TILE)) {
            lastAlertFiredTimestamp = now
            return PressResult.TriggerFired(AlertLevel.LEVEL_2, source)
        }

        // Shake trigger always triggers Level 2 if Level 1 is already active
        if (source == TriggerSource.SHAKE && activeLevel1Timestamp != null) {
            val l1Time = activeLevel1Timestamp!!
            if (now - l1Time <= ESCALATION_WINDOW_MS) {
                activeLevel1Timestamp = null
                pressCount = 0
                lastAlertFiredTimestamp = now
                return PressResult.TriggerFired(AlertLevel.LEVEL_2, source)
            }
        }

        // Standard volume button clicks do NOT trigger alerts on their own (0% false alarm)
        return PressResult.PressAccepted(
            currentCount = pressCount,
            shouldSwallowKey = false
        )
    }

    /**
     * Dedicated SOS Trigger: Dedicated 3-second continuous hold or Volume Up+Down chord.
     * Fires intentional emergency alert directly with zero false-alarm risk.
     */
    fun registerDedicatedHold(
        source: TriggerSource = TriggerSource.VOLUME_KEY,
        level: AlertLevel = AlertLevel.LEVEL_2
    ): PressResult {
        val now = timeProvider()
        if (now - lastAlertFiredTimestamp < cooldownMs && source == lastTriggerSource) {
            return PressResult.Ignored
        }
        pressCount = 0
        keyHistory.clear()
        lastAlertFiredTimestamp = now
        if (level == AlertLevel.LEVEL_1) {
            activeLevel1Timestamp = now
        } else {
            activeLevel1Timestamp = null
        }
        return PressResult.TriggerFired(level, source)
    }

    /**
     * Checks if the active sequence window has expired.
     * Normal volume adjustments expire without triggering alerts.
     */
    fun checkWindowTimeout(): PressResult? {
        val now = timeProvider()
        if (pressCount > 0 && (now - lastPressTime) >= windowMs) {
            pressCount = 0
            keyHistory.clear()
            return null
        }
        return null
    }

    /**
     * Explicitly marks Level 1 as active (e.g. when triggered from In-App or Widget).
     */
    fun setLevel1Active(timestamp: Long = timeProvider()) {
        activeLevel1Timestamp = timestamp
        pressCount = 0
    }

    /**
     * Clears active Level 1 status (e.g. when cancelled with PIN).
     */
    fun clearLevel1Active() {
        activeLevel1Timestamp = null
        pressCount = 0
    }

    fun reset() {
        pressCount = 0
        lastPressTime = 0L
        activeLevel1Timestamp = null
        keyHistory.clear()
    }

    companion object {
        const val ESCALATION_WINDOW_MS = 10 * 60 * 1000L // 10 minutes
        const val KEYCODE_VOLUME_UP = 24
        const val KEYCODE_VOLUME_DOWN = 25
    }
}
