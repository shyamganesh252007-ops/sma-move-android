package com.smamove.android.core.permissions

/**
 * Represents the contextual runtime state of an Android permission.
 */
sealed interface PermissionState {

    /**
     * Permission has been explicitly granted by the user or system.
     */
    data object Granted : PermissionState

    /**
     * Permission has not been requested yet in this session or lifetime.
     */
    data object NotRequested : PermissionState

    /**
     * Permission was denied, but Android allows retrying with a rationale.
     */
    data class Denied(val canRetry: Boolean = true) : PermissionState

    /**
     * Permission was permanently denied ("Don't ask again") or blocked by OS policy.
     * Directs the patient to Android App Settings.
     */
    data object PermanentlyDenied : PermissionState
}
