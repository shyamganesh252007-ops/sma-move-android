package com.smamove.android.feature.movetrack

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Lightweight on-device target identity consistency tracker for MoveTrack.
 *
 * Maintains continuity of the initially selected person using normalized pose
 * bounding-box position, scale, and temporal consistency—without biometric
 * identification, face recognition, or cloud matching.
 */
enum class TargetTrackingState {
    UNINITIALIZED,
    TRACKING,
    PARTIAL_TARGET,
    REACQUIRING,
    TARGET_LOST,
    UNCERTAIN
}

data class TargetAnchor(
    val centerX: Float,
    val centerY: Float,
    val scale: Float,
    val lastSeenTimestampMs: Long
)

data class TargetFrameEvaluation(
    val state: TargetTrackingState,
    val matchedLandmarks: List<PoseLandmarkPoint>,
    val isTargetFrameValid: Boolean,
    val visibleLandmarkCount: Int,
    val upperBodyVisibleCount: Int
)

class MoveTrackTargetTracker(
    private val visibilityThreshold: Float = 0.45f,
    private val maxCenterJump: Float = 0.28f,
    private val reacquireCenterJump: Float = 0.34f,
    private val maxScaleRatio: Float = 1.85f,
    private val reacquireGraceMs: Long = 2000L
) {
    private var anchor: TargetAnchor? = null

    fun reset() {
        anchor = null
    }

    fun currentAnchor(): TargetAnchor? = anchor

    fun processFrame(
        candidates: List<List<PoseLandmarkPoint>>,
        timestampMs: Long
    ): TargetFrameEvaluation {
        val validCandidates = candidates.mapNotNull { pose ->
            extractCandidateMetrics(pose)
        }

        val current = anchor
        if (current == null) {
            // Lock onto the best initial candidate with sufficient upper-body visibility
            val initial = validCandidates
                .filter { it.hasShoulders && it.upperBodyVisibleCount >= 2 }
                .maxByOrNull { it.upperBodyVisibleCount * 10f + it.scale }
                ?: return TargetFrameEvaluation(
                    state = TargetTrackingState.UNINITIALIZED,
                    matchedLandmarks = emptyList(),
                    isTargetFrameValid = false,
                    visibleLandmarkCount = 0,
                    upperBodyVisibleCount = 0
                )

            anchor = TargetAnchor(
                centerX = initial.centerX,
                centerY = initial.centerY,
                scale = initial.scale,
                lastSeenTimestampMs = timestampMs
            )

            val state = if (initial.visibleLandmarkCount < 6 || initial.upperBodyVisibleCount < 4) {
                TargetTrackingState.PARTIAL_TARGET
            } else {
                TargetTrackingState.TRACKING
            }

            return TargetFrameEvaluation(
                state = state,
                matchedLandmarks = initial.landmarks,
                isTargetFrameValid = true,
                visibleLandmarkCount = initial.visibleLandmarkCount,
                upperBodyVisibleCount = initial.upperBodyVisibleCount
            )
        }

        // Target is already locked: score candidates against anchor
        val isReacquiringWindow = (timestampMs - current.lastSeenTimestampMs) <= reacquireGraceMs
        val allowedJump = if (isReacquiringWindow) reacquireCenterJump else maxCenterJump

        val scoredMatches = validCandidates.mapNotNull { cand ->
            val dist = hypot(cand.centerX - current.centerX, cand.centerY - current.centerY)
            val minScale = min(cand.scale, current.scale).coerceAtLeast(0.05f)
            val maxScale = max(cand.scale, current.scale)
            val scaleRatio = maxScale / minScale

            if (dist <= allowedJump && scaleRatio <= maxScaleRatio) {
                val score = dist + (scaleRatio - 1f) * 0.25f
                cand to score
            } else {
                null
            }
        }.sortedBy { it.second }

        if (scoredMatches.size >= 2) {
            val bestScore = scoredMatches[0].second
            val secondScore = scoredMatches[1].second
            if ((secondScore - bestScore) < 0.04f) {
                // Ambiguous identity: do not guess or silently switch
                return TargetFrameEvaluation(
                    state = TargetTrackingState.UNCERTAIN,
                    matchedLandmarks = emptyList(),
                    isTargetFrameValid = false,
                    visibleLandmarkCount = 0,
                    upperBodyVisibleCount = 0
                )
            }
        }

        val bestMatch = scoredMatches.firstOrNull()?.first
        if (bestMatch != null) {
            // Smoothly update anchor with EMA to follow natural movement
            val alpha = 0.35f
            anchor = TargetAnchor(
                centerX = current.centerX + (bestMatch.centerX - current.centerX) * alpha,
                centerY = current.centerY + (bestMatch.centerY - current.centerY) * alpha,
                scale = current.scale + (bestMatch.scale - current.scale) * alpha,
                lastSeenTimestampMs = timestampMs
            )

            val isPartial = bestMatch.visibleLandmarkCount < 6 ||
                !bestMatch.hasShoulders ||
                bestMatch.upperBodyVisibleCount < 4

            return TargetFrameEvaluation(
                state = if (isPartial) TargetTrackingState.PARTIAL_TARGET else TargetTrackingState.TRACKING,
                matchedLandmarks = bestMatch.landmarks,
                isTargetFrameValid = true,
                visibleLandmarkCount = bestMatch.visibleLandmarkCount,
                upperBodyVisibleCount = bestMatch.upperBodyVisibleCount
            )
        }

        // No confident match for the locked target
        val lostState = if (isReacquiringWindow) {
            TargetTrackingState.REACQUIRING
        } else {
            TargetTrackingState.TARGET_LOST
        }

        return TargetFrameEvaluation(
            state = lostState,
            matchedLandmarks = emptyList(),
            isTargetFrameValid = false,
            visibleLandmarkCount = 0,
            upperBodyVisibleCount = 0
        )
    }

    private data class CandidateMetrics(
        val landmarks: List<PoseLandmarkPoint>,
        val centerX: Float,
        val centerY: Float,
        val scale: Float,
        val visibleLandmarkCount: Int,
        val upperBodyVisibleCount: Int,
        val hasShoulders: Boolean
    )

    private fun extractCandidateMetrics(pose: List<PoseLandmarkPoint>): CandidateMetrics? {
        val visible = pose.filter {
            it.visibility >= visibilityThreshold && it.presence >= visibilityThreshold
        }
        if (visible.size < 2) return null

        val upperBody = visible.filter { it.index in 11..16 || it.index == 23 || it.index == 24 }
        val anchorPoints = if (upperBody.size >= 2) upperBody else visible

        var minX = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var minY = Float.MAX_VALUE
        var maxY = Float.MIN_VALUE
        var sumX = 0f
        var sumY = 0f

        for (pt in anchorPoints) {
            sumX += pt.x
            sumY += pt.y
            if (pt.x < minX) minX = pt.x
            if (pt.x > maxX) maxX = pt.x
            if (pt.y < minY) minY = pt.y
            if (pt.y > maxY) maxY = pt.y
        }

        val count = anchorPoints.size.toFloat()
        val centerX = sumX / count
        val centerY = sumY / count
        val scale = hypot(maxX - minX, maxY - minY).coerceAtLeast(0.05f)
        val hasShoulders = visible.any { it.index == 11 } && visible.any { it.index == 12 }

        return CandidateMetrics(
            landmarks = pose,
            centerX = centerX,
            centerY = centerY,
            scale = scale,
            visibleLandmarkCount = visible.size,
            upperBodyVisibleCount = upperBody.size,
            hasShoulders = hasShoulders
        )
    }
}
