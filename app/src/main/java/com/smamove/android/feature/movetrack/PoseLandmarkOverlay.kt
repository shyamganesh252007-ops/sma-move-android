package com.smamove.android.feature.movetrack

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.smamove.android.ui.theme.DeepOliveSecondary
import com.smamove.android.ui.theme.LocalSmaAccessibility
import com.smamove.android.ui.theme.SagePrimary

/**
 * Standard MediaPipe Pose 33-landmark connectivity pairs.
 */
val POSE_CONNECTIONS = listOf(
    // Torso & Shoulders
    11 to 12, // Left Shoulder - Right Shoulder
    11 to 23, // Left Shoulder - Left Hip
    12 to 24, // Right Shoulder - Right Hip
    23 to 24, // Left Hip - Right Hip

    // Left Arm
    11 to 13, // Left Shoulder - Left Elbow
    13 to 15, // Left Elbow - Left Wrist

    // Right Arm
    12 to 14, // Right Shoulder - Right Elbow
    14 to 16, // Right Elbow - Right Wrist

    // Left Leg
    23 to 25, // Left Hip - Left Knee
    25 to 27, // Left Knee - Left Ankle
    27 to 29, // Left Ankle - Left Heel
    27 to 31, // Left Ankle - Left Foot Index
    29 to 31, // Left Heel - Left Foot Index

    // Right Leg
    24 to 26, // Right Hip - Right Knee
    26 to 28, // Right Knee - Right Ankle
    28 to 30, // Right Ankle - Right Heel
    28 to 32, // Right Ankle - Right Foot Index
    30 to 32, // Right Heel - Right Foot Index

    // Head
    0 to 1,
    1 to 2,
    2 to 3,
    3 to 7,
    0 to 4,
    4 to 5,
    5 to 6,
    6 to 8,
    9 to 10
)

/**
 * Composable Canvas overlay that maps detected MediaPipe landmarks to the screen.
 *
 * Guarantees:
 * 1. Normalized [0.0, 1.0] coordinates are scaled accurately to canvas dimensions.
 * 2. Visual rendering respects LocalSmaAccessibility (highContrast, reducedMotion).
 * 3. Shows strictly neutral geometric joints and connectivity vectors (non-diagnostic).
 * 4. Stale or empty landmark results clear cleanly from the screen.
 */
@Composable
fun PoseLandmarkOverlay(
    landmarks: List<PoseLandmarkPoint>,
    imageWidth: Int = 0,
    imageHeight: Int = 0,
    modifier: Modifier = Modifier,
    minVisibility: Float = 0.4f
) {
    val accessibility = LocalSmaAccessibility.current
    val isHighContrast = accessibility.highContrast

    val lineColor = if (isHighContrast) Color(0xFF004D40) else SagePrimary
    val jointColor = if (isHighContrast) Color(0xFFFFD54F) else DeepOliveSecondary
    val jointBorderColor = if (isHighContrast) Color.Black else Color.White

    val strokeWidth = if (isHighContrast) 6.dp else 3.5.dp
    val jointRadius = if (isHighContrast) 8.dp else 5.dp
    val jointBorderWidth = if (isHighContrast) 2.5.dp else 1.5.dp

    if (landmarks.isEmpty()) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val canvasWidth = size.width
        val canvasHeight = size.height

        // Pre-map valid landmarks to screen coordinates using crop-aware FILL_CENTER transformation
        val pointsMap = HashMap<Int, Offset>(landmarks.size)
        for (landmark in landmarks) {
            if (landmark.visibility >= minVisibility && landmark.presence >= minVisibility) {
                val point = PoseCoordinateTransformer.transformNormalizedToCanvas(
                    normalizedX = landmark.x,
                    normalizedY = landmark.y,
                    imageWidth = imageWidth,
                    imageHeight = imageHeight,
                    canvasWidth = canvasWidth,
                    canvasHeight = canvasHeight
                )
                pointsMap[landmark.index] = point
            }
        }

        // 1. Draw connecting skeletal bones
        for ((startIndex, endIndex) in POSE_CONNECTIONS) {
            val startPoint = pointsMap[startIndex]
            val endPoint = pointsMap[endIndex]

            if (startPoint != null && endPoint != null) {
                drawLine(
                    color = lineColor,
                    start = startPoint,
                    end = endPoint,
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // 2. Draw joint landmarks
        for ((_, point) in pointsMap) {
            // Outer white / black border ring
            drawCircle(
                color = jointBorderColor,
                radius = (jointRadius + jointBorderWidth).toPx(),
                center = point
            )
            // Core colored dot
            drawCircle(
                color = jointColor,
                radius = jointRadius.toPx(),
                center = point
            )
        }
    }
}
