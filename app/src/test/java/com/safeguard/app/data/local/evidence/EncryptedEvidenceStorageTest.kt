package com.safeguard.app.data.local.evidence

import android.content.Context
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class EncryptedEvidenceStorageTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var testKey: SecretKey
    private lateinit var storage: EncryptedEvidenceStorage
    private lateinit var filesDir: File

    @Before
    fun setup() {
        filesDir = tempFolder.newFolder("app_files")
        context = mockk(relaxed = true)
        every { context.filesDir } returns filesDir

        val keyGen = KeyGenerator.getInstance("AES")
        keyGen.init(256)
        testKey = keyGen.generateKey()

        storage = EncryptedEvidenceStorage(context, testKey)
    }

    @Test
    fun `encrypt and decrypt round trip succeeds`() {
        val originalText = "EMERGENCY_EVIDENCE_AUDIO_OR_PHOTO_DATA_12345"
        val sourceFile = File(filesDir, "sample_raw.bin").apply {
            writeBytes(originalText.toByteArray(Charsets.UTF_8))
        }

        val encryptedFile = storage.encryptAndSave(sourceFile, "sample_encrypted.bin.enc")
        assertNotNull(encryptedFile)
        assertTrue(encryptedFile!!.exists())
        // Encrypted file has 12 bytes IV + ciphertext + 16 bytes tag
        assertTrue(encryptedFile.length() > originalText.length)

        val decryptedBytes = storage.decrypt(encryptedFile)
        assertNotNull(decryptedBytes)
        assertEquals(originalText, String(decryptedBytes!!, Charsets.UTF_8))
    }

    @Test
    fun `tampered encrypted file fails authentication tag check and returns null`() {
        val originalText = "CONFIDENTIAL_AUDIO"
        val sourceFile = File(filesDir, "sample.bin").apply {
            writeBytes(originalText.toByteArray(Charsets.UTF_8))
        }

        val encryptedFile = storage.encryptAndSave(sourceFile, "tampered.bin.enc")!!
        val bytes = encryptedFile.readBytes()
        // Tamper with the last byte of the ciphertext / tag
        bytes[bytes.size - 1] = (bytes[bytes.size - 1].toInt() xor 0xFF).toByte()
        encryptedFile.writeBytes(bytes)

        val decrypted = storage.decrypt(encryptedFile)
        assertNull("Tampered file must fail GCM authentication check", decrypted)
    }

    @Test
    fun `file listing and deletion work accurately`() {
        val dummy1 = File(filesDir, "f1.bin").apply { writeText("data1") }
        val dummy2 = File(filesDir, "f2.bin").apply { writeText("data2") }

        storage.encryptAndSave(dummy1, "photo_1.jpg.enc")
        storage.encryptAndSave(dummy2, "audio_1.m4a.enc")

        val files = storage.getAllEvidenceFiles()
        assertEquals(2, files.size)

        val target = files.first { it.name == "photo_1.jpg.enc" }
        val deleted = storage.deleteEvidenceFile(target)
        assertTrue(deleted)
        assertEquals(1, storage.getAllEvidenceFiles().size)

        val clearedCount = storage.deleteAllEvidence()
        assertEquals(1, clearedCount)
        assertEquals(0, storage.getAllEvidenceFiles().size)
    }
}
