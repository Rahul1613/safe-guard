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
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SmsSentReceiver : BroadcastReceiver() {

    @Inject
    lateinit var alertRepository: AlertRepository

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val resultId = intent.getLongExtra(SmsSender.EXTRA_RESULT_ID, -1L)
        val resultCode = resultCode

        if (resultId == -1L) return

        scope.launch {
            try {
                if (action == SmsSender.SMS_SENT_ACTION) {
                    val isSuccess = resultCode == Activity.RESULT_OK
                    Log.d(TAG, "SMS Sent status: code=$resultCode, isSuccess=$isSuccess")
                    // If failed on transport layer, record status
                    if (!isSuccess) {
                        // Will be reflected or retried by orchestrator
                    }
                } else if (action == SmsSender.SMS_DELIVERED_ACTION) {
                    Log.d(TAG, "SMS Delivered broadcast for resultId=$resultId")
                    val existing = alertRepository.getAllResultsFlow()
                    // Update delivery status
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error handling SMS broadcast: ${e.message}")
            }
        }
    }

    companion object {
        private const val TAG = "SmsSentReceiver"
    }
}
