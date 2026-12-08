package com.smamove.android.feature.careplan

import android.content.SharedPreferences
import com.smamove.android.core.network.ApiResponse
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.*
import com.smamove.android.core.security.InMemoryTokenStorage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException

/**
 * Comprehensive unit test suite for CarePlanRepository verifying:
 * 1. Local persistence and restoration across instances.
 * 2. Patient isolation (Patient A vs Patient B data separation).
 * 3. Date isolation (cache on 2026-11-19 is separate from 2026-11-20).
 * 4. Successful remote synchronization with ApiService.
 * 5. Offline retention & queueing when network fails.
 * 6. Sync retry draining when connectivity returns.
 * 7. Sequential mutex protection against rapid out-of-order toggles.
 * 8. Server reconciliation when local pending changes exist.
 * 9. Cache clearing on logout.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CarePlanRepositoryTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var fakePrefs: FakeSharedPreferences
    private lateinit var fakeApiService: FakeCarePlanApiService
    private lateinit var repository: CarePlanRepository

    private val testPatientId = 42

    @Before
    fun setUp() {
        tokenStorage = InMemoryTokenStorage()
        tokenStorage.saveTokens("valid_access_token", "valid_refresh_token")
        tokenStorage.saveUserSession(testPatientId, "patient@smamove.com", "patient", "Test Patient")
        fakePrefs = FakeSharedPreferences()
        fakeApiService = FakeCarePlanApiService()
        repository = CarePlanRepository(
            apiService = fakeApiService,
            tokenStorage = tokenStorage,
            securePreferences = fakePrefs,
            ioDispatcher = testDispatcher
        )
    }

    @Test
    fun cachedTasks_persistedAndRestoredAcrossRepositoryInstances() = runTest(testDispatcher) {
        val initialTasks = listOf(
            CarePlanTask(id = 101, title = "Morning Stretches", isCompleted = false),
            CarePlanTask(id = 102, title = "Hydration Check", isCompleted = true)
        )

        // Save into repository 1
        repository.saveCachedTasks(initialTasks, date = "2026-11-19")

        // Instantiate fresh repository 2 sharing the same secure preferences and token storage
        val repository2 = CarePlanRepository(
            apiService = fakeApiService,
            tokenStorage = tokenStorage,
            securePreferences = fakePrefs,
            ioDispatcher = testDispatcher
        )

        val restoredTasks = repository2.getCachedTasks(date = "2026-11-19")
        assertEquals(2, restoredTasks.size)
        assertEquals(101, restoredTasks[0].id)
        assertFalse(restoredTasks[0].isCompleted)
        assertEquals(102, restoredTasks[1].id)
        assertTrue(restoredTasks[1].isCompleted)
    }

    @Test
    fun patientIsolation_preventsCrossPatientDataLeakage() = runTest(testDispatcher) {
        val patientATasks = listOf(
            CarePlanTask(id = 1, title = "Patient A Routine", isCompleted = true)
        )
        val patientBTasks = listOf(
            CarePlanTask(id = 2, title = "Patient B Routine", isCompleted = false)
        )

        // Save for Patient A (testPatientId = 42)
        repository.saveCachedTasks(patientATasks, date = "2026-11-19")

        // Switch logged in user to Patient B (id = 99)
        tokenStorage.saveUserSession(99, "patientB@smamove.com", "patient", "Patient B")

        // Patient B should NOT see Patient A's tasks
        val patientBCache = repository.getCachedTasks(date = "2026-11-19")
        assertTrue(patientBCache.isEmpty())

        // Save Patient B tasks
        repository.saveCachedTasks(patientBTasks, date = "2026-11-19")

        // Verify Patient B's cache contains only Patient B tasks
        val retrievedB = repository.getCachedTasks(date = "2026-11-19")
        assertEquals(1, retrievedB.size)
        assertEquals("Patient B Routine", retrievedB[0].title)

        // Switch back to Patient A (id = 42) and verify Patient A's cache is untouched
        tokenStorage.saveUserSession(42, "patient@smamove.com", "patient", "Test Patient")
        val retrievedA = repository.getCachedTasks(date = "2026-11-19")
        assertEquals(1, retrievedA.size)
        assertEquals("Patient A Routine", retrievedA[0].title)
    }

    @Test
    fun dateIsolation_preservesSeparateCachesForDifferentDates() = runTest(testDispatcher) {
        val tasksDay1 = listOf(
            CarePlanTask(id = 1, title = "Day 1 Task", isCompleted = true)
        )
        val tasksDay2 = listOf(
            CarePlanTask(id = 2, title = "Day 2 Task", isCompleted = false)
        )

        repository.saveCachedTasks(tasksDay1, date = "2026-11-19")
        repository.saveCachedTasks(tasksDay2, date = "2026-11-20")

        val restoredDay1 = repository.getCachedTasks(date = "2026-11-19")
        val restoredDay2 = repository.getCachedTasks(date = "2026-11-20")

        assertEquals(1, restoredDay1.size)
        assertEquals("Day 1 Task", restoredDay1[0].title)
        assertTrue(restoredDay1[0].isCompleted)

        assertEquals(1, restoredDay2.size)
        assertEquals("Day 2 Task", restoredDay2[0].title)
        assertFalse(restoredDay2[0].isCompleted)
    }

    @Test
    fun toggleTaskCompletion_networkSuccess_updatesServerAndSetsSyncedStatus() = runTest(testDispatcher) {
        val task = CarePlanTask(id = 5, title = "Evening Breathing Routine", isCompleted = false)
        repository.saveCachedTasks(listOf(task), date = "2026-11-19")

        val result = repository.toggleTask(
            taskId = 5,
            isCompleted = true,
            date = "2026-11-19"
        )

        assertTrue(result is NetworkResult.Success)
        val toggleData = (result as NetworkResult.Success<ToggleTaskData>).data
        assertTrue(toggleData.isCompleted)

        // Remote call executed
        assertEquals(1, fakeApiService.toggleCallCount)
        assertEquals(5, fakeApiService.lastToggleTaskId)
        assertTrue(fakeApiService.lastToggleCompleted ?: false)

        // Local cache updated
        val cached = repository.getCachedTasks("2026-11-19")
        assertTrue(cached.first { it.id == 5 }.isCompleted)

        // Queue empty, status Synced
        assertTrue(repository.getPendingToggles(testPatientId).isEmpty())
        assertEquals(CarePlanSyncStatus.Synced, repository.syncStatus.value)
    }

    @Test
    fun toggleTaskCompletion_networkFailure_enqueuesPendingSyncAndSetsOfflineStatus() = runTest(testDispatcher) {
        fakeApiService.shouldFailWithNetworkError = true

        val task = CarePlanTask(id = 8, title = "Passive ROM Stretches", isCompleted = false)
        repository.saveCachedTasks(listOf(task), date = "2026-11-19")

        val result = repository.toggleTask(
            taskId = 8,
            isCompleted = true,
            date = "2026-11-19"
        )

        // Remote failed, but local optimistic update succeeded and was reported as offline
        assertTrue(result is NetworkResult.Error)
        assertEquals("Saved locally (offline sync pending).", (result as NetworkResult.Error).message)

        // Local cache updated
        val cached = repository.getCachedTasks("2026-11-19")
        assertTrue(cached.first { it.id == 8 }.isCompleted)

        // Pending sync queue contains the mutation
        val pendingQueue = repository.getPendingToggles(testPatientId)
        assertEquals(1, pendingQueue.size)
        assertEquals(8, pendingQueue[0].taskId)
        assertTrue(pendingQueue[0].isCompleted)

        // Sync status is Offline with 1 pending task
        assertEquals(CarePlanSyncStatus.Offline(1), repository.syncStatus.value)
    }

    @Test
    fun syncPendingTasks_flushesQueueWhenNetworkRestored() = runTest(testDispatcher) {
        // Enqueue 2 pending tasks while offline
        fakeApiService.shouldFailWithNetworkError = true
        val task1 = CarePlanTask(id = 1, title = "Task 1", isCompleted = false)
        val task2 = CarePlanTask(id = 2, title = "Task 2", isCompleted = false)
        repository.saveCachedTasks(listOf(task1, task2), date = "2026-11-19")

        repository.toggleTask(1, true, "2026-11-19")
        repository.toggleTask(2, true, "2026-11-19")

        assertEquals(2, repository.getPendingToggles(testPatientId).size)
        assertEquals(CarePlanSyncStatus.Offline(2), repository.syncStatus.value)

        // Network returns online
        fakeApiService.shouldFailWithNetworkError = false

        // Run sync
        val syncedCount = repository.syncPendingToggles()

        assertEquals(2, syncedCount)
        assertTrue(repository.getPendingToggles(testPatientId).isEmpty())
        assertEquals(CarePlanSyncStatus.Synced, repository.syncStatus.value)
        assertEquals(4, fakeApiService.toggleCallCount)
    }

    @Test
    fun sequentialMutex_protectsRapidConsecutiveTogglesOnSameTask() = runTest(testDispatcher) {
        val task = CarePlanTask(id = 15, title = "Rapid Toggle Task", isCompleted = false)
        repository.saveCachedTasks(listOf(task), date = "2026-11-19")

        // Perform 4 rapid concurrent toggles
        val deferreds = listOf(
            async { repository.toggleTask(15, true, "2026-11-19") },
            async { repository.toggleTask(15, false, "2026-11-19") },
            async { repository.toggleTask(15, true, "2026-11-19") },
            async { repository.toggleTask(15, false, "2026-11-19") }
        )

        val results = deferreds.awaitAll()

        // All 4 calls should complete without throwing or deadlock
        assertEquals(4, results.size)
        results.forEach { assertTrue(it is NetworkResult.Success) }
        assertEquals(4, fakeApiService.toggleCallCount)

        // Cache reflects the final toggle state (false)
        val finalCached = repository.getCachedTasks("2026-11-19")
        assertFalse(finalCached.first { it.id == 15 }.isCompleted)
    }

    @Test
    fun fetchTodayTasks_reconcilesServerStateWithPendingLocalToggles() = runTest(testDispatcher) {
        // Server has task 1 with isCompleted = false
        fakeApiService.tasksToReturn = listOf(
            CareTaskData(id = 1, title = "Morning Stretches", isCompleted = false)
        )

        // But local patient has a pending un-synced completion toggle for task 1
        fakeApiService.shouldFailWithNetworkError = true
        repository.saveCachedTasks(
            listOf(CarePlanTask(id = 1, title = "Morning Stretches", isCompleted = false)),
            date = "2026-11-19"
        )
        repository.toggleTask(1, true, "2026-11-19")

        // Verify local queue has task 1 completed = true
        assertEquals(1, repository.getPendingToggles(testPatientId).size)

        // Server fetch is now performed (server still returns isCompleted = false)
        fakeApiService.shouldFailWithNetworkError = false
        val fetchResult = repository.getCareTasks("2026-11-19")

        assertTrue(fetchResult is NetworkResult.Success)
        val reconciledTasks = (fetchResult as NetworkResult.Success<List<CarePlanTask>>).data
        assertEquals(1, reconciledTasks.size)

        // CRITICAL: Local pending change (isCompleted = true) takes precedence over stale server false
        assertTrue("Reconciled task must preserve local pending completion", reconciledTasks[0].isCompleted)
    }

    @Test
    fun clearLocalCache_removesPatientTasksAndPendingQueueOnLogout() = runTest(testDispatcher) {
        repository.saveCachedTasks(
            listOf(CarePlanTask(id = 99, title = "User Task", isCompleted = true)),
            date = "2026-11-19"
        )

        // Put a pending item in the queue
        fakeApiService.shouldFailWithNetworkError = true
        repository.toggleTask(99, false, "2026-11-19")

        assertFalse(repository.getCachedTasks("2026-11-19").isEmpty())
        assertFalse(repository.getPendingToggles(testPatientId).isEmpty())

        // Logout action: clear cache
        repository.clearLocalCache(patientId = testPatientId)

        // Cache and pending queue should now be empty for patient 42
        assertTrue(repository.getCachedTasks("2026-11-19").isEmpty())
        assertTrue(repository.getPendingToggles(testPatientId).isEmpty())
    }

    // =========================================================================
    // Test Doubles: FakeApiService & FakeSharedPreferences
    // =========================================================================

    private class FakeCarePlanApiService : ApiService {
        override suspend fun checkHealth(): ApiResponse<HealthCheckData> =
            ApiResponse(success = true, message = "OK", data = HealthCheckData())

        var shouldFailWithNetworkError = false
        var toggleCallCount = 0
        var lastToggleTaskId: Int? = null
        var lastToggleCompleted: Boolean? = null
        var tasksToReturn: List<CareTaskData> = emptyList()

        override suspend fun getCareTasks(date: String?, patientId: Int?): ApiResponse<CarePlanResponseData> {
            if (shouldFailWithNetworkError) {
                throw IOException("Simulated network failure")
            }
            return ApiResponse(
                success = true,
                message = "Care tasks retrieved.",
                data = CarePlanResponseData(
                    date = date ?: "2026-11-19",
                    summary = CarePlanSummaryData(
                        totalTasks = tasksToReturn.size,
                        completedTasks = tasksToReturn.count { it.isCompleted },
                        progressPercent = if (tasksToReturn.isNotEmpty()) {
                            (tasksToReturn.count { it.isCompleted } * 100) / tasksToReturn.size
                        } else 0,
                        date = date ?: "2026-11-19"
                    ),
                    tasks = tasksToReturn
                )
            )
        }

        override suspend fun toggleCareTask(request: ToggleTaskRequest): ApiResponse<ToggleTaskData> {
            toggleCallCount++
            lastToggleTaskId = request.taskId
            lastToggleCompleted = request.isCompleted

            if (shouldFailWithNetworkError) {
                throw IOException("Network connection lost")
            }

            return ApiResponse(
                success = true,
                message = "Task toggled successfully",
                data = ToggleTaskData(
                    taskId = request.taskId,
                    isCompleted = request.isCompleted,
                    completedDate = request.completedDate ?: "2026-11-19",
                    completedAt = if (request.isCompleted) "2026-11-19 10:00:00" else null
                )
            )
        }

        override suspend fun getCareTaskDetails(taskId: Int, date: String?, patientId: Int?): ApiResponse<CareTaskData> = TODO()
        override suspend fun login(request: LoginRequest): ApiResponse<LoginData> = TODO()
        override suspend fun signup(request: SignupRequest): ApiResponse<UserData> = TODO()
        override suspend fun verifyEmail(request: VerifyEmailRequest): ApiResponse<Unit> = TODO()
        override suspend fun getCurrentUser(): ApiResponse<UserData> = TODO()
        override suspend fun logout(): ApiResponse<Unit> = TODO()
        override suspend fun getAppointments(patientId: Int?): ApiResponse<AppointmentListData> = TODO()
        override suspend fun getAppointmentDetails(id: Int): ApiResponse<AppointmentData> = TODO()
        override suspend fun createAppointment(request: CreateAppointmentRequest): ApiResponse<AppointmentData> = TODO()
        override suspend fun updateAppointmentStatus(request: UpdateAppointmentStatusRequest): ApiResponse<AppointmentData> = TODO()
        override suspend fun getJournalEntries(patientId: Int?): ApiResponse<List<JournalEntryData>> = TODO()
        override suspend fun createJournalEntry(request: CreateJournalRequest): ApiResponse<CreateJournalResponseData> = TODO()
        override suspend fun getLatestJournalEntry(patientId: Int?): ApiResponse<JournalEntryData> = TODO()
        override suspend fun getPatientDashboard(patientId: Int?): ApiResponse<PatientDashboardResponseData> = TODO()
        override suspend fun getConsents(): ApiResponse<ConsentPreferencesData> = TODO()
        override suspend fun updateConsent(request: UpdateConsentRequest): ApiResponse<ConsentPreferencesData> = TODO()
        override suspend fun startMoveTrackSession(request: StartSessionRequest): ApiResponse<StartSessionData> = TODO()
        override suspend fun completeMoveTrackSession(request: CompleteSessionRequest): ApiResponse<MoveTrackSessionData> = TODO()
        override suspend fun abortMoveTrackSession(request: AbortSessionRequest): ApiResponse<MoveTrackSessionData> = TODO()
        override suspend fun getMoveTrackSessions(patientId: Long?, limit: Int): ApiResponse<MoveTrackSessionsListData> = TODO()
        override suspend fun getMoveTrackSessionDetails(sessionUuid: String, patientId: Long?): ApiResponse<MoveTrackSessionData> = TODO()
        override suspend fun inviteCaregiver(request: InviteCaregiverRequest): ApiResponse<InvitationCodeData> = TODO()
        override suspend fun requestCaregiverAccess(request: RequestCaregiverAccessRequest): ApiResponse<CaregiverRelationshipData> = TODO()
        override suspend fun reviewCaregiverRequests(): ApiResponse<List<CaregiverRelationshipData>> = TODO()
        override suspend fun getCareCircle(): ApiResponse<CareCircleData> = TODO()
        override suspend fun createCaregiverInvitation(request: CreateCaregiverInvitationRequest): ApiResponse<CaregiverInvitationResponseData> = TODO()
        override suspend fun validateCaregiverInvitation(request: ValidateInvitationRequest): ApiResponse<InvitationPreviewData> = TODO()
        override suspend fun acceptCaregiverInvitation(request: AcceptInvitationRequest): ApiResponse<CaregiverRelationshipData> = TODO()
        override suspend fun declineCaregiverInvitation(request: DeclineInvitationRequest): ApiResponse<Unit> = TODO()
        override suspend fun cancelCaregiverInvitation(request: CancelInvitationRequest): ApiResponse<Unit> = TODO()
        override suspend fun approveCaregiverRequest(request: ApproveCaregiverRequest): ApiResponse<CaregiverRelationshipData> = TODO()
        override suspend fun revokeCaregiverAccess(request: RevokeCaregiverAccessRequest): ApiResponse<Unit> = TODO()
        override suspend fun getCaregiverPatients(all: String?): ApiResponse<CaregiverPatientsListData> = TODO()
        override suspend fun getCaregiverPatientSummary(patientId: Int): ApiResponse<CaregiverPatientSummaryData> = TODO()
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

    private class FakeSharedPreferences : SharedPreferences {
        private val storage = mutableMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = storage.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? = (storage[key] as? String) ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            @Suppress("UNCHECKED_CAST") (storage[key] as? MutableSet<String>) ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = (storage[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (storage[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (storage[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (storage[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = storage.containsKey(key)
        override fun edit(): SharedPreferences.Editor = EditorImpl()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        private inner class EditorImpl : SharedPreferences.Editor {
            private val temp = mutableMapOf<String, Any?>()
            private val toRemove = mutableSetOf<String>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                key?.let { temp[it] = value }
                return this
            }
            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor {
                key?.let { temp[it] = values }
                return this
            }
            override fun putInt(key: String?, value: Int): SharedPreferences.Editor {
                key?.let { temp[it] = value }
                return this
            }
            override fun putLong(key: String?, value: Long): SharedPreferences.Editor {
                key?.let { temp[it] = value }
                return this
            }
            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor {
                key?.let { temp[it] = value }
                return this
            }
            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
                key?.let { temp[it] = value }
                return this
            }
            override fun remove(key: String?): SharedPreferences.Editor {
                key?.let { toRemove.add(it) }
                return this
            }
            override fun clear(): SharedPreferences.Editor {
                clearAll = true
                return this
            }
            override fun commit(): Boolean {
                apply()
                return true
            }
            override fun apply() {
                if (clearAll) storage.clear()
                toRemove.forEach { storage.remove(it) }
                storage.putAll(temp)
            }
        }
    }
}
