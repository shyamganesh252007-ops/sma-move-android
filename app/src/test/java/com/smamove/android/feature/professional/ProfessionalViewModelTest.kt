package com.smamove.android.feature.professional

import com.smamove.android.core.network.ApiResponse
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.dto.*
import com.smamove.android.core.security.InMemoryTokenStorage
import com.smamove.android.feature.auth.AuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfessionalViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var fakeApiService: FakeApiService
    private lateinit var professionalRepository: ProfessionalRepository
    private lateinit var authRepository: AuthRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tokenStorage = InMemoryTokenStorage()
        tokenStorage.saveTokens("test_token", "test_refresh")
        fakeApiService = FakeApiService()
        professionalRepository = ProfessionalRepository(fakeApiService, tokenStorage, testDispatcher)
        authRepository = AuthRepository(fakeApiService, tokenStorage)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initialization loads verification status and authenticated profile`() = runTest(testDispatcher) {
        fakeApiService.currentUserHandler = {
            ApiResponse(
                success = true,
                message = "Current user retrieved.",
                data = UserData(
                    id = 12,
                    fullName = "Dr. Genuine Specialist",
                    email = "specialist@hospital.org",
                    role = "professional",
                    accountStatus = "active"
                )
            )
        }

        fakeApiService.statusHandler = {
            ApiResponse(
                success = true,
                message = "Status retrieved.",
                data = ProfessionalVerificationStatusData(
                    verificationStatus = "pending",
                    registrationNumber = "STATE-REG-5555",
                    institutionName = "Children's Health Center"
                )
            )
        }

        val viewModel = ProfessionalViewModel(professionalRepository, authRepository, testDispatcher)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Dr. Genuine Specialist", state.userFullName)
        assertEquals("specialist@hospital.org", state.userEmail)
        assertEquals("pending", state.verificationStatus)
        assertFalse(state.isVerified)
        assertEquals("STATE-REG-5555", state.registrationNumber)
        assertEquals("Children's Health Center", state.institutionName)
        // Ensure no fabricated data in state
        assertNotEquals("Dr. Eleanor Vance", state.userFullName)
        assertNotEquals("Dr. Aris Thorne", state.userFullName)
    }

    @Test
    fun `unverified professional has empty patient list and access restricted`() = runTest(testDispatcher) {
        fakeApiService.currentUserHandler = {
            ApiResponse(
                success = true,
                message = "User",
                data = UserData(id = 5, fullName = "Dr. Unverified Clinician", email = "test@clinic.org", role = "professional", accountStatus = "active")
            )
        }

        fakeApiService.statusHandler = {
            ApiResponse(
                success = true,
                message = "Status",
                data = ProfessionalVerificationStatusData(
                    verificationStatus = "pending_documents",
                    canAccessClinicalRecords = false
                )
            )
        }

        fakeApiService.patientsHandler = {
            ApiResponse(
                success = true,
                message = "Patients",
                data = ProfessionalPatientsListData(
                    verificationStatus = "pending_documents",
                    isVerified = false,
                    patients = emptyList(),
                    notice = "Credential verification pending. Authorized patient assignments will be accessible once credentials are verified."
                )
            )
        }

        val viewModel = ProfessionalViewModel(professionalRepository, authRepository, testDispatcher)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isVerified)
        assertFalse(state.canAccessClinicalRecords)
        assertTrue(state.authorizedPatients.isEmpty())
        assertNotNull(state.patientsNotice)
    }

    @Test
    fun `verified professional loads authentic authorized patient roster`() = runTest(testDispatcher) {
        fakeApiService.currentUserHandler = {
            ApiResponse(
                success = true,
                message = "User",
                data = UserData(id = 8, fullName = "Dr. Verified Specialist", email = "verified@hospital.org", role = "professional", accountStatus = "active")
            )
        }

        fakeApiService.statusHandler = {
            ApiResponse(
                success = true,
                message = "Status",
                data = ProfessionalVerificationStatusData(
                    verificationStatus = "verified",
                    canAccessClinicalRecords = true
                )
            )
        }

        val realPatients = listOf(
            AuthorizedPatientItem(
                accessId = 1,
                patientUserId = 101,
                patientName = "Patient Alice",
                patientEmail = "alice@example.com",
                clinicalScope = "Respiratory Telemetry"
            )
        )

        fakeApiService.patientsHandler = {
            ApiResponse(
                success = true,
                message = "Patients retrieved",
                data = ProfessionalPatientsListData(
                    verificationStatus = "verified",
                    isVerified = true,
                    patients = realPatients,
                    totalCount = 1
                )
            )
        }

        val viewModel = ProfessionalViewModel(professionalRepository, authRepository, testDispatcher)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isVerified)
        assertTrue(state.canAccessClinicalRecords)
        assertEquals(1, state.authorizedPatients.size)
        assertEquals("Patient Alice", state.authorizedPatients[0].patientName)
        // Ensure no fake demo patients
        assertFalse(state.authorizedPatients.any { it.patientName == "Elena Vance" || it.patientName == "Aarav Patel" })
    }

    @Test
    fun `submitVerification transitions status to pending and sets submissionSuccess`() = runTest(testDispatcher) {
        fakeApiService.currentUserHandler = {
            ApiResponse(success = true, message = "User", data = UserData(id = 8, fullName = "Dr. New", email = "new@hosp.org", role = "professional", accountStatus = "active"))
        }

        fakeApiService.submitHandler = { req ->
            ApiResponse(
                success = true,
                message = "Credentials submitted for review.",
                data = ProfessionalVerificationStatusData(
                    verificationStatus = "pending",
                    registrationNumber = req.registrationNumber,
                    institutionName = req.institutionName
                )
            )
        }

        val viewModel = ProfessionalViewModel(professionalRepository, authRepository, testDispatcher)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.submitVerification(
            registrationNumber = "DMC-NEW-1234",
            institutionName = "General Hospital"
        )
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.submissionSuccess)
        assertEquals("pending", state.verificationStatus)
        assertEquals("DMC-NEW-1234", state.registrationNumber)
        assertEquals("General Hospital", state.institutionName)
    }

    @Test
    fun `rejected verification status displays board rejection notes`() = runTest(testDispatcher) {
        fakeApiService.currentUserHandler = {
            ApiResponse(success = true, message = "User", data = UserData(id = 1, fullName = "Dr. Clinician", email = "clinician@test.org", role = "professional", accountStatus = "active"))
        }

        fakeApiService.statusHandler = {
            ApiResponse(
                success = true,
                message = "Status",
                data = ProfessionalVerificationStatusData(
                    verificationStatus = "rejected",
                    verificationNotes = "License registration expired. Please provide renewed council registration."
                )
            )
        }

        val viewModel = ProfessionalViewModel(professionalRepository, authRepository, testDispatcher)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("rejected", state.verificationStatus)
        assertFalse(state.isVerified)
        assertEquals("License registration expired. Please provide renewed council registration.", state.verificationNotes)
    }

    private class FakeApiService : ApiService {
        override suspend fun checkHealth(): ApiResponse<HealthCheckData> =
            ApiResponse(success = true, message = "OK", data = HealthCheckData())

        var currentUserHandler: (suspend () -> ApiResponse<UserData>)? = null
        var statusHandler: (suspend () -> ApiResponse<ProfessionalVerificationStatusData>)? = null
        var submitHandler: (suspend (SubmitProfessionalVerificationRequest) -> ApiResponse<ProfessionalVerificationStatusData>)? = null
        var patientsHandler: (suspend () -> ApiResponse<ProfessionalPatientsListData>)? = null

        override suspend fun getCurrentUser(): ApiResponse<UserData> =
            currentUserHandler?.invoke() ?: ApiResponse(success = true, message = "User", data = UserData(id = 1, fullName = "Doctor", email = "doc@test.org", role = "professional", accountStatus = "active"))

        override suspend fun getProfessionalVerificationStatus(): ApiResponse<ProfessionalVerificationStatusData> =
            statusHandler?.invoke() ?: ApiResponse(success = true, message = "Status", data = ProfessionalVerificationStatusData())

        override suspend fun submitProfessionalVerification(request: SubmitProfessionalVerificationRequest): ApiResponse<ProfessionalVerificationStatusData> =
            submitHandler?.invoke(request) ?: ApiResponse(success = true, message = "Submitted", data = ProfessionalVerificationStatusData(verificationStatus = "pending"))

        override suspend fun uploadProfessionalDocument(
            documentType: okhttp3.RequestBody,
            document: okhttp3.MultipartBody.Part
        ): ApiResponse<ProfessionalDocumentUploadResponse> =
            ApiResponse(success = true, message = "Uploaded", data = ProfessionalDocumentUploadResponse())

        override suspend fun getProfessionalPatients(): ApiResponse<ProfessionalPatientsListData> =
            patientsHandler?.invoke() ?: ApiResponse(success = true, message = "Patients", data = ProfessionalPatientsListData())

        override suspend fun login(request: LoginRequest): ApiResponse<LoginData> = TODO()
        override suspend fun signup(request: SignupRequest): ApiResponse<UserData> = TODO()
        override suspend fun verifyEmail(request: VerifyEmailRequest): ApiResponse<Unit> = TODO()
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
        override suspend fun getMoveTrackSessions(patientId: Long?, limit: Int): ApiResponse<MoveTrackSessionsListData> = TODO()
        override suspend fun getMoveTrackSessionDetails(sessionUuid: String, patientId: Long?): ApiResponse<MoveTrackSessionData> = TODO()
        override suspend fun createCaregiverInvitation(request: CreateCaregiverInvitationRequest): ApiResponse<CaregiverInvitationResponseData> = TODO()
        override suspend fun inviteCaregiver(request: InviteCaregiverRequest): ApiResponse<InvitationCodeData> = TODO()
        override suspend fun validateCaregiverInvitation(request: ValidateInvitationRequest): ApiResponse<InvitationPreviewData> = TODO()
        override suspend fun acceptCaregiverInvitation(request: AcceptInvitationRequest): ApiResponse<CaregiverRelationshipData> = TODO()
        override suspend fun declineCaregiverInvitation(request: DeclineInvitationRequest): ApiResponse<Unit> = TODO()
        override suspend fun cancelCaregiverInvitation(request: CancelInvitationRequest): ApiResponse<Unit> = TODO()
        override suspend fun requestCaregiverAccess(request: RequestCaregiverAccessRequest): ApiResponse<CaregiverRelationshipData> = TODO()
        override suspend fun getCareCircle(): ApiResponse<CareCircleData> = TODO()
        override suspend fun reviewCaregiverRequests(): ApiResponse<List<CaregiverRelationshipData>> = TODO()
        override suspend fun approveCaregiverRequest(request: ApproveCaregiverRequest): ApiResponse<CaregiverRelationshipData> = TODO()
        override suspend fun revokeCaregiverAccess(request: RevokeCaregiverAccessRequest): ApiResponse<Unit> = TODO()
        override suspend fun getCaregiverPatients(all: String?): ApiResponse<CaregiverPatientsListData> = TODO()
        override suspend fun getCaregiverPatientSummary(patientId: Int): ApiResponse<CaregiverPatientSummaryData> = TODO()
        override suspend fun getMedicalDocuments(category: String?, patientId: Int?): ApiResponse<MedicalDocumentListData> = TODO()
        override suspend fun uploadMedicalDocument(request: CreateDocumentRequest): ApiResponse<DocumentUploadResponseData> = TODO()
        override suspend fun deleteMedicalDocument(request: DeleteDocumentRequest): ApiResponse<Unit> = TODO()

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
}
