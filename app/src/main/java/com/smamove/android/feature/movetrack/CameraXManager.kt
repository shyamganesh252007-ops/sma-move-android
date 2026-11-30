package com.smamove.android.feature.movetrack

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * CameraX coordinator for live on-device posture tracking.
 *
 * Guarantees:
 * 1. Coordinates CameraX Preview and ImageAnalysis with STRATEGY_KEEP_ONLY_LATEST.
 * 2. Uses a dedicated single-threaded background executor for frame ingestion.
 * 3. Rotates and mirrors camera frames appropriately so landmarks align with screen orientation.
 * 4. Strictly closes every ImageProxy exactly once, preventing camera pipeline starvation.
 * 5. Re-enters and unbinds cleanly during lifecycle pauses or teardown.
 */
class CameraXManager(
    private val context: Context,
    private val onFrameAvailable: (Bitmap) -> Unit,
    private val onError: (String) -> Unit = {}
) {
    private val tag = "CameraXManager"

    private var cameraProvider: ProcessCameraProvider? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var preview: Preview? = null
    private var analysisExecutor: ExecutorService? = null

    private var lensFacing: Int = CameraSelector.LENS_FACING_FRONT
    private val isProcessingFrame = AtomicBoolean(false)
    private val isStarted = AtomicBoolean(false)

    /**
     * Binds CameraX Preview and ImageAnalysis use cases to the provided LifecycleOwner and PreviewView.
     * Prevents duplicate binding or leaking background executors if called multiple times.
     */
    fun startCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        useFrontCamera: Boolean = true
    ) {
        val targetFacing = if (useFrontCamera) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK

        // If already running, adjust lens facing if changed and avoid duplicating executor
        if (isStarted.get()) {
            if (lensFacing != targetFacing) {
                lensFacing = targetFacing
                bindCameraUseCases(lifecycleOwner, previewView)
            }
            return
        }

        lensFacing = targetFacing
        analysisExecutor?.shutdown()
        analysisExecutor = Executors.newSingleThreadExecutor()

        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            try {
                cameraProvider = cameraProviderFuture.get()
                bindCameraUseCases(lifecycleOwner, previewView)
                isStarted.set(true)
                Log.i(tag, "CameraX bound successfully (lensFacing=$lensFacing)")
            } catch (e: Exception) {
                val msg = "Failed to initialize CameraX: ${e.message}"
                Log.e(tag, msg, e)
                onError(msg)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun bindCameraUseCases(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView
    ) {
        val provider = cameraProvider ?: return

        // 1. Preview Use Case with explicit 4:3 target aspect ratio
        preview = Preview.Builder()
            .setTargetAspectRatio(AspectRatio.RATIO_4_3)
            .build()
            .also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

        // 2. ImageAnalysis Use Case matching 4:3 aspect ratio with backpressure KEEP_ONLY_LATEST
        imageAnalysis = ImageAnalysis.Builder()
            .setTargetAspectRatio(AspectRatio.RATIO_4_3)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()
            .also { analysis ->
                analysis.setAnalyzer(
                    analysisExecutor ?: Executors.newSingleThreadExecutor()
                ) { imageProxy ->
                    processImageProxy(imageProxy)
                }
            }

        // 3. Camera Selector
        val cameraSelector = CameraSelector.Builder()
            .requireLensFacing(lensFacing)
            .build()

        try {
            provider.unbindAll()
            provider.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                preview,
                imageAnalysis
            )
        } catch (e: Exception) {
            val msg = "Failed to bind CameraX use cases: ${e.message}"
            Log.e(tag, msg, e)
            onError(msg)
        }
    }

    private fun processImageProxy(imageProxy: ImageProxy) {
        // Prevent overlapping frame processing
        if (isProcessingFrame.getAndSet(true)) {
            imageProxy.close()
            return
        }

        try {
            val rotationDegrees = imageProxy.imageInfo.rotationDegrees
            val bitmap = imageProxy.toBitmap()

            // Rotate and mirror if front-facing
            val matrix = Matrix().apply {
                postRotate(rotationDegrees.toFloat())
                if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                    postScale(-1f, 1f, bitmap.width / 2f, bitmap.height / 2f)
                }
            }

            val rotatedBitmap = Bitmap.createBitmap(
                bitmap,
                0,
                0,
                bitmap.width,
                bitmap.height,
                matrix,
                true
            )

            // Immediately recycle original unrotated bitmap if an altered copy was instantiated
            if (rotatedBitmap != bitmap) {
                bitmap.recycle()
            }

            onFrameAvailable(rotatedBitmap)
        } catch (e: Throwable) {
            Log.e(tag, "Error processing camera frame: ${e.message}", e)
        } finally {
            // Guarantee imageProxy is closed exactly once
            imageProxy.close()
            isProcessingFrame.set(false)
        }
    }

    /**
     * Toggles between front and back camera lenses.
     */
    fun toggleCamera(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
            CameraSelector.LENS_FACING_BACK
        } else {
            CameraSelector.LENS_FACING_FRONT
        }
        if (isStarted.get()) {
            bindCameraUseCases(lifecycleOwner, previewView)
        }
    }

    /**
     * Unbinds camera use cases and shuts down the background analysis executor.
     */
    fun stopCamera() {
        if (!isStarted.getAndSet(false)) return
        try {
            cameraProvider?.unbindAll()
            analysisExecutor?.shutdown()
            analysisExecutor = null
            Log.i(tag, "CameraX resources released.")
        } catch (e: Exception) {
            Log.e(tag, "Error releasing CameraX resources: ${e.message}", e)
        }
    }
}
