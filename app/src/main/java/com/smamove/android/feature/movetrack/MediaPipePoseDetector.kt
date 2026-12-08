package com.smamove.android.feature.movetrack

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Single detected landmark coordinate normalized to [0.0, 1.0].
 */
data class PoseLandmarkPoint(
    val index: Int,
    val x: Float,
    val y: Float,
    val z: Float = 0f,
    val visibility: Float = 1f,
    val presence: Float = 1f
)

/**
 * Result data holder dispatched to UI overlays.
 */
data class PoseDetectionResult(
    val landmarks: List<PoseLandmarkPoint>,
    val timestampMs: Long,
    val inferenceTimeMs: Long,
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
    val candidatePoses: List<List<PoseLandmarkPoint>> =
        if (landmarks.isNotEmpty()) listOf(landmarks) else emptyList()
)

/**
 * Dedicated detector component wrapping Google MediaPipe Tasks Vision Pose Landmarker.
 *
 * Guarantees:
 * 1. Uses official pre-trained pose_landmarker_lite.task model in assets.
 * 2. Operates in RunningMode.LIVE_STREAM for asynchronous, non-blocking camera frame detection.
 * 3. Enforces monotonic timestamp ordering.
 * 4. Fails safely without throwing unhandled exceptions if model is missing or unsupported.
 * 5. Processes frames purely on-device with zero network transmission or storage.
 */
class MediaPipePoseDetector(
    private val context: Context,
    private val modelPath: String = "models/pose_landmarker_lite.task",
    private val minDetectionConfidence: Float = 0.5f,
    private val minTrackingConfidence: Float = 0.5f,
    private val minPresenceConfidence: Float = 0.5f,
    private val onResult: (PoseDetectionResult) -> Unit = {},
    private val onError: (String) -> Unit = {}
) {
    private val tag = "MediaPipePoseDetector"

    private var poseLandmarker: PoseLandmarker? = null
    private var lastFrameTimestampMs: Long = 0L
    private val isInitializing = AtomicBoolean(false)
    private val isClosed = AtomicBoolean(false)

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    init {
        initialize()
    }

    /**
     * Initializes the PoseLandmarker from the bundled asset.
     */
    fun initialize(): Boolean {
        if (isClosed.get() || isInitializing.getAndSet(true)) {
            return false
        }

        return try {
            val baseOptionsBuilder = BaseOptions.builder()
                .setModelAssetPath(modelPath)
                .setDelegate(Delegate.CPU)

            val options = PoseLandmarker.PoseLandmarkerOptions.builder()
                .setBaseOptions(baseOptionsBuilder.build())
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setNumPoses(2)
                .setMinPoseDetectionConfidence(minDetectionConfidence)
                .setMinTrackingConfidence(minTrackingConfidence)
                .setMinPosePresenceConfidence(minPresenceConfidence)
                .setResultListener { result: PoseLandmarkerResult, inputImage: MPImage ->
                    handleDetectionResult(result, inputImage)
                }
                .setErrorListener { error: RuntimeException ->
                    Log.e(tag, "MediaPipe detection error: ${error.message}", error)
                    onError(error.message ?: "Pose detection error")
                }
                .build()

            poseLandmarker = PoseLandmarker.createFromOptions(context, options)
            _isReady.value = true
            Log.i(tag, "MediaPipe PoseLandmarker initialized successfully with model: $modelPath")
            true
        } catch (e: Throwable) {
            _isReady.value = false
            poseLandmarker = null
            val errorMsg = "Failed to initialize MediaPipe PoseLandmarker: ${e.message}"
            Log.e(tag, errorMsg, e)
            onError(errorMsg)
            false
        } finally {
            isInitializing.set(false)
        }
    }

    /**
     * Dispatches an upright Bitmap frame into MediaPipe LIVE_STREAM analysis.
     * Enforces strictly monotonic timestamps in a thread-safe manner.
     */
    @Synchronized
    fun detectLiveStream(bitmap: Bitmap) {
        val landmarker = poseLandmarker ?: return
        if (isClosed.get() || !_isReady.value) return

        try {
            val mpImage = BitmapImageBuilder(bitmap).build()
            val now = SystemClock.uptimeMillis()
            val frameTimestampMs = if (now > lastFrameTimestampMs) now else lastFrameTimestampMs + 1
            lastFrameTimestampMs = frameTimestampMs

            landmarker.detectAsync(mpImage, frameTimestampMs)
        } catch (e: Throwable) {
            Log.e(tag, "Error queuing frame for MediaPipe detection: ${e.message}", e)
        }
    }

    private fun handleDetectionResult(result: PoseLandmarkerResult, inputImage: MPImage) {
        val landmarksList = result.landmarks()
        if (landmarksList.isEmpty()) {
            onResult(
                PoseDetectionResult(
                    landmarks = emptyList(),
                    timestampMs = result.timestampMs(),
                    inferenceTimeMs = 0L,
                    imageWidth = inputImage.width,
                    imageHeight = inputImage.height
                )
            )
            return
        }

        val candidatePoses = landmarksList.map { personLandmarks ->
            personLandmarks.mapIndexed { index, landmark ->
                PoseLandmarkPoint(
                    index = index,
                    x = landmark.x(),
                    y = landmark.y(),
                    z = landmark.z(),
                    visibility = if (landmark.visibility().isPresent) landmark.visibility().get() else 1f,
                    presence = if (landmark.presence().isPresent) landmark.presence().get() else 1f
                )
            }
        }

        onResult(
            PoseDetectionResult(
                landmarks = candidatePoses.firstOrNull() ?: emptyList(),
                timestampMs = result.timestampMs(),
                inferenceTimeMs = 0L,
                imageWidth = inputImage.width,
                imageHeight = inputImage.height,
                candidatePoses = candidatePoses
            )
        )
    }

    /**
     * Safely closes the PoseLandmarker and releases native resources.
     */
    @Synchronized
    fun close() {
        if (isClosed.getAndSet(true)) return
        _isReady.value = false
        try {
            poseLandmarker?.close()
        } catch (e: Throwable) {
            Log.e(tag, "Error closing PoseLandmarker: ${e.message}", e)
        } finally {
            poseLandmarker = null
        }
    }
}
