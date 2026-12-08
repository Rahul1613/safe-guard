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
    fun `test 2 and 3 presses do not trigger false alarm alerts after window timeout`() {
        val res1 = counter.registerPress()
        assertTrue(res1 is PressResult.PressAccepted)

        currentTime += 200L
        val res2 = counter.registerPress()
        assertTrue(res2 is PressResult.PressAccepted)
        assertEquals(2, (res2 as PressResult.PressAccepted).currentCount)

        // Expire window
        currentTime += 1500L
        val timeoutResult = counter.checkWindowTimeout()
        assertNull("Volume clicks must not trigger false alarm alerts", timeoutResult)
    }

    @Test
    fun `test 4 and 5 rapid presses do not trigger false alarm alerts without dedicated gesture`() {
        repeat(5) {
            counter.registerPress()
            currentTime += 100L
        }
        currentTime += 1500L
        val timeoutResult = counter.checkWindowTimeout()
        assertNull("Rapid clicks must not trigger accidental alerts", timeoutResult)
    }

    @Test
    fun `test dedicated hold immediately triggers Level 2 emergency alert`() {
        val res = counter.registerDedicatedHold()
        assertTrue(res is PressResult.TriggerFired)
        assertEquals(AlertLevel.LEVEL_2, (res as PressResult.TriggerFired).level)
    }

    @Test
    fun `test trigger cooldown blocks duplicate triggers within cooldown window`() {
        val res1 = counter.registerDedicatedHold()
        assertTrue(res1 is PressResult.TriggerFired)

        // Advance 10 seconds (< 30s cooldown)
        currentTime += 10_000L
        val res2 = counter.registerDedicatedHold()
        assertTrue("Subsequent trigger during cooldown must be ignored", res2 is PressResult.Ignored)

        // Advance beyond 30s cooldown
        currentTime += 25_000L
        val res3 = counter.registerDedicatedHold()
        assertTrue("Trigger after cooldown expires must fire", res3 is PressResult.TriggerFired)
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
        counter.setLevel1Active(currentTime)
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

    @Test
    fun `test alternating volume sequence Down-Up-Down immediately triggers Level 1`() {
        // Down (25)
        val r1 = counter.registerPress(keyCode = PressCounter.KEYCODE_VOLUME_DOWN)
        assertTrue(r1 is PressResult.PressAccepted)

        currentTime += 150L
        // Up (24)
        val r2 = counter.registerPress(keyCode = PressCounter.KEYCODE_VOLUME_UP)
        assertTrue(r2 is PressResult.PressAccepted)

        currentTime += 150L
        // Down (25) -> Completes intentional alternating sequence
        val r3 = counter.registerPress(keyCode = PressCounter.KEYCODE_VOLUME_DOWN)
        assertTrue("Alternating Down-Up-Down sequence must immediately trigger Level 1", r3 is PressResult.TriggerFired)
        assertEquals(AlertLevel.LEVEL_1, (r3 as PressResult.TriggerFired).level)
        assertTrue(counter.isLevel1Active)
    }

    @Test
    fun `test alternating volume sequence Up-Down-Up immediately triggers Level 1`() {
        // Up (24)
        counter.registerPress(keyCode = PressCounter.KEYCODE_VOLUME_UP)
        currentTime += 150L
        // Down (25)
        counter.registerPress(keyCode = PressCounter.KEYCODE_VOLUME_DOWN)
        currentTime += 150L
        // Up (24) -> Completes intentional alternating sequence
        val r3 = counter.registerPress(keyCode = PressCounter.KEYCODE_VOLUME_UP)
        assertTrue("Alternating Up-Down-Up sequence must immediately trigger Level 1", r3 is PressResult.TriggerFired)
        assertEquals(AlertLevel.LEVEL_1, (r3 as PressResult.TriggerFired).level)
    }

    @Test
    fun `test same volume key pressed three times does not trigger alternating sequence`() {
        // Down, Down, Down
        counter.registerPress(keyCode = PressCounter.KEYCODE_VOLUME_DOWN)
        currentTime += 150L
        counter.registerPress(keyCode = PressCounter.KEYCODE_VOLUME_DOWN)
        currentTime += 150L
        val r3 = counter.registerPress(keyCode = PressCounter.KEYCODE_VOLUME_DOWN)
        // 3 presses of the same button is PressAccepted (waiting for window timeout)
        assertTrue(r3 is PressResult.PressAccepted)
        assertEquals(3, (r3 as PressResult.PressAccepted).currentCount)
    }
}
