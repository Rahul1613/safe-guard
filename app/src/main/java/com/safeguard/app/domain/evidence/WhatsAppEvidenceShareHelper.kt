package com.safeguard.app.domain.evidence

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.safeguard.app.data.local.evidence.EncryptedEvidenceStorage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Utility enabling 1-tap sharing of decrypted emergency evidence files
 * directly to WhatsApp contacts or other secure messaging channels.
 */
@Singleton
class WhatsAppEvidenceShareHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val encryptedStorage: EncryptedEvidenceStorage
) {

    /**
     * Decrypts the latest evidence photo or audio clip temporarily into a cache file
     * and triggers Android Intent to send it directly to WhatsApp.
     */
    fun shareLatestEvidenceToWhatsApp(phoneNumber: String? = null): Boolean {
        return try {
            val files = encryptedStorage.getAllEvidenceFiles()
            if (files.isEmpty()) {
                Log.w(TAG, "No evidence files available to share.")
                return false
            }

            // Pick the latest evidence file
            val latestEncryptedFile = files.sortedByDescending { it.lastModified() }.first()
            val decryptedBytes = encryptedStorage.decrypt(latestEncryptedFile)
            if (decryptedBytes == null) {
                Log.e(TAG, "Failed to decrypt latest evidence file for sharing.")
                return false
            }

            val isAudio = latestEncryptedFile.name.contains("audio")
            val extension = if (isAudio) ".mp4" else ".jpg"
            val mimeType = if (isAudio) "audio/mp4" else "image/jpeg"

            // Write to app cache dir for FileProvider
            val shareCacheDir = File(context.cacheDir, "evidence_share").apply { mkdirs() }
            val tempShareFile = File(shareCacheDir, "SafeGuard_Evidence_${System.currentTimeMillis()}$extension")
            tempShareFile.writeBytes(decryptedBytes)

            val contentUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempShareFile
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "SafeGuard Emergency Alert Evidence: Captured securely during an active SOS emergency."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

                // If phone number is specified, target WhatsApp directly
                if (!phoneNumber.isNullOrBlank()) {
                    val cleanPhone = phoneNumber.replace("+", "").replace(" ", "").replace("-", "")
                    putExtra("jid", "$cleanPhone@s.whatsapp.net")
                }
                setPackage("com.whatsapp")
            }

            // Verify if WhatsApp is installed, otherwise fallback to standard share chooser
            val pm = context.packageManager
            if (intent.resolveActivity(pm) != null) {
                context.startActivity(intent)
            } else {
                Log.i(TAG, "WhatsApp not installed, launching generic system chooser.")
                val chooser = Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = mimeType
                        putExtra(Intent.EXTRA_STREAM, contentUri)
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "SafeGuard Emergency Alert Evidence: Captured securely during an active SOS emergency."
                        )
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                    "Share SafeGuard Emergency Evidence"
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }

            // Schedule secure shred/cleanup of the temporary decrypted cache file after share handoff
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                kotlinx.coroutines.delay(60_000L) // 1 minute cleanup window
                secureShredTempFile(tempShareFile)
            }

            true
        } catch (e: Exception) {
            Log.e(TAG, "Error sharing evidence: ${e.message}", e)
            false
        }
    }

    /**
     * Securely overwrites the temporary decrypted evidence file with zeros before deletion
     * to eliminate forensic artifact recovery from internal storage cache.
     */
    private fun secureShredTempFile(file: File) {
        if (!file.exists()) return
        try {
            val length = file.length()
            val randomBytes = ByteArray(4096)
            java.io.RandomAccessFile(file, "rws").use { raf ->
                var written = 0L
                while (written < length) {
                    val toWrite = minOf(randomBytes.size.toLong(), length - written).toInt()
                    raf.write(randomBytes, 0, toWrite)
                    written += toWrite
                }
            }
            Log.d(TAG, "Securely shredded temporary share file: ${file.name}")
        } catch (e: Exception) {
            Log.w(TAG, "Shredding temp file encountered an issue: ${e.message}")
        } finally {
            file.delete()
        }
    }

    companion object {
        private const val TAG = "WhatsAppEvidenceShare"
    }
}
