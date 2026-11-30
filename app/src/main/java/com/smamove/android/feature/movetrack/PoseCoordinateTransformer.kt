package com.smamove.android.feature.movetrack

import androidx.compose.ui.geometry.Offset

/**
 * Coordinate transformation utility aligning MediaPipe pose landmarks with CameraX preview.
 *
 * Mathematically accounts for:
 * 1. Aspect ratio differences between the camera frame and the visible Viewport / Canvas.
 * 2. PreviewView.ScaleType.FILL_CENTER cropping (scaling uniformly to fill and centering).
 * 3. Camera sensor rotation (0°, 90°, 180°, 270°).
 * 4. Front-camera horizontal mirroring vs rear-camera non-mirrored display.
 * 5. Boundary coordinates and safe fallback handling.
 */
object PoseCoordinateTransformer {

    data class RotatedResult(
        val x: Float,
        val y: Float,
        val width: Int,
        val height: Int
    )

    /**
     * Rotates normalized [0.0, 1.0] coordinates by the given clockwise rotation angle.
     */
    fun rotateCoordinates(
        x: Float,
        y: Float,
        width: Int,
        height: Int,
        rotationDegrees: Int
    ): RotatedResult {
        val normalizedDegrees = ((rotationDegrees % 360) + 360) % 360
        return when (normalizedDegrees) {
            90 -> RotatedResult(
                x = 1.0f - y,
                y = x,
                width = height,
                height = width
            )
            180 -> RotatedResult(
                x = 1.0f - x,
                y = 1.0f - y,
                width = width,
                height = height
            )
            270 -> RotatedResult(
                x = y,
                y = 1.0f - x,
                width = height,
                height = width
            )
            else -> RotatedResult(
                x = x,
                y = y,
                width = width,
                height = height
            )
        }
    }

    /**
     * Maps normalized MediaPipe landmark coordinates [0.0, 1.0] to Compose Canvas pixels.
     *
     * In PreviewView.ScaleType.FILL_CENTER:
     * - The camera frame is scaled uniformly by S = max(canvasWidth / imageWidth, canvasHeight / imageHeight)
     *   so that both dimensions are >= canvas dimensions without distortion.
     * - The scaled frame is centered in the canvas: excess width or height is cropped equally on both sides.
     * - Center (0.5, 0.5) always maps to (canvasWidth / 2, canvasHeight / 2).
     */
    fun transformNormalizedToCanvas(
        normalizedX: Float,
        normalizedY: Float,
        imageWidth: Int,
        imageHeight: Int,
        canvasWidth: Float,
        canvasHeight: Float
    ): Offset {
        if (imageWidth <= 0 || imageHeight <= 0 || canvasWidth <= 0f || canvasHeight <= 0f) {
            return Offset(normalizedX * canvasWidth, normalizedY * canvasHeight)
        }

        val scale = maxOf(
            canvasWidth / imageWidth.toFloat(),
            canvasHeight / imageHeight.toFloat()
        )

        val scaledWidth = imageWidth * scale
        val scaledHeight = imageHeight * scale

        // Centered uniform projection
        val px = (canvasWidth / 2f) + (normalizedX - 0.5f) * scaledWidth
        val py = (canvasHeight / 2f) + (normalizedY - 0.5f) * scaledHeight

        return Offset(px, py)
    }

    /**
     * Complete end-to-end transformation mapping raw camera sensor coordinates [0.0, 1.0]
     * to Canvas pixel coordinates, accounting for sensor rotation, front-camera mirroring,
     * and FILL_CENTER aspect-ratio crop scaling.
     */
    fun transformRawToCanvas(
        rawX: Float,
        rawY: Float,
        sensorWidth: Int,
        sensorHeight: Int,
        canvasWidth: Float,
        canvasHeight: Float,
        rotationDegrees: Int = 0,
        isFrontCamera: Boolean = false
    ): Offset {
        val (rotatedX, rotatedY, rotWidth, rotHeight) = rotateCoordinates(
            x = rawX,
            y = rawY,
            width = sensorWidth,
            height = sensorHeight,
            rotationDegrees = rotationDegrees
        )

        // Mirror horizontally if front-facing camera
        val mirroredX = if (isFrontCamera) 1.0f - rotatedX else rotatedX

        return transformNormalizedToCanvas(
            normalizedX = mirroredX,
            normalizedY = rotatedY,
            imageWidth = rotWidth,
            imageHeight = rotHeight,
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight
        )
    }
}
