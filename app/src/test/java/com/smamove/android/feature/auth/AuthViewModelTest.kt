package com.smamove.android.feature.auth

import com.smamove.android.core.network.ApiResponse
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.dto.*
import com.smamove.android.core.security.InMemoryTokenStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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
class AuthViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var fakeApiService: FakeApiService
    private lateinit var repository: AuthRepository
    private lateinit var viewModel: AuthViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tokenStorage = InMemoryTokenStorage()
        fakeApiService = FakeApiService()
        repository = AuthRepository(fakeApiService, tokenStorage)
        viewModel = AuthViewModel(repository, testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // =========================================================================
    // 1. Successful Login
    // =========================================================================

    @Test
    fun login_success_updatesStateToSuccessWithUserData() = runTest(testDispatcher) {
        val testUser = UserData(
            id = 42,
            fullName = "Eleanor Vance",
            email = "eleanor@smamove.com",
            role = "patient",
            accountStatus = "active",
            emailVerifiedAt = "2026-11-04 10:00:00"
        )
        val loginData = LoginData(
            accessToken = "token_eleanor_123",
            refreshToken = "refresh_eleanor_456",
            tokenType = "Bearer",
            expiresAt = "2026-11-05 10:00:00",
            user = testUser
        )

        fakeApiService.loginHandler = {
            ApiResponse(
                success = true,
                message = "Authentication successful.",
                data = loginData
            )
        }

        viewModel.submitLogin("eleanor@smamove.com", "Password@123")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.isSuccess)
        assertNull(state.error)
        assertNotNull(state.user)
        assertEquals("Eleanor Vance", state.user?.fullName)
        assertEquals("patient", state.user?.role)
        assertTrue(tokenStorage.hasValidToken())
    }

    // =========================================================================
    // 2. Invalid Credentials
    // =========================================================================

    @Test
    fun login_invalidCredentials_updatesStateWithError() = runTest(testDispatcher) {
        val errorJson = """
            {
                "success": false,
                "message": "Invalid email or password.",
                "data": null
            }
        """.trimIndent()

        fakeApiService.loginHandler = {
            val response = Response.error<LoginData>(
                401,
                errorJson.toResponseBody("application/json".toMediaType())
            )
            throw HttpException(response)
        }

        viewModel.submitLogin("wrong@smamove.com", "WrongPassword")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.isSuccess)
        assertNotNull(state.error)
        assertTrue(state.error!!.contains("Invalid email or password."))
        assertFalse(tokenStorage.hasValidToken())
    }

    // =========================================================================
    // 3. Network Failure
    // =========================================================================

    @Test
    fun login_networkFailure_updatesStateWithNetworkError() = runTest(testDispatcher) {
        fakeApiService.loginHandler = {
            throw IOException("Failed to connect to backend server")
        }

        viewModel.submitLogin("patient@smamove.com", "Password@123")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.isSuccess)
        assertNotNull(state.error)
        assertTrue(
            state.error!!.contains("Network communication") ||
                    state.error!!.contains("Failed to connect")
        )
        assertFalse(tokenStorage.hasValidToken())
    }

    // =========================================================================
    // 4. Duplicate Submission Prevention
    // =========================================================================

    @Test
    fun login_duplicateSubmission_isPreventedWhileLoading() = runTest(testDispatcher) {
        val testUser = UserData(
            id = 42,
            fullName = "Eleanor Vance",
            email = "eleanor@smamove.com",
            role = "patient",
            accountStatus = "active"
        )
        val loginData = LoginData(
            accessToken = "token_eleanor_123",
            refreshToken = "refresh_eleanor_456",
            user = testUser
        )

        fakeApiService.loginHandler = {
            ApiResponse(
                success = true,
                message = "Authentication successful.",
                data = loginData
            )
        }

        // Trigger first submission (synchronously sets isLoading = true)
        viewModel.submitLogin("eleanor@smamove.com", "Password@123")
        assertTrue(viewModel.uiState.value.isLoading)

        // Attempt second submission while still in loading state
        viewModel.submitLogin("eleanor@smamove.com", "Password@123")

        advanceUntilIdle()

        assertEquals(1, fakeApiService.loginCallCount)
        assertTrue(viewModel.uiState.value.isSuccess)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    // =========================================================================
    // 5. Successful Signup
    // =========================================================================

    @Test
    fun signup_success_updatesStateToSuccess() = runTest(testDispatcher) {
        val registeredUser = UserData(
            id = 55,
            fullName = "Sarah Connor",
            email = "sarah@caregiver.com",
            role = "caregiver",
            accountStatus = "active",
            emailVerified = false,
            activationNotice = "Please verify your email address."
        )

        fakeApiService.signupHandler = {
            ApiResponse(
                success = true,
                message = "User registered successfully.",
                data = registeredUser
            )
        }

        viewModel.submitSignup(
            fullName = "Sarah Connor",
            email = "sarah@caregiver.com",
            pass = "SecurePassword@123",
            role = "caregiver"
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.isSuccess)
        assertNull(state.error)
        assertNotNull(state.user)
        assertEquals("Sarah Connor", state.user?.fullName)
        assertEquals("caregiver", state.user?.role)
    }

    // =========================================================================
    // 6. Signup Validation Errors
    // =========================================================================

    @Test
    fun signup_validationErrors_updatesStateWithDetailedError() = runTest(testDispatcher) {
        val validationErrorJson = """
            {
                "success": false,
                "message": "Validation failed.",
                "errors": {
                    "email": ["The email has already been taken."],
                    "password": ["Password must contain at least 8 characters."]
                }
            }
        """.trimIndent()

        fakeApiService.signupHandler = {
            val response = Response.error<UserData>(
                422,
                validationErrorJson.toResponseBody("application/json".toMediaType())
            )
            throw HttpException(response)
        }

        viewModel.submitSignup(
            fullName = "Duplicate User",
            email = "duplicate@smamove.com",
            pass = "Password@123",
            role = "patient"
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.isSuccess)
        assertNotNull(state.error)
        assertTrue(state.error!!.contains("Validation failed."))
        assertTrue(state.error!!.contains("email"))
    }

    // =========================================================================
    // 7. Professional Login Has No Synthetic Verification Bypass
    // =========================================================================

    @Test
    fun professional_login_doesNotGrantSyntheticVerification() = runTest(testDispatcher) {
        val unverifiedProfessional = UserData(
            id = 88,
            fullName = "Dr. Unverified Clinician",
            email = "clinician@hospital.org",
            role = "professional",
            accountStatus = "pending_verification",
            emailVerified = false,
            emailVerifiedAt = null
        )
        val loginData = LoginData(
            accessToken = "token_prof_88",
            refreshToken = "refresh_prof_88",
            user = unverifiedProfessional
        )

        fakeApiService.loginHandler = {
            ApiResponse(
                success = true,
                message = "Authentication successful.",
                data = loginData
            )
        }

        viewModel.submitLogin("clinician@hospital.org", "ClinicianPass@123")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isSuccess)
        assertNotNull(state.user)
        assertEquals("professional", state.user?.role)
        assertEquals("pending_verification", state.user?.accountStatus)
        assertFalse(state.user?.isEmailVerified ?: true)
        // Ensure no synthetic bypass elevates privileges
        assertEquals(88, tokenStorage.getUserId())
        assertEquals("professional", tokenStorage.getUserRole())
    }

    // =========================================================================
    // 8. Navigation Callback Verification
    // =========================================================================

    @Test
    fun navigationCallback_firesOnlyAfterGenuineSuccess() = runTest(testDispatcher) {
        var navigatedToRole: String? = null
        val onNavigateSuccess: (String) -> Unit = { role ->
            navigatedToRole = role
        }

        // Test 8a: Failed login does NOT trigger navigation
        val errorJson = """{"success":false,"message":"Unauthorized"}"""
        fakeApiService.loginHandler = {
            val response = Response.error<LoginData>(
                401,
                errorJson.toResponseBody("application/json".toMediaType())
            )
            throw HttpException(response)
        }

        viewModel.submitLogin("bad@smamove.com", "BadPass")
        advanceUntilIdle()

        if (viewModel.uiState.value.isSuccess) {
            onNavigateSuccess(viewModel.uiState.value.user?.role ?: "")
        }
        assertNull("Callback must not fire on failure", navigatedToRole)

        // Test 8b: Successful login triggers navigation exactly once
        val validUser = UserData(
            id = 12,
            fullName = "Marcus Vance",
            email = "marcus@smamove.com",
            role = "caregiver",
            accountStatus = "active"
        )
        val validLogin = LoginData(
            accessToken = "tok_12",
            refreshToken = "ref_12",
            user = validUser
        )

        fakeApiService.loginHandler = {
            ApiResponse(
                success = true,
                message = "Authenticated",
                data = validLogin
            )
        }

        viewModel.submitLogin("marcus@smamove.com", "Password@123")
        advanceUntilIdle()

        if (viewModel.uiState.value.isSuccess) {
            onNavigateSuccess(viewModel.uiState.value.user?.role ?: "")
        }
        assertEquals("caregiver", navigatedToRole)
    }

    // =========================================================================
    // 9. Loading State Emission
    // =========================================================================

    @Test
    fun login_loadingState_isExposedDuringRequest() = runTest(testDispatcher) {
        val testUser = UserData(
            id = 42,
            fullName = "Eleanor Vance",
            email = "eleanor@smamove.com",
            role = "patient",
            accountStatus = "active"
        )
        val loginData = LoginData(
            accessToken = "token_eleanor_123",
            refreshToken = "refresh_eleanor_456",
            user = testUser
        )

        fakeApiService.loginHandler = {
            ApiResponse(
                success = true,
                message = "Authentication successful.",
                data = loginData
            )
        }

        assertFalse(viewModel.uiState.value.isLoading)

        viewModel.submitLogin("eleanor@smamove.com", "Password@123")
        assertTrue("isLoading must be true immediately upon submission", viewModel.uiState.value.isLoading)

        advanceUntilIdle()
        assertFalse("isLoading must reset to false upon completion", viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.isSuccess)
    }

    // =========================================================================
    // 10. Clear Error Resets State
    // =========================================================================

    @Test
    fun clearError_resetsErrorState() = runTest(testDispatcher) {
        val errorJson = """{"success":false,"message":"Some error"}"""
        fakeApiService.loginHandler = {
            val response = Response.error<LoginData>(
                400,
                errorJson.toResponseBody("application/json".toMediaType())
            )
            throw HttpException(response)
        }

        viewModel.submitLogin("test@smamove.com", "Pass")
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.error)

        viewModel.clearError()
        assertNull(viewModel.uiState.value.error)
    }

    // =========================================================================
    // 11. Caregiver Registration & Email Verification Tests
    // =========================================================================

    @Test
    fun signup_caregiverRole_successUpdatesStateWithCaregiverUser() = runTest(testDispatcher) {
        val caregiverUser = UserData(
            id = 99,
            fullName = "Marcus Caregiver",
            email = "caregiver@smamove.com",
            role = "caregiver",
            accountStatus = "pending"
        )

        fakeApiService.signupHandler = {
            ApiResponse(success = true, message = "Registration successful", data = caregiverUser)
        }

        viewModel.submitSignup(
            fullName = "Marcus Caregiver",
            email = "caregiver@smamove.com",
            pass = "SecurePass123!",
            role = "caregiver"
        )
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isSuccess)
        assertEquals("caregiver", viewModel.uiState.value.user?.role)
        assertEquals("pending", viewModel.uiState.value.user?.accountStatus)
    }

    @Test
    fun verifyEmail_success_updatesStateToSuccess() = runTest(testDispatcher) {
        fakeApiService.verifyEmailHandler = {
            ApiResponse(success = true, message = "Account successfully verified.", data = Unit)
        }

        viewModel.submitEmailVerification("caregiver@smamove.com", "123456")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isSuccess)
        assertNull(viewModel.uiState.value.error)
        assertEquals(1, fakeApiService.verifyEmailCallCount)
    }

    @Test
    fun verifyEmail_emptyInputs_setsValidationErrorWithoutCallingApi() = runTest(testDispatcher) {
        viewModel.submitEmailVerification("", "")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSuccess)
        assertNotNull(viewModel.uiState.value.error)
        assertEquals(0, fakeApiService.verifyEmailCallCount)
    }

    @Test
    fun verifyEmail_apiError_updatesErrorState() = runTest(testDispatcher) {
        val errorJson = """{"success":false,"message":"Invalid or expired verification code."}"""
        fakeApiService.verifyEmailHandler = {
            val response = Response.error<Unit>(
                400,
                errorJson.toResponseBody("application/json".toMediaType())
            )
            throw HttpException(response)
        }

        viewModel.submitEmailVerification("caregiver@smamove.com", "999999")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSuccess)
        assertEquals("Invalid or expired verification code.", viewModel.uiState.value.error)
    }

    // =========================================================================
    // Fake ApiService Implementation for In-Memory Unit Testing
    // =========================================================================

    private class FakeApiService : ApiService {
        override suspend fun checkHealth(): ApiResponse<HealthCheckData> =
            ApiResponse(success = true, message = "OK", data = HealthCheckData())

        var loginHandler: (suspend (LoginRequest) -> ApiResponse<LoginData>)? = null
        var signupHandler: (suspend (SignupRequest) -> ApiResponse<UserData>)? = null
        var verifyEmailHandler: (suspend (VerifyEmailRequest) -> ApiResponse<Unit>)? = null
        var getCurrentUserHandler: (suspend () -> ApiResponse<UserData>)? = null
        var logoutHandler: (suspend () -> ApiResponse<Unit>)? = null

        var loginCallCount = 0
        var signupCallCount = 0
        var verifyEmailCallCount = 0

        override suspend fun login(request: LoginRequest): ApiResponse<LoginData> {
            loginCallCount++
            return loginHandler?.invoke(request) ?: throw IllegalStateException("loginHandler not set")
        }

        override suspend fun signup(request: SignupRequest): ApiResponse<UserData> {
            signupCallCount++
            return signupHandler?.invoke(request) ?: throw IllegalStateException("signupHandler not set")
        }

        override suspend fun verifyEmail(request: VerifyEmailRequest): ApiResponse<Unit> {
            verifyEmailCallCount++
            return verifyEmailHandler?.invoke(request) ?: ApiResponse(success = true, message = "Verified", data = Unit)
        }

        override suspend fun getCurrentUser(): ApiResponse<UserData> {
            return getCurrentUserHandler?.invoke() ?: throw IllegalStateException("getCurrentUserHandler not set")
        }

        override suspend fun logout(): ApiResponse<Unit> {
            return logoutHandler?.invoke() ?: ApiResponse(success = true, message = "Logged out")
        }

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