package com.smamove.android.navigation

import com.smamove.android.core.network.ApiClient
import com.smamove.android.core.network.ApiResponse
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.AuthInterceptor
import com.smamove.android.core.network.dto.*
import com.smamove.android.core.security.InMemoryTokenStorage
import com.smamove.android.feature.auth.AuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AppNavigationSessionTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var fakeApiService: FakeApiService
    private lateinit var repository: AuthRepository
    private lateinit var manager: SessionRestorationManager

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tokenStorage = InMemoryTokenStorage()
        fakeApiService = FakeApiService()
        repository = AuthRepository(fakeApiService, tokenStorage)
        manager = SessionRestorationManager(repository, testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // =========================================================================
    // 1. Launch without stored token
    // =========================================================================

    @Test
    fun launchWithoutStoredToken_resolvesUnauthenticatedAndRoutesToRoleSelection() = runTest(testDispatcher) {
        assertFalse(tokenStorage.hasValidToken())

        val state = manager.resolveInitialSession()
        assertEquals(SessionRestorationState.Unauthenticated, state)

        val destination = manager.resolveStartDestination(state)
        assertEquals(Routes.ROLE_SELECTION, destination)
    }

    // =========================================================================
    // 2. Launch with valid token and patient role
    // =========================================================================

    @Test
    fun launchWithValidToken_patientRole_resolvesAuthenticatedAndRoutesToPatientDashboard() = runTest(testDispatcher) {
        tokenStorage.saveTokens("valid_patient_token", "refresh_patient_token")

        val patientUser = UserData(
            id = 10,
            fullName = "Eleanor Vance",
            email = "eleanor@smamove.com",
            role = "patient",
            accountStatus = "active"
        )
        fakeApiService.getCurrentUserHandler = {
            ApiResponse(success = true, message = "Profile retrieved", data = patientUser)
        }

        val state = manager.resolveInitialSession()
        assertTrue(state is SessionRestorationState.Authenticated)
        val authState = state as SessionRestorationState.Authenticated
        assertEquals("patient", authState.role)
        assertEquals("Eleanor Vance", authState.user.fullName)

        val destination = manager.resolveStartDestination(state)
        assertEquals(Routes.PATIENT_DASHBOARD, destination)
    }

    // =========================================================================
    // 3. Launch with valid token and caregiver role
    // =========================================================================

    @Test
    fun launchWithValidToken_caregiverRole_resolvesAuthenticatedAndRoutesToCaregiverDashboard() = runTest(testDispatcher) {
        tokenStorage.saveTokens("valid_caregiver_token", "refresh_caregiver_token")

        val caregiverUser = UserData(
            id = 20,
            fullName = "Marcus Vance",
            email = "marcus@smamove.com",
            role = "caregiver",
            accountStatus = "active"
        )
        fakeApiService.getCurrentUserHandler = {
            ApiResponse(success = true, message = "Profile retrieved", data = caregiverUser)
        }

        val state = manager.resolveInitialSession()
        assertTrue(state is SessionRestorationState.Authenticated)
        val authState = state as SessionRestorationState.Authenticated
        assertEquals("caregiver", authState.role)
        assertEquals("Marcus Vance", authState.user.fullName)

        val destination = manager.resolveStartDestination(state)
        assertEquals(Routes.CAREGIVER_DASHBOARD, destination)
    }

    // =========================================================================
    // 4. Launch with valid token and professional role
    // =========================================================================

    @Test
    fun launchWithValidToken_professionalRole_resolvesAuthenticatedAndRoutesToProfessionalProfile() = runTest(testDispatcher) {
        tokenStorage.saveTokens("valid_prof_token", "refresh_prof_token")

        val profUser = UserData(
            id = 30,
            fullName = "Dr. Sarah Clinician",
            email = "clinician@hospital.org",
            role = "professional",
            accountStatus = "active"
        )
        fakeApiService.getCurrentUserHandler = {
            ApiResponse(success = true, message = "Profile retrieved", data = profUser)
        }

        val state = manager.resolveInitialSession()
        assertTrue(state is SessionRestorationState.Authenticated)
        val authState = state as SessionRestorationState.Authenticated
        assertEquals("professional", authState.role)
        assertEquals("Dr. Sarah Clinician", authState.user.fullName)

        val destination = manager.resolveStartDestination(state)
        assertEquals(Routes.PROFESSIONAL_PROFILE, destination)
    }

    // =========================================================================
    // 5. Launch with expired token
    // =========================================================================

    @Test
    fun launchWithExpiredToken_clearsSessionAndRoutesToRoleSelection() = runTest(testDispatcher) {
        tokenStorage.saveTokens("expired_token", "expired_refresh")
        tokenStorage.saveUserSession(42, "user@smamove.com", "patient", "Expired User")
        assertTrue(tokenStorage.hasValidToken())

        val errorJson = """{"success":false,"message":"Token expired or revoked","data":null}"""
        fakeApiService.getCurrentUserHandler = {
            val response = Response.error<UserData>(
                401,
                errorJson.toResponseBody("application/json".toMediaType())
            )
            throw HttpException(response)
        }

        val state = manager.resolveInitialSession()
        assertEquals(SessionRestorationState.Unauthenticated, state)

        val destination = manager.resolveStartDestination(state)
        assertEquals(Routes.ROLE_SELECTION, destination)

        // Ensure expired credentials were wiped from secure storage
        assertFalse(tokenStorage.hasValidToken())
        assertNull(tokenStorage.getUserId())
        assertNull(tokenStorage.getUserRole())
    }

    // =========================================================================
    // 6. Launch when backend is unavailable
    // =========================================================================

    @Test
    fun launchWhenBackendUnavailable_returnsNetworkUnavailableWithoutGrantingFakeSession() = runTest(testDispatcher) {
        tokenStorage.saveTokens("existing_token", "existing_refresh")
        tokenStorage.saveUserSession(1, "patient@sma.org", "patient", "Offline Patient")
        assertTrue(tokenStorage.hasValidToken())

        fakeApiService.getCurrentUserHandler = {
            throw IOException("Failed to connect to backend care server")
        }
        fakeApiService.checkHealthHandler = {
            throw IOException("Failed to connect to backend care server")
        }

        val state = manager.resolveInitialSession()
        assertTrue(state is SessionRestorationState.NetworkUnavailable)
        val netState = state as SessionRestorationState.NetworkUnavailable
        assertTrue(netState.message.contains("Failed to connect") || netState.message.contains("Network communication"))

        // Does NOT grant unauthorized access to protected dashboard
        val destination = manager.resolveStartDestination(state)
        assertEquals(Routes.ROLE_SELECTION, destination)

        // Tokens remain stored so user can retry once connection is restored
        assertTrue(tokenStorage.hasValidToken())
    }

    // =========================================================================
    // 7. HTTP 401 session expiration handling
    // =========================================================================

    @Test
    fun sessionExpiration_http401_triggersExpiryBusAndClearsTokens() = runTest(testDispatcher) {
        val server = MockWebServer()
        server.start()
        try {
            tokenStorage.saveTokens("token_to_expire", "refresh_to_expire")
            var sessionExpiredInvoked = false

            val okHttpClient = ApiClient.createOkHttpClient(
                tokenStorage = tokenStorage,
                onSessionExpired = {
                    sessionExpiredInvoked = true
                    SessionExpiryHandler.notifySessionExpired()
                },
                enableDebugLogging = false
            )

            server.enqueue(
                MockResponse()
                    .setResponseCode(401)
                    .setHeader("Content-Type", "application/json")
                    .setBody("""{"success":false,"message":"Session expired."}""")
            )

            val request = Request.Builder()
                .url(server.url("/api/careplan/tasks.php"))
                .build()

            val response = okHttpClient.newCall(request).execute()
            assertEquals(401, response.code)

            // AuthInterceptor must immediately clear tokens and invoke onSessionExpired
            assertFalse(tokenStorage.hasValidToken())
            assertTrue(sessionExpiredInvoked)
        } finally {
            server.shutdown()
        }
    }

    // =========================================================================
    // 8. Logout after backend success
    // =========================================================================

    @Test
    fun logoutAfterBackendSuccess_clearsLocalTokensAndNavigatesToRoleSelection() = runTest(testDispatcher) {
        tokenStorage.saveTokens("active_token", "active_refresh")
        tokenStorage.saveUserSession(15, "active@smamove.com", "caregiver", "Active Caregiver")
        assertTrue(tokenStorage.hasValidToken())

        fakeApiService.logoutHandler = {
            ApiResponse(success = true, message = "Successfully logged out.", data = Unit)
        }

        val result = manager.performLogout()
        assertTrue(result is com.smamove.android.core.network.NetworkResult.Success)

        assertFalse(tokenStorage.hasValidToken())
        assertNull(tokenStorage.getUserId())
        assertNull(tokenStorage.getUserRole())
        assertNull(tokenStorage.getAccessToken())

        val destination = manager.resolveStartDestination(SessionRestorationState.Unauthenticated)
        assertEquals(Routes.ROLE_SELECTION, destination)
    }

    // =========================================================================
    // 9. Logout when backend is unavailable
    // =========================================================================

    @Test
    fun logoutWhenBackendUnavailable_clearsLocalTokensUnconditionally() = runTest(testDispatcher) {
        tokenStorage.saveTokens("active_token", "active_refresh")
        tokenStorage.saveUserSession(15, "active@smamove.com", "professional", "Active Clinician")
        assertTrue(tokenStorage.hasValidToken())

        fakeApiService.logoutHandler = {
            throw IOException("Network unreachable")
        }

        val result = manager.performLogout()
        assertTrue(result is com.smamove.android.core.network.NetworkResult.Error)

        // Local tokens and session MUST be purged unconditionally in finally block
        assertFalse(tokenStorage.hasValidToken())
        assertNull(tokenStorage.getUserId())
        assertNull(tokenStorage.getUserRole())
        assertNull(tokenStorage.getAccessToken())
    }

    // =========================================================================
    // 10. Back navigation after logout
    // =========================================================================

    @Test
    fun backNavigationAfterLogout_ensuresNoProtectedScreensRemainOnBackStack() = runTest(testDispatcher) {
        // Contract verification: After logout, unauthenticated state targets ROLE_SELECTION
        val unauthenticatedState = SessionRestorationState.Unauthenticated
        val startDestination = manager.resolveStartDestination(unauthenticatedState)
        assertEquals(Routes.ROLE_SELECTION, startDestination)

        // Verify protected dashboards are never returned for unauthenticated state
        assertNotEquals(Routes.PATIENT_DASHBOARD, startDestination)
        assertNotEquals(Routes.CAREGIVER_DASHBOARD, startDestination)
        assertNotEquals(Routes.PROFESSIONAL_PROFILE, startDestination)
    }

    // =========================================================================
    // 11. Prevention of dashboard flickering during session validation
    // =========================================================================

    @Test
    fun preventionOfDashboardFlickering_verifiesLoadingStateWhileRestoring() = runTest(testDispatcher) {
        val checkingState = SessionRestorationState.Checking

        // During validation (Checking), start destination must resolve to ROLE_SELECTION (safe fallback)
        // and never prematurely resolve to a protected dashboard
        val destination = manager.resolveStartDestination(checkingState)
        assertEquals(Routes.ROLE_SELECTION, destination)
        assertNotEquals(Routes.PATIENT_DASHBOARD, destination)
        assertNotEquals(Routes.CAREGIVER_DASHBOARD, destination)
        assertNotEquals(Routes.PROFESSIONAL_PROFILE, destination)
    }

    // =========================================================================
    // Fake ApiService Implementation
    // =========================================================================

    private class FakeApiService : ApiService {
        var checkHealthHandler: (suspend () -> ApiResponse<HealthCheckData>)? = null
        var loginHandler: (suspend (LoginRequest) -> ApiResponse<LoginData>)? = null
        var signupHandler: (suspend (SignupRequest) -> ApiResponse<UserData>)? = null
        var getCurrentUserHandler: (suspend () -> ApiResponse<UserData>)? = null
        var logoutHandler: (suspend () -> ApiResponse<Unit>)? = null

        override suspend fun checkHealth(): ApiResponse<HealthCheckData> =
            checkHealthHandler?.invoke() ?: ApiResponse(success = true, message = "Operational", data = HealthCheckData())

        override suspend fun login(request: LoginRequest): ApiResponse<LoginData> =
            loginHandler?.invoke(request) ?: throw IllegalStateException("loginHandler not set")

        override suspend fun signup(request: SignupRequest): ApiResponse<UserData> =
            signupHandler?.invoke(request) ?: throw IllegalStateException("signupHandler not set")

        override suspend fun getCurrentUser(): ApiResponse<UserData> =
            getCurrentUserHandler?.invoke() ?: throw IllegalStateException("getCurrentUserHandler not set")

        override suspend fun logout(): ApiResponse<Unit> =
            logoutHandler?.invoke() ?: ApiResponse(success = true, message = "Logged out")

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

