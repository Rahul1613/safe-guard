package com.safeguard.app.domain.alert.sender

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.SmsManager
import android.util.Log
import com.safeguard.app.domain.model.ChannelResult
import com.safeguard.app.domain.model.ChannelType
import com.safeguard.app.domain.model.Contact
import com.safeguard.app.domain.model.DeliveryStatus
import com.safeguard.app.domain.repository.AlertRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SmsSender @Inject constructor(
    @ApplicationContext private val context: Context,
    private val alertRepository: AlertRepository
) {
    data class QueuedSms(
        val sessionId: Long,
        val contact: Contact,
        val messageText: String,
        val simSubId: Int = -1,
        val resultId: Long
    )

    data class PendingSmsRetry(
        val sessionId: Long,
        val contact: Contact?,
        val phone: String,
        val messageText: String,
        val attemptedSubIds: MutableSet<Int>
    )

    private val pendingQueue = ConcurrentLinkedQueue<QueuedSms>()
    private val pendingRetries = java.util.concurrent.ConcurrentHashMap<Long, PendingSmsRetry>()
    private val requestIdGenerator = AtomicInteger(100)
    private val testRetryIdGenerator = java.util.concurrent.atomic.AtomicLong(-100L)
    private val recentDispatches = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val queuePrefs by lazy {
        context.getSharedPreferences("safeguard_offline_sms_queue", Context.MODE_PRIVATE)
    }

    init {
        loadPersistedQueue()
    }

    private fun loadPersistedQueue() {
        try {
            val raw = queuePrefs.getString(KEY_QUEUE_JSON, null) ?: return
            val arr = org.json.JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val contact = Contact(
                    id = obj.optLong("contactId", 0L),
                    name = obj.optString("contactName", ""),
                    phone = obj.getString("phone"),
                    priority = obj.optInt("priority", 1)
                )
                pendingQueue.add(
                    QueuedSms(
                        sessionId = obj.optLong("sessionId", 0L),
                        contact = contact,
                        messageText = obj.getString("messageText"),
                        simSubId = obj.optInt("simSubId", -1),
                        resultId = obj.optLong("resultId", 0L)
                    )
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load persisted SMS queue: ${e.message}")
        }
    }

    private fun persistQueue() {
        try {
            val arr = org.json.JSONArray()
            pendingQueue.forEach { item ->
                val obj = org.json.JSONObject().apply {
                    put("sessionId", item.sessionId)
                    put("contactId", item.contact.id)
                    put("contactName", item.contact.name)
                    put("phone", item.contact.phone)
                    put("priority", item.contact.priority)
                    put("messageText", item.messageText)
                    put("simSubId", item.simSubId)
                    put("resultId", item.resultId)
                }
                arr.put(obj)
            }
            queuePrefs.edit().putString(KEY_QUEUE_JSON, arr.toString()).commit()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to persist SMS queue: ${e.message}")
        }
    }

    fun hasQueuedMessages(): Boolean = pendingQueue.isNotEmpty()
    val queuedCount: Int get() = pendingQueue.size

    /**
     * Auto-flushes any queued offline SMS when cellular / network connection is restored.
     */
    suspend fun flushQueuedMessages(): Int {
        if (pendingQueue.isEmpty()) return 0
        Log.i(TAG, "Flushing ${pendingQueue.size} queued offline SMS...")
        var sentCount = 0
        val iterator = pendingQueue.iterator()
        while (iterator.hasNext()) {
            val queued = iterator.next()
            try {
                val smsManager = getSmsManager(queued.simSubId)
                val parts = smsManager.divideMessage(queued.messageText)
                smsManager.sendMultipartTextMessage(
                    queued.contact.phone,
                    null,
                    parts,
                    null,
                    null
                )
                iterator.remove()
                persistQueue()
                sentCount++
                val updatedResult = ChannelResult(
                    id = queued.resultId,
                    sessionId = queued.sessionId,
                    channel = ChannelType.SMS,
                    contactId = queued.contact.id,
                    status = DeliveryStatus.SENT
                )
                alertRepository.updateChannelResult(updatedResult)
                Log.i(TAG, "Successfully flushed queued SMS to ${queued.contact.phone}")
            } catch (e: Exception) {
                Log.w(TAG, "Cellular still unavailable for ${queued.contact.phone}: ${e.message}")
                break // Wait for next connectivity change
            }
        }
        return sentCount
    }

    /**
     * Dispatches a direct verification or test SMS immediately without logging to emergency session.
     */
    fun sendDirectTestSms(phone: String, messageText: String, simSubId: Int = -1): Boolean {
        return try {
            val effectiveSubId = resolveInitialSubId(simSubId)
            val cleanPhone = phone.trim().replace(" ", "").replace("-", "")
            val retryKey = testRetryIdGenerator.decrementAndGet()
            pendingRetries[retryKey] = PendingSmsRetry(
                sessionId = 0L,
                contact = null,
                phone = cleanPhone,
                messageText = messageText,
                attemptedSubIds = java.util.Collections.synchronizedSet(mutableSetOf(effectiveSubId))
            )
            dispatchRawSms(
                phone = cleanPhone,
                messageText = messageText,
                simSubId = effectiveSubId,
                resultId = retryKey,
                sessionId = 0L
            )
            Log.i(TAG, "Direct test SMS handed off to SmsManager for $cleanPhone (subId=$effectiveSubId)")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Direct test SMS failed: ${e.message}", e)
            false
        }
    }

    private fun dispatchRawSms(
        phone: String,
        messageText: String,
        simSubId: Int,
        resultId: Long,
        sessionId: Long,
        includeDeliveredIntent: Boolean = false
    ) {
        val smsManager = getSmsManager(simSubId)
        val parts = smsManager.divideMessage(messageText)
        val sentIntents = ArrayList<PendingIntent>()
        val deliveredIntents = if (includeDeliveredIntent) ArrayList<PendingIntent>() else null

        for (i in parts.indices) {
            val reqId = requestIdGenerator.incrementAndGet()
            sentIntents.add(
                PendingIntent.getBroadcast(
                    context,
                    reqId,
                    Intent(SMS_SENT_ACTION).apply {
                        setPackage(context.packageName)
                        setClass(context, com.safeguard.app.receiver.SmsSentReceiver::class.java)
                        putExtra(EXTRA_RESULT_ID, resultId)
                        putExtra(EXTRA_SESSION_ID, sessionId)
                        putExtra(EXTRA_SUB_ID, simSubId)
                        putExtra(EXTRA_PART_INDEX, i)
                        putExtra(EXTRA_TOTAL_PARTS, parts.size)
                    },
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
            if (deliveredIntents != null) {
                deliveredIntents.add(
                    PendingIntent.getBroadcast(
                        context,
                        reqId + 50000,
                        Intent(SMS_DELIVERED_ACTION).apply {
                            setPackage(context.packageName)
                            setClass(context, com.safeguard.app.receiver.SmsSentReceiver::class.java)
                            putExtra(EXTRA_RESULT_ID, resultId)
                            putExtra(EXTRA_SESSION_ID, sessionId)
                            putExtra(EXTRA_PART_INDEX, i)
                            putExtra(EXTRA_TOTAL_PARTS, parts.size)
                        },
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                )
            }
        }

        if (parts.size == 1) {
            smsManager.sendTextMessage(phone, null, parts[0], sentIntents[0], deliveredIntents?.getOrNull(0))
        } else {
            smsManager.sendMultipartTextMessage(phone, null, parts, sentIntents, deliveredIntents)
        }
    }

    suspend fun retryWithFailoverSim(resultId: Long, failedSubId: Int, errorCode: Int): Boolean {
        val retryState = pendingRetries[resultId] ?: return false
        val activeSims = getActiveSimSubIds()
        if (failedSubId >= 0) {
            retryState.attemptedSubIds.add(failedSubId)
        }
        val nextSimSubId = activeSims.firstOrNull { !retryState.attemptedSubIds.contains(it) }
        if (nextSimSubId == null) {
            pendingRetries.remove(resultId)
            Log.w(TAG, "No untried backup SIM available for resultId=$resultId (tried=${retryState.attemptedSubIds}, active=$activeSims)")
            return false
        }

        retryState.attemptedSubIds.add(nextSimSubId)
        return try {
            Log.i(TAG, "Auto SIM failover: retrying resultId=$resultId on backup subId=$nextSimSubId after subId=$failedSubId failed (code=$errorCode)")
            if (resultId > 0L && retryState.contact != null) {
                alertRepository.updateChannelResult(
                    ChannelResult(
                        id = resultId,
                        sessionId = retryState.sessionId,
                        channel = ChannelType.SMS,
                        contactId = retryState.contact.id,
                        status = DeliveryStatus.QUEUED,
                        error = "Primary SIM failed (code=$errorCode); retrying on backup SIM"
                    )
                )
            }
            dispatchRawSms(
                phone = retryState.phone,
                messageText = retryState.messageText,
                simSubId = nextSimSubId,
                resultId = resultId,
                sessionId = retryState.sessionId,
                includeDeliveredIntent = resultId > 0L
            )
            if (resultId > 0L && retryState.contact != null) {
                alertRepository.updateChannelResult(
                    ChannelResult(
                        id = resultId,
                        sessionId = retryState.sessionId,
                        channel = ChannelType.SMS,
                        contactId = retryState.contact.id,
                        status = DeliveryStatus.SENT
                    )
                )
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Auto SIM failover dispatch failed on subId=$nextSimSubId: ${e.message}", e)
            false
        }
    }

    fun clearPendingRetry(resultId: Long) {
        pendingRetries.remove(resultId)
    }

    private fun resolveInitialSubId(simSubId: Int): Int {
        if (simSubId >= 0) return simSubId
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val defaultSubId = android.telephony.SubscriptionManager.getDefaultSmsSubscriptionId()
            if (defaultSubId != android.telephony.SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                return defaultSubId
            }
        }
        return getActiveSimSubIds().firstOrNull() ?: -1
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun getActiveSimSubIds(): List<Int> {
        return try {
            val hasPhoneState = androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.READ_PHONE_STATE
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!hasPhoneState) return emptyList()
            val subMgr = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? android.telephony.SubscriptionManager
            subMgr?.activeSubscriptionInfoList?.map { it.subscriptionId } ?: emptyList()
        } catch (e: Exception) {
            Log.w(TAG, "Could not query active SIMs: ${e.message}")
            emptyList()
        }
    }

    suspend fun sendEmergencySms(
        sessionId: Long,
        contact: Contact,
        messageText: String,
        simSubId: Int = -1,
        isTestMode: Boolean = false
    ): ChannelResult {
        val initialResult = ChannelResult(
            sessionId = sessionId,
            channel = ChannelType.SMS,
            contactId = contact.id,
            status = DeliveryStatus.QUEUED
        )
        val resultId = alertRepository.logChannelResult(initialResult)

        if (isTestMode) {
            Log.i(TAG, "Test mode: Simulated SMS to ${contact.name} (${contact.phone})")
            val testResult = initialResult.copy(id = resultId, status = DeliveryStatus.SENT)
            alertRepository.updateChannelResult(testResult)
            return testResult
        }

        // Duplicate message prevention (skip for critical status-change messages like Safe/Duress)
        val isStatusChange = messageText.contains("safe now", ignoreCase = true) ||
            messageText.contains("Duress", ignoreCase = true)
        if (!isStatusChange) {
            val dedupKey = "${contact.phone}:${messageText.hashCode()}"
            val lastSent = recentDispatches[dedupKey] ?: 0L
            val now = System.currentTimeMillis()
            if (now - lastSent < DEDUPLICATION_WINDOW_MS) {
                Log.i(TAG, "Duplicate SMS suppressed for ${contact.phone} within 2m window")
                val dedupResult = initialResult.copy(id = resultId, status = DeliveryStatus.SENT)
                alertRepository.updateChannelResult(dedupResult)
                return dedupResult
            }
            recentDispatches[dedupKey] = now
        }

        // Retry policy: Up to 3 attempts with 5-second backoff per spec
        var attempt = 0
        var lastError: String? = null
        val effectiveSubId = resolveInitialSubId(simSubId)
        pendingRetries[resultId] = PendingSmsRetry(
            sessionId = sessionId,
            contact = contact,
            phone = contact.phone,
            messageText = messageText,
            attemptedSubIds = java.util.Collections.synchronizedSet(mutableSetOf(effectiveSubId))
        )

        while (attempt < MAX_RETRIES) {
            attempt++
            try {
                dispatchRawSms(
                    phone = contact.phone,
                    messageText = messageText,
                    simSubId = effectiveSubId,
                    resultId = resultId,
                    sessionId = sessionId,
                    includeDeliveredIntent = true
                )

                Log.i(TAG, "SMS dispatched to ${contact.phone} on subId=$effectiveSubId (attempt $attempt)")
                val sentResult = initialResult.copy(id = resultId, status = DeliveryStatus.SENT)
                alertRepository.updateChannelResult(sentResult)
                return sentResult
            } catch (e: Exception) {
                lastError = e.message
                Log.w(TAG, "SMS dispatch attempt $attempt failed for ${contact.phone}: $lastError")
                if (attempt < MAX_RETRIES) {
                    delay(RETRY_BACKOFF_MS)
                }
            }
        }

        // If all retries failed (e.g. no signal, dead zone), queue in offline buffer
        val queuedItem = QueuedSms(
            sessionId = sessionId,
            contact = contact,
            messageText = messageText,
            simSubId = simSubId,
            resultId = resultId
        )
        pendingQueue.add(queuedItem)
        persistQueue()

        val queuedResult = initialResult.copy(
            id = resultId,
            status = DeliveryStatus.QUEUED,
            error = "No cellular signal. Queued in offline buffer for auto-flush on signal recovery ($lastError)"
        )
        alertRepository.updateChannelResult(queuedResult)
        Log.i(TAG, "SMS queued in offline buffer for ${contact.phone} (Total queued: ${pendingQueue.size})")
        return queuedResult
    }

    private fun getSmsManager(simSubId: Int): SmsManager {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val defaultSmsManager = context.getSystemService(SmsManager::class.java)
            if (simSubId >= 0) {
                return defaultSmsManager?.createForSubscriptionId(simSubId)
                    ?: @Suppress("DEPRECATION") SmsManager.getSmsManagerForSubscriptionId(simSubId)
            }
            val defaultSubId = android.telephony.SubscriptionManager.getDefaultSmsSubscriptionId()
            if (defaultSubId != android.telephony.SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                return defaultSmsManager?.createForSubscriptionId(defaultSubId)
                    ?: @Suppress("DEPRECATION") SmsManager.getSmsManagerForSubscriptionId(defaultSubId)
            }
            if (defaultSmsManager != null) return defaultSmsManager
        }
        return if (simSubId >= 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            @Suppress("DEPRECATION")
            SmsManager.getSmsManagerForSubscriptionId(simSubId)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }
    }

    companion object {
        const val SMS_SENT_ACTION = "com.safeguard.app.SMS_SENT"
        const val SMS_DELIVERED_ACTION = "com.safeguard.app.SMS_DELIVERED"
        const val EXTRA_RESULT_ID = "extra_result_id"
        const val EXTRA_SESSION_ID = "extra_session_id"
        const val EXTRA_SUB_ID = "extra_sub_id"
        const val EXTRA_PART_INDEX = "extra_part_index"
        const val EXTRA_TOTAL_PARTS = "extra_total_parts"
        const val DEDUPLICATION_WINDOW_MS = 120_000L // 2 minutes

        private const val MAX_RETRIES = 3
        private const val RETRY_BACKOFF_MS = 5000L
        private const val KEY_QUEUE_JSON = "offline_sms_queue_json"
        private const val TAG = "SmsSender"
    }
}
