package com.safeguard.app.domain.alert.sender

import android.view.accessibility.AccessibilityNodeInfo
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WhatsAppAutoSendControllerTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var controller: WhatsAppAutoSendController

    @Before
    fun setup() {
        controller = WhatsAppAutoSendController(dispatcher = testDispatcher)
    }

    @Test
    fun `initial state is disarmed`() {
        assertFalse(controller.isArmed)
    }

    @Test
    fun `arm sets isArmed to true`() {
        controller.arm()
        assertTrue(controller.isArmed)
    }

    @Test
    fun `watchdog automatically disarms after 6 seconds`() = runTest(testDispatcher) {
        controller.arm()
        assertTrue(controller.isArmed)

        testDispatcher.scheduler.advanceTimeBy(3000L)
        testDispatcher.scheduler.runCurrent()
        assertTrue(controller.isArmed)

        testDispatcher.scheduler.advanceTimeBy(3000L)
        testDispatcher.scheduler.runCurrent()
        assertFalse(controller.isArmed)
    }

    @Test
    fun `tryClickSendButton clicks matching send node and disarms`() {
        controller.arm()
        assertTrue(controller.isArmed)

        val mockNode = mockk<AccessibilityNodeInfo>(relaxed = true)
        every { mockNode.findAccessibilityNodeInfosByViewId("com.whatsapp:id/send") } returns listOf(mockNode)
        every { mockNode.performAction(AccessibilityNodeInfo.ACTION_CLICK) } returns true

        val clicked = controller.tryClickSendButton(mockNode)
        assertTrue(clicked)
        assertFalse("Controller must disarm after clicking", controller.isArmed)
        verify(exactly = 1) { mockNode.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
    }

    @Test
    fun `tryClickSendButton ignores nodes when not armed`() {
        val mockNode = mockk<AccessibilityNodeInfo>(relaxed = true)
        val clicked = controller.tryClickSendButton(mockNode)
        assertFalse(clicked)
        verify(exactly = 0) { mockNode.performAction(any()) }
    }
}
