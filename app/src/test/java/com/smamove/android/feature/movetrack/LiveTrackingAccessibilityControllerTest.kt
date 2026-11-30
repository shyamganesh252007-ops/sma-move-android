package com.smamove.android.feature.movetrack

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests verifying Day 3 Task 7 Phase 4:
 * Accessible Live Tracking Announcements & TalkBack Support.
 */
class LiveTrackingAccessibilityControllerTest {

    private val emittedAnnouncements = mutableListOf<String>()
    private var simulatedTimeMs = 10000L
    private var isAccessibilityEnabled = true

    private lateinit var controller: LiveTrackingAccessibilityController

    @Before
    fun setUp() {
        emittedAnnouncements.clear()
        simulatedTimeMs = 10000L
        isAccessibilityEnabled = true

        controller = LiveTrackingAccessibilityController(
            onAnnounce = { emittedAnnouncements.add(it) },
            isAccessibilityEnabled = { isAccessibilityEnabled },
            minTransitionGapMs = 1000L,
            currentTimeProvider = { simulatedTimeMs }
        )
    }

    // ================================================================
    // 1. Tracking Start Announcement
    // ================================================================

    @Test
    fun `tracking start triggers expected announcement exactly once`() {
        controller.onTrackingStarted()

        assertEquals(1, emittedAnnouncements.size)
        assertEquals("Movement tracking started.", emittedAnnouncements[0])

        // Redundant invocations must not re-announce
        controller.onTrackingStarted()
        controller.onTrackingStarted()
        assertEquals(1, emittedAnnouncements.size)
    }

    // ================================================================
    // 2. Pause and Resume Announcements
    // ================================================================

    @Test
    fun `pause and resume trigger distinct announcements with deduplication`() {
        controller.onTrackingStarted()
        emittedAnnouncements.clear()

        // 1. Pause
        controller.onPause()
        assertEquals(1, emittedAnnouncements.size)
        assertEquals("Movement tracking paused.", emittedAnnouncements[0])

        // Calling pause while already paused must not re-announce
        controller.onPause()
        assertEquals(1, emittedAnnouncements.size)

        // 2. Resume
        controller.onResume()
        assertEquals(2, emittedAnnouncements.size)
        assertEquals("Movement tracking resumed.", emittedAnnouncements[1])

        // Calling resume while already active must not re-announce
        controller.onResume()
        assertEquals(2, emittedAnnouncements.size)
    }

    // ================================================================
    // 3. Session End Announcement
    // ================================================================

    @Test
    fun `session end triggers expected announcement and terminates subsequent events`() {
        controller.onTrackingStarted()
        emittedAnnouncements.clear()

        controller.onSessionEnded()
        assertEquals(1, emittedAnnouncements.size)
        assertEquals("Movement tracking ended.", emittedAnnouncements[0])

        // Subsequent session end or state changes must be blocked
        controller.onSessionEnded()
        controller.onPause()
        controller.onResume()
        controller.onCameraSwitched(false)
        controller.onDetectionStateChanged(true)
        assertEquals(1, emittedAnnouncements.size)
    }

    // ================================================================
    // 4. Front and Rear Camera Switch Announcements
    // ================================================================

    @Test
    fun `camera switching announces front and rear camera selections appropriately`() {
        controller.onTrackingStarted()
        emittedAnnouncements.clear()

        // Switch to rear camera
        controller.onCameraSwitched(isFrontCamera = false)
        assertEquals(1, emittedAnnouncements.size)
        assertEquals("Rear camera selected.", emittedAnnouncements[0])

        // Duplicate call with same lens facing must not re-announce
        controller.onCameraSwitched(isFrontCamera = false)
        assertEquals(1, emittedAnnouncements.size)

        // Switch to front camera
        controller.onCameraSwitched(isFrontCamera = true)
        assertEquals(2, emittedAnnouncements.size)
        assertEquals("Front camera selected.", emittedAnnouncements[1])

        // Duplicate front camera call
        controller.onCameraSwitched(isFrontCamera = true)
        assertEquals(2, emittedAnnouncements.size)
    }

    // ================================================================
    // 5. Person Not Detected Announcement After Stale Timeout
    // ================================================================

    @Test
    fun `person not detected announcement triggers when person moves out of camera frame`() {
        controller.onTrackingStarted()
        emittedAnnouncements.clear()

        // Initially person is detected
        controller.onDetectionStateChanged(isDetected = true)
        assertEquals(1, emittedAnnouncements.size)
        assertEquals("Person detected.", emittedAnnouncements[0])

        // Advance time past transition gap (simulating 800ms stale timeout in MoveTrackLiveTrackingScreen)
        simulatedTimeMs += 1200L

        // Detection lost
        controller.onDetectionStateChanged(isDetected = false)
        assertEquals(2, emittedAnnouncements.size)
        assertEquals(
            "Person not detected. Please position yourself within the camera frame.",
            emittedAnnouncements[1]
        )
    }

    // ================================================================
    // 6. Person Detected Recovery Announcement
    // ================================================================

    @Test
    fun `person detected recovery announces only upon genuine transition from not detected`() {
        controller.onTrackingStarted()
        controller.onDetectionStateChanged(isDetected = false)
        emittedAnnouncements.clear()

        simulatedTimeMs += 1500L

        // Transition back to detected
        controller.onDetectionStateChanged(isDetected = true)
        assertEquals(1, emittedAnnouncements.size)
        assertEquals("Person detected.", emittedAnnouncements[0])
    }

    // ================================================================
    // 7. Duplicate Detection-Loss Suppression
    // ================================================================

    @Test
    fun `duplicate detection loss is suppressed while person remains outside frame`() {
        controller.onTrackingStarted()
        emittedAnnouncements.clear()

        // Person detected first
        controller.onDetectionStateChanged(isDetected = true)
        simulatedTimeMs += 1200L

        // Person leaves frame
        controller.onDetectionStateChanged(isDetected = false)
        assertEquals(2, emittedAnnouncements.size)
        assertEquals("Person not detected. Please position yourself within the camera frame.", emittedAnnouncements[1])

        // Subsequent ticks while detection remains false must NOT re-announce
        for (i in 1..20) {
            simulatedTimeMs += 500L
            controller.onDetectionStateChanged(isDetected = false)
        }
        assertEquals(2, emittedAnnouncements.size)
    }

    // ================================================================
    // 8. Duplicate Recovery Suppression
    // ================================================================

    @Test
    fun `subsequent continuous 30 FPS frames with person detected do not cause repeated announcements`() {
        controller.onTrackingStarted()
        emittedAnnouncements.clear()

        // First detection
        controller.onDetectionStateChanged(isDetected = true)
        assertEquals(1, emittedAnnouncements.size)
        assertEquals("Person detected.", emittedAnnouncements[0])

        // Simulate 60 continuous camera frames (2 seconds at 30 FPS)
        for (frame in 1..60) {
            simulatedTimeMs += 33L
            controller.onDetectionStateChanged(isDetected = true)
        }

        // Must still be only 1 announcement
        assertEquals(1, emittedAnnouncements.size)
    }

    // ================================================================
    // 9. Rapid State Transitions Without Duplicate Announcements
    // ================================================================

    @Test
    fun `rapid landmark flutters within transition gap are safely throttled`() {
        controller.onTrackingStarted()
        emittedAnnouncements.clear()

        // Detection lost at t = 10000ms
        controller.onDetectionStateChanged(isDetected = false)
        assertEquals(1, emittedAnnouncements.size)

        // Rapid jitter back to detected at t = 10200ms (< 1000ms gap)
        simulatedTimeMs += 200L
        controller.onDetectionStateChanged(isDetected = true)

        // Must be throttled; no duplicate announcement emitted
        assertEquals(1, emittedAnnouncements.size)

        // After gap elapses, valid transition is permitted
        simulatedTimeMs += 1000L
        controller.onDetectionStateChanged(isDetected = true)
        assertEquals(2, emittedAnnouncements.size)
        assertEquals("Person detected.", emittedAnnouncements[1])
    }

    // ================================================================
    // 10. No Repeated Announcement While Detection Remains Lost
    // ================================================================

    @Test
    fun `long duration without detection produces no repetitive voice fatigue`() {
        controller.onTrackingStarted()
        emittedAnnouncements.clear()

        controller.onDetectionStateChanged(isDetected = false)
        assertEquals(1, emittedAnnouncements.size)

        // Advance 10 minutes (600,000ms) with continued lack of detection
        simulatedTimeMs += 600000L
        controller.onDetectionStateChanged(isDetected = false)

        assertEquals(1, emittedAnnouncements.size)
    }

    // ================================================================
    // 11. Announcement Behavior When Accessibility Services Are Unavailable
    // ================================================================

    @Test
    fun `announcements are completely silenced when accessibility services are disabled`() {
        isAccessibilityEnabled = false

        controller.onTrackingStarted()
        controller.onPause()
        controller.onResume()
        controller.onCameraSwitched(true)
        controller.onDetectionStateChanged(true)
        controller.onDetectionStateChanged(false)
        controller.onSessionEnded()

        assertTrue(
            "No announcements should be dispatched when accessibility services are inactive",
            emittedAnnouncements.isEmpty()
        )
    }

    // ================================================================
    // 12. Privacy-Safe and Non-Diagnostic Announcement Content
    // ================================================================

    @Test
    fun `all announcement messages adhere strictly to non-diagnostic privacy standards`() {
        isAccessibilityEnabled = true

        controller.onTrackingStarted()
        controller.onPause()
        controller.onResume()
        controller.onCameraSwitched(true)
        controller.onCameraSwitched(false)
        simulatedTimeMs += 1500L
        controller.onDetectionStateChanged(true)
        simulatedTimeMs += 1500L
        controller.onDetectionStateChanged(false)
        controller.onSessionEnded()

        val prohibitedTerms = listOf(
            "patient", "john", "doe", "diagnosis", "disease", "sma",
            "severe", "normal", "abnormal", "good", "bad", "score",
            "fail", "pass", "posture correct", "spine", "doctor"
        )

        for (announcement in emittedAnnouncements) {
            val lower = announcement.lowercase()
            for (term in prohibitedTerms) {
                assertFalse(
                    "Announcement must not contain prohibited clinical or sensitive term '$term': $announcement",
                    lower.contains(term)
                )
            }
        }
    }
}
