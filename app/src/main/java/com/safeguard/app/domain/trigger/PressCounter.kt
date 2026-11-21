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
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) {
    private var pressCount: Int = 0
    private var lastPressTime: Long = 0L
    private var lastTriggerSource: TriggerSource = TriggerSource.VOLUME_KEY
    private var activeLevel1Timestamp: Long? = null

    val currentCount: Int get() = pressCount
    val isLevel1Active: Boolean get() = activeLevel1Timestamp != null

    /**
     * Registers a press from a hardware volume key or virtual trigger source.
     *
     * @param source Origin of the trigger (VOLUME_KEY, SHAKE, WIDGET, TILE, IN_APP).
     * @param isRepeat True if the Android KeyEvent has repeatCount > 0.
     */
    fun registerPress(
        source: TriggerSource = TriggerSource.VOLUME_KEY,
        isRepeat: Boolean = false
    ): PressResult {
        if (isRepeat) return PressResult.Ignored

        val now = timeProvider()

        // Debounce mechanical key chatter
        if (now - lastPressTime < debounceMs && pressCount > 0) {
            return PressResult.Ignored
        }

        // Check if previous press sequence timed out before this new press
        if (pressCount > 0 && (now - lastPressTime) > windowMs) {
            // Previous sequence expired without firing (or was 1 press)
            pressCount = 0
        }

        pressCount++
        lastPressTime = now
        lastTriggerSource = source

        // Instant Level 2 on 5 or more rapid presses
        if (pressCount >= 5) {
            pressCount = 0
            activeLevel1Timestamp = null
            return PressResult.TriggerFired(AlertLevel.LEVEL_2, source)
        }

        // Shake trigger always triggers Level 2 if Level 1 is already active
        if (source == TriggerSource.SHAKE && activeLevel1Timestamp != null) {
            val l1Time = activeLevel1Timestamp!!
            if (now - l1Time <= ESCALATION_WINDOW_MS) {
                activeLevel1Timestamp = null
                pressCount = 0
                return PressResult.TriggerFired(AlertLevel.LEVEL_2, source)
            }
        }

        // 2 or more presses: Swallow keys so volume does not adjust during emergency
        val shouldSwallow = pressCount >= 2
        return PressResult.PressAccepted(
            currentCount = pressCount,
            shouldSwallowKey = shouldSwallow
        )
    }

    /**
     * Checks if the active sequence window has expired.
     * Call this when a timer fires after [windowMs] has elapsed without new presses.
     */
    fun checkWindowTimeout(): PressResult? {
        val now = timeProvider()
        if (pressCount > 0 && (now - lastPressTime) >= windowMs) {
            val count = pressCount
            val source = lastTriggerSource
            pressCount = 0

            return when {
                // If Level 1 is already active and user pressed 2+ times, escalate to Level 2
                activeLevel1Timestamp != null && count >= 2 -> {
                    val l1Time = activeLevel1Timestamp!!
                    activeLevel1Timestamp = null
                    if (now - l1Time <= ESCALATION_WINDOW_MS) {
                        PressResult.TriggerFired(AlertLevel.LEVEL_2, source)
                    } else {
                        PressResult.TriggerFired(AlertLevel.LEVEL_1, source)
                    }
                }
                count in 2..3 -> {
                    activeLevel1Timestamp = now
                    PressResult.TriggerFired(AlertLevel.LEVEL_1, source)
                }
                count == 4 -> {
                    PressResult.TriggerFired(AlertLevel.FAST_CALL, source)
                }
                else -> {
                    // Single press -> completely ignored! Normal volume adjustment.
                    null
                }
            }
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
    }

    companion object {
        const val ESCALATION_WINDOW_MS = 10 * 60 * 1000L // 10 minutes
    }
}
