package com.smamove.android.feature.movetrack

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class MoveTrackSessionManagerTest {

    private lateinit var manager: MoveTrackSessionManager

    @Before
    fun setUp() {
        manager = MoveTrackSessionManager()
    }

    // ================================================================
    // resolveTrackingAction — revised permission sequence
    // ================================================================

    @Test
    fun `resolveTrackingAction returns ProceedWithoutCamera when consent is opted out`() {
        val outcome = resolveTrackingAction(
            cameraConsentOptIn = false,
            isCameraPermissionGranted = false
        )
        assertEquals(MoveTrackActionOutcome.ProceedWithoutCamera, outcome)
    }

    @Test
    fun `resolveTrackingAction returns ProceedWithoutCamera even if permission was previously granted`() {
        val outcome = resolveTrackingAction(
            cameraConsentOptIn = false,
            isCameraPermissionGranted = true
        )
        assertEquals(MoveTrackActionOutcome.ProceedWithoutCamera, outcome)
    }

    @Test
    fun `resolveTrackingAction returns RequestCameraPermission when consent is on but permission not granted`() {
        val outcome = resolveTrackingAction(
            cameraConsentOptIn = true,
            isCameraPermissionGranted = false
        )
        assertEquals(MoveTrackActionOutcome.RequestCameraPermission, outcome)
    }

    @Test
    fun `resolveTrackingAction returns StartTrackingSession when both consent and permission are granted`() {
        val outcome = resolveTrackingAction(
            cameraConsentOptIn = true,
            isCameraPermissionGranted = true
        )
        assertEquals(MoveTrackActionOutcome.StartTrackingSession, outcome)
    }

    // ================================================================
    // MoveTrackSessionManager — session lifecycle & CameraX / MediaPipe
    // ================================================================

    @Test
    fun `initial state is IDLE and summary is null`() {
        assertEquals(MoveTrackSessionState.IDLE, manager.sessionState.value)
        assertNull(manager.latestSummary.value)
        assertFalse(manager.isCameraXInitialized)
    }

    @Test
    fun `startSession fails and requires permission when consent is false`() {
        val started = manager.startSession(hasConsent = false, isCameraPermissionGranted = true)
        assertFalse(started)
        assertEquals(MoveTrackSessionState.PERMISSION_REQUIRED, manager.sessionState.value)
        assertNull(manager.latestSummary.value)
        assertFalse(manager.isCameraXInitialized)
    }

    @Test
    fun `startSession fails and requires permission when camera permission is false`() {
        val started = manager.startSession(hasConsent = true, isCameraPermissionGranted = false)
        assertFalse(started)
        assertEquals(MoveTrackSessionState.PERMISSION_REQUIRED, manager.sessionState.value)
        assertNull(manager.latestSummary.value)
        assertFalse(manager.isCameraXInitialized)
    }

    @Test
    fun `startSession succeeds and initializes CameraX when both consent and camera permission are granted`() {
        val started = manager.startSession(hasConsent = true, isCameraPermissionGranted = true)
        assertTrue(started)
        assertEquals(MoveTrackSessionState.TRACKING, manager.sessionState.value)
        assertNotNull(manager.latestSummary.value)
        assertTrue(manager.latestSummary.value!!.isTrackingActive)
        assertEquals(33, manager.latestSummary.value!!.landmarkCount)
        assertTrue(manager.isCameraXInitialized)
    }

    @Test
    fun `initializeMediaPipeIfAvailable safely evaluates classpath without throwing`() {
        val isAvailable = manager.initializeMediaPipeIfAvailable()
        // MediaPipe may or may not be bundled in test classpath, but must not crash
        assertEquals(isAvailable, manager.isMediaPipeAvailable)
    }

    @Test
    fun `pauseProcessing pauses tracking when active`() {
        manager.startSession(hasConsent = true, isCameraPermissionGranted = true)
        manager.pauseProcessing()
        assertEquals(MoveTrackSessionState.PAUSED, manager.sessionState.value)
    }

    @Test
    fun `pauseProcessing is a no-op when not tracking`() {
        assertEquals(MoveTrackSessionState.IDLE, manager.sessionState.value)
        manager.pauseProcessing()
        assertEquals(MoveTrackSessionState.IDLE, manager.sessionState.value)
    }

    @Test
    fun `resumeProcessing restores tracking if permission and consent remain valid`() {
        manager.startSession(hasConsent = true, isCameraPermissionGranted = true)
        manager.pauseProcessing()
        assertEquals(MoveTrackSessionState.PAUSED, manager.sessionState.value)

        manager.resumeProcessing(hasConsent = true, isCameraPermissionGranted = true)
        assertEquals(MoveTrackSessionState.TRACKING, manager.sessionState.value)
    }

    @Test
    fun `resumeProcessing stops and requires permission if permission revoked while paused`() {
        manager.startSession(hasConsent = true, isCameraPermissionGranted = true)
        manager.pauseProcessing()

        manager.resumeProcessing(hasConsent = true, isCameraPermissionGranted = false)
        assertEquals(MoveTrackSessionState.PERMISSION_REQUIRED, manager.sessionState.value)
    }

    @Test
    fun `resumeProcessing stops and requires permission if consent revoked while paused`() {
        manager.startSession(hasConsent = true, isCameraPermissionGranted = true)
        manager.pauseProcessing()

        manager.resumeProcessing(hasConsent = false, isCameraPermissionGranted = true)
        assertEquals(MoveTrackSessionState.PERMISSION_REQUIRED, manager.sessionState.value)
    }

    @Test
    fun `stopProcessing stops tracking, marks summary inactive, and resets CameraX`() {
        manager.startSession(hasConsent = true, isCameraPermissionGranted = true)
        manager.stopProcessing()

        assertEquals(MoveTrackSessionState.STOPPED, manager.sessionState.value)
        assertFalse(manager.latestSummary.value!!.isTrackingActive)
        assertFalse(manager.isCameraXInitialized)
    }

    @Test
    fun `processFrameOnDevice produces summary only when state is TRACKING`() {
        // When not tracking:
        val earlyResult = manager.processFrameOnDevice(1000L, 33, 85)
        assertNull(earlyResult)

        // Start tracking:
        manager.startSession(hasConsent = true, isCameraPermissionGranted = true)
        val result = manager.processFrameOnDevice(2000L, 33, 92)
        assertNotNull(result)
        assertEquals(2000L, result!!.timestampMs)
        assertEquals(33, result.landmarkCount)
        assertEquals(92, result.postureConsistencyPercent)
        assertTrue(result.isTrackingActive)
    }

    @Test
    fun `processFrameOnDevice coerces score between 0 and 100`() {
        manager.startSession(hasConsent = true, isCameraPermissionGranted = true)
        val lowResult = manager.processFrameOnDevice(1000L, 33, -10)
        assertEquals(0, lowResult!!.postureConsistencyPercent)

        val highResult = manager.processFrameOnDevice(1000L, 33, 150)
        assertEquals(100, highResult!!.postureConsistencyPercent)
    }

    @Test
    fun `processFrameOnDevice returns null after stopProcessing`() {
        manager.startSession(hasConsent = true, isCameraPermissionGranted = true)
        manager.stopProcessing()
        val result = manager.processFrameOnDevice(3000L, 33, 80)
        assertNull(result)
    }

    // ================================================================
    // End-to-end: consent toggle → Start Tracking → permission → session
    // ================================================================

    @Test
    fun `full sequence - consent on, permission granted, session starts`() {
        // 1. Patient toggles consent ON (no permission request)
        val consentOptIn = true
        // 2. Patient taps Start Tracking — resolve action
        val outcome = resolveTrackingAction(
            cameraConsentOptIn = consentOptIn,
            isCameraPermissionGranted = true
        )
        assertEquals(MoveTrackActionOutcome.StartTrackingSession, outcome)
        // 3. Session starts
        val started = manager.startSession(hasConsent = true, isCameraPermissionGranted = true)
        assertTrue(started)
        assertEquals(MoveTrackSessionState.TRACKING, manager.sessionState.value)
        assertTrue(manager.isCameraXInitialized)
    }

    @Test
    fun `full sequence - consent on, permission not granted, requests permission`() {
        // 1. Patient toggles consent ON
        val consentOptIn = true
        // 2. Patient taps Start Tracking — resolve action
        val outcome = resolveTrackingAction(
            cameraConsentOptIn = consentOptIn,
            isCameraPermissionGranted = false
        )
        // Should prompt for permission, NOT start session yet
        assertEquals(MoveTrackActionOutcome.RequestCameraPermission, outcome)
        // Session should NOT be started
        assertEquals(MoveTrackSessionState.IDLE, manager.sessionState.value)
        assertFalse(manager.isCameraXInitialized)
    }

    @Test
    fun `full sequence - consent off, proceeds without camera regardless of permission state`() {
        val outcome = resolveTrackingAction(
            cameraConsentOptIn = false,
            isCameraPermissionGranted = false
        )
        assertEquals(MoveTrackActionOutcome.ProceedWithoutCamera, outcome)
        // Session manager is never invoked — state stays IDLE
        assertEquals(MoveTrackSessionState.IDLE, manager.sessionState.value)
        assertFalse(manager.isCameraXInitialized)
    }
}
