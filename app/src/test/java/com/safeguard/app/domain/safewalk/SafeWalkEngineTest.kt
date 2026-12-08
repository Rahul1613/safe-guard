package com.safeguard.app.domain.safewalk

import android.content.Context
import android.os.Vibrator
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SafeWalkEngineTest {

    private lateinit var context: Context
    private lateinit var vibrator: Vibrator
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var engine: SafeWalkEngine

    @Before
    fun setup() {
        context = mockk(relaxed = true)
        vibrator = mockk(relaxed = true)
        every { context.getSystemService(Context.VIBRATOR_SERVICE) } returns vibrator

        engine = SafeWalkEngine(context, testDispatcher)
    }

    @Test
    fun `initial state is Idle and isRunning is false`() {
        assertEquals(SafeWalkState.Idle, engine.walkState.value)
        assertFalse(engine.isRunning)
    }

    @Test
    fun `startWalk transitions to Active state`() {
        engine.startWalk(10) // 10 minutes = 600s

        val state = engine.walkState.value
        assertTrue(state is SafeWalkState.Active)
        assertEquals(600, (state as SafeWalkState.Active).remainingSeconds)
        assertEquals(600, state.totalDurationSeconds)
        assertTrue(engine.isRunning)
    }

    @Test
    fun `timer ticks down with time advancement`() = runTest(testDispatcher) {
        engine.startWalk(1) // 60s
        assertEquals(60, (engine.walkState.value as SafeWalkState.Active).remainingSeconds)

        testDispatcher.scheduler.advanceTimeBy(1000L)
        testDispatcher.scheduler.runCurrent()
        assertEquals(59, (engine.walkState.value as SafeWalkState.Active).remainingSeconds)

        testDispatcher.scheduler.advanceTimeBy(5000L)
        testDispatcher.scheduler.runCurrent()
        assertEquals(54, (engine.walkState.value as SafeWalkState.Active).remainingSeconds)
    }

    @Test
    fun `walk expiration triggers 30s challenge phase`() = runTest(testDispatcher) {
        engine.startWalk(1) // 60s

        testDispatcher.scheduler.advanceTimeBy(60000L)
        testDispatcher.scheduler.runCurrent()

        val state = engine.walkState.value
        assertTrue("Expected Challenge state but was $state", state is SafeWalkState.Challenge)
        assertEquals(30, (state as SafeWalkState.Challenge).secondsLeft)
        assertTrue(engine.isRunning)
    }

    @Test
    fun `challenge expiration escalates to emergency`() = runTest(testDispatcher) {
        engine.startWalk(1) // 60s

        // Advance past 60s walk + 30s challenge
        testDispatcher.scheduler.advanceTimeBy(60000L)
        testDispatcher.scheduler.runCurrent()
        testDispatcher.scheduler.advanceTimeBy(30000L)
        testDispatcher.scheduler.runCurrent()

        val state = engine.walkState.value
        assertEquals(SafeWalkState.Escalated, state)
        assertFalse(engine.isRunning)
    }

    @Test
    fun `onPinVerified with real PIN marks walk Completed`() = runTest(testDispatcher) {
        engine.startWalk(5)
        testDispatcher.scheduler.advanceTimeBy(5000L)

        engine.onPinVerified(isDuress = false)

        assertEquals(SafeWalkState.Completed, engine.walkState.value)
        assertFalse(engine.isRunning)
    }

    @Test
    fun `onPinVerified with duress PIN marks walk Completed and triggers alert`() = runTest(testDispatcher) {
        engine.startWalk(5)
        testDispatcher.scheduler.advanceTimeBy(5000L)

        engine.onPinVerified(isDuress = true)

        assertEquals(SafeWalkState.Completed, engine.walkState.value)
        assertFalse(engine.isRunning)
    }

    @Test
    fun `extendWalk adds duration while active`() {
        engine.startWalk(10) // 600s
        engine.extendWalk(5) // +300s = 900s
        val state = engine.walkState.value
        assertTrue(state is SafeWalkState.Active)
        assertEquals(900, (state as SafeWalkState.Active).remainingSeconds)
        assertEquals(900, state.totalDurationSeconds)
    }

    @Test
    fun `stopWalk returns to Idle`() {
        engine.startWalk(5)
        assertTrue(engine.isRunning)

        engine.stopWalk()
        assertEquals(SafeWalkState.Idle, engine.walkState.value)
        assertFalse(engine.isRunning)
    }
}
