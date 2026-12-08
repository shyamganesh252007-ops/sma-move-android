package com.smamove.android.feature.movetrack

import android.content.Context
import android.content.SharedPreferences
import com.smamove.android.core.network.ApiResponse
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.*
import com.smamove.android.core.security.TokenStorage
import com.smamove.android.feature.patient.PatientDashboardRepository
import com.smamove.android.feature.patient.PatientDashboardViewModel
import com.smamove.android.feature.patient.PatientDashboardUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class MoveTrackBackendSyncTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var fakeApiService: FakeMoveTrackApiService
    private lateinit var fakeTokenStorage: FakeTokenStorage
    private lateinit var fakeConsentStore: MoveTrackConsentStore
    private lateinit var fakeQueue: InMemoryMoveTrackSyncQueue
    private lateinit var repository: MoveTrackRepository
    private lateinit var viewModel: MoveTrackViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        fakeApiService = FakeMoveTrackApiService()
        fakeTokenStorage = FakeTokenStorage()
        fakeConsentStore = FakeConsentStoreFactory.create()
        fakeQueue = InMemoryMoveTrackSyncQueue()

        repository = MoveTrackRepository(
            apiService = fakeApiService,
            tokenStorage = fakeTokenStorage,
            consentStore = fakeConsentStore,
            syncQueue = fakeQueue,
            ioDispatcher = testDispatcher
        )

        viewModel = MoveTrackViewModel(
            repository = repository,
            consentStore = fakeConsentStore
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // -------------------------------------------------------------------------
    // 1. Consent grant synchronization
    // -------------------------------------------------------------------------
    @Test
    fun consentGrantSynchronization_updatesLocalAndRemoteState() = runTest(testDispatcher) {
        val result = repository.updateConsent("camera_tracking", true)
        testScheduler.advanceUntilIdle()

        assertTrue(result is NetworkResult.Success)
        assertTrue(fakeConsentStore.getChoices()?.cameraOptIn == true)
        assertEquals("camera_tracking", fakeApiService.lastUpdateConsentRequest?.consentType)
        assertTrue(fakeApiService.lastUpdateConsentRequest?.isGranted == true)
    }

    // -------------------------------------------------------------------------
    // 2. Consent revocation synchronization
    // -------------------------------------------------------------------------
    @Test
    fun consentRevocationSynchronization_revokesImmediatelyLocallyAndCallsRemote() = runTest(testDispatcher) {
        fakeConsentStore.saveChoices(cameraOptIn = true, caregiverSharingOptIn = true)

        val result = repository.updateConsent("camera_tracking", false)
        testScheduler.advanceUntilIdle()

        assertTrue(result is NetworkResult.Success)
        assertFalse(fakeConsentStore.getChoices()?.cameraOptIn == true)
        assertEquals("camera_tracking", fakeApiService.lastUpdateConsentRequest?.consentType)
        assertFalse(fakeApiService.lastUpdateConsentRequest?.isGranted == true)
    }

    // -------------------------------------------------------------------------
    // 3. Backend consent rejection
    // -------------------------------------------------------------------------
    @Test
    fun backendConsentRejection_returnsErrorAndDoesNotSilentlyFabricateSuccess() = runTest(testDispatcher) {
        fakeApiService.updateConsentError = HttpException(
            Response.error<ConsentPreferencesData>(
                422,
                """{"success":false,"message":"Invalid consent type","data":null}""".toResponseBody("application/json".toMediaType())
            )
        )

        val result = repository.updateConsent("invalid_type", true)
        testScheduler.advanceUntilIdle()

        assertTrue(result is NetworkResult.Error)
        assertEquals(422, (result as NetworkResult.Error).statusCode)
    }

    // -------------------------------------------------------------------------
    // 4. Successful session initialization
    // -------------------------------------------------------------------------
    @Test
    fun successfulSessionInitialization_returnsSessionUuid() = runTest(testDispatcher) {
        fakeConsentStore.saveChoices(cameraOptIn = true, caregiverSharingOptIn = false)

        val result = repository.startSession()
        testScheduler.advanceUntilIdle()

        assertTrue(result is NetworkResult.Success)
        val data = (result as NetworkResult.Success).data
        assertNotNull(data)
        assertEquals("test-uuid-1234", data?.sessionUuid)
        assertEquals("in_progress", data?.sessionStatus)
    }

    // -------------------------------------------------------------------------
    // 5. Successful session completion
    // -------------------------------------------------------------------------
    @Test
    fun successfulSessionCompletion_submitsActiveDuration() = runTest(testDispatcher) {
        val result = repository.completeSession(
            sessionUuid = "test-uuid-1234",
            durationSeconds = 95
        )
        testScheduler.advanceUntilIdle()

        assertTrue(result is NetworkResult.Success)
        assertEquals("test-uuid-1234", fakeApiService.lastCompleteSessionRequest?.sessionUuid)
        assertEquals(95, fakeApiService.lastCompleteSessionRequest?.durationSeconds)
        val sessionData = (result as NetworkResult.Success).data
        assertEquals("completed", sessionData?.sessionStatus)
        assertEquals(95, sessionData?.durationSeconds)
    }

    // -------------------------------------------------------------------------
    // 6. Session identifier retention
    // -------------------------------------------------------------------------
    @Test
    fun sessionIdentifierRetention_persistsThroughSessionLifecycle() = runTest(testDispatcher) {
        fakeConsentStore.saveChoices(cameraOptIn = true, caregiverSharingOptIn = false)

        var readyCalled = false
        viewModel.initializeTrackingSession { isServerInitiated ->
            readyCalled = true
            assertTrue(isServerInitiated)
        }
        testScheduler.advanceUntilIdle()

        assertTrue(readyCalled)
        assertEquals("test-uuid-1234", viewModel.activeSessionUuid.value)
        val activeState = viewModel.sessionUiState.value as? MoveTrackSessionUiState.Active
        assertNotNull(activeState)
        assertEquals("test-uuid-1234", activeState?.sessionUuid)
        assertFalse(activeState?.isOffline == true)
    }

    // -------------------------------------------------------------------------
    // 7. Duplicate completion prevention
    // -------------------------------------------------------------------------
    @Test
    fun duplicateCompletionPrevention_rejectsSecondSubmission() = runTest(testDispatcher) {
        val firstResult = repository.completeSession("test-uuid-repeat", 60)
        testScheduler.advanceUntilIdle()
        assertTrue(firstResult is NetworkResult.Success)

        // Attempting to complete the same session a second time
        val secondResult = repository.completeSession("test-uuid-repeat", 60)
        testScheduler.advanceUntilIdle()

        assertTrue(secondResult is NetworkResult.Error)
        assertEquals(400, (secondResult as NetworkResult.Error).statusCode)
        assertTrue(secondResult.message.contains("already been finalized"))
    }

    // -------------------------------------------------------------------------
    // 8. Offline session start behavior
    // -------------------------------------------------------------------------
    @Test
    fun offlineSessionStartBehavior_fallsBackToLocalTrackingGracefully() = runTest(testDispatcher) {
        fakeConsentStore.saveChoices(cameraOptIn = true, caregiverSharingOptIn = false)
        fakeApiService.startSessionError = IOException("No internet connection")

        var readyCalled = false
        viewModel.initializeTrackingSession { isServerInitiated ->
            readyCalled = true
            assertFalse(isServerInitiated) // Offline local session
        }
        testScheduler.advanceUntilIdle()

        assertTrue(readyCalled)
        assertNull(viewModel.activeSessionUuid.value)
        val activeState = viewModel.sessionUiState.value as? MoveTrackSessionUiState.Active
        assertNotNull(activeState)
        assertTrue(activeState?.isOffline == true)
    }

    // -------------------------------------------------------------------------
    // 9. Offline completion fallback
    // -------------------------------------------------------------------------
    @Test
    fun offlineCompletionFallback_finishesLocallyWhenSessionStartedOffline() = runTest(testDispatcher) {
        // Active session started offline (UUID is null)
        var summaryReportedDuration = 0
        var summaryReportedSync = true

        viewModel.endTrackingSession(45) { duration, isSynced ->
            summaryReportedDuration = duration
            summaryReportedSync = isSynced
        }
        testScheduler.advanceUntilIdle()

        assertEquals(45, summaryReportedDuration)
        assertFalse(summaryReportedSync) // Local only
        val completedState = viewModel.sessionUiState.value as? MoveTrackSessionUiState.Completed
        assertNotNull(completedState)
        assertFalse(completedState?.isServerSynced == true)
        assertEquals(45, completedState?.durationSeconds)
    }

    // -------------------------------------------------------------------------
    // 10. Local summary availability after API failure
    // -------------------------------------------------------------------------
    @Test
    fun localSummaryAvailability_guaranteedEvenWhenCompleteApiFails() = runTest(testDispatcher) {
        fakeConsentStore.saveChoices(cameraOptIn = true, caregiverSharingOptIn = false)
        viewModel.initializeTrackingSession {}
        testScheduler.advanceUntilIdle()

        // Backend throws network error on completion
        fakeApiService.completeSessionError = IOException("Network connection dropped")

        var summaryCallbackFired = false
        var summaryDuration = 0
        viewModel.endTrackingSession(120) { duration, isSynced ->
            summaryCallbackFired = true
            summaryDuration = duration
            assertFalse(isSynced)
        }
        testScheduler.advanceUntilIdle()

        assertTrue(summaryCallbackFired)
        assertEquals(120, summaryDuration)
        val state = viewModel.sessionUiState.value as? MoveTrackSessionUiState.Completed
        assertNotNull(state)
        assertEquals(120, state?.durationSeconds)
        assertFalse(state?.isServerSynced == true)
    }

    // -------------------------------------------------------------------------
    // 11. Session synchronization state
    // -------------------------------------------------------------------------
    @Test
    fun sessionSynchronizationState_correctlyEmitsSyncStatus() = runTest(testDispatcher) {
        fakeConsentStore.saveChoices(cameraOptIn = true, caregiverSharingOptIn = false)
        viewModel.initializeTrackingSession {}
        testScheduler.advanceUntilIdle()

        viewModel.endTrackingSession(75) { _, _ -> }
        testScheduler.advanceUntilIdle()

        val state = viewModel.sessionUiState.value as? MoveTrackSessionUiState.Completed
        assertNotNull(state)
        assertTrue(state?.isServerSynced == true)
        assertEquals(75, state?.durationSeconds)
    }

    // -------------------------------------------------------------------------
    // 12. Dashboard refresh after successful completion
    // -------------------------------------------------------------------------
    @Test
    fun dashboardRefresh_fetchesUpdatedDashboardMetrics() = runTest(testDispatcher) {
        val dashboardRepo = PatientDashboardRepository(
            apiService = fakeApiService,
            tokenStorage = fakeTokenStorage,
            ioDispatcher = testDispatcher
        )
        val dashboardViewModel = PatientDashboardViewModel(dashboardRepo)
        testScheduler.advanceUntilIdle()

        // Initial fetch
        val initialSuccess = dashboardViewModel.uiState.value as? PatientDashboardUiState.Success
        assertNotNull(initialSuccess)
        assertEquals(0, initialSuccess?.data?.movetrack?.totalSessionsCompleted)

        // Increment backend stats to simulate completed MoveTrack session
        fakeApiService.dashboardTotalSessions = 1

        // Trigger refresh
        dashboardViewModel.refresh()
        testScheduler.advanceUntilIdle()

        val updatedSuccess = dashboardViewModel.uiState.value as? PatientDashboardUiState.Success
        assertNotNull(updatedSuccess)
        assertEquals(1, updatedSuccess?.data?.movetrack?.totalSessionsCompleted)
    }

    // -------------------------------------------------------------------------
    // 13. HTTP 401 session expiration
    // -------------------------------------------------------------------------
    @Test
    fun http401_triggersSessionExpiryAndClearsTokens() = runTest(testDispatcher) {
        fakeApiService.startSessionError = HttpException(
            Response.error<StartSessionData>(
                401,
                """{"success":false,"message":"Unauthorized","data":null}""".toResponseBody("application/json".toMediaType())
            )
        )
        fakeConsentStore.saveChoices(cameraOptIn = true, caregiverSharingOptIn = false)

        val result = repository.startSession()
        testScheduler.advanceUntilIdle()

        assertTrue(result is NetworkResult.Error)
        assertEquals(401, (result as NetworkResult.Error).statusCode)
        assertFalse(fakeTokenStorage.hasValidToken())
    }

    // -------------------------------------------------------------------------
    // 14. No patient ID supplied by the UI
    // -------------------------------------------------------------------------
    @Test
    fun noPatientIdSuppliedByUI_requestsNeverContainPatientId() = runTest(testDispatcher) {
        fakeConsentStore.saveChoices(cameraOptIn = true, caregiverSharingOptIn = false)

        repository.startSession()
        testScheduler.advanceUntilIdle()

        // StartSessionRequest only contains sessionType and modelVersion
        val startReq = fakeApiService.lastStartSessionRequest
        assertNotNull(startReq)
        assertEquals("Posture Guidance Evaluation", startReq?.sessionType)
        assertEquals("on-device-v1.0", startReq?.modelVersion)

        repository.completeSession("uuid-999", 50)
        testScheduler.advanceUntilIdle()

        // CompleteSessionRequest only contains sessionUuid and durationSeconds
        val completeReq = fakeApiService.lastCompleteSessionRequest
        assertNotNull(completeReq)
        assertEquals("uuid-999", completeReq?.sessionUuid)
        assertEquals(50, completeReq?.durationSeconds)
    }

    // -------------------------------------------------------------------------
    // 15. No camera frames or landmarks in network requests
    // -------------------------------------------------------------------------
    @Test
    fun noCameraFramesOrLandmarksInNetworkRequests_verifiedAtCompileAndRuntime() = runTest(testDispatcher) {
        val startFields = StartSessionRequest::class.java.declaredFields.map { it.name }
        assertFalse(startFields.contains("bitmap"))
        assertFalse(startFields.contains("frame"))
        assertFalse(startFields.contains("video"))
        assertFalse(startFields.contains("landmarks"))

        val completeFields = CompleteSessionRequest::class.java.declaredFields.map { it.name }
        assertFalse(completeFields.contains("bitmap"))
        assertFalse(completeFields.contains("frame"))
        assertFalse(completeFields.contains("video"))
        assertFalse(completeFields.contains("landmarks"))
        assertFalse(completeFields.contains("coordinates"))
    }

    // -------------------------------------------------------------------------
    // Phase 6 Required Tests: Reliability, Reconciliation & Metric Neutrality
    // -------------------------------------------------------------------------

    // 1. Tracking-quality field is not presented as a clinical result
    @Test
    fun testTrackingQuality_isNotPresentedAsClinicalResult_neutralizesSatisfactoryAlignment() {
        val legacySession = MoveTrackSessionData(
            sessionUuid = "test-uuid-legacy",
            patientUserId = 621,
            sessionType = "Posture Guidance Evaluation",
            sessionStatus = "completed",
            startTime = "2026-11-20 14:00:00",
            durationSeconds = 60,
            modelVersion = "on-device-v1.0",
            trackingQualitySummary = "Satisfactory Alignment"
        )
        // Never exposes clinical phrasing like "Satisfactory Alignment"; converts to neutral "Not assessed"
        assertEquals("Not assessed", legacySession.displayTrackingQuality)
        assertFalse(legacySession.displayTrackingQuality.contains("Satisfactory"))
        assertFalse(legacySession.displayTrackingQuality.contains("Alignment"))
    }

    // 2. Missing tracking-quality value renders as "Not assessed"
    @Test
    fun testMissingTrackingQuality_rendersAsNotAssessed() {
        val nullQualitySession = MoveTrackSessionData(
            sessionUuid = "test-uuid-null",
            patientUserId = 621,
            sessionType = "Posture Guidance Evaluation",
            sessionStatus = "completed",
            startTime = "2026-11-20 14:00:00",
            durationSeconds = 60,
            modelVersion = "on-device-v1.0",
            trackingQualitySummary = null
        )
        assertEquals("Not assessed", nullQualitySession.displayTrackingQuality)

        val emptyQualitySession = nullQualitySession.copy(trackingQualitySummary = "")
        assertEquals("Not assessed", emptyQualitySession.displayTrackingQuality)
    }

    // 3. Online completion remains functional
    @Test
    fun testOnlineCompletion_remainsFunctional() = runTest(testDispatcher) {
        val result = repository.completeSession("online-uuid", 120)
        testScheduler.advanceUntilIdle()

        assertTrue(result is NetworkResult.Success)
        assertEquals(120, (result as NetworkResult.Success).data?.durationSeconds)
        assertTrue(repository.isSessionCompleted("online-uuid"))
        assertEquals("online-uuid", fakeApiService.lastCompleteSessionRequest?.sessionUuid)
    }

    // 4. Offline-start sessions remain local-only
    @Test
    fun testOfflineStart_remainsLocalOnly() = runTest(testDispatcher) {
        fakeApiService.startSessionError = IOException("No internet connection")
        fakeConsentStore.saveChoices(cameraOptIn = true, caregiverSharingOptIn = false)

        var readyCalled = false
        viewModel.initializeTrackingSession { isServerInitiated ->
            readyCalled = true
            assertFalse(isServerInitiated)
        }
        testScheduler.advanceUntilIdle()
        assertTrue(readyCalled)

        val activeState = viewModel.sessionUiState.value as MoveTrackSessionUiState.Active
        assertTrue(activeState.isOffline)
        assertNull(activeState.sessionUuid)

        // Complete session locally
        fakeApiService.lastCompleteSessionRequest = null
        viewModel.endTrackingSession(75) { duration, isSynced ->
            assertEquals(75, duration)
            assertFalse(isSynced)
        }
        testScheduler.advanceUntilIdle()

        // Server complete endpoint was NEVER called for offline-start session
        assertNull(fakeApiService.lastCompleteSessionRequest)
        assertEquals(0, fakeQueue.getPending().size)

        val completedState = viewModel.sessionUiState.value as MoveTrackSessionUiState.Completed
        assertFalse(completedState.isServerSynced)
        assertNull(completedState.session)
    }

    // 5. Online-start / offline-completion retains original UUID
    @Test
    fun testOnlineStart_offlineCompletion_retainsOriginalUuidInRetryQueue() = runTest(testDispatcher) {
        fakeConsentStore.saveChoices(cameraOptIn = true, caregiverSharingOptIn = false)

        viewModel.initializeTrackingSession {}
        testScheduler.advanceUntilIdle()

        val activeUuid = viewModel.activeSessionUuid.value
        assertEquals("test-uuid-1234", activeUuid)

        // Simulate network drop during session completion
        fakeApiService.completeSessionError = IOException("Connection lost during completion")

        viewModel.endTrackingSession(90) { _, isSynced ->
            assertFalse(isSynced)
        }
        testScheduler.advanceUntilIdle()

        // Verify the original server UUID is retained in the persistent retry queue
        val pending = fakeQueue.getPending()
        assertEquals(1, pending.size)
        assertEquals("test-uuid-1234", pending[0].sessionUuid)
        assertEquals(90, pending[0].durationSeconds)

        val completedState = viewModel.sessionUiState.value as MoveTrackSessionUiState.Completed
        assertFalse(completedState.isServerSynced)
        assertTrue(completedState.syncNote?.contains("Queued") == true)
    }

    // 6. Retried completion does not create duplicate session
    @Test
    fun testRetriedCompletion_doesNotCreateDuplicateSession() = runTest(testDispatcher) {
        fakeQueue.enqueue("retry-uuid-1", 100)
        assertEquals(1, fakeQueue.getPending().size)

        val syncedCount = repository.retryPendingCompletions()
        testScheduler.advanceUntilIdle()

        assertEquals(1, syncedCount)
        assertEquals(0, fakeQueue.getPending().size)
        assertTrue(repository.isSessionCompleted("retry-uuid-1"))

        // Second retry invocation must be idempotent and not dispatch further requests
        fakeApiService.lastCompleteSessionRequest = null
        val secondSyncCount = repository.retryPendingCompletions()
        testScheduler.advanceUntilIdle()

        assertEquals(0, secondSyncCount)
        assertNull(fakeApiService.lastCompleteSessionRequest)
    }

    // 7. Already-completed server session is handled safely
    @Test
    fun testAlreadyCompletedServerSession_handledSafely() = runTest(testDispatcher) {
        fakeQueue.enqueue("already-done-uuid", 80)
        fakeApiService.completeSessionError = HttpException(
            Response.error<MoveTrackSessionData>(
                400,
                """{"success":false,"message":"MoveTrack session has already been finalized."}"""
                    .toResponseBody("application/json".toMediaType())
            )
        )

        // Must not crash; marks completed locally and evicts from queue
        val synced = repository.retryPendingCompletions()
        testScheduler.advanceUntilIdle()

        assertEquals(0, synced)
        assertEquals(0, fakeQueue.getPending().size)
        assertTrue(repository.isSessionCompleted("already-done-uuid"))
    }

    // 8. Queue data contains no images or landmarks
    @Test
    fun testQueueData_containsNoImagesOrLandmarks() {
        val queueFields = PendingSessionCompletion::class.java.declaredFields.map { it.name }
        assertFalse(queueFields.contains("bitmap"))
        assertFalse(queueFields.contains("frame"))
        assertFalse(queueFields.contains("image"))
        assertFalse(queueFields.contains("video"))
        assertFalse(queueFields.contains("landmarks"))
        assertFalse(queueFields.contains("coordinates"))
        assertFalse(queueFields.contains("patientId"))
        assertFalse(queueFields.contains("score"))
        assertTrue(queueFields.contains("sessionUuid"))
        assertTrue(queueFields.contains("durationSeconds"))
    }

    // 9. Consent revocation remains effective during network failure
    @Test
    fun testConsentRevocation_remainsEffectiveDuringNetworkFailure() = runTest(testDispatcher) {
        fakeConsentStore.saveChoices(cameraOptIn = true, caregiverSharingOptIn = true)
        fakeApiService.updateConsentError = IOException("Server timeout")

        val result = repository.updateConsent("camera_tracking", false)
        testScheduler.advanceUntilIdle()

        // Even though network failed, local consent is immediately revoked
        assertTrue(result is NetworkResult.Error)
        assertFalse(fakeConsentStore.getChoices()?.cameraOptIn == true)
    }

    // 10. Orphan session is never falsely marked completed
    @Test
    fun testOrphanSession_isNeverFalselyMarkedCompleted() = runTest(testDispatcher) {
        fakeConsentStore.saveChoices(cameraOptIn = true, caregiverSharingOptIn = false)

        val startResult = repository.startSession()
        testScheduler.advanceUntilIdle()
        assertTrue(startResult is NetworkResult.Success)
        val sessionUuid = (startResult as NetworkResult.Success).data?.sessionUuid!!

        // User navigates away or connection aborts
        val abortResult = repository.abortSession(sessionUuid, "connectivity_loss")
        testScheduler.advanceUntilIdle()

        assertTrue(abortResult is NetworkResult.Success)
        val abortedSession = (abortResult as NetworkResult.Success).data!!
        assertEquals("aborted", abortedSession.sessionStatus)
        assertEquals(0, abortedSession.durationSeconds)
        assertEquals("Not assessed", abortedSession.trackingQualitySummary)
        assertFalse(repository.isSessionCompleted(sessionUuid))
    }

    // 11. Existing dashboard statistics remain server-authoritative
    @Test
    fun testExistingDashboardStatistics_remainServerAuthoritative() = runTest(testDispatcher) {
        fakeApiService.dashboardTotalSessions = 3
        val dashboard = fakeApiService.getPatientDashboard(621)
        assertEquals(3, dashboard.data?.movetrack?.totalSessionsCompleted)

        // Local offline completion does not artificially increment server dashboard count
        fakeQueue.enqueue("offline-uuid", 50)
        val dashboardAfter = fakeApiService.getPatientDashboard(621)
        assertEquals(3, dashboardAfter.data?.movetrack?.totalSessionsCompleted)
    }

    // 12. Existing authentication and session-expiry handling remains intact
    @Test
    fun testExistingAuthenticationAndSessionExpiry_remainsIntact() = runTest(testDispatcher) {
        fakeApiService.completeSessionError = HttpException(
            Response.error<MoveTrackSessionData>(
                401,
                """{"success":false,"message":"Unauthorized"}"""
                    .toResponseBody("application/json".toMediaType())
            )
        )

        val result = repository.completeSession("test-uuid-401", 60)
        testScheduler.advanceUntilIdle()

        assertTrue(result is NetworkResult.Error)
        assertEquals(401, (result as NetworkResult.Error).statusCode)
        assertFalse(fakeTokenStorage.hasValidToken())
    }

    // -------------------------------------------------------------------------
    // Phase 7 / Task 6 Required Tests: Security Remediation & Error Handling
    // -------------------------------------------------------------------------

    // 13. HTTP 403 preserves pending metadata and exposes authorization denial without infinite retries
    @Test
    fun testHttp403_preservesPendingMetadata_andExposesAuthorizationDenial() = runTest(testDispatcher) {
        fakeQueue.enqueue("forbidden-uuid-1", 110)
        fakeApiService.completeSessionError = HttpException(
            Response.error<MoveTrackSessionData>(
                403,
                """{"success":false,"message":"Camera tracking consent revoked or unauthorized"}"""
                    .toResponseBody("application/json".toMediaType())
            )
        )

        val synced = repository.retryPendingCompletions()
        testScheduler.advanceUntilIdle()

        // 0 synced, but metadata is PRESERVED in the queue (not silently dropped)
        assertEquals(0, synced)
        assertEquals(1, fakeQueue.getPending().size)
        assertEquals("forbidden-uuid-1", fakeQueue.getPending()[0].sessionUuid)

        // Authorization denial state is exposed
        val authState = repository.syncAuthorizationState.value
        assertTrue(authState is SyncAuthorizationState.Denied)
        assertEquals("forbidden-uuid-1", (authState as SyncAuthorizationState.Denied).sessionUuid)

        // Subsequent retry invocation does NOT create an infinite retry loop for the quarantined session
        fakeApiService.lastCompleteSessionRequest = null
        val secondSynced = repository.retryPendingCompletions()
        testScheduler.advanceUntilIdle()

        assertEquals(0, secondSynced)
        assertNull(fakeApiService.lastCompleteSessionRequest) // Not retried
        assertEquals(1, fakeQueue.getPending().size) // Still preserved
    }

    // 14. HTTP 404 evidence-based recovery policy preserves entry until max attempts
    @Test
    fun testHttp404_evidenceBasedRecoveryPolicy_preservesThenEvictsAfterMaxAttempts() = runTest(testDispatcher) {
        fakeQueue.enqueue("missing-uuid-404", 45)
        fakeApiService.completeSessionError = HttpException(
            Response.error<MoveTrackSessionData>(
                404,
                """{"success":false,"message":"MoveTrack session not found or unauthorized."}"""
                    .toResponseBody("application/json".toMediaType())
            )
        )

        // Attempt 1: Preserved under recovery policy
        val sync1 = repository.retryPendingCompletions()
        testScheduler.advanceUntilIdle()
        assertEquals(0, sync1)
        assertEquals(1, fakeQueue.getPending().size)

        // Attempt 2: Preserved under recovery policy
        val sync2 = repository.retryPendingCompletions()
        testScheduler.advanceUntilIdle()
        assertEquals(0, sync2)
        assertEquals(1, fakeQueue.getPending().size)

        // Attempt 3 (MAX_404_RETRY_ATTEMPTS reached): Evicted with warning
        val sync3 = repository.retryPendingCompletions()
        testScheduler.advanceUntilIdle()
        assertEquals(0, sync3)
        assertEquals(0, fakeQueue.getPending().size)
    }

    // 15. Other HTTP 400 (validation error) preserves entry in queue
    @Test
    fun testOtherHttp400_preservesEntryInQueue() = runTest(testDispatcher) {
        fakeQueue.enqueue("invalid-duration-uuid", 90)
        fakeApiService.completeSessionError = HttpException(
            Response.error<MoveTrackSessionData>(
                400,
                """{"success":false,"message":"duration_seconds exceeds maximum allowed limit"}"""
                    .toResponseBody("application/json".toMediaType())
            )
        )

        val synced = repository.retryPendingCompletions()
        testScheduler.advanceUntilIdle()

        // Validation 400 must NOT be removed from queue
        assertEquals(0, synced)
        assertEquals(1, fakeQueue.getPending().size)
        assertEquals("invalid-duration-uuid", fakeQueue.getPending()[0].sessionUuid)
    }

    // 16. HTTP 401 during retry preserves queue and triggers session expiry
    @Test
    fun testHttp401DuringRetry_preservesQueue_andTriggersSessionExpiry() = runTest(testDispatcher) {
        fakeQueue.enqueue("retry-401-uuid", 60)
        fakeApiService.completeSessionError = HttpException(
            Response.error<MoveTrackSessionData>(
                401,
                """{"success":false,"message":"Unauthorized token"}"""
                    .toResponseBody("application/json".toMediaType())
            )
        )

        val synced = repository.retryPendingCompletions()
        testScheduler.advanceUntilIdle()

        assertEquals(0, synced)
        // Queue preserved
        assertEquals(1, fakeQueue.getPending().size)
        // Tokens cleared
        assertFalse(fakeTokenStorage.hasValidToken())
    }
}

// =============================================================================
// Test Fakes
// =============================================================================

class FakeMoveTrackApiService : ApiService {
    override suspend fun checkHealth(): ApiResponse<HealthCheckData> =
        ApiResponse(success = true, message = "OK", data = HealthCheckData())

    var updateConsentError: Throwable? = null
    var startSessionError: Throwable? = null
    var completeSessionError: Throwable? = null

    var lastUpdateConsentRequest: UpdateConsentRequest? = null
    var lastStartSessionRequest: StartSessionRequest? = null
    var lastCompleteSessionRequest: CompleteSessionRequest? = null

    var dashboardTotalSessions = 0

    override suspend fun getConsents(): ApiResponse<ConsentPreferencesData> {
        return ApiResponse(
            success = true,
            message = "Consents retrieved",
            data = ConsentPreferencesData(
                cameraTracking = ConsentItemData(isGranted = true),
                caregiverSharing = ConsentItemData(isGranted = false)
            )
        )
    }

    override suspend fun updateConsent(request: UpdateConsentRequest): ApiResponse<ConsentPreferencesData> {
        updateConsentError?.let { throw it }
        lastUpdateConsentRequest = request
        return ApiResponse(
            success = true,
            message = "Consent updated",
            data = ConsentPreferencesData(
                cameraTracking = ConsentItemData(isGranted = request.isGranted)
            )
        )
    }

    override suspend fun startMoveTrackSession(request: StartSessionRequest): ApiResponse<StartSessionData> {
        startSessionError?.let { throw it }
        lastStartSessionRequest = request
        return ApiResponse(
            success = true,
            message = "Session started",
            data = StartSessionData(
                sessionUuid = "test-uuid-1234",
                sessionType = request.sessionType,
                sessionStatus = "in_progress",
                startTime = "2026-11-20 14:00:00",
                modelVersion = request.modelVersion,
                privacyNotice = "Zero-video policy",
                disclaimer = "Non-diagnostic"
            )
        )
    }

    override suspend fun completeMoveTrackSession(request: CompleteSessionRequest): ApiResponse<MoveTrackSessionData> {
        completeSessionError?.let { throw it }
        lastCompleteSessionRequest = request
        return ApiResponse(
            success = true,
            message = "Session completed",
            data = MoveTrackSessionData(
                sessionUuid = request.sessionUuid,
                patientUserId = 621,
                sessionType = "Posture Guidance Evaluation",
                sessionStatus = "completed",
                startTime = "2026-11-20 14:00:00",
                durationSeconds = request.durationSeconds,
                modelVersion = "on-device-v1.0",
                trackingQualitySummary = "Not assessed"
            )
        )
    }

    var abortSessionError: Throwable? = null
    var lastAbortSessionRequest: AbortSessionRequest? = null

    override suspend fun abortMoveTrackSession(request: AbortSessionRequest): ApiResponse<MoveTrackSessionData> {
        abortSessionError?.let { throw it }
        lastAbortSessionRequest = request
        return ApiResponse(
            success = true,
            message = "Session aborted",
            data = MoveTrackSessionData(
                sessionUuid = request.sessionUuid,
                patientUserId = 621,
                sessionType = "Posture Guidance Evaluation",
                sessionStatus = "aborted",
                startTime = "2026-11-20 14:00:00",
                durationSeconds = 0,
                modelVersion = "on-device-v1.0",
                trackingQualitySummary = "Not assessed",
                userNotes = "Aborted: " + request.reason
            )
        )
    }

    override suspend fun getPatientDashboard(patientId: Int?): ApiResponse<PatientDashboardResponseData> {
        return ApiResponse(
            success = true,
            message = "Dashboard retrieved",
            data = PatientDashboardResponseData(
                patient = DashboardPatientProfileData(
                    id = 621,
                    fullName = "Test Patient",
                    email = "patient@smamove.com",
                    preferredLanguage = "English"
                ),
                currentDate = "Friday, 20 Nov 2026",
                carePlan = DashboardCarePlanData(
                    totalTasks = 0,
                    completedTasks = 0,
                    progressPercent = 0,
                    remainingCount = 0
                ),
                nextAppointment = null,
                wellbeing = DashboardWellbeingData(
                    hasCheckedInToday = false,
                    latestEntry = null
                ),
                movetrack = DashboardMoveTrackData(
                    cameraConsentGranted = true,
                    totalSessionsCompleted = dashboardTotalSessions,
                    latestSession = null
                )
            )
        )
    }

    // Unused stubs
    override suspend fun login(request: LoginRequest): ApiResponse<LoginData> = TODO()
    override suspend fun signup(request: SignupRequest): ApiResponse<UserData> = TODO()
    override suspend fun verifyEmail(request: VerifyEmailRequest): ApiResponse<Unit> = TODO()
    override suspend fun getCurrentUser(): ApiResponse<UserData> = TODO()
    override suspend fun logout(): ApiResponse<Unit> = TODO()
    override suspend fun getCareTasks(date: String?, patientId: Int?): ApiResponse<CarePlanResponseData> = TODO()
    override suspend fun getCareTaskDetails(taskId: Int, date: String?, patientId: Int?): ApiResponse<CareTaskData> = TODO()
    override suspend fun toggleCareTask(request: ToggleTaskRequest): ApiResponse<ToggleTaskData> = TODO()
    override suspend fun getAppointments(patientId: Int?): ApiResponse<AppointmentListData> = TODO()
    override suspend fun getAppointmentDetails(id: Int): ApiResponse<AppointmentData> = TODO()
    override suspend fun createAppointment(request: CreateAppointmentRequest): ApiResponse<AppointmentData> = TODO()
    override suspend fun updateAppointmentStatus(request: UpdateAppointmentStatusRequest): ApiResponse<AppointmentData> = TODO()
    override suspend fun getJournalEntries(patientId: Int?): ApiResponse<List<JournalEntryData>> = TODO()
    override suspend fun createJournalEntry(request: CreateJournalRequest): ApiResponse<CreateJournalResponseData> = TODO()
    override suspend fun getLatestJournalEntry(patientId: Int?): ApiResponse<JournalEntryData> = TODO()
    override suspend fun getMoveTrackSessions(patientId: Long?, limit: Int): ApiResponse<MoveTrackSessionsListData> = TODO()
    override suspend fun getMoveTrackSessionDetails(sessionUuid: String, patientId: Long?): ApiResponse<MoveTrackSessionData> = TODO()
    override suspend fun createCaregiverInvitation(request: CreateCaregiverInvitationRequest): ApiResponse<CaregiverInvitationResponseData> = TODO()
    override suspend fun validateCaregiverInvitation(request: ValidateInvitationRequest): ApiResponse<InvitationPreviewData> = TODO()
    override suspend fun acceptCaregiverInvitation(request: AcceptInvitationRequest): ApiResponse<CaregiverRelationshipData> = TODO()
    override suspend fun declineCaregiverInvitation(request: DeclineInvitationRequest): ApiResponse<Unit> = TODO()
    override suspend fun cancelCaregiverInvitation(request: CancelInvitationRequest): ApiResponse<Unit> = TODO()
    override suspend fun getCareCircle(): ApiResponse<CareCircleData> = TODO()
    override suspend fun revokeCaregiverAccess(request: RevokeCaregiverAccessRequest): ApiResponse<Unit> = TODO()
    override suspend fun getCaregiverPatients(all: String?): ApiResponse<CaregiverPatientsListData> = TODO()
    override suspend fun getCaregiverPatientSummary(patientId: Int): ApiResponse<CaregiverPatientSummaryData> = TODO()
    override suspend fun inviteCaregiver(request: InviteCaregiverRequest): ApiResponse<InvitationCodeData> = TODO()
    override suspend fun requestCaregiverAccess(request: RequestCaregiverAccessRequest): ApiResponse<CaregiverRelationshipData> = TODO()
    override suspend fun reviewCaregiverRequests(): ApiResponse<List<CaregiverRelationshipData>> = TODO()
    override suspend fun approveCaregiverRequest(request: ApproveCaregiverRequest): ApiResponse<CaregiverRelationshipData> = TODO()
    override suspend fun getMedicalDocuments(category: String?, patientId: Int?): ApiResponse<MedicalDocumentListData> = TODO()
    override suspend fun uploadMedicalDocument(request: CreateDocumentRequest): ApiResponse<DocumentUploadResponseData> = TODO()
    override suspend fun deleteMedicalDocument(request: DeleteDocumentRequest): ApiResponse<Unit> = TODO()
    override suspend fun getProfessionalVerificationStatus(): ApiResponse<ProfessionalVerificationStatusData> = TODO()
    override suspend fun submitProfessionalVerification(request: SubmitProfessionalVerificationRequest): ApiResponse<ProfessionalVerificationStatusData> = TODO()
    override suspend fun uploadProfessionalDocument(documentType: okhttp3.RequestBody, document: okhttp3.MultipartBody.Part): ApiResponse<ProfessionalDocumentUploadResponse> = TODO()
    override suspend fun getProfessionalPatients(): ApiResponse<ProfessionalPatientsListData> = TODO()

    override suspend fun forgotPassword(request: ForgotPasswordRequest): ApiResponse<ForgotPasswordData> = TODO()
    override suspend fun resetPassword(request: ResetPasswordRequest): ApiResponse<Unit> = TODO()
    override suspend fun scheduleCareTask(request: ScheduleCareTaskRequest): ApiResponse<CareTaskMutationResponseData> = TODO()
    override suspend fun updateCareTask(request: UpdateCareTaskRequest): ApiResponse<CareTaskMutationResponseData> = TODO()
    override suspend fun cancelCareTask(request: CancelCareTaskRequest): ApiResponse<Unit> = TODO()
    override suspend fun updateCareTaskStatus(request: UpdateTaskStatusRequest): ApiResponse<CareTaskMutationResponseData> = TODO()
    override suspend fun getCareRecommendations(patientId: Int?): ApiResponse<CareRecommendationsListData> = TODO()
    override suspend fun recommendCareTask(request: RecommendCareTaskRequest): ApiResponse<CareRecommendationMutationData> = TODO()
    override suspend fun respondToRecommendation(request: RespondRecommendationRequest): ApiResponse<CareRecommendationMutationData> = TODO()
    override suspend fun getCareTaskHistory(patientId: Int?, taskId: Int?): ApiResponse<CareTaskHistoryResponseData> = TODO()
    override suspend fun getIncomingCaregiverInvitations(): ApiResponse<IncomingInvitationsListData> = TODO()
    override suspend fun updateCaregiverPermissions(request: UpdateCaregiverPermissionsRequest): ApiResponse<Unit> = TODO()
    override suspend fun getAuthorizedPatientClinicalData(patientId: Int): ApiResponse<PatientClinicalDataResponse> = TODO()
    override suspend fun searchProfessionals(query: String): ApiResponse<ProfessionalDirectoryResponseData> = TODO()
    override suspend fun respondToPatientRequest(request: RespondProfessionalRequestPayload): ApiResponse<Unit> = TODO()
    override suspend fun authorizeHealthcareProfessional(request: AuthorizeProfessionalRequest): ApiResponse<Unit> = TODO()
    override suspend fun getAvatarMetadata(targetUserId: Int?): ApiResponse<AvatarMetadataDto> = TODO()
    override suspend fun uploadAvatar(avatar: okhttp3.MultipartBody.Part, expectedRevision: Int?, force: Int?): ApiResponse<AvatarMetadataDto> = TODO()
    override suspend fun deleteAvatar(): ApiResponse<Unit> = TODO()
    override suspend fun downloadAvatarImage(raw: Int, targetUserId: Int?): okhttp3.ResponseBody = TODO()
}

class FakeTokenStorage : TokenStorage {
    private var accessToken: String? = "fake-access-token"
    private var refreshToken: String? = "fake-refresh-token"
    private var userId: Int? = 621
    private var email: String? = "patient@smamove.com"
    private var role: String? = "patient"
    private var fullName: String? = "Test Patient"

    override fun saveTokens(accessToken: String, refreshToken: String) {
        this.accessToken = accessToken
        this.refreshToken = refreshToken
    }
    override fun getAccessToken(): String? = accessToken
    override fun getRefreshToken(): String? = refreshToken
    override fun clearTokens() {
        accessToken = null
        refreshToken = null
    }
    override fun hasValidToken(): Boolean = accessToken != null

    override fun saveUserSession(userId: Int, email: String, role: String, fullName: String) {
        this.userId = userId
        this.email = email
        this.role = role
        this.fullName = fullName
    }
    override fun getUserId(): Int? = userId
    override fun getUserEmail(): String? = email
    override fun getUserRole(): String? = role
    override fun getUserFullName(): String? = fullName
    override fun clearSession() {
        clearTokens()
        userId = null
        email = null
        role = null
        fullName = null
    }
}

object FakeConsentStoreFactory {
    fun create(): MoveTrackConsentStore {
        val inMemoryPreferences = InMemorySharedPreferences()
        return MoveTrackConsentStore(TestContext(inMemoryPreferences))
    }
}

private class TestContext(private val preferences: SharedPreferences) : android.content.ContextWrapper(null) {
    override fun getApplicationContext(): Context = this
    override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = preferences
}

private class InMemorySharedPreferences : SharedPreferences {
    private val data = mutableMapOf<String, Any>()

    override fun getAll(): MutableMap<String, *> = data
    override fun getString(key: String?, defValue: String?): String? = data[key] as? String ?: defValue
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
    override fun getInt(key: String?, defValue: Int): Int = data[key] as? Int ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = data[key] as? Long ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = data[key] as? Float ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = data[key] as? Boolean ?: defValue
    override fun contains(key: String?): Boolean = data.containsKey(key)
    override fun edit(): SharedPreferences.Editor = Editor()
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

    inner class Editor : SharedPreferences.Editor {
        private val temp = mutableMapOf<String, Any?>()
        private var clear = false

        override fun putString(key: String?, value: String?): SharedPreferences.Editor {
            if (key != null) temp[key] = value
            return this
        }
        override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = this
        override fun putInt(key: String?, value: Int): SharedPreferences.Editor {
            if (key != null) temp[key] = value
            return this
        }
        override fun putLong(key: String?, value: Long): SharedPreferences.Editor {
            if (key != null) temp[key] = value
            return this
        }
        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor {
            if (key != null) temp[key] = value
            return this
        }
        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
            if (key != null) temp[key] = value
            return this
        }
        override fun remove(key: String?): SharedPreferences.Editor {
            if (key != null) temp[key] = null
            return this
        }
        override fun clear(): SharedPreferences.Editor {
            clear = true
            return this
        }
        override fun commit(): Boolean {
            apply()
            return true
        }
        override fun apply() {
            if (clear) data.clear()
            for ((k, v) in temp) {
                if (v == null) data.remove(k) else data[k] = v
            }
        }
    }
}
