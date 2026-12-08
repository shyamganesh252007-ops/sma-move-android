package com.smamove.android.feature.auth

import com.smamove.android.core.network.ApiClient
import com.smamove.android.core.network.ApiResponse
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.*
import com.smamove.android.core.security.InMemoryTokenStorage
import com.smamove.android.feature.profile.ProfileUiState
import com.smamove.android.feature.profile.ProfileViewModel
import com.smamove.android.navigation.SessionExpiryHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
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

/**
 * Rigorous architectural test suite validating all 10 core session management scenarios:
 *
 * 1. Successful login clears obsolete session-expiry state.
 * 2. Successful login fetches current user's profile.
 * 3. Profile displays real authenticated user information.
 * 4. Invalid credentials do not clear genuine session error.
 * 5. Genuine 401 triggers session expiry.
 * 6. Delayed 401 from old session does not expire new session (epoch/generation ID verification).
 * 7. Token persistence works across app restart.
 * 8. Profile cache invalidated when user changes.
 * 9. Network errors do not get classified as session expiry.
 * 10. Logout clears authenticated session.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionManagementArchitectureTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var fakeApiService: ArchitectureFakeApiService
    private lateinit var repository: AuthRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        SessionExpiryHandler.resetForTesting()
        tokenStorage = InMemoryTokenStorage()
        fakeApiService = ArchitectureFakeApiService()
        repository = AuthRepository(fakeApiService, tokenStorage)
    }

    @After
    fun tearDown() {
        SessionExpiryHandler.resetForTesting()
        Dispatchers.resetMain()
    }

    // =========================================================================
    // Scenario 1: Successful login clears obsolete session-expiry state
    // =========================================================================

    @Test
    fun scenario1_successfulLogin_clearsObsoleteSessionExpiryState() = runTest(testDispatcher) {
        // Arrange: Stale session expiry event exists in the handler
        SessionExpiryHandler.notifySessionExpired()
        val oldEpoch = SessionExpiryHandler.currentEpoch()

        fakeApiService.loginHandler = {
            ApiResponse(
                success = true,
                message = "Authenticated",
                data = LoginData(
                    accessToken = "token_session_new",
                    user = createTestUser(id = 1, name = "Aarav Sharma", email = "aarav@smamove.in", role = "patient")
                )
            )
        }

        // Act: User successfully signs in
        val loginResult = repository.login("aarav@smamove.in", "password123")

        // Assert
        assertTrue("Login must succeed", loginResult.isSuccess)
        val newEpoch = SessionExpiryHandler.currentEpoch()
        assertTrue("Session generation epoch must advance on login", newEpoch > oldEpoch)

        // Stale expiry event from old session must not be present in the newly established session
        val obsoleteEvent = withTimeoutOrNull(50) {
            SessionExpiryHandler.expiryEvents.firstOrNull()
        }
        assertNull("Obsolete expiry event must be cleared", obsoleteEvent)
    }

    // =========================================================================
    // Scenario 2: Successful login fetches current user's profile
    // =========================================================================

    @Test
    fun scenario2_successfulLogin_fetchesCurrentUserProfile() = runTest(testDispatcher) {
        val testUser = createTestUser(id = 42, name = "Vikram Malhotra", email = "vikram@smamove.in", role = "patient")

        fakeApiService.getCurrentUserHandler = {
            ApiResponse(success = true, message = "Profile retrieved", data = testUser)
        }

        fakeApiService.loginHandler = {
            ApiResponse(
                success = true,
                message = "Authenticated",
                data = LoginData(accessToken = "valid_token_42", user = testUser)
            )
        }

        // Initialize ProfileViewModel in unauthenticated state
        val profileViewModel = ProfileViewModel(repository, testDispatcher)
        advanceUntilIdle()
        assertTrue("Initially unauthenticated profile state must be Empty", profileViewModel.uiState.value is ProfileUiState.Empty)

        // Act: Log in
        val loginResult = repository.login("vikram@smamove.in", "password123")
        assertTrue(loginResult.isSuccess)
        advanceUntilIdle()

        // Assert: ProfileViewModel automatically loads the profile
        val profileState = profileViewModel.uiState.value
        assertTrue("Profile state must transition to Success upon login", profileState is ProfileUiState.Success)
        val successState = profileState as ProfileUiState.Success
        assertEquals("Vikram Malhotra", successState.user.fullName)
        assertEquals("vikram@smamove.in", successState.user.email)
    }

    // =========================================================================
    // Scenario 3: Profile displays real authenticated user information
    // =========================================================================

    @Test
    fun scenario3_profileDisplaysRealAuthenticatedUserInformation() = runTest(testDispatcher) {
        tokenStorage.saveTokens("token_test_real", "refresh_test_real")

        val patientDetails = buildJsonObject {
            put("preferred_language", "Tamil")
            put("date_of_birth", "1998-09-21")
            put("emergency_contact_name", "Kavitha R")
            put("emergency_contact_phone", "+91 91234 56789")
        }

        val authoritativeUser = UserData(
            id = 55,
            fullName = "Ananya Raman",
            email = "ananya.raman@smamove.in",
            role = "patient",
            accountStatus = "active",
            rawProfile = patientDetails
        )

        fakeApiService.getCurrentUserHandler = {
            ApiResponse(success = true, message = "OK", data = authoritativeUser)
        }

        val profileViewModel = ProfileViewModel(repository, testDispatcher)
        advanceUntilIdle()

        val state = profileViewModel.uiState.value
        assertTrue("Profile must be in Success state", state is ProfileUiState.Success)
        val success = state as ProfileUiState.Success

        // Verify that only authoritative real data is displayed without placeholder values
        assertEquals(55, success.user.id)
        assertEquals("Ananya Raman", success.user.fullName)
        assertEquals("ananya.raman@smamove.in", success.user.email)
        assertEquals("patient", success.user.role)
        assertFalse("Profile has patient details, must not be marked empty", success.isProfileEmpty)

        val profile = success.user.patientProfile
        assertNotNull(profile)
        assertEquals("Tamil", profile?.preferredLanguage)
        assertEquals("1998-09-21", profile?.dateOfBirth)
        assertEquals("Kavitha R", profile?.emergencyContactName)
        assertEquals("+91 91234 56789", profile?.emergencyContactPhone)
    }

    // =========================================================================
    // Scenario 4: Invalid credentials do not clear genuine session error
    // =========================================================================

    @Test
    fun scenario4_invalidCredentials_doNotClearGenuineSessionError() = runTest(testDispatcher) {
        val initialEpoch = SessionExpiryHandler.currentEpoch()

        fakeApiService.loginHandler = {
            val errorBody = """{"success":false,"message":"Invalid credentials."}"""
            val response = Response.error<LoginData>(
                401,
                errorBody.toResponseBody("application/json".toMediaType())
            )
            throw HttpException(response)
        }

        // Act: Attempt login with invalid credentials
        val result = repository.login("wrong@smamove.in", "badpass")

        // Assert
        assertTrue("Login must fail", result.isError)
        val currentEpoch = SessionExpiryHandler.currentEpoch()
        assertEquals("Failed login attempt must not advance session generation epoch", initialEpoch, currentEpoch)
        assertFalse("No tokens must be created on failed login", tokenStorage.hasValidToken())
    }

    // =========================================================================
    // Scenario 5: Genuine 401 triggers session expiry
    // =========================================================================

    @Test
    fun scenario5_genuine401_triggersSessionExpiry() = runTest(testDispatcher) {
        tokenStorage.saveTokens("expired_access_token", "expired_refresh_token")
        tokenStorage.saveUserSession(10, "active@smamove.in", "patient", "Active Patient")

        fakeApiService.getCurrentUserHandler = {
            val errorBody = """{"success":false,"message":"Invalid, expired, or revoked authentication token."}"""
            val response = Response.error<UserData>(
                401,
                errorBody.toResponseBody("application/json".toMediaType())
            )
            throw HttpException(response)
        }

        var expiryEventReceived = false
        val job = launch {
            SessionExpiryHandler.expiryEvents.first()
            expiryEventReceived = true
        }

        val profileViewModel = ProfileViewModel(repository, testDispatcher)
        advanceUntilIdle()

        // Assert
        assertTrue("Session expiry event must be broadcast on genuine 401", expiryEventReceived)
        assertFalse("Tokens must be cleared from storage upon genuine 401", tokenStorage.hasValidToken())

        val state = profileViewModel.uiState.value
        assertTrue("ProfileUiState must transition to Error", state is ProfileUiState.Error)
        val errorState = state as ProfileUiState.Error
        assertTrue("isSessionExpired must be true on 401", errorState.isSessionExpired)
        assertTrue("Message must indicate session expiration", errorState.message.contains("session has expired", ignoreCase = true))

        job.cancel()
    }

    // =========================================================================
    // Scenario 6: Delayed 401 from old session does not expire new session
    // =========================================================================

    @Test
    fun scenario6_delayed401FromOldSession_doesNotExpireNewSession() = runTest(testDispatcher) {
        // Arrange: Session 1 is active (Epoch 1)
        tokenStorage.saveTokens("session_1_token", "session_1_refresh")
        val session1Epoch = SessionExpiryHandler.currentEpoch()

        val profileViewModel = ProfileViewModel(repository, testDispatcher)

        // Act: User signs in to establish Session 2 (Epoch 2)
        fakeApiService.loginHandler = {
            ApiResponse(
                success = true,
                message = "Authenticated as Session 2",
                data = LoginData(
                    accessToken = "session_2_token",
                    user = createTestUser(id = 88, name = "Dr. Priya Nair", email = "priya@smamove.in", role = "professional")
                )
            )
        }

        val loginResult = repository.login("priya@smamove.in", "secure_password")
        assertTrue("Login for Session 2 must succeed", loginResult.isSuccess)
        val session2Epoch = SessionExpiryHandler.currentEpoch()
        assertTrue("Session 2 epoch must be newer than Session 1", session2Epoch > session1Epoch)

        // Simulate a delayed 401 response from Session 1 arriving now
        val wasAccepted = SessionExpiryHandler.notifySessionExpired(session1Epoch)
        assertFalse("Delayed 401 with stale epoch must be rejected by SessionExpiryHandler", wasAccepted)

        // Verify Session 2 tokens remain completely untouched
        assertTrue("Session 2 tokens must remain valid and not cleared by stale 401", tokenStorage.hasValidToken())
        assertEquals("session_2_token", tokenStorage.getAccessToken())
    }

    // =========================================================================
    // Scenario 7: Token persistence works across app restart
    // =========================================================================

    @Test
    fun scenario7_tokenPersistence_worksAcrossAppRestart() = runTest(testDispatcher) {
        // Arrange: Save tokens in storage before "restart"
        tokenStorage.saveTokens("persisted_access_token", "persisted_refresh_token")
        tokenStorage.saveUserSession(99, "restart@smamove.in", "patient", "Restart User")

        // Act: Simulate app restart by instantiating fresh repository and restoration manager
        val freshRepository = AuthRepository(fakeApiService, tokenStorage)

        fakeApiService.getCurrentUserHandler = {
            ApiResponse(
                success = true,
                message = "Restored",
                data = createTestUser(id = 99, name = "Restart User", email = "restart@smamove.in", role = "patient")
            )
        }

        // Assert
        assertTrue("Token must persist across restart", freshRepository.hasValidToken())
        assertEquals("persisted_access_token", freshRepository.getAccessToken())
        assertEquals(99, freshRepository.getUserId())

        val restoreResult = freshRepository.restoreSession()
        assertTrue("Session restoration must succeed with persisted token", restoreResult.isSuccess)
        val restoredUser = (restoreResult as NetworkResult.Success).data
        assertEquals("Restart User", restoredUser.fullName)
    }

    // =========================================================================
    // Scenario 8: Profile cache invalidated when user changes
    // =========================================================================

    @Test
    fun scenario8_profileCacheInvalidated_whenUserChanges() = runTest(testDispatcher) {
        val userA = createTestUser(id = 1, name = "Patient Alpha", email = "alpha@smamove.in", role = "patient")
        val userB = createTestUser(id = 2, name = "Patient Beta", email = "beta@smamove.in", role = "patient")

        // Setup User A
        tokenStorage.saveTokens("token_user_a", "refresh_user_a")
        fakeApiService.getCurrentUserHandler = {
            ApiResponse(success = true, data = userA)
        }

        val profileViewModel = ProfileViewModel(repository, testDispatcher)
        advanceUntilIdle()

        val stateA = profileViewModel.uiState.value
        assertTrue(stateA is ProfileUiState.Success)
        assertEquals("Patient Alpha", (stateA as ProfileUiState.Success).user.fullName)

        // Act: User B logs in
        fakeApiService.loginHandler = {
            ApiResponse(
                success = true,
                data = LoginData(accessToken = "token_user_b", user = userB)
            )
        }
        fakeApiService.getCurrentUserHandler = {
            ApiResponse(success = true, data = userB)
        }

        repository.login("beta@smamove.in", "secret")
        advanceUntilIdle()

        // Assert: Cache was invalidated and User B's profile is now displayed
        val stateB = profileViewModel.uiState.value
        assertTrue("State must be Success for User B", stateB is ProfileUiState.Success)
        val successB = stateB as ProfileUiState.Success
        assertEquals("Patient Beta", successB.user.fullName)
        assertEquals("beta@smamove.in", successB.user.email)
    }

    // =========================================================================
    // Scenario 9: Network errors do not get classified as session expiry
    // =========================================================================

    @Test
    fun scenario9_networkErrors_doNotGetClassifiedAsSessionExpiry() = runTest(testDispatcher) {
        tokenStorage.saveTokens("valid_token", "valid_refresh")

        fakeApiService.getCurrentUserHandler = {
            throw IOException("SocketTimeoutException: Connection to care server timed out.")
        }

        var sessionExpiryTriggered = false
        val job = launch {
            SessionExpiryHandler.expiryEvents.first()
            sessionExpiryTriggered = true
        }

        val profileViewModel = ProfileViewModel(repository, testDispatcher)
        advanceUntilIdle()

        // Assert
        assertFalse("Session expiry must NOT be triggered for network IO errors", sessionExpiryTriggered)
        assertTrue("Tokens must remain intact during temporary network drops", tokenStorage.hasValidToken())

        val state = profileViewModel.uiState.value
        assertTrue("State must be Error", state is ProfileUiState.Error)
        val errorState = state as ProfileUiState.Error
        assertFalse("isSessionExpired must be false for network timeout", errorState.isSessionExpired)
        assertTrue("Message should explain network drop", errorState.message.contains("timed out") || errorState.message.contains("connection"))

        job.cancel()
    }

    // =========================================================================
    // Scenario 10: Logout clears authenticated session
    // =========================================================================

    @Test
    fun scenario10_logout_clearsAuthenticatedSession() = runTest(testDispatcher) {
        tokenStorage.saveTokens("token_to_logout", "refresh_to_logout")
        tokenStorage.saveUserSession(77, "logout@smamove.in", "patient", "Logged In User")

        fakeApiService.logoutHandler = {
            ApiResponse(success = true, message = "Successfully logged out")
        }

        val profileViewModel = ProfileViewModel(repository, testDispatcher)
        advanceUntilIdle()

        val initialEpoch = SessionExpiryHandler.currentEpoch()

        // Act: Logout
        val logoutResult = repository.logout()

        // Assert
        assertTrue("Logout must succeed", logoutResult.isSuccess)
        assertFalse("Tokens must be cleared on logout", tokenStorage.hasValidToken())
        assertNull("Access token must be null", tokenStorage.getAccessToken())
        assertNull("User ID must be cleared", tokenStorage.getUserId())
        assertTrue("Session epoch must advance on logout to prevent stale callbacks", SessionExpiryHandler.currentEpoch() > initialEpoch)

        advanceUntilIdle()
        val postLogoutState = profileViewModel.uiState.value
        assertTrue("ProfileUiState must transition to Empty/Unauthenticated, not session expired error", postLogoutState is ProfileUiState.Empty)
    }

    // =========================================================================
    // Scenario 6B: OkHttp AuthInterceptor filters delayed 401 from old session
    // =========================================================================

    @Test
    fun scenario6B_authInterceptor_delayed401DoesNotWipeNewSession() = runTest {
        val server = MockWebServer()
        server.start()

        try {
            tokenStorage.saveTokens("token_session_1", "refresh_session_1")

            var sessionExpiryCount = 0
            val okHttpClient = ApiClient.createOkHttpClient(
                tokenStorage = tokenStorage,
                onSessionExpired = { sessionExpiryCount++ },
                enableDebugLogging = false
            )

            // Start a new session in the application (Session 2)
            SessionExpiryHandler.startNewSession()
            tokenStorage.saveTokens("token_session_2", "refresh_session_2")

            // Simulate server returning 401 for an old request
            server.enqueue(
                MockResponse()
                    .setResponseCode(401)
                    .setHeader("Content-Type", "application/json")
                    .setBody("""{"success":false,"message":"Session expired."}""")
            )

            val request = okhttp3.Request.Builder()
                .url(server.url("/api/careplan/tasks.php"))
                .header("Authorization", "Bearer token_session_1") // Old token sent
                .build()

            val response = okHttpClient.newCall(request).execute()
            assertEquals(401, response.code)

            // Assert: AuthInterceptor must NOT clear Session 2's tokens because the token in the request was old
            assertTrue("Session 2 tokens must remain intact", tokenStorage.hasValidToken())
            assertEquals("token_session_2", tokenStorage.getAccessToken())
            assertEquals("Stale 401 must not trigger session expiry callback", 0, sessionExpiryCount)
        } finally {
            server.shutdown()
        }
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private fun createTestUser(id: Int, name: String, email: String, role: String): UserData {
        return UserData(
            id = id,
            fullName = name,
            email = email,
            role = role,
            accountStatus = "active"
        )
    }

    private class ArchitectureFakeApiService : ApiService {
        override suspend fun checkHealth(): ApiResponse<HealthCheckData> =
            ApiResponse(success = true, message = "OK", data = HealthCheckData())

        var loginHandler: (suspend (LoginRequest) -> ApiResponse<LoginData>)? = null
        var signupHandler: (suspend (SignupRequest) -> ApiResponse<UserData>)? = null
        var getCurrentUserHandler: (suspend () -> ApiResponse<UserData>)? = null
        var logoutHandler: (suspend () -> ApiResponse<Unit>)? = null

        override suspend fun login(request: LoginRequest): ApiResponse<LoginData> {
            return loginHandler?.invoke(request) ?: throw IllegalStateException("loginHandler not set")
        }

        override suspend fun signup(request: SignupRequest): ApiResponse<UserData> {
            return signupHandler?.invoke(request) ?: throw IllegalStateException("signupHandler not set")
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
        override suspend fun getMoveTrackSessions(patientId: Long?, limit: Int): ApiResponse<MoveTrackSessionsListData> = TODO()
        override suspend fun getMoveTrackSessionDetails(sessionUuid: String, patientId: Long?): ApiResponse<MoveTrackSessionData> = TODO()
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
