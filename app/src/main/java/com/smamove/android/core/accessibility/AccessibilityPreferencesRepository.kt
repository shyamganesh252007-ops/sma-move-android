package com.smamove.android.core.accessibility

import android.content.Context
import android.content.SharedPreferences
import android.view.accessibility.AccessibilityManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Repository managing persistent accessibility preferences and observing live system accessibility state.
 */
class AccessibilityPreferencesRepository(
    private val context: Context,
    private val preferences: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
) {

    private val systemAccessibilityManager =
        context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager

    private val _state = MutableStateFlow(readPersistedState())
    val state: StateFlow<SmaAccessibilityState> = _state.asStateFlow()

    private val touchExplorationListener =
        AccessibilityManager.TouchExplorationStateChangeListener { enabled ->
            _state.update { it.copy(isTouchExplorationActive = enabled) }
        }

    private val accessibilityStateListener =
        AccessibilityManager.AccessibilityStateChangeListener { enabled ->
            _state.update { it.copy(isAccessibilityServiceActive = enabled) }
        }

    init {
        systemAccessibilityManager?.let { am ->
            try {
                am.addTouchExplorationStateChangeListener(touchExplorationListener)
                am.addAccessibilityStateChangeListener(accessibilityStateListener)
            } catch (_: Throwable) {
                // Ignore in headless test environments
            }
        }
    }

    private fun readPersistedState(): SmaAccessibilityState {
        val isTouchExploration = systemAccessibilityManager?.isTouchExplorationEnabled ?: false
        val isServiceActive = systemAccessibilityManager?.isEnabled ?: false

        return SmaAccessibilityState(
            textScaling = preferences.getBoolean(KEY_TEXT_SCALING, false),
            highContrast = preferences.getBoolean(KEY_HIGH_CONTRAST, false),
            reducedMotion = preferences.getBoolean(KEY_REDUCED_MOTION, false),
            generousTouchTargets = preferences.getBoolean(KEY_GENEROUS_TOUCH, true),
            gestureNavigationEnabled = preferences.getBoolean(KEY_GESTURE_NAV, true),
            singleTapConfirmation = preferences.getBoolean(KEY_SINGLE_TAP, true),
            interactionSensitivity = preferences.getFloat(KEY_SENSITIVITY, 1.0f),
            isTouchExplorationActive = isTouchExploration,
            isAccessibilityServiceActive = isServiceActive
        )
    }

    fun setTextScaling(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_TEXT_SCALING, enabled).apply()
        _state.update { it.copy(textScaling = enabled) }
    }

    fun setHighContrast(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_HIGH_CONTRAST, enabled).apply()
        _state.update { it.copy(highContrast = enabled) }
    }

    fun setReducedMotion(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_REDUCED_MOTION, enabled).apply()
        _state.update { it.copy(reducedMotion = enabled) }
    }

    fun setGenerousTouchTargets(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_GENEROUS_TOUCH, enabled).apply()
        _state.update { it.copy(generousTouchTargets = enabled) }
    }

    fun setGestureNavigationEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_GESTURE_NAV, enabled).apply()
        _state.update { it.copy(gestureNavigationEnabled = enabled) }
    }

    fun setSingleTapConfirmation(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_SINGLE_TAP, enabled).apply()
        _state.update { it.copy(singleTapConfirmation = enabled) }
    }

    fun setInteractionSensitivity(sensitivity: Float) {
        preferences.edit().putFloat(KEY_SENSITIVITY, sensitivity).apply()
        _state.update { it.copy(interactionSensitivity = sensitivity) }
    }

    fun cleanup() {
        systemAccessibilityManager?.let { am ->
            try {
                am.removeTouchExplorationStateChangeListener(touchExplorationListener)
                am.removeAccessibilityStateChangeListener(accessibilityStateListener)
            } catch (_: Throwable) {
                // Ignore
            }
        }
    }

    companion object {
        const val PREFS_NAME = "sma_move_accessibility"
        const val KEY_TEXT_SCALING = "pref_text_scaling"
        const val KEY_HIGH_CONTRAST = "pref_high_contrast"
        const val KEY_REDUCED_MOTION = "pref_reduced_motion"
        const val KEY_GENEROUS_TOUCH = "pref_generous_touch_targets"
        const val KEY_GESTURE_NAV = "pref_gesture_navigation"
        const val KEY_SINGLE_TAP = "pref_single_tap"
        const val KEY_SENSITIVITY = "pref_sensitivity"
    }
}
