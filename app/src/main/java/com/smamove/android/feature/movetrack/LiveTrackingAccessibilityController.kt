package com.smamove.android.feature.movetrack

/**
 * Manages and throttles spoken accessibility announcements for live posture tracking sessions.
 *
 * Guarantees:
 * 1. Dispatches announcements only on genuine state transitions.
 * 2. Deduplicates repeated states and suppresses flutters/jitter.
 * 3. Does not continuously announce while a person remains undetected.
 * 4. Suppresses detection announcements while tracking is paused or confirmation dialogs are open.
 * 5. Uses strictly neutral, non-diagnostic terminology for clinical safety and privacy.
 */
class LiveTrackingAccessibilityController(
    private val onAnnounce: (String) -> Unit,
    private val isAccessibilityEnabled: () -> Boolean = { true },
    private val minTransitionGapMs: Long = 1000L,
    private val currentTimeProvider: () -> Long = { System.currentTimeMillis() }
) {
    enum class DetectionState {
        INITIAL,
        DETECTED,
        NOT_DETECTED
    }

    private var hasAnnouncedTrackingStarted = false
    private var isPaused = false
    private var isSessionEnded = false
    private var currentCameraIsFront: Boolean? = null
    private var detectionState = DetectionState.INITIAL
    private var lastAnnouncementTimeMs = 0L

    companion object {
        const val MSG_TRACKING_STARTED = "Movement tracking started."
        const val MSG_TRACKING_PAUSED = "Movement tracking paused."
        const val MSG_TRACKING_RESUMED = "Movement tracking resumed."
        const val MSG_TRACKING_ENDED = "Movement tracking ended."
        const val MSG_FRONT_CAMERA = "Front camera selected."
        const val MSG_REAR_CAMERA = "Rear camera selected."
        const val MSG_PERSON_NOT_DETECTED = "Person not detected. Please position yourself within the camera frame."
        const val MSG_PERSON_DETECTED = "Person detected."
    }

    private fun announceIfEnabled(message: String) {
        if (isAccessibilityEnabled()) {
            lastAnnouncementTimeMs = currentTimeProvider()
            onAnnounce(message)
        }
    }

    fun onTrackingStarted() {
        if (isSessionEnded || hasAnnouncedTrackingStarted) return
        hasAnnouncedTrackingStarted = true
        isPaused = false
        announceIfEnabled(MSG_TRACKING_STARTED)
    }

    fun onPause() {
        if (isSessionEnded || isPaused) return
        isPaused = true
        announceIfEnabled(MSG_TRACKING_PAUSED)
    }

    fun onResume() {
        if (isSessionEnded || !isPaused) return
        isPaused = false
        announceIfEnabled(MSG_TRACKING_RESUMED)
    }

    fun onSessionEnded() {
        if (isSessionEnded) return
        isSessionEnded = true
        announceIfEnabled(MSG_TRACKING_ENDED)
    }

    fun onCameraSwitched(isFrontCamera: Boolean) {
        if (isSessionEnded) return
        if (currentCameraIsFront == isFrontCamera) return
        currentCameraIsFront = isFrontCamera
        val message = if (isFrontCamera) MSG_FRONT_CAMERA else MSG_REAR_CAMERA
        announceIfEnabled(message)
    }

    fun onDetectionStateChanged(isDetected: Boolean, sessionPaused: Boolean = isPaused) {
        if (isSessionEnded || sessionPaused || !hasAnnouncedTrackingStarted) return

        val now = currentTimeProvider()
        val elapsedSinceLast = now - lastAnnouncementTimeMs

        if (isDetected) {
            if (detectionState != DetectionState.DETECTED) {
                if (detectionState == DetectionState.NOT_DETECTED && elapsedSinceLast < minTransitionGapMs) {
                    return // Throttled flutter
                }
                detectionState = DetectionState.DETECTED
                announceIfEnabled(MSG_PERSON_DETECTED)
            }
        } else {
            if (detectionState == DetectionState.DETECTED) {
                if (elapsedSinceLast < minTransitionGapMs) {
                    return // Throttled flutter
                }
                detectionState = DetectionState.NOT_DETECTED
                announceIfEnabled(MSG_PERSON_NOT_DETECTED)
            } else if (detectionState == DetectionState.INITIAL) {
                detectionState = DetectionState.NOT_DETECTED
                announceIfEnabled(MSG_PERSON_NOT_DETECTED)
            }
            // If already in NOT_DETECTED state, suppress repeated announcements while outside frame
        }
    }

    fun resetForTests() {
        hasAnnouncedTrackingStarted = false
        isPaused = false
        isSessionEnded = false
        currentCameraIsFront = null
        detectionState = DetectionState.INITIAL
        lastAnnouncementTimeMs = 0L
    }
}
