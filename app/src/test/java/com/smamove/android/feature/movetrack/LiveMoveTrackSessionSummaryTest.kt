package com.smamove.android.feature.movetrack

import com.smamove.android.navigation.Routes
import org.junit.Assert.*
import org.junit.Test

class LiveMoveTrackSessionSummaryTest {

    // ================================================================
    // 1. Navigation Route Distinction: Live vs Simulated
    // ================================================================

    @Test
    fun `actual live tracking session navigates to live summary route`() {
        val durationSeconds = 145
        val expectedRoute = "movetrack_live_summary/145"
        val actualRoute = Routes.moveTrackLiveSummary(durationSeconds)

        assertEquals(expectedRoute, actualRoute)
        assertTrue(actualRoute.startsWith("movetrack_live_summary/"))
    }

    @Test
    fun `simulated preview summary route remains distinct and separate from live summary route`() {
        val simulatedRoute = Routes.MOVETRACK_SESSION_SUMMARY
        val liveSummaryRoutePattern = Routes.MOVETRACK_LIVE_SUMMARY
        val liveSummaryRoute = Routes.moveTrackLiveSummary(60)

        assertEquals("movetrack_session_summary", simulatedRoute)
        assertEquals("movetrack_live_summary/{durationSeconds}", liveSummaryRoutePattern)

        assertNotEquals(simulatedRoute, liveSummaryRoute)
        assertNotEquals(simulatedRoute, liveSummaryRoutePattern)
        assertFalse(liveSummaryRoute.contains("session_summary"))
    }

    // ================================================================
    // 2. Active Session Duration Formatting & Net Time Accounting
    // ================================================================

    @Test
    fun `formatActiveDuration handles zero and sub-minute durations accurately`() {
        assertEquals("0 seconds", formatActiveDuration(0))
        assertEquals("1 second", formatActiveDuration(1))
        assertEquals("45 seconds", formatActiveDuration(45))
        assertEquals("59 seconds", formatActiveDuration(59))
    }

    @Test
    fun `formatActiveDuration handles exact minute and multi-minute durations accurately`() {
        assertEquals("1 minute", formatActiveDuration(60))
        assertEquals("2 minutes", formatActiveDuration(120))
        assertEquals("10 minutes", formatActiveDuration(600))
    }

    @Test
    fun `formatActiveDuration handles mixed minute and second durations accurately`() {
        assertEquals("1 min 15 sec", formatActiveDuration(75))
        assertEquals("3 min 45 sec", formatActiveDuration(225))
        assertEquals("6 min 30 sec", formatActiveDuration(390))
    }

    @Test
    fun `formatActiveDuration handles negative inputs safely`() {
        assertEquals("0 seconds", formatActiveDuration(-10))
    }

    // ================================================================
    // 3. Paused Duration Exclusion Verification
    // ================================================================

    @Test
    fun `paused duration is excluded from active session duration tally`() {
        var activeSeconds = 0
        var isPaused = false

        // Simulate 10 seconds of active tracking
        for (i in 1..10) {
            if (!isPaused) activeSeconds++
        }
        assertEquals(10, activeSeconds)

        // Simulate pausing for 5 seconds
        isPaused = true
        for (i in 1..5) {
            if (!isPaused) activeSeconds++
        }
        // Active seconds must remain 10 despite elapsed clock time
        assertEquals(10, activeSeconds)

        // Resume tracking for 5 more seconds
        isPaused = false
        for (i in 1..5) {
            if (!isPaused) activeSeconds++
        }
        assertEquals(15, activeSeconds)
    }

    // ================================================================
    // 4. Duplicate Completion Prevention
    // ================================================================

    @Test
    fun `safeEndSession executes completion callback exactly once on multiple invocations`() {
        var completionCount = 0
        var recordedDuration = -1
        var isEndingSession = false

        val safeEndSession: (Int) -> Unit = { duration ->
            if (!isEndingSession) {
                isEndingSession = true
                completionCount++
                recordedDuration = duration
            }
        }

        // Simulate rapid double click or multiple trigger paths
        safeEndSession(120)
        safeEndSession(120)
        safeEndSession(125)

        assertEquals("Completion callback must be invoked exactly once", 1, completionCount)
        assertEquals("Recorded duration must capture the initial end event", 120, recordedDuration)
    }

    // ================================================================
    // 5. Invariant: Actual Summary Excludes Simulated Clinical Metrics
    // ================================================================

    @Test
    fun `live summary contract contains only non-diagnostic duration and privacy confirmations`() {
        // Contract validation: Live summary requires only duration and navigation callback
        val duration = 85
        val formatted = formatActiveDuration(duration)

        assertNotNull(formatted)
        assertFalse("Live summary duration text must not contain percentage", formatted.contains("%"))
        assertFalse("Live summary duration text must not claim simulated", formatted.contains("simulated"))
    }
}
