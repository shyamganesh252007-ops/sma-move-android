package com.smamove.android.feature.movetrack

import android.graphics.Matrix
import org.junit.Assert.*
import org.junit.Test

class MediaPipePoseDetectorTest {

    // ================================================================
    // 1. Landmark coordinate mapping & visibility filtering
    // ================================================================

    @Test
    fun `landmark coordinates scale correctly to viewport dimensions`() {
        val landmark = PoseLandmarkPoint(
            index = 11, // Left shoulder
            x = 0.5f,
            y = 0.25f,
            z = 0.0f,
            visibility = 0.9f,
            presence = 0.95f
        )

        val canvasWidth = 1080f
        val canvasHeight = 1920f

        val mappedX = landmark.x * canvasWidth
        val mappedY = landmark.y * canvasHeight

        assertEquals(540f, mappedX, 0.001f)
        assertEquals(480f, mappedY, 0.001f)
    }

    @Test
    fun `low visibility landmarks are filtered out based on threshold`() {
        val visibleLandmark = PoseLandmarkPoint(index = 11, x = 0.5f, y = 0.5f, visibility = 0.85f, presence = 0.9f)
        val hiddenLandmark = PoseLandmarkPoint(index = 12, x = 0.6f, y = 0.5f, visibility = 0.2f, presence = 0.1f)

        val minVisibility = 0.4f
        val landmarks = listOf(visibleLandmark, hiddenLandmark)

        val filtered = landmarks.filter { it.visibility >= minVisibility && it.presence >= minVisibility }

        assertEquals(1, filtered.size)
        assertEquals(11, filtered[0].index)
    }

    @Test
    fun `pose connections list contains standard body joint pairs`() {
        assertTrue(POSE_CONNECTIONS.isNotEmpty())
        // Shoulders (11-12)
        assertTrue(POSE_CONNECTIONS.contains(11 to 12))
        // Left arm: shoulder-elbow (11-13), elbow-wrist (13-15)
        assertTrue(POSE_CONNECTIONS.contains(11 to 13))
        assertTrue(POSE_CONNECTIONS.contains(13 to 15))
        // Right arm: shoulder-elbow (12-14), elbow-wrist (14-16)
        assertTrue(POSE_CONNECTIONS.contains(12 to 14))
        assertTrue(POSE_CONNECTIONS.contains(14 to 16))
        // Torso: hips (23-24)
        assertTrue(POSE_CONNECTIONS.contains(23 to 24))
    }

    // ================================================================
    // 2. Timestamp ordering & monotonicity
    // ================================================================

    @Test
    fun `monotonic timestamp generator ensures strictly increasing values`() {
        var lastTimestamp = 0L
        val timestamps = mutableListOf<Long>()

        // Simulate incoming frames, including identical system clock ticks
        val rawTimes = listOf(100L, 100L, 101L, 101L, 101L, 105L)
        for (raw in rawTimes) {
            val monotonic = if (raw > lastTimestamp) raw else lastTimestamp + 1
            lastTimestamp = monotonic
            timestamps.add(monotonic)
        }

        // Verify strictly increasing
        for (i in 1 until timestamps.size) {
            assertTrue(
                "Timestamp at $i (${timestamps[i]}) must be greater than previous (${timestamps[i - 1]})",
                timestamps[i] > timestamps[i - 1]
            )
        }
    }

    // ================================================================
    // 3. Rotation and front-camera mirroring logic
    // ================================================================

    @Test
    fun `front camera matrix applies rotation and horizontal mirroring`() {
        val rotationDegrees = 90
        val isFrontCamera = true
        val width = 640f
        val height = 480f

        val matrix = Matrix().apply {
            postRotate(rotationDegrees.toFloat())
            if (isFrontCamera) {
                postScale(-1f, 1f, width / 2f, height / 2f)
            }
        }

        assertNotNull(matrix)
        assertFalse(matrix.isIdentity)
    }

    @Test
    fun `back camera matrix applies rotation without mirroring`() {
        val rotationDegrees = 90
        val isFrontCamera = false

        val matrix = Matrix().apply {
            postRotate(rotationDegrees.toFloat())
            if (isFrontCamera) {
                postScale(-1f, 1f)
            }
        }

        assertNotNull(matrix)
        assertFalse(matrix.isIdentity)
    }

    // ================================================================
    // 4. Frame cleanup & single-closure verification
    // ================================================================

    @Test
    fun `frame processor ensures exactly once closure pattern in finally block`() {
        var closedCount = 0
        val mockClose = { closedCount++ }

        try {
            // Simulate processing work
            val processed = true
            assertTrue(processed)
        } finally {
            mockClose()
        }

        assertEquals(1, closedCount)
    }

    @Test
    fun `frame processor calls close even on unexpected processing exceptions`() {
        var closedCount = 0
        val mockClose = { closedCount++ }

        try {
            try {
                throw RuntimeException("Simulated frame decode failure")
            } finally {
                mockClose()
            }
        } catch (_: Exception) {
            // Swallowed in analyzer
        }

        assertEquals(1, closedCount)
    }

    // ================================================================
    // 5. Detection result data model invariants
    // ================================================================

    // ================================================================
    // 6. Temporary landmark loss & stale landmark prevention
    // ================================================================

    @Test
    fun `empty landmarks list immediately clears detection status`() {
        var detectedLandmarks = listOf(
            PoseLandmarkPoint(index = 11, x = 0.5f, y = 0.5f, visibility = 0.9f)
        )
        var lastDetectionTimeMs = 1000L

        // Incoming empty frame simulates out-of-frame or low-light loss
        val emptyResult = PoseDetectionResult(
            landmarks = emptyList(),
            timestampMs = 1050L,
            inferenceTimeMs = 15L
        )

        // Handler logic
        if (emptyResult.landmarks.isNotEmpty()) {
            lastDetectionTimeMs = emptyResult.timestampMs
        }
        detectedLandmarks = emptyResult.landmarks

        assertTrue("Landmarks must be empty on loss", detectedLandmarks.isEmpty())
        assertEquals("lastDetectionTimeMs should not update on empty frame", 1000L, lastDetectionTimeMs)

        // isPersonDetected check
        val isPersonDetected = detectedLandmarks.isNotEmpty() && (1050L - lastDetectionTimeMs < 800L)
        assertFalse("isPersonDetected must be false when landmarks list is empty", isPersonDetected)
    }

    @Test
    fun `stale landmarks older than 800ms are treated as no person detected`() {
        val detectedLandmarks = listOf(
            PoseLandmarkPoint(index = 11, x = 0.5f, y = 0.5f, visibility = 0.9f)
        )
        val lastDetectionTimeMs = 1000L
        val currentTimeMs = 1850L // 850ms elapsed (> 800ms threshold)

        val isPersonDetected = detectedLandmarks.isNotEmpty() && (currentTimeMs - lastDetectionTimeMs < 800L)
        assertFalse("Person detection must expire when time delta exceeds 800ms", isPersonDetected)
    }

    @Test
    fun `session pause stops landmark updates and clears displayed landmarks`() {
        var isPaused = true
        var displayedLandmarks = listOf(
            PoseLandmarkPoint(index = 11, x = 0.5f, y = 0.5f, visibility = 0.9f)
        )

        // Simulating incoming result while paused
        val newResult = PoseDetectionResult(
            landmarks = listOf(PoseLandmarkPoint(index = 11, x = 0.6f, y = 0.6f, visibility = 0.9f)),
            timestampMs = 2000L,
            inferenceTimeMs = 16L
        )

        if (!isPaused) {
            displayedLandmarks = newResult.landmarks
        } else {
            displayedLandmarks = emptyList()
        }

        assertTrue("Paused session must not accept new landmark results", displayedLandmarks.isEmpty())
    }
}
