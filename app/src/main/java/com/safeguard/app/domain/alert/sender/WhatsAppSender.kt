package com.safeguard.app.domain.alert.sender

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.safeguard.app.domain.model.ChannelResult
import com.safeguard.app.domain.model.ChannelType
import com.safeguard.app.domain.model.Contact
import com.safeguard.app.domain.model.DeliveryStatus
import com.safeguard.app.domain.model.WhatsAppMode
import com.safeguard.app.domain.repository.AlertRepository
import com.safeguard.app.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WhatsAppSender @Inject constructor(
    @ApplicationContext private val context: Context,
    private val alertRepository: AlertRepository,
    private val settingsRepository: SettingsRepository,
    private val autoSendController: WhatsAppAutoSendController
) {
    suspend fun sendWhatsAppAlert(
        sessionId: Long,
        contact: Contact,
        messageText: String
    ): ChannelResult {
        val initialResult = ChannelResult(
            sessionId = sessionId,
            channel = ChannelType.WHATSAPP,
            contactId = contact.id,
            status = DeliveryStatus.QUEUED
        )
        val resultId = alertRepository.logChannelResult(initialResult)

        return try {
            val settings = settingsRepository.settingsFlow.first()
            if (settings.whatsappMode == WhatsAppMode.AUTO) {
                autoSendController.arm()
            }

            val encodedText = URLEncoder.encode(messageText, "UTF-8")
            var cleanPhone = contact.phone.replace("+", "").replace(" ", "").replace("-", "")
            // Auto-format Indian mobile numbers for WhatsApp international requirements
            if (cleanPhone.length == 10 && cleanPhone.matches(Regex("^[6-9][0-9]{9}$"))) {
                cleanPhone = "91$cleanPhone"
            } else if (cleanPhone.length == 11 && cleanPhone.startsWith("0")) {
                cleanPhone = "91" + cleanPhone.substring(1)
            }
            val uri = Uri.parse("whatsapp://send?phone=$cleanPhone&text=$encodedText")

            var launched = false
            for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        setPackage(pkg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                    context.startActivity(intent)
                    launched = true
                    Log.i(TAG, "WhatsApp intent dispatched directly to $pkg for $cleanPhone")
                    break
                } catch (e: Exception) {
                    Log.d(TAG, "Could not open directly with $pkg: ${e.message}")
                }
            }

            if (!launched) {
                // Fallback to generic ACTION_VIEW
                val genericIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(genericIntent)
            }

            val sentResult = initialResult.copy(id = resultId, status = DeliveryStatus.SENT)
            alertRepository.updateChannelResult(sentResult)
            sentResult
        } catch (e: Exception) {
            Log.w(TAG, "WhatsApp dispatch failed: ${e.message}")
            val failedResult = initialResult.copy(
                id = resultId,
                status = DeliveryStatus.FAILED,
                error = e.message
            )
            alertRepository.updateChannelResult(failedResult)
            failedResult
        }
    }

    companion object {
        private const val TAG = "WhatsAppSender"
    }
}
