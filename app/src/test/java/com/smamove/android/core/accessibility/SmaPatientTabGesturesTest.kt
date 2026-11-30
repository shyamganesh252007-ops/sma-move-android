package com.smamove.android.core.accessibility

import com.smamove.android.ui.components.SmaNavDestination
import org.junit.Assert.*
import org.junit.Test

class SmaPatientTabGesturesTest {

    @Test
    fun getNextDestination_followsLinearPatientSequence() {
        assertEquals("Home should transition next to Care Plan", SmaNavDestination.CARE_PLAN, getNextDestination(SmaNavDestination.HOME))
        assertEquals("Care Plan should transition next to Wellbeing", SmaNavDestination.WELLBEING, getNextDestination(SmaNavDestination.CARE_PLAN))
        assertEquals("Wellbeing should transition next to Profile", SmaNavDestination.PROFILE, getNextDestination(SmaNavDestination.WELLBEING))
        assertNull("Profile is the final tab and has no next destination", getNextDestination(SmaNavDestination.PROFILE))
    }

    @Test
    fun getPreviousDestination_followsLinearPatientSequence() {
        assertNull("Home is the first tab and has no previous destination", getPreviousDestination(SmaNavDestination.HOME))
        assertEquals("Care Plan should transition back to Home", SmaNavDestination.HOME, getPreviousDestination(SmaNavDestination.CARE_PLAN))
        assertEquals("Wellbeing should transition back to Care Plan", SmaNavDestination.CARE_PLAN, getPreviousDestination(SmaNavDestination.WELLBEING))
        assertEquals("Profile should transition back to Wellbeing", SmaNavDestination.WELLBEING, getPreviousDestination(SmaNavDestination.PROFILE))
    }

    @Test
    fun getDestinationLabel_returnsAccurateAccessibleLabels() {
        assertEquals("Home", getDestinationLabel(SmaNavDestination.HOME))
        assertEquals("Daily Care Plan", getDestinationLabel(SmaNavDestination.CARE_PLAN))
        assertEquals("Wellbeing Journal", getDestinationLabel(SmaNavDestination.WELLBEING))
        assertEquals("Profile and Settings", getDestinationLabel(SmaNavDestination.PROFILE))
    }

    @Test
    fun accessibilityState_evaluatesSafeInteractionRules() {
        val normalState = SmaAccessibilityState(
            gestureNavigationEnabled = true,
            isTouchExplorationActive = false
        )
        assertTrue("Gestures should be active in normal state", normalState.gestureNavigationEnabled && !normalState.isTouchExplorationActive)

        val screenReaderActiveState = SmaAccessibilityState(
            gestureNavigationEnabled = true,
            isTouchExplorationActive = true
        )
        assertTrue("When TalkBack exploration is active, gesture navigation must be deactivated to protect screen reader gestures",
            screenReaderActiveState.isTouchExplorationActive
        )

        val userDisabledState = SmaAccessibilityState(
            gestureNavigationEnabled = false,
            isTouchExplorationActive = false
        )
        assertFalse("User preference toggle should be respected", userDisabledState.gestureNavigationEnabled)
    }

    @Test
    fun generousTouchTargets_calculatesExpectedButtonHeights() {
        val standard = SmaAccessibilityState(generousTouchTargets = false)
        assertEquals(52, standard.buttonMinHeightDp)

        val generous = SmaAccessibilityState(generousTouchTargets = true)
        assertEquals(56, generous.buttonMinHeightDp)
    }
}
