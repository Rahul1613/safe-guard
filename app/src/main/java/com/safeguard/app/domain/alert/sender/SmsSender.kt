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
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SmsSender @Inject constructor(
    @ApplicationContext private val context: Context,
    private val alertRepository: AlertRepository
) {
    private val requestIdGenerator = AtomicInteger(100)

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

        // Retry policy: Up to 3 attempts with 5-second backoff per spec
        var attempt = 0
        var lastError: String? = null

        while (attempt < MAX_RETRIES) {
            attempt++
            try {
                val smsManager = getSmsManager(simSubId)
                val parts = smsManager.divideMessage(messageText)

                val sentIntents = ArrayList<PendingIntent>()
                val deliveredIntents = ArrayList<PendingIntent>()

                for (i in parts.indices) {
                    val reqId = requestIdGenerator.incrementAndGet()
                    val sentIntent = PendingIntent.getBroadcast(
                        context,
                        reqId,
                        Intent(SMS_SENT_ACTION).apply {
                            putExtra(EXTRA_RESULT_ID, resultId)
                            putExtra(EXTRA_SESSION_ID, sessionId)
                            putExtra(EXTRA_PART_INDEX, i)
                            putExtra(EXTRA_TOTAL_PARTS, parts.size)
                        },
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                    val deliveredIntent = PendingIntent.getBroadcast(
                        context,
                        reqId + 50000,
                        Intent(SMS_DELIVERED_ACTION).apply {
                            putExtra(EXTRA_RESULT_ID, resultId)
                            putExtra(EXTRA_SESSION_ID, sessionId)
                        },
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                    sentIntents.add(sentIntent)
                    deliveredIntents.add(deliveredIntent)
                }

                smsManager.sendMultipartTextMessage(
                    contact.phone,
                    null,
                    parts,
                    sentIntents,
                    deliveredIntents
                )

                Log.i(TAG, "SMS dispatched to ${contact.phone} (attempt $attempt)")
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

        val failedResult = initialResult.copy(
            id = resultId,
            status = DeliveryStatus.FAILED,
            error = "Failed after $MAX_RETRIES retries: $lastError"
        )
        alertRepository.updateChannelResult(failedResult)
        return failedResult
    }

    private fun getSmsManager(simSubId: Int): SmsManager {
        return if (simSubId >= 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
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
        const val EXTRA_PART_INDEX = "extra_part_index"
        const val EXTRA_TOTAL_PARTS = "extra_total_parts"

        private const val MAX_RETRIES = 3
        private const val RETRY_BACKOFF_MS = 5000L
        private const val TAG = "SmsSender"
    }
}
