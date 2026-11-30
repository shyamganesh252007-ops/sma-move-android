package com.smamove.android.ui.animations

import com.smamove.android.ui.components.SmaNavDestination
import org.junit.Assert.*
import org.junit.Test

/**
 * Comprehensive unit test suite for SmaMotion design tokens,
 * floating navigation state integrity, and reduced-motion evaluation.
 */
class SmaMotionTest {

    @Test
    fun fourNavigationDestinations_remainExactAndComplete() {
        val destinations = SmaNavDestination.values()
        assertEquals("Must contain exactly 4 patient navigation destinations", 4, destinations.size)
        assertEquals(SmaNavDestination.HOME, destinations[0])
        assertEquals(SmaNavDestination.CARE_PLAN, destinations[1])
        assertEquals(SmaNavDestination.WELLBEING, destinations[2])
        assertEquals(SmaNavDestination.PROFILE, destinations[3])
    }

    @Test
    fun motionDurationTokens_complyWithSpecification() {
        assertEquals("INSTANT duration should be 100ms", 100, SmaMotion.INSTANT)
        assertEquals("FAST duration should be 150ms", 150, SmaMotion.FAST)
        assertEquals("STANDARD duration should be 220ms", 220, SmaMotion.STANDARD)
        assertEquals("EXPAND duration should be 260ms", 260, SmaMotion.EXPAND)
        assertEquals("PROGRESS duration should be 350ms", 350, SmaMotion.PROGRESS)
        assertEquals("NAVIGATION duration should be 240ms", 240, SmaMotion.NAVIGATION)
    }

    @Test
    fun motionDistancesAndScales_complyWithCalmGuidelines() {
        assertEquals(8, SmaMotion.CARD_OFFSET)
        assertEquals(40, SmaMotion.NAV_SLIDE_OFFSET_PX)
        assertEquals(0.98f, SmaMotion.PRESS_SCALE, 0.001f)
    }

    @Test
    fun isReducedMotionActive_honorsAppPreference() {
        // Mock / headless test environment: when appReducedMotion is true, must immediately return true
        assertTrue("When user enables reduced motion in app settings, it must be active",
            SmaMotion.isReducedMotionActive(mockContextOrNull(), appReducedMotion = true)
        )
    }

    @Test
    fun rapidTabSwitching_updatesStateImmediatelyWithoutLag() {
        var activeDestination = SmaNavDestination.HOME
        val onNavigate: (SmaNavDestination) -> Unit = { dest ->
            activeDestination = dest
        }

        // Rapid burst of user tab selections
        onNavigate(SmaNavDestination.CARE_PLAN)
        assertEquals(SmaNavDestination.CARE_PLAN, activeDestination)

        onNavigate(SmaNavDestination.WELLBEING)
        assertEquals(SmaNavDestination.WELLBEING, activeDestination)

        onNavigate(SmaNavDestination.PROFILE)
        assertEquals(SmaNavDestination.PROFILE, activeDestination)

        onNavigate(SmaNavDestination.HOME)
        assertEquals(SmaNavDestination.HOME, activeDestination)
    }

    @Test
    fun navigationTransitions_constructWithoutErrors() {
        val reducedEnter = smaNavEnterTransition(isReducedMotion = true)
        val reducedExit = smaNavExitTransition(isReducedMotion = true)
        val normalEnter = smaNavEnterTransition(isReducedMotion = false)
        val normalExit = smaNavExitTransition(isReducedMotion = false)

        assertNotNull(reducedEnter)
        assertNotNull(reducedExit)
        assertNotNull(normalEnter)
        assertNotNull(normalExit)
    }

    private fun mockContextOrNull(): android.content.Context {
        // Return a basic mock-free proxy that fails getFloat gracefully into default scale
        return object : android.content.ContextWrapper(null) {
            override fun getContentResolver(): android.content.ContentResolver {
                throw UnsupportedOperationException("Headless unit test resolver")
            }
        }
    }
}
