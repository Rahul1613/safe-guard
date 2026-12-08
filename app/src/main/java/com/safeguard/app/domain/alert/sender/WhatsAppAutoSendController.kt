package com.safeguard.app.domain.alert.sender

import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages Mode B WhatsApp auto-send click detection and 6-second timeout watchdog.
 */
@Singleton
class WhatsAppAutoSendController(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main
) {
    @Inject
    constructor() : this(Dispatchers.Main)
    private val scope = CoroutineScope(dispatcher + SupervisorJob())
    private var watchdogJob: Job? = null
    var isArmed: Boolean = false
        private set

    var onPerformGestureClick: ((x: Float, y: Float) -> Unit)? = null

    @Synchronized
    fun arm() {
        Log.i(TAG, "Mode B WhatsApp Auto-Send armed with 6s timeout watchdog.")
        isArmed = true
        watchdogJob?.cancel()
        watchdogJob = scope.launch {
            delay(WATCHDOG_TIMEOUT_MS)
            if (isArmed) {
                Log.w(TAG, "Mode B WhatsApp auto-send watchdog timed out (6s). Disarming.")
                disarm()
            }
        }
    }

    @Synchronized
    fun disarm() {
        isArmed = false
        watchdogJob?.cancel()
        watchdogJob = null
    }

    /**
     * Inspects the active window hierarchy for WhatsApp's send button and performs ACTION_CLICK.
     * Returns true if the send button was found and clicked.
     */
    fun tryClickSendButton(rootNode: AccessibilityNodeInfo?): Boolean {
        if (!isArmed || rootNode == null) return false

        val sendNode = findSendButtonNode(rootNode)
        if (sendNode != null) {
            // Strategy 1: Direct accessibility action click
            var clicked = sendNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)

            // Strategy 2: If direct click didn't succeed, click its clickable parent
            if (!clicked) {
                var parent = sendNode.parent
                while (parent != null && !clicked) {
                    if (parent.isClickable) {
                        clicked = parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    }
                    parent = parent.parent
                }
            }

            // Strategy 3: Physical tap gesture dispatch right at the button's exact screen center
            val rect = android.graphics.Rect()
            sendNode.getBoundsInScreen(rect)
            if (rect.width() > 0 && rect.height() > 0) {
                onPerformGestureClick?.invoke(rect.exactCenterX(), rect.exactCenterY())
                clicked = true
            }

            Log.i(TAG, "WhatsApp Send button clicked successfully. bounds=$rect, actionClick=$clicked")
            disarm()
            return clicked
        }
        return false
    }

    private fun findSendButtonNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        // 1. Check known WhatsApp send button view IDs
        val knownIds = listOf(
            "com.whatsapp:id/send",
            "com.whatsapp.w4b:id/send",
            "com.whatsapp:id/send_container",
            "com.whatsapp:id/send_btn",
            "com.whatsapp:id/voice_note_btn",
            "com.whatsapp:id/entry_action"
        )
        for (id in knownIds) {
            val matches = node.findAccessibilityNodeInfosByViewId(id)
            if (matches.isNotEmpty()) {
                return matches.first()
            }
        }

        // 2. Check contentDescription across English, Hindi, Marathi, etc.
        val desc = node.contentDescription?.toString()
        if (desc != null && isSendTextMatch(desc)) {
            return node
        }

        // 3. Check node text
        val text = node.text?.toString()
        if (text != null && isSendTextMatch(text)) {
            return node
        }

        // 4. Recursively scan children
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val match = findSendButtonNode(child)
            if (match != null) return match
        }

        return null
    }

    private fun isSendTextMatch(str: String): Boolean {
        val lower = str.lowercase()
        return lower == "send" ||
                lower == "send message" ||
                lower == "भेजें" ||
                lower == "पाठवा" ||
                lower.contains("send") ||
                lower.contains("भेजें") ||
                lower.contains("पाठवा")
    }

    companion object {
        private const val TAG = "WhatsAppAutoSend"
        const val WATCHDOG_TIMEOUT_MS = 6000L
    }
}
