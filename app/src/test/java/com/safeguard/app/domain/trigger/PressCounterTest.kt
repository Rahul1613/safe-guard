package com.safeguard.app.domain.trigger

import com.safeguard.app.domain.model.AlertLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PressCounterTest {

    private var currentTime = 1000000L
    private lateinit var counter: PressCounter

    @Before
    fun setup() {
        currentTime = 1000000L
        counter = PressCounter(
            windowMs = 1500L,
            debounceMs = 80L,
            timeProvider = { currentTime }
        )
    }

    @Test
    fun `test 1 single press is accepted without swallowing and expires without alert`() {
        val result = counter.registerPress()

        assertTrue(result is PressResult.PressAccepted)
        assertEquals(1, (result as PressResult.PressAccepted).currentCount)
        assertFalse(result.shouldSwallowKey) // Do not swallow key on single press

        // Fast forward beyond window (1500 ms)
        currentTime += 1600L
        val timeoutResult = counter.checkWindowTimeout()
        assertNull("Single press must not trigger an alert", timeoutResult)
        assertEquals(0, counter.currentCount)
    }

    @Test
    fun `test 2 presses swallows keys and triggers Level 1 after window timeout`() {
        val res1 = counter.registerPress()
        assertTrue(res1 is PressResult.PressAccepted)
        assertFalse((res1 as PressResult.PressAccepted).shouldSwallowKey)

        currentTime += 200L
        val res2 = counter.registerPress()
        assertTrue(res2 is PressResult.PressAccepted)
        assertEquals(2, (res2 as PressResult.PressAccepted).currentCount)
        assertTrue("Sequence of 2 presses must swallow keys", res2.shouldSwallowKey)

        // Expire window
        currentTime += 1500L
        val timeoutResult = counter.checkWindowTimeout()
        assertTrue(timeoutResult is PressResult.TriggerFired)
        assertEquals(AlertLevel.LEVEL_1, (timeoutResult as PressResult.TriggerFired).level)
    }

    @Test
    fun `test 3 presses triggers Level 1 after window timeout`() {
        counter.registerPress()
        currentTime += 200L
        counter.registerPress()
        currentTime += 200L
        val res3 = counter.registerPress()

        assertTrue(res3 is PressResult.PressAccepted)
        assertEquals(3, (res3 as PressResult.PressAccepted).currentCount)
        assertTrue(res3.shouldSwallowKey)

        currentTime += 1500L
        val timeoutResult = counter.checkWindowTimeout()
        assertTrue(timeoutResult is PressResult.TriggerFired)
        assertEquals(AlertLevel.LEVEL_1, (timeoutResult as PressResult.TriggerFired).level)
    }

    @Test
    fun `test 4 presses triggers FAST_CALL after window timeout`() {
        repeat(4) {
            counter.registerPress()
            currentTime += 150L
        }

        currentTime += 1500L
        val timeoutResult = counter.checkWindowTimeout()
        assertTrue(timeoutResult is PressResult.TriggerFired)
        assertEquals(AlertLevel.FAST_CALL, (timeoutResult as PressResult.TriggerFired).level)
    }

    @Test
    fun `test 5 presses triggers Level 2 immediately without waiting for window`() {
        repeat(4) {
            counter.registerPress()
            currentTime += 100L
        }
        val res5 = counter.registerPress()
        assertTrue(res5 is PressResult.TriggerFired)
        assertEquals(AlertLevel.LEVEL_2, (res5 as PressResult.TriggerFired).level)
        assertEquals(0, counter.currentCount)
    }

    @Test
    fun `test window timing resets sequence if interval exceeds windowMs`() {
        counter.registerPress()
        assertEquals(1, counter.currentCount)

        // Advance 1600ms (> 1500ms windowMs)
        currentTime += 1600L

        val nextPress = counter.registerPress()
        assertTrue(nextPress is PressResult.PressAccepted)
        assertEquals("Should start fresh sequence after timeout", 1, (nextPress as PressResult.PressAccepted).currentCount)
    }

    @Test
    fun `test key repeat debounce ignores repeat events and sub-debounce intervals`() {
        val res1 = counter.registerPress()
        assertTrue(res1 is PressResult.PressAccepted)

        // Repeated key event
        val repeatRes = counter.registerPress(isRepeat = true)
        assertTrue(repeatRes is PressResult.Ignored)

        // Rapid duplicate key under 80ms
        currentTime += 30L
        val rapidRes = counter.registerPress()
        assertTrue(rapidRes is PressResult.Ignored)

        assertEquals(1, counter.currentCount)
    }

    @Test
    fun `test Level 1 escalation to Level 2 on any new trigger within 10 minutes`() {
        // Trigger Level 1
        counter.registerPress()
        currentTime += 200L
        counter.registerPress()
        currentTime += 1500L
        val l1Result = counter.checkWindowTimeout()
        assertTrue(l1Result is PressResult.TriggerFired)
        assertEquals(AlertLevel.LEVEL_1, (l1Result as PressResult.TriggerFired).level)
        assertTrue(counter.isLevel1Active)

        // 5 minutes later, any new press arrives
        currentTime += 5 * 60 * 1000L
        val escalatedRes = counter.registerPress(source = TriggerSource.SHAKE)

        assertTrue("New trigger during active L1 must immediately escalate to Level 2", escalatedRes is PressResult.TriggerFired)
        assertEquals(AlertLevel.LEVEL_2, (escalatedRes as PressResult.TriggerFired).level)
        assertEquals(TriggerSource.SHAKE, (escalatedRes as PressResult.TriggerFired).source)
    }

    @Test
    fun `test Level 1 escalation window expires after 10 minutes`() {
        counter.setLevel1Active(currentTime)

        // Advance 11 minutes (> 10 min escalation window)
        currentTime += 11 * 60 * 1000L

        val res = counter.registerPress()
        assertTrue(res is PressResult.PressAccepted)
        assertEquals(1, (res as PressResult.PressAccepted).currentCount)
    }

    @Test
    fun `test single accidental press during active Level 1 does not escalate`() {
        counter.setLevel1Active(currentTime)
        currentTime += 60 * 1000L // 1 minute later, accidental single volume click
        val res = counter.registerPress()
        assertTrue(res is PressResult.PressAccepted)
        assertEquals(1, (res as PressResult.PressAccepted).currentCount)
        assertFalse(res.shouldSwallowKey)

        // After window timeout, single press must expire without escalating
        currentTime += 1500L
        val timeoutResult = counter.checkWindowTimeout()
        assertNull("Accidental single press must not escalate to Level 2", timeoutResult)
    }
}
