package com.smamove.android.feature.movetrack

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests verifying Day 3 Task 7 Phase 3:
 * Camera Preview & MediaPipe Pose Overlay Alignment.
 */
class PoseCoordinateTransformerTest {

    private val tolerance = 0.001f

    // ================================================================
    // 1. Centered Subject Alignment
    // ================================================================

    @Test
    fun `centered subject (0_5, 0_5) maps exactly to canvas center regardless of aspect ratio or dimensions`() {
        // Test varying canvas and image dimensions
        val testCases = listOf(
            Triple(Pair(480, 640), Pair(1080f, 1920f), "Tall portrait phone"),
            Triple(Pair(640, 480), Pair(1920f, 1080f), "Landscape screen"),
            Triple(Pair(480, 640), Pair(1080f, 1080f), "Square viewport"),
            Triple(Pair(720, 1280), Pair(800f, 1600f), "Different aspect ratios")
        )

        for ((imageSize, canvasSize, description) in testCases) {
            val (imgW, imgH) = imageSize
            val (canW, canH) = canvasSize

            val offset = PoseCoordinateTransformer.transformNormalizedToCanvas(
                normalizedX = 0.5f,
                normalizedY = 0.5f,
                imageWidth = imgW,
                imageHeight = imgH,
                canvasWidth = canW,
                canvasHeight = canH
            )

            assertEquals("$description - Center X mismatch", canW / 2f, offset.x, tolerance)
            assertEquals("$description - Center Y mismatch", canH / 2f, offset.y, tolerance)
        }
    }

    @Test
    fun `centered raw sensor coordinate remains centered under all rotations and front-rear modes`() {
        val rotations = listOf(0, 90, 180, 270)
        val frontCameraModes = listOf(true, false)

        for (rot in rotations) {
            for (isFront in frontCameraModes) {
                val offset = PoseCoordinateTransformer.transformRawToCanvas(
                    rawX = 0.5f,
                    rawY = 0.5f,
                    sensorWidth = 640,
                    sensorHeight = 480,
                    canvasWidth = 1080f,
                    canvasHeight = 2400f,
                    rotationDegrees = rot,
                    isFrontCamera = isFront
                )

                assertEquals("Rotation $rot isFront=$isFront - Center X mismatch", 540f, offset.x, tolerance)
                assertEquals("Rotation $rot isFront=$isFront - Center Y mismatch", 1200f, offset.y, tolerance)
            }
        }
    }

    // ================================================================
    // 2. Portrait Aspect-Ratio Cropping (FILL_CENTER)
    // ================================================================

    @Test
    fun `portrait canvas taller than camera stream scales uniformly and crops left and right equally`() {
        // Canvas: 1080 x 1920 (aspect ratio 9/16 = 0.5625)
        // Camera frame: 480 x 640 (aspect ratio 3/4 = 0.75)
        // Stream is wider than canvas -> scaled by height:
        // Scale = 1920 / 640 = 3.0
        // Scaled dimensions: width = 480 * 3.0 = 1440, height = 1920
        // Excess width = 1440 - 1080 = 360 px -> cropped by 180 px on left and 180 px on right
        val canvasW = 1080f
        val canvasH = 1920f
        val imgW = 480
        val imgH = 640

        // Test vertical coordinates: no crop in vertical direction
        val topOffset = PoseCoordinateTransformer.transformNormalizedToCanvas(0.5f, 0.0f, imgW, imgH, canvasW, canvasH)
        val bottomOffset = PoseCoordinateTransformer.transformNormalizedToCanvas(0.5f, 1.0f, imgW, imgH, canvasW, canvasH)
        assertEquals(0f, topOffset.y, tolerance)
        assertEquals(1920f, bottomOffset.y, tolerance)

        // Test horizontal coordinates:
        // Center (0.5) is at 540
        val centerOffset = PoseCoordinateTransformer.transformNormalizedToCanvas(0.5f, 0.5f, imgW, imgH, canvasW, canvasH)
        assertEquals(540f, centerOffset.x, tolerance)

        // Frame left edge (0.0): 540 + (0 - 0.5) * 1440 = 540 - 720 = -180 px (cropped offscreen by 180px)
        val frameLeft = PoseCoordinateTransformer.transformNormalizedToCanvas(0.0f, 0.5f, imgW, imgH, canvasW, canvasH)
        assertEquals(-180f, frameLeft.x, tolerance)

        // Frame right edge (1.0): 540 + (1 - 0.5) * 1440 = 540 + 720 = 1260 px
        val frameRight = PoseCoordinateTransformer.transformNormalizedToCanvas(1.0f, 0.5f, imgW, imgH, canvasW, canvasH)
        assertEquals(1260f, frameRight.x, tolerance)

        // Visible screen left edge (x = 0): normalized u = (180) / 1440 = 0.125
        val visibleLeft = PoseCoordinateTransformer.transformNormalizedToCanvas(0.125f, 0.5f, imgW, imgH, canvasW, canvasH)
        assertEquals(0f, visibleLeft.x, tolerance)

        // Visible screen right edge (x = 1080): normalized u = (1440 - 180) / 1440 = 0.875
        val visibleRight = PoseCoordinateTransformer.transformNormalizedToCanvas(0.875f, 0.5f, imgW, imgH, canvasW, canvasH)
        assertEquals(1080f, visibleRight.x, tolerance)
    }

    // ================================================================
    // 3. Landscape Aspect-Ratio Cropping (FILL_CENTER)
    // ================================================================

    @Test
    fun `landscape canvas wider than camera stream scales uniformly and crops top and bottom equally`() {
        // Canvas: 1920 x 1080 (aspect ratio 16/9 = 1.7778)
        // Camera frame: 640 x 480 (aspect ratio 4/3 = 1.3333)
        // Stream is taller than canvas -> scaled by width:
        // Scale = 1920 / 640 = 3.0
        // Scaled dimensions: width = 1920, height = 480 * 3.0 = 1440
        // Excess height = 1440 - 1080 = 360 px -> cropped by 180 px on top and 180 px on bottom
        val canvasW = 1920f
        val canvasH = 1080f
        val imgW = 640
        val imgH = 480

        // Test horizontal coordinates: no crop in horizontal direction
        val leftOffset = PoseCoordinateTransformer.transformNormalizedToCanvas(0.0f, 0.5f, imgW, imgH, canvasW, canvasH)
        val rightOffset = PoseCoordinateTransformer.transformNormalizedToCanvas(1.0f, 0.5f, imgW, imgH, canvasW, canvasH)
        assertEquals(0f, leftOffset.x, tolerance)
        assertEquals(1920f, rightOffset.x, tolerance)

        // Test vertical coordinates:
        // Frame top edge (0.0): 540 + (0 - 0.5) * 1440 = 540 - 720 = -180 px (cropped offscreen by 180px)
        val frameTop = PoseCoordinateTransformer.transformNormalizedToCanvas(0.5f, 0.0f, imgW, imgH, canvasW, canvasH)
        assertEquals(-180f, frameTop.y, tolerance)

        // Frame bottom edge (1.0): 540 + (1 - 0.5) * 1440 = 540 + 720 = 1260 px
        val frameBottom = PoseCoordinateTransformer.transformNormalizedToCanvas(0.5f, 1.0f, imgW, imgH, canvasW, canvasH)
        assertEquals(1260f, frameBottom.y, tolerance)

        // Visible screen top edge (y = 0): normalized v = 180 / 1440 = 0.125
        val visibleTop = PoseCoordinateTransformer.transformNormalizedToCanvas(0.5f, 0.125f, imgW, imgH, canvasW, canvasH)
        assertEquals(0f, visibleTop.y, tolerance)

        // Visible screen bottom edge (y = 1080): normalized v = 0.875
        val visibleBottom = PoseCoordinateTransformer.transformNormalizedToCanvas(0.5f, 0.875f, imgW, imgH, canvasW, canvasH)
        assertEquals(1080f, visibleBottom.y, tolerance)
    }

    // ================================================================
    // 4. Front-Camera Mirroring vs Rear-Camera Non-Mirrored Behavior
    // ================================================================

    @Test
    fun `front-camera mirrors horizontally for natural selfie perspective`() {
        val sensorW = 640
        val sensorH = 480
        val canvasW = 640f
        val canvasH = 480f

        // Point on subject's right side (sensor x = 0.25)
        val rearOffset = PoseCoordinateTransformer.transformRawToCanvas(
            rawX = 0.25f,
            rawY = 0.5f,
            sensorWidth = sensorW,
            sensorHeight = sensorH,
            canvasWidth = canvasW,
            canvasHeight = canvasH,
            rotationDegrees = 0,
            isFrontCamera = false
        )
        // Rear camera keeps 0.25 -> px = 160
        assertEquals(160f, rearOffset.x, tolerance)

        val frontOffset = PoseCoordinateTransformer.transformRawToCanvas(
            rawX = 0.25f,
            rawY = 0.5f,
            sensorWidth = sensorW,
            sensorHeight = sensorH,
            canvasWidth = canvasW,
            canvasHeight = canvasH,
            rotationDegrees = 0,
            isFrontCamera = true
        )
        // Front camera mirrors 0.25 -> 0.75 -> px = 480
        assertEquals(480f, frontOffset.x, tolerance)

        // Y coordinate remains unaffected by horizontal mirroring
        assertEquals(rearOffset.y, frontOffset.y, tolerance)
    }

    @Test
    fun `rear-camera preserves true physical spatial orientation without mirroring`() {
        val sensorW = 640
        val sensorH = 480
        val canvasW = 640f
        val canvasH = 480f

        val leftPoint = PoseCoordinateTransformer.transformRawToCanvas(
            rawX = 0.1f,
            rawY = 0.5f,
            sensorWidth = sensorW,
            sensorHeight = sensorH,
            canvasWidth = canvasW,
            canvasHeight = canvasH,
            rotationDegrees = 0,
            isFrontCamera = false
        )
        val rightPoint = PoseCoordinateTransformer.transformRawToCanvas(
            rawX = 0.9f,
            rawY = 0.5f,
            sensorWidth = sensorW,
            sensorHeight = sensorH,
            canvasWidth = canvasW,
            canvasHeight = canvasH,
            rotationDegrees = 0,
            isFrontCamera = false
        )

        assertEquals(64f, leftPoint.x, tolerance)
        assertEquals(576f, rightPoint.x, tolerance)
        assertTrue("Rear camera left coordinate must be strictly less than right coordinate", leftPoint.x < rightPoint.x)
    }

    // ================================================================
    // 5. 90-Degree and 270-Degree Rotation
    // ================================================================

    @Test
    fun `90-degree clockwise rotation transforms coordinates and dimensions accurately`() {
        val result = PoseCoordinateTransformer.rotateCoordinates(
            x = 0.2f,
            y = 0.3f,
            width = 640,
            height = 480,
            rotationDegrees = 90
        )

        // 90 deg clockwise: x' = 1 - y = 0.7, y' = x = 0.2
        assertEquals(0.7f, result.x, tolerance)
        assertEquals(0.2f, result.y, tolerance)
        // Dimensions swap: 640x480 -> 480x640
        assertEquals(480, result.width)
        assertEquals(640, result.height)
    }

    @Test
    fun `270-degree clockwise rotation transforms coordinates and dimensions accurately`() {
        val result = PoseCoordinateTransformer.rotateCoordinates(
            x = 0.2f,
            y = 0.3f,
            width = 640,
            height = 480,
            rotationDegrees = 270
        )

        // 270 deg clockwise: x' = y = 0.3, y' = 1 - x = 0.8
        assertEquals(0.3f, result.x, tolerance)
        assertEquals(0.8f, result.y, tolerance)
        // Dimensions swap: 640x480 -> 480x640
        assertEquals(480, result.width)
        assertEquals(640, result.height)
    }

    @Test
    fun `180-degree and 360-degree rotation transforms correctly`() {
        val rot180 = PoseCoordinateTransformer.rotateCoordinates(0.2f, 0.3f, 640, 480, 180)
        assertEquals(0.8f, rot180.x, tolerance)
        assertEquals(0.7f, rot180.y, tolerance)
        assertEquals(640, rot180.width)
        assertEquals(480, rot180.height)

        val rot360 = PoseCoordinateTransformer.rotateCoordinates(0.2f, 0.3f, 640, 480, 360)
        assertEquals(0.2f, rot360.x, tolerance)
        assertEquals(0.3f, rot360.y, tolerance)
        assertEquals(640, rot360.width)
        assertEquals(480, rot360.height)
    }

    // ================================================================
    // 6. Boundary Coordinates & Fallbacks
    // ================================================================

    @Test
    fun `boundary coordinates at (0,0) and (1,1) produce valid finite offsets`() {
        val corners = listOf(
            Pair(0f, 0f),
            Pair(1f, 0f),
            Pair(0f, 1f),
            Pair(1f, 1f)
        )

        for ((x, y) in corners) {
            val offset = PoseCoordinateTransformer.transformNormalizedToCanvas(
                normalizedX = x,
                normalizedY = y,
                imageWidth = 480,
                imageHeight = 640,
                canvasWidth = 1080f,
                canvasHeight = 2400f
            )

            assertTrue("Offset X must be finite: ${offset.x}", !offset.x.isNaN() && !offset.x.isInfinite())
            assertTrue("Offset Y must be finite: ${offset.y}", !offset.y.isNaN() && !offset.y.isInfinite())
        }
    }

    @Test
    fun `zero or invalid dimensions safely fall back to unscaled canvas projection without crash`() {
        val fallback = PoseCoordinateTransformer.transformNormalizedToCanvas(
            normalizedX = 0.4f,
            normalizedY = 0.6f,
            imageWidth = 0,
            imageHeight = 0,
            canvasWidth = 1000f,
            canvasHeight = 1000f
        )

        assertEquals(400f, fallback.x, tolerance)
        assertEquals(600f, fallback.y, tolerance)
    }

    // ================================================================
    // 7. Consistent Transformation Between Preview & Overlay
    // ================================================================

    @Test
    fun `end-to-end pipeline matches staged pipeline transformation identically`() {
        // Raw frame from sensor: 640x480, front camera held in portrait (rotation = 270)
        val rawX = 0.35f
        val rawY = 0.45f
        val sensorW = 640
        val sensorH = 480
        val canvasW = 1080f
        val canvasH = 2160f

        // Pipeline A: End-to-end via transformRawToCanvas
        val offsetA = PoseCoordinateTransformer.transformRawToCanvas(
            rawX = rawX,
            rawY = rawY,
            sensorWidth = sensorW,
            sensorHeight = sensorH,
            canvasWidth = canvasW,
            canvasHeight = canvasH,
            rotationDegrees = 270,
            isFrontCamera = true
        )

        // Pipeline B: Step-by-step
        // 1. Rotate 270 deg: x1 = y = 0.45, y1 = 1 - x = 0.65
        val rot = PoseCoordinateTransformer.rotateCoordinates(rawX, rawY, sensorW, sensorH, 270)
        // 2. Mirror front: x2 = 1 - 0.45 = 0.55, y2 = 0.65
        val mirroredX = 1.0f - rot.x
        // 3. Project to canvas with FILL_CENTER
        val offsetB = PoseCoordinateTransformer.transformNormalizedToCanvas(
            normalizedX = mirroredX,
            normalizedY = rot.y,
            imageWidth = rot.width,
            imageHeight = rot.height,
            canvasWidth = canvasW,
            canvasHeight = canvasH
        )

        assertEquals("End-to-end X matches step-by-step X", offsetB.x, offsetA.x, tolerance)
        assertEquals("End-to-end Y matches step-by-step Y", offsetB.y, offsetA.y, tolerance)
    }
}
