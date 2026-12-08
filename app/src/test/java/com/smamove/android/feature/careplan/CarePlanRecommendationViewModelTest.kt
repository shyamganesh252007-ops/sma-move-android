package com.smamove.android.feature.careplan

import android.content.SharedPreferences
import com.smamove.android.core.network.ApiResponse
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.dto.*
import com.smamove.android.core.security.InMemoryTokenStorage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class CarePlanRecommendationViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var fakeApi: FakeRecommendationApiService
    private lateinit var repository: CarePlanRepository
    private lateinit var viewModel: CarePlanViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tokenStorage = InMemoryTokenStorage().apply {
            saveTokens("valid-token", "valid-refresh")
            saveUserSession(630, "patient@smamove.test", "patient", "Test Patient")
        }
        fakeApi = FakeRecommendationApiService()
        repository = CarePlanRepository(
            apiService = fakeApi,
            tokenStorage = tokenStorage,
            securePreferences = InMemorySharedPreferences(),
            ioDispatcher = testDispatcher
        )
        viewModel = CarePlanViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadRecommendations_setsLoadingStateWhileInFlight() = runTest(testDispatcher) {
        val gate = CompletableDeferred<ApiResponse<CareRecommendationsListData>>()
        fakeApi.recommendationsHandler = { gate.await() }

        advanceUntilIdle() // finish initial loadTasks from init
        viewModel.loadRecommendations()
        testDispatcher.scheduler.runCurrent()

        assertTrue(viewModel.isLoadingRecommendations.value)
        assertNull(viewModel.recommendationsError.value)

        gate.complete(ApiResponse(success = true, data = CareRecommendationsListData()))
        advanceUntilIdle()

        assertFalse(viewModel.isLoadingRecommendations.value)
    }

    @Test
    fun loadRecommendations_emptyResponse_exposesEmptyListWithoutError() = runTest(testDispatcher) {
        fakeApi.recommendationsHandler = {
            ApiResponse(success = true, data = CareRecommendationsListData(recommendations = emptyList(), pendingCount = 0, totalCount = 0))
        }

        viewModel.loadRecommendations()
        advanceUntilIdle()

        assertFalse(viewModel.isLoadingRecommendations.value)
        assertNull(viewModel.recommendationsError.value)
        assertTrue(viewModel.recommendations.value.isEmpty())
    }

    @Test
    fun loadRecommendations_returnsItems_displaysRecommendations() = runTest(testDispatcher) {
        val sampleRec = CareTaskData(
            id = 901,
            patientUserId = 630,
            title = "Gentle Neck Mobility",
            category = "Mobility",
            taskSource = "professional",
            recommendationStatus = "pending_patient_approval",
            safetyInstructions = "Stop if uncomfortable.",
            recommendedByName = "Dr. Clinician"
        )
        fakeApi.recommendationsHandler = {
            ApiResponse(
                success = true,
                data = CareRecommendationsListData(recommendations = listOf(sampleRec), pendingCount = 1, totalCount = 1)
            )
        }

        viewModel.loadRecommendations()
        advanceUntilIdle()

        assertFalse(viewModel.isLoadingRecommendations.value)
        assertNull(viewModel.recommendationsError.value)
        assertEquals(1, viewModel.recommendations.value.size)
        assertEquals("Gentle Neck Mobility", viewModel.recommendations.value.first().title)
        assertEquals("pending_patient_approval", viewModel.recommendations.value.first().recommendationStatus)
    }

    @Test
    fun loadRecommendations_errorThenRetry_exposesErrorThenRecovers() = runTest(testDispatcher) {
        fakeApi.recommendationsHandler = {
            throw IOException("Network unreachable")
        }

        viewModel.loadRecommendations()
        advanceUntilIdle()

        assertFalse(viewModel.isLoadingRecommendations.value)
        assertNotNull(viewModel.recommendationsError.value)
        assertTrue(viewModel.recommendations.value.isEmpty())

        // Retry succeeds
        val rec = CareTaskData(
            id = 902,
            patientUserId = 630,
            title = "Breathing Exercise",
            category = "Respiratory care",
            taskSource = "professional",
            recommendationStatus = "pending_patient_approval"
        )
        fakeApi.recommendationsHandler = {
            ApiResponse(success = true, data = CareRecommendationsListData(recommendations = listOf(rec), pendingCount = 1, totalCount = 1))
        }

        viewModel.loadRecommendations()
        advanceUntilIdle()

        assertNull(viewModel.recommendationsError.value)
        assertEquals(1, viewModel.recommendations.value.size)
        assertEquals("Breathing Exercise", viewModel.recommendations.value.first().title)
    }

    @Test
    fun refreshAll_refreshesBothTasksAndRecommendations_andPreventsDuplicateInFlightCalls() = runTest(testDispatcher) {
        advanceUntilIdle() // clear init loadTasks
        fakeApi.tasksCallCount = 0
        fakeApi.recommendationsCallCount = 0

        val tasksGate = CompletableDeferred<ApiResponse<CarePlanResponseData>>()
        val recsGate = CompletableDeferred<ApiResponse<CareRecommendationsListData>>()
        fakeApi.tasksHandler = { tasksGate.await() }
        fakeApi.recommendationsHandler = { recsGate.await() }

        viewModel.refreshAll()
        testDispatcher.scheduler.runCurrent()
        // Calling refreshAll again while in flight should not trigger duplicate requests
        viewModel.refreshAll()
        testDispatcher.scheduler.runCurrent()

        assertEquals(1, fakeApi.tasksCallCount)
        assertEquals(1, fakeApi.recommendationsCallCount)

        tasksGate.complete(ApiResponse(success = true, data = CarePlanResponseData(date = "2026-12-07")))
        recsGate.complete(ApiResponse(success = true, data = CareRecommendationsListData()))
        advanceUntilIdle()

        assertFalse(viewModel.isLoading.value)
        assertFalse(viewModel.isLoadingRecommendations.value)
    }

    @Test
    fun loadRecommendations_skipsDuplicateTabReloadUntilForceRefreshOrLogout() = runTest(testDispatcher) {
        advanceUntilIdle()
        fakeApi.recommendationsCallCount = 0

        viewModel.loadRecommendations()
        advanceUntilIdle()
        assertEquals(1, fakeApi.recommendationsCallCount)

        // Returning to tab without forceRefresh skips redundant API call
        viewModel.loadRecommendations(forceRefresh = false)
        advanceUntilIdle()
        assertEquals(1, fakeApi.recommendationsCallCount)

        // Explicit refresh forces API call
        viewModel.loadRecommendations(forceRefresh = true)
        advanceUntilIdle()
        assertEquals(2, fakeApi.recommendationsCallCount)

        // Account switch / logout clears flag so next user loads fresh data
        viewModel.clearInMemorySession()
        viewModel.loadRecommendations(forceRefresh = false)
        advanceUntilIdle()
        assertEquals(3, fakeApi.recommendationsCallCount)
    }

    private class FakeRecommendationApiService : ApiService {
        var tasksCallCount = 0
        var recommendationsCallCount = 0
        var tasksHandler: (suspend () -> ApiResponse<CarePlanResponseData>)? = null
        var recommendationsHandler: (suspend () -> ApiResponse<CareRecommendationsListData>)? = null

        override suspend fun getCareTasks(date: String?, patientId: Int?): ApiResponse<CarePlanResponseData> {
            tasksCallCount++
            return tasksHandler?.invoke() ?: ApiResponse(success = true, data = CarePlanResponseData(date = "2026-12-07"))
        }

        override suspend fun getCareRecommendations(patientId: Int?): ApiResponse<CareRecommendationsListData> {
            recommendationsCallCount++
            return recommendationsHandler?.invoke() ?: ApiResponse(success = true, data = CareRecommendationsListData())
        }

        override suspend fun checkHealth(): ApiResponse<HealthCheckData> = ApiResponse(success = true, data = HealthCheckData())
        override suspend fun login(request: LoginRequest): ApiResponse<LoginData> = TODO()
        override suspend fun signup(request: SignupRequest): ApiResponse<UserData> = TODO()
        override suspend fun verifyEmail(request: VerifyEmailRequest): ApiResponse<Unit> = TODO()
        override suspend fun getCurrentUser(): ApiResponse<UserData> = TODO()
        override suspend fun logout(): ApiResponse<Unit> = TODO()
        override suspend fun forgotPassword(request: ForgotPasswordRequest): ApiResponse<ForgotPasswordData> = TODO()
        override suspend fun resetPassword(request: ResetPasswordRequest): ApiResponse<Unit> = TODO()
        override suspend fun getPatientDashboard(patientId: Int?): ApiResponse<PatientDashboardResponseData> = TODO()
        override suspend fun getCareTaskDetails(taskId: Int, date: String?, patientId: Int?): ApiResponse<CareTaskData> = TODO()
        override suspend fun toggleCareTask(request: ToggleTaskRequest): ApiResponse<ToggleTaskData> = TODO()
        override suspend fun scheduleCareTask(request: ScheduleCareTaskRequest): ApiResponse<CareTaskMutationResponseData> = TODO()
        override suspend fun updateCareTask(request: UpdateCareTaskRequest): ApiResponse<CareTaskMutationResponseData> = TODO()
        override suspend fun cancelCareTask(request: CancelCareTaskRequest): ApiResponse<Unit> = TODO()
        override suspend fun updateCareTaskStatus(request: UpdateTaskStatusRequest): ApiResponse<CareTaskMutationResponseData> = TODO()
        override suspend fun recommendCareTask(request: RecommendCareTaskRequest): ApiResponse<CareRecommendationMutationData> = TODO()
        override suspend fun respondToRecommendation(request: RespondRecommendationRequest): ApiResponse<CareRecommendationMutationData> = TODO()
        override suspend fun getCareTaskHistory(patientId: Int?, taskId: Int?): ApiResponse<CareTaskHistoryResponseData> = TODO()
        override suspend fun getAppointments(patientId: Int?): ApiResponse<AppointmentListData> = TODO()
        override suspend fun getAppointmentDetails(id: Int): ApiResponse<AppointmentData> = TODO()
        override suspend fun createAppointment(request: CreateAppointmentRequest): ApiResponse<AppointmentData> = TODO()
        override suspend fun updateAppointmentStatus(request: UpdateAppointmentStatusRequest): ApiResponse<AppointmentData> = TODO()
        override suspend fun getJournalEntries(patientId: Int?): ApiResponse<List<JournalEntryData>> = TODO()
        override suspend fun createJournalEntry(request: CreateJournalRequest): ApiResponse<CreateJournalResponseData> = TODO()
        override suspend fun getLatestJournalEntry(patientId: Int?): ApiResponse<JournalEntryData> = TODO()
        override suspend fun getConsents(): ApiResponse<ConsentPreferencesData> = TODO()
        override suspend fun updateConsent(request: UpdateConsentRequest): ApiResponse<ConsentPreferencesData> = TODO()
        override suspend fun startMoveTrackSession(request: StartSessionRequest): ApiResponse<StartSessionData> = TODO()
        override suspend fun completeMoveTrackSession(request: CompleteSessionRequest): ApiResponse<MoveTrackSessionData> = TODO()
        override suspend fun abortMoveTrackSession(request: AbortSessionRequest): ApiResponse<MoveTrackSessionData> = TODO()
        override suspend fun getMoveTrackSessions(patientId: Long?, limit: Int): ApiResponse<MoveTrackSessionsListData> = TODO()
        override suspend fun getMoveTrackSessionDetails(sessionUuid: String, patientId: Long?): ApiResponse<MoveTrackSessionData> = TODO()
        override suspend fun createCaregiverInvitation(request: CreateCaregiverInvitationRequest): ApiResponse<CaregiverInvitationResponseData> = TODO()
        override suspend fun inviteCaregiver(request: InviteCaregiverRequest): ApiResponse<InvitationCodeData> = TODO()
        override suspend fun validateCaregiverInvitation(request: ValidateInvitationRequest): ApiResponse<InvitationPreviewData> = TODO()
        override suspend fun acceptCaregiverInvitation(request: AcceptInvitationRequest): ApiResponse<CaregiverRelationshipData> = TODO()
        override suspend fun declineCaregiverInvitation(request: DeclineInvitationRequest): ApiResponse<Unit> = TODO()
        override suspend fun cancelCaregiverInvitation(request: CancelInvitationRequest): ApiResponse<Unit> = TODO()
        override suspend fun requestCaregiverAccess(request: RequestCaregiverAccessRequest): ApiResponse<CaregiverRelationshipData> = TODO()
        override suspend fun getIncomingCaregiverInvitations(): ApiResponse<IncomingInvitationsListData> = TODO()
        override suspend fun getCareCircle(): ApiResponse<CareCircleData> = TODO()
        override suspend fun reviewCaregiverRequests(): ApiResponse<List<CaregiverRelationshipData>> = TODO()
        override suspend fun approveCaregiverRequest(request: ApproveCaregiverRequest): ApiResponse<CaregiverRelationshipData> = TODO()
        override suspend fun revokeCaregiverAccess(request: RevokeCaregiverAccessRequest): ApiResponse<Unit> = TODO()
        override suspend fun updateCaregiverPermissions(request: UpdateCaregiverPermissionsRequest): ApiResponse<Unit> = TODO()
        override suspend fun getCaregiverPatients(all: String?): ApiResponse<CaregiverPatientsListData> = TODO()
        override suspend fun getCaregiverPatientSummary(patientId: Int): ApiResponse<CaregiverPatientSummaryData> = TODO()
        override suspend fun getMedicalDocuments(category: String?, patientId: Int?): ApiResponse<MedicalDocumentListData> = TODO()
        override suspend fun uploadMedicalDocument(request: CreateDocumentRequest): ApiResponse<DocumentUploadResponseData> = TODO()
        override suspend fun deleteMedicalDocument(request: DeleteDocumentRequest): ApiResponse<Unit> = TODO()
        override suspend fun getProfessionalVerificationStatus(): ApiResponse<ProfessionalVerificationStatusData> = TODO()
        override suspend fun submitProfessionalVerification(request: SubmitProfessionalVerificationRequest): ApiResponse<ProfessionalVerificationStatusData> = TODO()
        override suspend fun uploadProfessionalDocument(documentType: RequestBody, document: MultipartBody.Part): ApiResponse<ProfessionalDocumentUploadResponse> = TODO()
        override suspend fun getProfessionalPatients(): ApiResponse<ProfessionalPatientsListData> = TODO()
        override suspend fun getAuthorizedPatientClinicalData(patientId: Int): ApiResponse<PatientClinicalDataResponse> = TODO()
        override suspend fun searchProfessionals(query: String): ApiResponse<ProfessionalDirectoryResponseData> = TODO()
        override suspend fun respondToPatientRequest(request: RespondProfessionalRequestPayload): ApiResponse<Unit> = TODO()
        override suspend fun authorizeHealthcareProfessional(request: AuthorizeProfessionalRequest): ApiResponse<Unit> = TODO()
        override suspend fun getAvatarMetadata(targetUserId: Int?): ApiResponse<AvatarMetadataDto> = TODO()
        override suspend fun uploadAvatar(avatar: MultipartBody.Part, expectedRevision: Int?, force: Int?): ApiResponse<AvatarMetadataDto> = TODO()
        override suspend fun deleteAvatar(): ApiResponse<Unit> = TODO()
        override suspend fun downloadAvatarImage(raw: Int, targetUserId: Int?): ResponseBody = TODO()
    }

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = mutableMapOf<String, Any?>()
        override fun getAll(): MutableMap<String, *> = data.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? = (data[key] as? String) ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private var clearAll = false
            override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) pending[key] = values }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
            override fun remove(key: String?) = apply { if (key != null) pending[key] = null }
            override fun clear() = apply { clearAll = true }
            override fun commit(): Boolean { apply(); return true }
            override fun apply() {
                if (clearAll) data.clear()
                pending.forEach { (k, v) -> if (v == null) data.remove(k) else data[k] = v }
            }
        }
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    }
}
