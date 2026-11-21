package com.safeguard.app.domain.ocr

import android.graphics.Bitmap
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.regex.Pattern
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class PlateOcrScanner @Inject constructor() {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun scanLicensePlate(bitmap: Bitmap): String? =
        suspendCancellableCoroutine { continuation ->
            val image = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val fullText = visionText.text
                    val detectedPlate = extractIndianPlate(fullText)
                    Log.i(TAG, "OCR scan result: detected='$detectedPlate' from raw text: '$fullText'")
                    continuation.resume(detectedPlate)
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "ML Kit OCR failed: ${e.message}", e)
                    continuation.resume(null)
                }
        }

    fun extractIndianPlate(rawText: String): String? {
        val normalized = rawText.uppercase()
            .replace("\n", " ")
            .replace(".", "")

        val matcher = PLATE_PATTERN.matcher(normalized)
        if (matcher.find()) {
            val rawMatch = matcher.group()
            return cleanPlateFormat(rawMatch)
        }
        return null
    }

    private fun cleanPlateFormat(plate: String): String {
        val clean = plate.replace("-", " ").replace("\\s+".toRegex(), " ").trim()
        return clean
    }

    companion object {
        private const val TAG = "PlateOcrScanner"
        // Regex matches Indian plates: 2 letters state + 1-2 digits RTO (optional Delhi letter) + 1-3 letters series + 4 digits
        // Examples: MH 02 AB 1234, DL 1C AA 1111, KA 05 M 9999, HR 26 DQ 5555
        private val PLATE_PATTERN = Pattern.compile(
            "\\b[A-Z]{2}[ -]?[0-9]{1,2}[A-Z]?[ -]?[A-Z]{1,3}[ -]?[0-9]{4}\\b"
        )
    }
}
