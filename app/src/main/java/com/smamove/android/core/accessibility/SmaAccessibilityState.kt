package com.smamove.android.core.accessibility

/**
 * Global accessibility preferences and live accessibility service state.
 */
data class SmaAccessibilityState(
    /**
     * Increases body, headline, and label font scaling for effortless reading.
     */
    val textScaling: Boolean = false,

    /**
     * Enhances color contrast with deeper text, darkened surfaces, and sharpened borders.
     */
    val highContrast: Boolean = false,

    /**
     * Eliminates or minimizes rapid animations and sliding transitions.
     */
    val reducedMotion: Boolean = false,

    /**
     * Enforces minimum 52dp touch targets on buttons, chips, and interactive elements.
     */
    val generousTouchTargets: Boolean = true,

    /**
     * Enables horizontal swipe gestures between primary patient tabs (Home, Care Plan, Wellbeing, Profile).
     * Automatically disabled when TalkBack / touch exploration is active.
     */
    val gestureNavigationEnabled: Boolean = true,

    /**
     * Replaces complex multi-touch or swipe actions with simple single-tap confirmations.
     */
    val singleTapConfirmation: Boolean = true,

    /**
     * Interaction touch sensitivity factor (1.0f = standard, 1.25f = generous, 0.75f = firm).
     */
    val interactionSensitivity: Float = 1.0f,

    /**
     * Whether Android TalkBack or another touch-exploration screen reader service is currently running.
     * Detected live from android.view.accessibility.AccessibilityManager.
     */
    val isTouchExplorationActive: Boolean = false,

    /**
     * Whether any Android accessibility service (TalkBack, Voice Access, Switch Access) is active.
     */
    val isAccessibilityServiceActive: Boolean = false
) {
    /**
     * Effective touch target height for buttons and major interactive elements.
     */
    val buttonMinHeightDp: Int
        get() = if (generousTouchTargets) 56 else 52
}
