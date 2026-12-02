package com.smamove.android.feature.records.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Progress update emitted while scanning multi-page documents on-device.
 */
data class OcrProgress(
    val currentPage: Int,
    val totalPages: Int
)

/**
 * Result of genuine on-device OCR execution via Google ML Kit Text Recognition.
 */
sealed class OnDeviceOcrOutcome {
    data class Success(
        val text: String,
        val pagesProcessed: Int,
        val totalPages: Int,
        val truncatedByPageCap: Boolean = false
    ) : OnDeviceOcrOutcome()

    data class NoTextFound(
        val pagesProcessed: Int,
        val totalPages: Int
    ) : OnDeviceOcrOutcome()

    data class Error(
        val message: String,
        val cause: Throwable? = null
    ) : OnDeviceOcrOutcome()
}

/**
 * Performs 100% on-device OCR on user-selected JPEG, PNG, and PDF medical documents.
 *
 * - Images are decoded with [ImageDecoder] (respecting EXIF orientation and bounded to [MAX_BITMAP_DIMENSION_PX]).
 * - PDFs are rendered page-by-page using Android [PdfRenderer] up to [MAX_PDF_PAGES] pages.
 * - Text recognition runs locally via Google ML Kit Latin-script [TextRecognizer].
 * - Never transmits document images, bitmaps, or recognized text off the device.
 */
object OnDeviceOcrProcessor {

    private const val MAX_BITMAP_DIMENSION_PX = 2048
    private const val PDF_RENDER_SCALE = 2.0f
    const val MAX_PDF_PAGES = 10

    private val SUPPORTED_IMAGE_MIME_TYPES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png"
    )

    private const val MIME_PDF = "application/pdf"

    suspend fun extractText(
        context: Context,
        uri: Uri,
        mimeType: String,
        onProgress: (OcrProgress) -> Unit = {}
    ): OnDeviceOcrOutcome = withContext(Dispatchers.IO) {
        val normalizedMime = mimeType.lowercase().trim()
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

        try {
            when {
                normalizedMime == MIME_PDF -> {
                    processPdf(
                        context = context,
                        uri = uri,
                        recognizer = recognizer,
                        onProgress = onProgress
                    )
                }

                normalizedMime in SUPPORTED_IMAGE_MIME_TYPES -> {
                    onProgress(OcrProgress(currentPage = 1, totalPages = 1))
                    processImage(
                        context = context,
                        uri = uri,
                        recognizer = recognizer
                    )
                }

                else -> {
                    OnDeviceOcrOutcome.Error(
                        message = "Unsupported file format ($mimeType) for on-device OCR. Please select a JPEG, PNG, or PDF document."
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (se: SecurityException) {
            OnDeviceOcrOutcome.Error(
                message = "Permission to read the selected document expired. Please select the file again.",
                cause = se
            )
        } catch (oom: OutOfMemoryError) {
            OnDeviceOcrOutcome.Error(
                message = "The document is too large to process in device memory. Try a smaller image or PDF.",
                cause = oom
            )
        } catch (t: Throwable) {
            OnDeviceOcrOutcome.Error(
                message = "Could not extract text from the selected document: ${t.localizedMessage ?: "unreadable file"}.",
                cause = t
            )
        } finally {
            recognizer.close()
        }
    }

    private suspend fun processImage(
        context: Context,
        uri: Uri,
        recognizer: TextRecognizer
    ): OnDeviceOcrOutcome {
        currentCoroutineContext().ensureActive()

        val bitmap = decodeBoundedBitmap(context, uri)
            ?: return OnDeviceOcrOutcome.Error(
                message = "Unable to decode the selected image. The file may be corrupted or unreadable."
            )

        return try {
            currentCoroutineContext().ensureActive()
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            val recognized = recognizer.process(inputImage).awaitResult()
            val cleanedText = recognized.text.trim()

            if (cleanedText.isBlank()) {
                OnDeviceOcrOutcome.NoTextFound(pagesProcessed = 1, totalPages = 1)
            } else {
                OnDeviceOcrOutcome.Success(
                    text = cleanedText,
                    pagesProcessed = 1,
                    totalPages = 1,
                    truncatedByPageCap = false
                )
            }
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    private suspend fun processPdf(
        context: Context,
        uri: Uri,
        recognizer: TextRecognizer,
        onProgress: (OcrProgress) -> Unit
    ): OnDeviceOcrOutcome {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null

        return try {
            pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: return OnDeviceOcrOutcome.Error(
                    message = "Unable to open the selected PDF file."
                )

            renderer = PdfRenderer(pfd)
            val totalPages = renderer.pageCount
            if (totalPages <= 0) {
                return OnDeviceOcrOutcome.Error(
                    message = "The selected PDF contains no readable pages."
                )
            }

            val pagesToProcess = min(totalPages, MAX_PDF_PAGES)
            val truncatedByPageCap = totalPages > MAX_PDF_PAGES
            val pageTexts = mutableListOf<String>()

            for (pageIndex in 0 until pagesToProcess) {
                currentCoroutineContext().ensureActive()
                onProgress(OcrProgress(currentPage = pageIndex + 1, totalPages = pagesToProcess))

                val pageText = renderAndRecognizePdfPage(
                    renderer = renderer,
                    pageIndex = pageIndex,
                    recognizer = recognizer
                )
                if (pageText.isNotBlank()) {
                    pageTexts.add(pageText)
                }
            }

            val combinedText = pageTexts.joinToString(separator = "\n\n").trim()
            if (combinedText.isBlank()) {
                OnDeviceOcrOutcome.NoTextFound(
                    pagesProcessed = pagesToProcess,
                    totalPages = totalPages
                )
            } else {
                OnDeviceOcrOutcome.Success(
                    text = combinedText,
                    pagesProcessed = pagesToProcess,
                    totalPages = totalPages,
                    truncatedByPageCap = truncatedByPageCap
                )
            }
        } finally {
            try {
                renderer?.close()
            } catch (_: Throwable) {
            }
            try {
                pfd?.close()
            } catch (_: Throwable) {
            }
        }
    }

    private suspend fun renderAndRecognizePdfPage(
        renderer: PdfRenderer,
        pageIndex: Int,
        recognizer: TextRecognizer
    ): String {
        var page: PdfRenderer.Page? = null
        var bitmap: Bitmap? = null

        return try {
            page = renderer.openPage(pageIndex)
            val (targetWidth, targetHeight) = computeTargetDimensions(
                sourceWidth = page.width,
                sourceHeight = page.height,
                preferredScale = PDF_RENDER_SCALE
            )

            bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888).apply {
                Canvas(this).drawColor(Color.WHITE)
            }

            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            currentCoroutineContext().ensureActive()

            val inputImage = InputImage.fromBitmap(bitmap, 0)
            val recognized = recognizer.process(inputImage).awaitResult()
            recognized.text.trim()
        } finally {
            if (bitmap != null && !bitmap.isRecycled) {
                bitmap.recycle()
            }
            try {
                page?.close()
            } catch (_: Throwable) {
            }
        }
    }

    private fun decodeBoundedBitmap(context: Context, uri: Uri): Bitmap? {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val srcWidth = info.size.width
            val srcHeight = info.size.height
            val maxDim = max(srcWidth, srcHeight)
            if (maxDim > MAX_BITMAP_DIMENSION_PX && maxDim > 0) {
                val scale = MAX_BITMAP_DIMENSION_PX.toFloat() / maxDim.toFloat()
                val targetW = max(1, (srcWidth * scale).roundToInt())
                val targetH = max(1, (srcHeight * scale).roundToInt())
                decoder.setTargetSize(targetW, targetH)
            }
        }
    }

    private fun computeTargetDimensions(
        sourceWidth: Int,
        sourceHeight: Int,
        preferredScale: Float
    ): Pair<Int, Int> {
        val safeWidth = max(1, sourceWidth)
        val safeHeight = max(1, sourceHeight)
        val scaledWidth = safeWidth * preferredScale
        val scaledHeight = safeHeight * preferredScale
        val maxScaled = max(scaledWidth, scaledHeight)

        val clampFactor = if (maxScaled > MAX_BITMAP_DIMENSION_PX) {
            MAX_BITMAP_DIMENSION_PX.toFloat() / maxScaled
        } else {
            1.0f
        }

        val finalWidth = max(1, (scaledWidth * clampFactor).roundToInt())
        val finalHeight = max(1, (scaledHeight * clampFactor).roundToInt())
        return finalWidth to finalHeight
    }

    private suspend fun Task<Text>.awaitResult(): Text =
        suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { result ->
                if (continuation.isActive) {
                    continuation.resume(result)
                }
            }
            addOnFailureListener { exception ->
                if (continuation.isActive) {
                    continuation.resumeWithException(exception)
                }
            }
            addOnCanceledListener {
                if (continuation.isActive) {
                    continuation.cancel()
                }
            }
        }
}
