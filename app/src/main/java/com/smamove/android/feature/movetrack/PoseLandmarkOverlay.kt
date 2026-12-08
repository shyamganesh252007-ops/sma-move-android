package com.smamove.android.feature.movetrack

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.smamove.android.ui.animations.SmaMotion
import com.smamove.android.ui.animations.rememberSmaReducedMotion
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
 * 3. Shows strictly neutral geometric joints and connectivity vectors with a subtle teal glow.
 * 4. Stale or empty landmark results clear immediately without leaving ghosted joints.
 */
@Composable
fun PoseLandmarkOverlay(
    landmarks: List<PoseLandmarkPoint>,
    imageWidth: Int = 0,
    imageHeight: Int = 0,
    modifier: Modifier = Modifier,
    minVisibility: Float = 0.45f,
    isActiveTracking: Boolean = true
) {
    val accessibility = LocalSmaAccessibility.current
    val isHighContrast = accessibility.highContrast
    val isReducedMotion = rememberSmaReducedMotion()

    val hasValidLandmarks = landmarks.isNotEmpty()
    val appearanceAlpha by animateFloatAsState(
        targetValue = if (hasValidLandmarks) 1f else 0f,
        animationSpec = if (isReducedMotion) snap() else tween(durationMillis = SmaMotion.FAST),
        label = "poseAppearanceAlpha"
    )

    if (!hasValidLandmarks || appearanceAlpha <= 0.01f) return

    val pulseScale: Float
    val glowAlpha: Float
    if (!isReducedMotion && isActiveTracking) {
        val infiniteTransition = rememberInfiniteTransition(label = "poseBreathingTransition")
        val animatedScale by infiniteTransition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "poseJointPulse"
        )
        val animatedGlow by infiniteTransition.animateFloat(
            initialValue = 0.16f,
            targetValue = 0.30f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "poseGlowAlpha"
        )
        pulseScale = animatedScale
        glowAlpha = animatedGlow
    } else {
        pulseScale = 1f
        glowAlpha = 0.22f
    }

    val coreLineColor = (if (isHighContrast) Color(0xFF172B4D) else Color(0xFF6B9BCB)).copy(alpha = 0.92f * appearanceAlpha)
    val glowLineColor = (if (isHighContrast) Color(0xFF315B91) else Color(0xFF8BB7EA)).copy(alpha = glowAlpha * appearanceAlpha)
    val jointColor = (if (isHighContrast) Color(0xFFFFD54F) else Color(0xFF2E8B83)).copy(alpha = appearanceAlpha)
    val jointHaloColor = (if (isHighContrast) Color(0xFFFFD54F) else Color(0xFF8BB7EA)).copy(alpha = glowAlpha * appearanceAlpha)
    val jointBorderColor = (if (isHighContrast) Color.Black else Color.White).copy(alpha = 0.95f * appearanceAlpha)

    val strokeWidth = if (isHighContrast) 5.5.dp else 3.5.dp
    val glowStrokeWidth = if (isHighContrast) 11.dp else 8.5.dp
    val jointRadius = if (isHighContrast) 7.5.dp else 4.8.dp
    val jointBorderWidth = if (isHighContrast) 2.2.dp else 1.5.dp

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

        // 1. Draw subtle teal glow underneath skeletal connections
        val glowPx = glowStrokeWidth.toPx()
        val linePx = strokeWidth.toPx()
        for ((startIndex, endIndex) in POSE_CONNECTIONS) {
            val startPoint = pointsMap[startIndex]
            val endPoint = pointsMap[endIndex]

            if (startPoint != null && endPoint != null) {
                drawLine(
                    color = glowLineColor,
                    start = startPoint,
                    end = endPoint,
                    strokeWidth = glowPx,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = coreLineColor,
                    start = startPoint,
                    end = endPoint,
                    strokeWidth = linePx,
                    cap = StrokeCap.Round
                )
            }
        }

        // 2. Draw joint landmarks with soft outer halo & subtle breathing pulse
        val haloRadiusPx = (jointRadius * 1.95f).toPx() * pulseScale
        val borderRadiusPx = (jointRadius + jointBorderWidth).toPx()
        val coreRadiusPx = jointRadius.toPx()
        for ((_, point) in pointsMap) {
            drawCircle(
                color = jointHaloColor,
                radius = haloRadiusPx,
                center = point
            )
            drawCircle(
                color = jointBorderColor,
                radius = borderRadiusPx,
                center = point
            )
            drawCircle(
                color = jointColor,
                radius = coreRadiusPx,
                center = point
            )
        }
    }
}
