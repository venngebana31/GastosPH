package com.gastosph.app.core.ocr

import android.content.Context
import android.net.Uri
import com.gastosph.app.core.common.IoDispatcher
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Raw text lines produced by on-device OCR.
 *
 * Intentionally separated from semantic receipt parsing (spec FR-RCP-004).
 */
data class OcrRecognitionResult(
    val lines: List<String>,
    val rawText: String,
)

interface ReceiptTextRecognizer {
    suspend fun recognizeFromFile(imageFile: File): OcrRecognitionResult
}

/**
 * Runs on-device text recognition using the bundled offline-capable ML Kit Latin model
 * (`com.google.mlkit:text-recognition`, spec FR-RCP-002, FR-RCP-013, NFR-OFF-003).
 *
 * Executes off the main thread (NFR-PERF-001) and requires no network access.
 */
@Singleton
class MlKitReceiptTextRecognizer @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ReceiptTextRecognizer {

    private val client by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    override suspend fun recognizeFromFile(imageFile: File): OcrRecognitionResult =
        withContext(ioDispatcher) {
            val inputImage = InputImage.fromFilePath(context, Uri.fromFile(imageFile))
            val visionText = suspendCancellableCoroutine { continuation ->
                client.process(inputImage)
                    .addOnSuccessListener { result ->
                        if (continuation.isActive) {
                            continuation.resume(result)
                        }
                    }
                    .addOnFailureListener { error ->
                        if (continuation.isActive) {
                            continuation.resumeWithException(error)
                        }
                    }
            }

            // Sort blocks/lines top-to-bottom so multi-column receipts read naturally.
            val orderedLines = visionText.textBlocks
                .sortedBy { it.boundingBox?.top ?: Int.MAX_VALUE }
                .flatMap { block ->
                    block.lines
                        .sortedBy { it.boundingBox?.top ?: Int.MAX_VALUE }
                        .map { it.text.trim() }
                        .filter { it.isNotEmpty() }
                }

            OcrRecognitionResult(
                lines = orderedLines,
                rawText = orderedLines.joinToString("\n"),
            )
        }
}
