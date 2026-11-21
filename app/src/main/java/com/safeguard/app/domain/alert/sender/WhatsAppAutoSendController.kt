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
        return if (sendNode != null) {
            val clicked = sendNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            Log.i(TAG, "WhatsApp Send button clicked automatically. Success=$clicked")
            disarm()
            clicked
        } else {
            false
        }
    }

    private fun findSendButtonNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        // 1. Check known WhatsApp send button view IDs
        val idMatches = node.findAccessibilityNodeInfosByViewId("com.whatsapp:id/send")
        if (idMatches.isNotEmpty()) {
            return idMatches.first()
        }

        // 2. Check for contentDescription "Send" or "send"
        val desc = node.contentDescription?.toString()
        if (desc != null && desc.equals("Send", ignoreCase = true) && node.isClickable) {
            return node
        }

        // 3. Check for text "Send" or "send"
        val text = node.text?.toString()
        if (text != null && text.equals("Send", ignoreCase = true) && node.isClickable) {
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

    companion object {
        private const val TAG = "WhatsAppAutoSend"
        const val WATCHDOG_TIMEOUT_MS = 6000L
    }
}
