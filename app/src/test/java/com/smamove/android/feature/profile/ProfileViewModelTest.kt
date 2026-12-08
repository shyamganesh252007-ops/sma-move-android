package com.smamove.android.feature.profile

import com.smamove.android.core.network.ApiResponse
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.dto.*
import com.smamove.android.core.security.InMemoryTokenStorage
import com.smamove.android.feature.auth.AuthRepository
import com.smamove.android.navigation.SessionExpiryHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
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
class ProfileViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var fakeApiService: FakeApiService
    private lateinit var repository: AuthRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tokenStorage = InMemoryTokenStorage()
        tokenStorage.saveTokens("valid-test-token", "valid-refresh-token")
        fakeApiService = FakeApiService()
        repository = AuthRepository(fakeApiService, tokenStorage)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // =========================================================================
    // 1. Success with Patient Profile
    // =========================================================================

    @Test
    fun initialLoad_success_withPatientDetails_updatesStateToSuccess() = runTest(testDispatcher) {
        val patientJson = buildJsonObject {
            put("preferred_language", "Hindi")
            put("date_of_birth", "2000-05-15")
            put("emergency_contact_name", "Rajesh Vance")
            put("emergency_contact_phone", "+91 98765 43210")
        }

        val testUser = UserData(
            id = 101,
            fullName = "Aarav Sharma",
            email = "aarav@smamove.in",
            role = "patient",
            accountStatus = "active",
            emailVerifiedAt = "2026-11-18 10:00:00",
            createdAt = "2026-01-01",
            updatedAt = "2026-11-18",
            rawProfile = patientJson
        )

        fakeApiService.getCurrentUserHandler = {
            ApiResponse(success = true, data = testUser)
        }

        val viewModel = ProfileViewModel(repository, testDispatcher)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue("State should be Success but was: $state", state is ProfileUiState.Success)
        val successState = state as ProfileUiState.Success
        assertEquals("Aarav Sharma", successState.user.fullName)
        assertEquals("aarav@smamove.in", successState.user.email)
        assertEquals("patient", successState.user.role)
        assertFalse("Profile should not be marked empty", successState.isProfileEmpty)

        val patientProfile = successState.user.patientProfile
        assertNotNull(patientProfile)
        assertEquals("Hindi", patientProfile?.preferredLanguage)
        assertEquals("2000-05-15", patientProfile?.dateOfBirth)
        assertEquals("Rajesh Vance", patientProfile?.emergencyContactName)
        assertEquals("+91 98765 43210", patientProfile?.emergencyContactPhone)
    }

    // =========================================================================
    // 2. Success with Caregiver Profile
    // =========================================================================

    @Test
    fun initialLoad_success_withCaregiverDetails_updatesStateToSuccess() = runTest(testDispatcher) {
        val caregiverJson = buildJsonObject {
            put("relationship_description", "Parent")
            put("contact_number", "+91 98111 22334")
        }

        val testUser = UserData(
            id = 102,
            fullName = "Sunita Sharma",
            email = "sunita@smamove.in",
            role = "caregiver",
            accountStatus = "active",
            rawProfile = caregiverJson
        )

        fakeApiService.getCurrentUserHandler = {
            ApiResponse(success = true, data = testUser)
        }

        val viewModel = ProfileViewModel(repository, testDispatcher)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is ProfileUiState.Success)
        val successState = state as ProfileUiState.Success
        assertEquals("caregiver", successState.user.role)
        assertFalse(successState.isProfileEmpty)

        val caregiverProfile = successState.user.caregiverProfile
        assertNotNull(caregiverProfile)
        assertEquals("Parent", caregiverProfile?.relationshipDescription)
        assertEquals("+91 98111 22334", caregiverProfile?.contactNumber)
    }

    // =========================================================================
    // 3. Success with Professional Profile
    // =========================================================================

    @Test
    fun initialLoad_success_withProfessionalDetails_updatesStateToSuccess() = runTest(testDispatcher) {
        val proJson = buildJsonObject {
            put("professional_title", "Dr.")
            put("qualification", "MD")
            put("institution_name", "AIIMS New Delhi")
            put("registration_number", "HPR-IND-2026-99")
            put("verification_status", "verified")
        }

        val testUser = UserData(
            id = 103,
            fullName = "Dr. Ananya Roy",
            email = "ananya.roy@aiims.edu",
            role = "professional",
            accountStatus = "active",
            rawProfile = proJson
        )

        fakeApiService.getCurrentUserHandler = {
            ApiResponse(success = true, data = testUser)
        }

        val viewModel = ProfileViewModel(repository, testDispatcher)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is ProfileUiState.Success)
        val successState = state as ProfileUiState.Success
        assertEquals("professional", successState.user.role)
        assertFalse(successState.isProfileEmpty)

        val proProfile = successState.user.professionalProfile
        assertNotNull(proProfile)
        assertEquals("AIIMS New Delhi", proProfile?.institutionName)
        assertEquals("HPR-IND-2026-99", proProfile?.registrationNumber)
        assertEquals("verified", proProfile?.verificationStatus)
    }

    // =========================================================================
    // 4. Success with Empty Role Profile Details
    // =========================================================================

    @Test
    fun initialLoad_success_withUninitializedRoleProfile_setsIsProfileEmptyTrue() = runTest(testDispatcher) {
        val testUser = UserData(
            id = 104,
            fullName = "New Registered Patient",
            email = "newpatient@smamove.in",
            role = "patient",
            accountStatus = "active",
            rawProfile = null
        )

        fakeApiService.getCurrentUserHandler = {
            ApiResponse(success = true, data = testUser)
        }

        val viewModel = ProfileViewModel(repository, testDispatcher)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is ProfileUiState.Success)
        val successState = state as ProfileUiState.Success
        assertTrue("isProfileEmpty should be true when role profile is null", successState.isProfileEmpty)
    }

    // =========================================================================
    // 5. Empty Account Record
    // =========================================================================

    @Test
    fun initialLoad_emptyUserData_setsStateToEmpty() = runTest(testDispatcher) {
        val emptyUser = UserData(
            id = 0,
            fullName = "",
            email = "",
            role = "patient",
            accountStatus = "active"
        )

        fakeApiService.getCurrentUserHandler = {
            ApiResponse(success = true, data = emptyUser)
        }

        val viewModel = ProfileViewModel(repository, testDispatcher)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue("State should be Empty but was: $state", state is ProfileUiState.Empty)
    }

    // =========================================================================
    // 6. 401 Session Expiration
    // =========================================================================

    @Test
    fun initialLoad_401Unauthorized_notifiesSessionExpiryAndSetsErrorState() = runTest(testDispatcher) {
        val errorJson = """{"success":false,"message":"Unauthenticated session"}"""
        fakeApiService.getCurrentUserHandler = {
            val response = Response.error<UserData>(
                401,
                errorJson.toResponseBody("application/json".toMediaType())
            )
            throw HttpException(response)
        }

        var sessionExpiryTriggered = false
        val job = launch {
            SessionExpiryHandler.expiryEvents.first()
            sessionExpiryTriggered = true
        }

        val viewModel = ProfileViewModel(repository, testDispatcher)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue("State should be Error", state is ProfileUiState.Error)
        val errorState = state as ProfileUiState.Error
        assertTrue("isSessionExpired should be true on 401", errorState.isSessionExpired)
        assertTrue("Session expiry event should be fired", sessionExpiryTriggered)

        job.cancel()
    }

    // =========================================================================
    // 7. Network IO Error
    // =========================================================================

    @Test
    fun initialLoad_networkError_setsStateToErrorWithoutSessionExpired() = runTest(testDispatcher) {
        fakeApiService.getCurrentUserHandler = {
            throw IOException("Network connection timed out")
        }

        val viewModel = ProfileViewModel(repository, testDispatcher)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue("State should be Error", state is ProfileUiState.Error)
        val errorState = state as ProfileUiState.Error
        assertFalse("isSessionExpired should be false on network IO failure", errorState.isSessionExpired)
        assertTrue("Should contain network message", errorState.message.contains("Network connection") || errorState.message.contains("timed out"))
    }

    // =========================================================================
    // 8. Deduplication / Caching
    // =========================================================================

    @Test
    fun deduplication_avoidsRedundantNetworkCallWhenAlreadySuccess() = runTest(testDispatcher) {
        val testUser = UserData(
            id = 200,
            fullName = "Cached User",
            email = "cached@smamove.in",
            role = "patient",
            accountStatus = "active"
        )

        fakeApiService.getCurrentUserHandler = {
            ApiResponse(success = true, data = testUser)
        }

        val viewModel = ProfileViewModel(repository, testDispatcher)
        advanceUntilIdle()

        assertEquals(1, fakeApiService.getCurrentUserCallCount)

        // Calling loadProfile without forceRefresh should return immediately
        viewModel.loadProfile(forceRefresh = false)
        advanceUntilIdle()

        assertEquals("Call count must remain 1 due to in-memory caching", 1, fakeApiService.getCurrentUserCallCount)
    }

    // =========================================================================
    // 9. Force Refresh and Retry
    // =========================================================================

    @Test
    fun refresh_and_retry_bypassCacheAndForceFetch() = runTest(testDispatcher) {
        val testUser = UserData(
            id = 201,
            fullName = "Refreshed User",
            email = "refresh@smamove.in",
            role = "patient",
            accountStatus = "active"
        )

        fakeApiService.getCurrentUserHandler = {
            ApiResponse(success = true, data = testUser)
        }

        val viewModel = ProfileViewModel(repository, testDispatcher)
        advanceUntilIdle()
        assertEquals(1, fakeApiService.getCurrentUserCallCount)

        // refresh() forces network fetch
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(2, fakeApiService.getCurrentUserCallCount)

        // retry() also forces network fetch
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(3, fakeApiService.getCurrentUserCallCount)
    }

    // =========================================================================
    // 10. ViewModel Factory Verification
    // =========================================================================

    @Test
    fun factory_createsProfileViewModelInstance() = runTest(testDispatcher) {
        val factory = ProfileViewModelFactory(repository, testDispatcher)
        val instance = factory.create(ProfileViewModel::class.java)
        assertNotNull(instance)
    }

    // =========================================================================
    // Fake ApiService
    // =========================================================================

    private class FakeApiService : ApiService {
        override suspend fun checkHealth(): ApiResponse<HealthCheckData> =
            ApiResponse(success = true, message = "OK", data = HealthCheckData())

        var getCurrentUserHandler: (suspend () -> ApiResponse<UserData>)? = null
        var getCurrentUserCallCount = 0

        override suspend fun getCurrentUser(): ApiResponse<UserData> {
            getCurrentUserCallCount++
            return getCurrentUserHandler?.invoke()
                ?: throw IllegalStateException("getCurrentUserHandler not set")
        }

        override suspend fun login(request: LoginRequest): ApiResponse<LoginData> = TODO()
        override suspend fun signup(request: SignupRequest): ApiResponse<UserData> = TODO()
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
        override suspend fun getPatientDashboard(patientId: Int?): ApiResponse<PatientDashboardResponseData> = TODO()
        override suspend fun getConsents(): ApiResponse<ConsentPreferencesData> = TODO()
        override suspend fun updateConsent(request: UpdateConsentRequest): ApiResponse<ConsentPreferencesData> = TODO()
        override suspend fun startMoveTrackSession(request: StartSessionRequest): ApiResponse<StartSessionData> = TODO()
        override suspend fun completeMoveTrackSession(request: CompleteSessionRequest): ApiResponse<MoveTrackSessionData> = TODO()
        override suspend fun abortMoveTrackSession(request: AbortSessionRequest): ApiResponse<MoveTrackSessionData> = TODO()
        override suspend fun getMoveTrackSessions(
            patientId: Long?,
            limit: Int
        ): ApiResponse<MoveTrackSessionsListData> = TODO()
        override suspend fun getMoveTrackSessionDetails(
            sessionUuid: String,
            patientId: Long?
        ): ApiResponse<MoveTrackSessionData> = TODO()
        override suspend fun verifyEmail(request: VerifyEmailRequest): ApiResponse<Unit> =
            ApiResponse(success = true, message = "Verified", data = Unit)

        override suspend fun createCaregiverInvitation(request: CreateCaregiverInvitationRequest): ApiResponse<CaregiverInvitationResponseData> =
            ApiResponse(success = true, message = "Created", data = CaregiverInvitationResponseData(invitationCode = "SMA-TEST-1234"))

        override suspend fun validateCaregiverInvitation(request: ValidateInvitationRequest): ApiResponse<InvitationPreviewData> =
            ApiResponse(success = true, message = "Valid", data = InvitationPreviewData(invitationCode = request.invitationCode, patientName = "Test Patient"))

        override suspend fun acceptCaregiverInvitation(request: AcceptInvitationRequest): ApiResponse<CaregiverRelationshipData> =
            ApiResponse(success = true, message = "Accepted", data = CaregiverRelationshipData(accessStatus = "approved"))

        override suspend fun declineCaregiverInvitation(request: DeclineInvitationRequest): ApiResponse<Unit> =
            ApiResponse(success = true, message = "Declined", data = Unit)

        override suspend fun cancelCaregiverInvitation(request: CancelInvitationRequest): ApiResponse<Unit> =
            ApiResponse(success = true, message = "Cancelled", data = Unit)

        override suspend fun getCareCircle(): ApiResponse<CareCircleData> =
            ApiResponse(success = true, message = "CareCircle", data = CareCircleData())

        override suspend fun revokeCaregiverAccess(request: RevokeCaregiverAccessRequest): ApiResponse<Unit> =
            ApiResponse(success = true, message = "Revoked", data = Unit)

        override suspend fun getCaregiverPatients(all: String?): ApiResponse<CaregiverPatientsListData> =
            ApiResponse(success = true, message = "Patients", data = CaregiverPatientsListData())

        override suspend fun getCaregiverPatientSummary(patientId: Int): ApiResponse<CaregiverPatientSummaryData> =
            ApiResponse(success = true, message = "Summary", data = CaregiverPatientSummaryData(patientId = patientId, patientName = "Test Patient", relationshipType = "Caregiver", accessStatus = "approved"))

        override suspend fun inviteCaregiver(request: InviteCaregiverRequest): ApiResponse<InvitationCodeData> = TODO()
        override suspend fun requestCaregiverAccess(request: RequestCaregiverAccessRequest): ApiResponse<CaregiverRelationshipData> = TODO()
        override suspend fun reviewCaregiverRequests(): ApiResponse<List<CaregiverRelationshipData>> = TODO()
        override suspend fun approveCaregiverRequest(request: ApproveCaregiverRequest): ApiResponse<CaregiverRelationshipData> = TODO()
        override suspend fun getMedicalDocuments(category: String?, patientId: Int?): ApiResponse<MedicalDocumentListData> = TODO()
        override suspend fun uploadMedicalDocument(request: CreateDocumentRequest): ApiResponse<DocumentUploadResponseData> = TODO()
        override suspend fun deleteMedicalDocument(request: DeleteDocumentRequest): ApiResponse<Unit> = TODO()

        override suspend fun getProfessionalVerificationStatus(): ApiResponse<com.smamove.android.core.network.dto.ProfessionalVerificationStatusData> =
            ApiResponse(success = true, message = "Status", data = com.smamove.android.core.network.dto.ProfessionalVerificationStatusData())

        override suspend fun submitProfessionalVerification(request: com.smamove.android.core.network.dto.SubmitProfessionalVerificationRequest): ApiResponse<com.smamove.android.core.network.dto.ProfessionalVerificationStatusData> =
            ApiResponse(success = true, message = "Submitted", data = com.smamove.android.core.network.dto.ProfessionalVerificationStatusData(verificationStatus = "pending"))

        override suspend fun uploadProfessionalDocument(documentType: okhttp3.RequestBody, document: okhttp3.MultipartBody.Part): ApiResponse<com.smamove.android.core.network.dto.ProfessionalDocumentUploadResponse> =
            ApiResponse(success = true, message = "Uploaded", data = com.smamove.android.core.network.dto.ProfessionalDocumentUploadResponse())

        override suspend fun getProfessionalPatients(): ApiResponse<com.smamove.android.core.network.dto.ProfessionalPatientsListData> =
            ApiResponse(success = true, message = "Patients", data = com.smamove.android.core.network.dto.ProfessionalPatientsListData())

        override suspend fun forgotPassword(request: com.smamove.android.core.network.dto.ForgotPasswordRequest): ApiResponse<com.smamove.android.core.network.dto.ForgotPasswordData> = TODO()
        override suspend fun resetPassword(request: com.smamove.android.core.network.dto.ResetPasswordRequest): ApiResponse<Unit> = TODO()
        override suspend fun scheduleCareTask(request: com.smamove.android.core.network.dto.ScheduleCareTaskRequest): ApiResponse<com.smamove.android.core.network.dto.CareTaskMutationResponseData> = TODO()
        override suspend fun updateCareTask(request: com.smamove.android.core.network.dto.UpdateCareTaskRequest): ApiResponse<com.smamove.android.core.network.dto.CareTaskMutationResponseData> = TODO()
        override suspend fun cancelCareTask(request: com.smamove.android.core.network.dto.CancelCareTaskRequest): ApiResponse<Unit> = TODO()
        override suspend fun updateCareTaskStatus(request: com.smamove.android.core.network.dto.UpdateTaskStatusRequest): ApiResponse<com.smamove.android.core.network.dto.CareTaskMutationResponseData> = TODO()
        override suspend fun getCareRecommendations(patientId: Int?): ApiResponse<com.smamove.android.core.network.dto.CareRecommendationsListData> = TODO()
        override suspend fun recommendCareTask(request: com.smamove.android.core.network.dto.RecommendCareTaskRequest): ApiResponse<com.smamove.android.core.network.dto.CareRecommendationMutationData> = TODO()
        override suspend fun respondToRecommendation(request: com.smamove.android.core.network.dto.RespondRecommendationRequest): ApiResponse<com.smamove.android.core.network.dto.CareRecommendationMutationData> = TODO()
        override suspend fun getCareTaskHistory(patientId: Int?, taskId: Int?): ApiResponse<com.smamove.android.core.network.dto.CareTaskHistoryResponseData> = TODO()
        override suspend fun getIncomingCaregiverInvitations(): ApiResponse<com.smamove.android.core.network.dto.IncomingInvitationsListData> = TODO()
        override suspend fun updateCaregiverPermissions(request: com.smamove.android.core.network.dto.UpdateCaregiverPermissionsRequest): ApiResponse<Unit> = TODO()
        override suspend fun getAuthorizedPatientClinicalData(patientId: Int): ApiResponse<com.smamove.android.core.network.dto.PatientClinicalDataResponse> = TODO()
        override suspend fun searchProfessionals(query: String): ApiResponse<com.smamove.android.core.network.dto.ProfessionalDirectoryResponseData> = TODO()
        override suspend fun respondToPatientRequest(request: com.smamove.android.core.network.dto.RespondProfessionalRequestPayload): ApiResponse<Unit> = TODO()
        override suspend fun authorizeHealthcareProfessional(request: com.smamove.android.core.network.dto.AuthorizeProfessionalRequest): ApiResponse<Unit> = TODO()
        override suspend fun getAvatarMetadata(targetUserId: Int?): ApiResponse<com.smamove.android.core.network.dto.AvatarMetadataDto> = TODO()
        override suspend fun uploadAvatar(avatar: okhttp3.MultipartBody.Part, expectedRevision: Int?, force: Int?): ApiResponse<com.smamove.android.core.network.dto.AvatarMetadataDto> = TODO()
        override suspend fun deleteAvatar(): ApiResponse<Unit> = TODO()
        override suspend fun downloadAvatarImage(raw: Int, targetUserId: Int?): okhttp3.ResponseBody = TODO()
    }
}
