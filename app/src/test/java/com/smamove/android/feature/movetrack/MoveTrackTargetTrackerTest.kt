package com.smamove.android.feature.movetrack

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveTrackTargetTrackerTest {

    private fun buildUpperBodyPose(
        centerX: Float,
        centerY: Float,
        spread: Float = 0.12f,
        visibility: Float = 0.95f
    ): List<PoseLandmarkPoint> {
        val half = spread / 2f
        return listOf(
            PoseLandmarkPoint(index = 0, x = centerX, y = centerY - half * 1.4f, visibility = visibility, presence = visibility),
            PoseLandmarkPoint(index = 11, x = centerX - half, y = centerY - half * 0.4f, visibility = visibility, presence = visibility),
            PoseLandmarkPoint(index = 12, x = centerX + half, y = centerY - half * 0.4f, visibility = visibility, presence = visibility),
            PoseLandmarkPoint(index = 13, x = centerX - half * 1.2f, y = centerY + half * 0.2f, visibility = visibility, presence = visibility),
            PoseLandmarkPoint(index = 14, x = centerX + half * 1.2f, y = centerY + half * 0.2f, visibility = visibility, presence = visibility),
            PoseLandmarkPoint(index = 23, x = centerX - half * 0.8f, y = centerY + half, visibility = visibility, presence = visibility),
            PoseLandmarkPoint(index = 24, x = centerX + half * 0.8f, y = centerY + half, visibility = visibility, presence = visibility)
        )
    }

    @Test
    fun `1_stable_target_across_consecutive_frames`() {
        val tracker = MoveTrackTargetTracker()
        val pose1 = buildUpperBodyPose(centerX = 0.40f, centerY = 0.50f)
        val pose2 = buildUpperBodyPose(centerX = 0.42f, centerY = 0.51f)

        val eval1 = tracker.processFrame(listOf(pose1), timestampMs = 1000L)
        val eval2 = tracker.processFrame(listOf(pose2), timestampMs = 1033L)

        assertEquals(TargetTrackingState.TRACKING, eval1.state)
        assertTrue(eval1.isTargetFrameValid)
        assertEquals(TargetTrackingState.TRACKING, eval2.state)
        assertTrue(eval2.isTargetFrameValid)
        assertEquals(pose2, eval2.matchedLandmarks)
    }

    @Test
    fun `2_second_person_entering_frame_does_not_steal_lock`() {
        val tracker = MoveTrackTargetTracker()
        val originalTarget = buildUpperBodyPose(centerX = 0.30f, centerY = 0.50f, spread = 0.12f)
        tracker.processFrame(listOf(originalTarget), timestampMs = 1000L)

        // Second person enters prominently on the right side (listed first in candidates)
        val secondPerson = buildUpperBodyPose(centerX = 0.78f, centerY = 0.50f, spread = 0.18f)
        val eval = tracker.processFrame(listOf(secondPerson, originalTarget), timestampMs = 1033L)

        assertEquals(TargetTrackingState.TRACKING, eval.state)
        assertTrue(eval.isTargetFrameValid)
        assertEquals(originalTarget, eval.matchedLandmarks)
    }

    @Test
    fun `3_target_temporarily_disappearing_enters_reacquiring_then_target_lost`() {
        val tracker = MoveTrackTargetTracker(reacquireGraceMs = 2000L)
        val originalTarget = buildUpperBodyPose(centerX = 0.35f, centerY = 0.50f)
        tracker.processFrame(listOf(originalTarget), timestampMs = 1000L)

        // Empty frame within grace window
        val reacquiringEval = tracker.processFrame(emptyList(), timestampMs = 1500L)
        assertEquals(TargetTrackingState.REACQUIRING, reacquiringEval.state)
        assertFalse(reacquiringEval.isTargetFrameValid)
        assertTrue(reacquiringEval.matchedLandmarks.isEmpty())

        // Empty frame past grace window
        val lostEval = tracker.processFrame(emptyList(), timestampMs = 3500L)
        assertEquals(TargetTrackingState.TARGET_LOST, lostEval.state)
        assertFalse(lostEval.isTargetFrameValid)
    }

    @Test
    fun `4_target_returning_after_temporary_occlusion_resumes_tracking`() {
        val tracker = MoveTrackTargetTracker(reacquireGraceMs = 2000L)
        val originalTarget = buildUpperBodyPose(centerX = 0.40f, centerY = 0.50f)
        tracker.processFrame(listOf(originalTarget), timestampMs = 1000L)

        val occludedEval = tracker.processFrame(emptyList(), timestampMs = 1400L)
        assertEquals(TargetTrackingState.REACQUIRING, occludedEval.state)
        assertFalse(occludedEval.isTargetFrameValid)

        val returnedTarget = buildUpperBodyPose(centerX = 0.43f, centerY = 0.51f)
        val resumedEval = tracker.processFrame(listOf(returnedTarget), timestampMs = 1800L)
        assertEquals(TargetTrackingState.TRACKING, resumedEval.state)
        assertTrue(resumedEval.isTargetFrameValid)
        assertEquals(returnedTarget, resumedEval.matchedLandmarks)
    }

    @Test
    fun `5_uncertain_target_selection_when_two_candidates_equally_close`() {
        val tracker = MoveTrackTargetTracker()
        val originalTarget = buildUpperBodyPose(centerX = 0.50f, centerY = 0.50f)
        tracker.processFrame(listOf(originalTarget), timestampMs = 1000L)

        val candA = buildUpperBodyPose(centerX = 0.45f, centerY = 0.50f)
        val candB = buildUpperBodyPose(centerX = 0.55f, centerY = 0.50f)
        val uncertainEval = tracker.processFrame(listOf(candA, candB), timestampMs = 1033L)

        assertEquals(TargetTrackingState.UNCERTAIN, uncertainEval.state)
        assertFalse(uncertainEval.isTargetFrameValid)
        assertTrue(uncertainEval.matchedLandmarks.isEmpty())
    }

    @Test
    fun `6_tracking_percentage_excludes_frames_belonging_to_another_person`() {
        val tracker = MoveTrackTargetTracker()
        val originalTarget = buildUpperBodyPose(centerX = 0.25f, centerY = 0.50f)
        val otherPerson = buildUpperBodyPose(centerX = 0.80f, centerY = 0.50f)

        var totalFrames = 0
        var validTargetFrames = 0

        // 2 valid frames of original target
        listOf(1000L, 1033L).forEach { ts ->
            totalFrames++
            if (tracker.processFrame(listOf(originalTarget), ts).isTargetFrameValid) {
                validTargetFrames++
            }
        }
        // 2 frames where only the other person is visible
        listOf(1066L, 1100L).forEach { ts ->
            totalFrames++
            val eval = tracker.processFrame(listOf(otherPerson), ts)
            assertFalse(eval.isTargetFrameValid)
            if (eval.isTargetFrameValid) {
                validTargetFrames++
            }
        }

        val stabilityPercent = ((validTargetFrames * 100f) / totalFrames).toInt()
        assertEquals(4, totalFrames)
        assertEquals(2, validTargetFrames)
        assertEquals(50, stabilityPercent)
    }

    @Test
    fun `7_session_stop_resets_tracker_anchor`() {
        val tracker = MoveTrackTargetTracker()
        val originalTarget = buildUpperBodyPose(centerX = 0.50f, centerY = 0.50f)
        tracker.processFrame(listOf(originalTarget), timestampMs = 1000L)
        assertNotNull(tracker.currentAnchor())

        tracker.reset()
        assertNull(tracker.currentAnchor())
    }
}
