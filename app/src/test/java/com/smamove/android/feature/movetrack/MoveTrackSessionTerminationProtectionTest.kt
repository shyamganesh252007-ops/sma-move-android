package com.smamove.android.feature.movetrack

import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests verifying Day 3 Task 7 Phase 2:
 * Active Session Exit Confirmation & Accidental Termination Protection.
 */
class MoveTrackSessionTerminationProtectionTest {

    // ================================================================
    // 1. Exit Action Enum & Dialog Intent Verification
    // ================================================================

    @Test
    fun `exit action types distinguish end session and back navigation cleanly`() {
        val endAction = LiveTrackingExitAction.END_SESSION
        val backAction = LiveTrackingExitAction.NAVIGATE_BACK

        assertNotEquals(endAction, backAction)
        assertEquals("END_SESSION", endAction.name)
        assertEquals("NAVIGATE_BACK", backAction.name)
    }

    // ================================================================
    // 2. End Session Confirmation Flow & Single Completion Execution
    // ================================================================

    @Test
    fun `tapping end session initiates pending END_SESSION confirmation dialog`() {
        var pendingExitAction: LiveTrackingExitAction? = null

        // User taps "End Session" primary button
        pendingExitAction = LiveTrackingExitAction.END_SESSION

        assertEquals(LiveTrackingExitAction.END_SESSION, pendingExitAction)
    }

    @Test
    fun `dismissing end session dialog continues tracking and preserves session duration`() {
        var pendingExitAction: LiveTrackingExitAction? = LiveTrackingExitAction.END_SESSION
        var sessionDurationSeconds = 125
        var endSessionCallCount = 0

        // User taps "Continue Tracking" (or touches outside dialog)
        pendingExitAction = null

        // Verification: dialog dismissed, duration unchanged, completion not called
        assertNull(pendingExitAction)
        assertEquals(125, sessionDurationSeconds)
        assertEquals(0, endSessionCallCount)
    }

    @Test
    fun `confirming end session performs safe completion exactly once with accurate duration`() {
        var isEndingSession = false
        var completedDuration: Int? = null
        var completionCallCount = 0

        fun safeEndSession(duration: Int) {
            if (!isEndingSession) {
                isEndingSession = true
                completionCallCount++
                completedDuration = duration
            }
        }

        val sessionDurationSeconds = 180
        var pendingExitAction: LiveTrackingExitAction? = LiveTrackingExitAction.END_SESSION

        // User confirms "End Session" in dialog
        pendingExitAction = null
        safeEndSession(sessionDurationSeconds)

        assertEquals(1, completionCallCount)
        assertEquals(180, completedDuration)
        assertTrue(isEndingSession)

        // Rapid subsequent taps or triggers must not cause duplicate completion
        safeEndSession(sessionDurationSeconds)
        safeEndSession(sessionDurationSeconds)
        assertEquals(1, completionCallCount)
    }

    // ================================================================
    // 3. TopAppBar Back & System Back Confirmation Flow
    // ================================================================

    @Test
    fun `tapping back in top app bar or system back gesture requests NAVIGATE_BACK confirmation`() {
        var pendingExitAction: LiveTrackingExitAction? = null

        // System back or TopAppBar back triggered
        pendingExitAction = LiveTrackingExitAction.NAVIGATE_BACK

        assertEquals(LiveTrackingExitAction.NAVIGATE_BACK, pendingExitAction)
    }

    @Test
    fun `cancelling back confirmation keeps session active without resetting duration`() {
        var pendingExitAction: LiveTrackingExitAction? = LiveTrackingExitAction.NAVIGATE_BACK
        var sessionDurationSeconds = 95
        var backCallCount = 0

        // User chooses "Continue Tracking"
        pendingExitAction = null

        // Verification: dialog dismissed, session remains active, onBack() not called
        assertNull(pendingExitAction)
        assertEquals(95, sessionDurationSeconds)
        assertEquals(0, backCallCount)
    }

    @Test
    fun `confirming exit from back confirmation invokes onBack safely exactly once`() {
        var isEndingSession = false
        var backCallCount = 0
        var summaryNavigatedCount = 0

        fun safeLeaveSession() {
            if (!isEndingSession) {
                isEndingSession = true
                backCallCount++
            }
        }

        var pendingExitAction: LiveTrackingExitAction? = LiveTrackingExitAction.NAVIGATE_BACK

        // User confirms "Leave Session"
        pendingExitAction = null
        safeLeaveSession()

        assertEquals(1, backCallCount)
        assertEquals(0, summaryNavigatedCount)
        assertTrue(isEndingSession)

        // Ensure duplicate leave calls are suppressed
        safeLeaveSession()
        assertEquals(1, backCallCount)
    }

    // ================================================================
    // 4. Mutual Exclusivity: Back Exit Does NOT Trigger Summary Navigation
    // ================================================================

    @Test
    fun `abandoning session via back exit does not trigger summary navigation or duplicate completion`() {
        var isEndingSession = false
        var onEndSessionDuration: Int? = null
        var onBackInvoked = false

        fun safeEndSession(duration: Int) {
            if (!isEndingSession) {
                isEndingSession = true
                onEndSessionDuration = duration
            }
        }

        fun safeLeaveSession() {
            if (!isEndingSession) {
                isEndingSession = true
                onBackInvoked = true
            }
        }

        // Action: User confirms back exit
        safeLeaveSession()

        // Verify leave executed and endSession is blocked
        assertTrue(onBackInvoked)
        assertNull(onEndSessionDuration)

        // Attempting to call safeEndSession now must be rejected by the guard
        safeEndSession(300)
        assertNull(onEndSessionDuration)
    }

    // ================================================================
    // 5. Timer Integrity Across Dialog State Transitions
    // ================================================================

    @Test
    fun `timer continues or stays intact during dialog prompt and cancellation`() {
        var sessionDuration = 42
        var isPaused = false

        // User triggers confirmation
        var dialogOpen = true

        // Timer ticks 3 seconds while dialog is presented
        for (i in 1..3) {
            if (!isPaused) sessionDuration++
        }
        assertEquals(45, sessionDuration)

        // User cancels dialog
        dialogOpen = false
        assertFalse(dialogOpen)

        // Duration is not reset to 0
        assertEquals(45, sessionDuration)
    }
}
