package com.safeguard.app.data.local.evidence

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Handles hardware-backed AES-256-GCM encryption and decryption for sensitive
 * emergency evidence (photos, audio clips) in internal app storage.
 */
@Singleton
class EncryptedEvidenceStorage(
    @ApplicationContext private val context: Context,
    private val fallbackKey: SecretKey? = null
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(context, null)

    private val keyStore: KeyStore? = if (fallbackKey == null) {
        KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
    } else {
        null
    }

    private val evidenceDir: File = File(context.filesDir, "evidence").apply {
        if (!exists()) mkdirs()
    }

    init {
        if (fallbackKey == null) {
            ensureSecretKeyExists()
        }
    }

    private fun ensureSecretKeyExists() {
        val ks = keyStore ?: return
        if (!ks.containsAlias(KEY_ALIAS)) {
            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                KEYSTORE_PROVIDER
            )
            val keyGenSpec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()

            keyGenerator.init(keyGenSpec)
            keyGenerator.generateKey()
            Log.i(TAG, "Hardware-backed AES-256 key generated in Android Keystore.")
        }
    }

    private fun getSecretKey(): SecretKey {
        if (fallbackKey != null) return fallbackKey
        return (keyStore!!.getEntry(KEY_ALIAS, null) as KeyStore.SecretKeyEntry).secretKey
    }

    /**
     * Encrypts a source file (e.g. captured photo or audio clip) into internal storage with AES-GCM.
     * The 12-byte IV is prepended to the output file.
     */
    @Synchronized
    fun encryptAndSave(sourceFile: File, targetFileName: String): File? {
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getSecretKey())
            val iv = cipher.iv

            val targetFile = File(evidenceDir, targetFileName)
            val sourceBytes = sourceFile.readBytes()
            val encryptedBytes = cipher.doFinal(sourceBytes)

            FileOutputStream(targetFile).use { fos ->
                fos.write(iv)
                fos.write(encryptedBytes)
            }

            Log.i(TAG, "Encrypted ${sourceFile.name} (${sourceBytes.size} bytes) -> ${targetFile.name} (${targetFile.length()} bytes)")
            targetFile
        } catch (e: Exception) {
            Log.e(TAG, "Failed to encrypt evidence file ${sourceFile.name}", e)
            null
        }
    }

    /**
     * Decrypts an AES-GCM encrypted evidence file and returns its plaintext bytes.
     */
    @Synchronized
    fun decrypt(encryptedFile: File): ByteArray? {
        return try {
            if (!encryptedFile.exists() || encryptedFile.length() < GCM_IV_LENGTH) {
                return null
            }

            val fileBytes = encryptedFile.readBytes()
            val iv = fileBytes.copyOfRange(0, GCM_IV_LENGTH)
            val cipherText = fileBytes.copyOfRange(GCM_IV_LENGTH, fileBytes.size)

            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(GCM_TAG_LENGTH, iv)
            cipher.init(Cipher.DECRYPT_MODE, getSecretKey(), spec)

            cipher.doFinal(cipherText)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decrypt evidence file ${encryptedFile.name}", e)
            null
        }
    }

    fun getAllEvidenceFiles(): List<File> {
        return evidenceDir.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() } ?: emptyList()
    }

    fun deleteEvidenceFile(file: File): Boolean {
        return try {
            if (file.exists() && file.parentFile == evidenceDir) {
                file.delete()
            } else {
                false
            }
        } catch (e: Exception) {
            false
        }
    }

    fun deleteAllEvidence(): Int {
        var count = 0
        getAllEvidenceFiles().forEach {
            if (it.delete()) count++
        }
        return count
    }

    /**
     * Purges evidence older than [retentionDays] to prevent storing sensitive data forever.
     */
    fun purgeExpiredEvidence(retentionDays: Int = 7): Int {
        val cutoff = System.currentTimeMillis() - (retentionDays * 24 * 60 * 60 * 1000L)
        var count = 0
        getAllEvidenceFiles().forEach { file ->
            if (file.lastModified() < cutoff && file.delete()) {
                count++
            }
        }
        if (count > 0) {
            Log.i(TAG, "Purged $count expired evidence files older than $retentionDays days.")
        }
        return count
    }

    /**
     * Safely logs evidence capture failure without blocking or halting emergency dispatch.
     */
    fun recordCaptureFailure(type: String, reason: String) {
        Log.w(TAG, "Evidence capture failure recorded for type=$type: $reason")
    }

    companion object {
        private const val TAG = "EncryptedEvidence"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "safeguard_evidence_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_LENGTH = 128
    }
}
