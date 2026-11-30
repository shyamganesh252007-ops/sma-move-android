package com.smamove.android.core.accessibility

import android.content.Context
import android.os.SystemClock
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Dispatches targeted spoken announcements to TalkBack and screen readers
 * during significant application state transitions, with deduplication protection.
 */
object AccessibilityAnnouncer {

    private var lastAnnouncementText: String? = null
    private var lastAnnouncementTimestamp: Long = 0L
    private const val DEBOUNCE_WINDOW_MS = 1500L

    private val _announcements = MutableSharedFlow<String>(replay = 1, extraBufferCapacity = 64)
    val announcements: SharedFlow<String> = _announcements.asSharedFlow()

    /**
     * Announces a message to active screen readers.
     * Prevents redundant duplicate announcements within [DEBOUNCE_WINDOW_MS].
     */
    fun announce(
        context: Context,
        message: String,
        targetView: View? = null,
        force: Boolean = false
    ) {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) return

        val now = try {
            SystemClock.uptimeMillis()
        } catch (_: Throwable) {
            System.currentTimeMillis()
        }
        if (!force && trimmed == lastAnnouncementText && (now - lastAnnouncementTimestamp) < DEBOUNCE_WINDOW_MS) {
            return
        }

        lastAnnouncementText = trimmed
        lastAnnouncementTimestamp = now
        _announcements.tryEmit(trimmed)

        try {
            if (targetView != null && targetView.isAttachedToWindow) {
                targetView.announceForAccessibility(trimmed)
            } else {
                val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
                if (am?.isEnabled == true) {
                    val event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_ANNOUNCEMENT)
                    event.text.add(trimmed)
                    event.className = javaClass.name
                    event.packageName = context.packageName
                    am.sendAccessibilityEvent(event)
                }
            }
        } catch (_: Throwable) {
            // Graceful fallback on devices or test runners without accessibility framework
        }
    }

    // --- High-Level SMA State Change Announcements ---

    fun announceLoginSuccess(context: Context, userName: String) {
        announce(context, "Sign in successful. Welcome, $userName.")
    }

    fun announceLoginFailure(context: Context, reason: String) {
        announce(context, "Sign in failed: $reason")
    }

    fun announceSessionExpired(context: Context) {
        announce(context, "Your secure care session has expired. Please sign in again.")
    }

    fun announceTaskToggled(context: Context, taskTitle: String, isCompleted: Boolean) {
        val statusText = if (isCompleted) "marked as completed" else "marked as not completed"
        announce(context, "$taskTitle $statusText.")
    }

    fun announceWellbeingSaved(context: Context) {
        announce(context, "Wellbeing check-in saved successfully.")
    }

    fun announcePermissionChanged(context: Context, permissionName: String, isGranted: Boolean) {
        val status = if (isGranted) "granted" else "revoked"
        announce(context, "$permissionName access has been $status.")
    }

    fun announceInvitationAccepted(context: Context, careCircleMember: String) {
        announce(context, "Invitation accepted. Connected to $careCircleMember in CareCircle.")
    }

    fun announcePinLockout(context: Context, remainingSeconds: Long) {
        announce(context, "Keypad locked due to multiple incorrect attempts. Try again in $remainingSeconds seconds.")
    }

    fun announcePinUnlockSuccess(context: Context) {
        announce(context, "PIN verified successfully. Application unlocked.")
    }

    fun announceCameraConsentChanged(context: Context, isGranted: Boolean) {
        val status = if (isGranted) "enabled" else "paused"
        announce(context, "MoveTrack camera motion tracking has been $status.")
    }

    fun announceTabNavigated(context: Context, tabName: String) {
        announce(context, "Navigated to $tabName.")
    }

    // --- MoveTrack Live Posture Tracking Announcements ---

    fun announceTrackingStarted(context: Context) {
        announce(context, "Movement tracking started.")
    }

    fun announceTrackingPaused(context: Context) {
        announce(context, "Movement tracking paused.")
    }

    fun announceTrackingResumed(context: Context) {
        announce(context, "Movement tracking resumed.")
    }

    fun announceTrackingEnded(context: Context) {
        announce(context, "Movement tracking ended.")
    }

    fun announceCameraSelected(context: Context, isFrontCamera: Boolean) {
        val camera = if (isFrontCamera) "Front camera" else "Rear camera"
        announce(context, "$camera selected.")
    }

    fun announcePersonDetected(context: Context) {
        announce(context, "Person detected.")
    }

    fun announcePersonNotDetected(context: Context) {
        announce(context, "Person not detected. Please position yourself within the camera frame.")
    }

    /**
     * Resets internal debouncing cache for test isolation.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun resetForTests() {
        lastAnnouncementText = null
        lastAnnouncementTimestamp = 0L
        _announcements.resetReplayCache()
    }
}
