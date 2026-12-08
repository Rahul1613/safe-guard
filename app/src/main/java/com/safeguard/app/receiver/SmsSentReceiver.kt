package com.safeguard.app.receiver

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.safeguard.app.domain.alert.sender.SmsSender
import com.safeguard.app.domain.model.DeliveryStatus
import com.safeguard.app.domain.repository.AlertRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SmsSentReceiver : BroadcastReceiver() {

    @Inject
    lateinit var alertRepository: AlertRepository

    @Inject
    lateinit var smsSender: SmsSender

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val resultId = intent.getLongExtra(SmsSender.EXTRA_RESULT_ID, -1L)
        val failedSubId = intent.getIntExtra(SmsSender.EXTRA_SUB_ID, -1)
        val partIndex = intent.getIntExtra(SmsSender.EXTRA_PART_INDEX, 0)
        val totalParts = intent.getIntExtra(SmsSender.EXTRA_TOTAL_PARTS, 1)
        val code = resultCode

        if (resultId == -1L) return

        val pendingResult = goAsync()
        scope.launch {
            try {
                if (action == SmsSender.SMS_SENT_ACTION) {
                    val isSuccess = code == Activity.RESULT_OK
                    Log.i(TAG, "SMS Sent status: resultId=$resultId, subId=$failedSubId, code=$code, isSuccess=$isSuccess, part=${partIndex + 1}/$totalParts")
                    if (isSuccess) {
                        if (partIndex + 1 >= totalParts) {
                            smsSender.clearPendingRetry(resultId)
                        }
                        return@launch
                    }

                    // Attempt Auto SIM Failover to backup active SIM
                    val retried = smsSender.retryWithFailoverSim(resultId, failedSubId, code)
                    if (retried) {
                        Log.i(TAG, "Auto SIM failover triggered for resultId=$resultId")
                        return@launch
                    }

                    if (resultId > 0L) {
                        val results = alertRepository.getAllResultsFlow().first()
                        results.find { it.id == resultId }?.let { existing ->
                            alertRepository.updateChannelResult(
                                existing.copy(
                                    status = DeliveryStatus.FAILED,
                                    error = "Carrier SMS failed on all available SIMs (resultCode=$code)"
                                )
                            )
                        }
                    }
                } else if (action == SmsSender.SMS_DELIVERED_ACTION) {
                    Log.d(TAG, "SMS Delivered broadcast for resultId=$resultId (part=${partIndex + 1}/$totalParts)")
                    if (partIndex + 1 >= totalParts) {
                        val results = alertRepository.getAllResultsFlow().first()
                        results.find { it.id == resultId }?.let { existing ->
                            alertRepository.updateChannelResult(existing.copy(status = DeliveryStatus.DELIVERED))
                            Log.i(TAG, "Updated channel result $resultId to DELIVERED")
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error handling SMS broadcast: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "SmsSentReceiver"
    }
}
