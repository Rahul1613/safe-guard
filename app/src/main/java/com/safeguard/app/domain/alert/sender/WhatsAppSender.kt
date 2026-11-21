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
            val cleanPhone = contact.phone.replace("+", "").replace(" ", "").replace("-", "")
            val uri = Uri.parse("whatsapp://send?phone=$cleanPhone&text=$encodedText")

            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                Log.i(TAG, "WhatsApp intent dispatched to $cleanPhone")
                val sentResult = initialResult.copy(id = resultId, status = DeliveryStatus.SENT)
                alertRepository.updateChannelResult(sentResult)
                sentResult
            } else {
                // Fallback to web wa.me
                val webUri = Uri.parse("https://api.whatsapp.com/send?phone=$cleanPhone&text=$encodedText")
                val webIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
                val sentResult = initialResult.copy(id = resultId, status = DeliveryStatus.SENT)
                alertRepository.updateChannelResult(sentResult)
                sentResult
            }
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
