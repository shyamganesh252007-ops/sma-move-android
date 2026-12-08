package com.smamove.android.feature.caregiver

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

@OptIn(ExperimentalCoroutinesApi::class)
class CareCircleViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var fakeApiService: FakeCaregiverApiService
    private lateinit var repository: CareCircleRepository
    private lateinit var viewModel: CareCircleViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tokenStorage = InMemoryTokenStorage()
        tokenStorage.saveTokens("valid_token", "refresh_token")
        tokenStorage.saveUserSession(1, "patient@smamove.com", "patient", "Test Patient")
        fakeApiService = FakeCaregiverApiService()
        repository = CareCircleRepository(fakeApiService, tokenStorage, testDispatcher)
        viewModel = CareCircleViewModel(repository, testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadCareCircle_success_updatesUiStateWithCareCircle() = runTest(testDispatcher) {
        viewModel.loadCareCircle()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.error)
        assertEquals(1, state.careCircle.connectedCaregivers.size)
        assertEquals(1, state.careCircle.pendingRequests.size)
        assertEquals(1, state.careCircle.activeInvitations.size)
    }

    @Test
    fun createInvitation_success_updatesLastCreatedInvitation() = runTest(testDispatcher) {
        var callbackInvoked = false
        viewModel.createInvitation(
            caregiverName = "Marcus Caregiver",
            caregiverContact = "+91 98765 43210",
            relationshipType = "Primary Family Caregiver",
            canViewCarePlan = true,
            canReceiveSummaries = true,
            onSuccess = { callbackInvoked = true }
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNotNull(state.lastCreatedInvitation)
        assertEquals("SMA-INVITE-1234", state.lastCreatedInvitation?.invitationCode)
        assertTrue(callbackInvoked)
    }

    @Test
    fun createInvitation_blankFields_setsValidationErrorWithoutCallingRepo() = runTest(testDispatcher) {
        viewModel.createInvitation(
            caregiverName = "",
            caregiverContact = "",
            relationshipType = "Primary Family Caregiver",
            canViewCarePlan = true,
            canReceiveSummaries = true
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNotNull(state.error)
        assertNull(state.lastCreatedInvitation)
    }

    @Test
    fun cancelInvitation_success_updatesSuccessMessageAndRefreshes() = runTest(testDispatcher) {
        viewModel.cancelInvitation(10)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNotNull(state.successMessage)
    }

    @Test
    fun approvePendingRequest_success_updatesSuccessMessage() = runTest(testDispatcher) {
        var callbackInvoked = false
        viewModel.approvePendingRequest(
            relationshipId = 2,
            canViewCarePlan = true,
            canReceiveSummaries = true,
            onSuccess = { callbackInvoked = true }
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNotNull(state.successMessage)
        assertTrue(callbackInvoked)
    }

    @Test
    fun rejectPendingRequest_success_updatesSuccessMessage() = runTest(testDispatcher) {
        var callbackInvoked = false
        viewModel.rejectPendingRequest(
            relationshipId = 2,
            onSuccess = { callbackInvoked = true }
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNotNull(state.successMessage)
        assertTrue(callbackInvoked)
    }

    @Test
    fun revokeAccess_success_updatesSuccessMessage() = runTest(testDispatcher) {
        viewModel.revokeAccess(relationshipId = 1)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNotNull(state.successMessage)
    }

    @Test
    fun validateInvitationCode_success_setsInvitationPreview() = runTest(testDispatcher) {
        viewModel.validateInvitationCode("SMA-INVITE-1234")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNotNull(state.invitationPreview)
        assertEquals("SMA-INVITE-1234", state.invitationPreview?.invitationCode)
        assertEquals("Elena Vance", state.invitationPreview?.patientName)
    }

    @Test
    fun validateInvitationCode_blank_setsValidationError() = runTest(testDispatcher) {
        viewModel.validateInvitationCode("")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNotNull(state.error)
        assertNull(state.invitationPreview)
    }

    @Test
    fun acceptInvitation_success_setsInvitationAccepted() = runTest(testDispatcher) {
        var callbackInvoked = false
        viewModel.acceptInvitation("SMA-INVITE-1234", onSuccess = { callbackInvoked = true })
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.isInvitationAccepted)
        assertNull(state.invitationPreview)
        assertTrue(callbackInvoked)
    }

    @Test
    fun declineInvitation_success_clearsPreview() = runTest(testDispatcher) {
        var callbackInvoked = false
        viewModel.declineInvitation("SMA-INVITE-1234", onSuccess = { callbackInvoked = true })
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.invitationPreview)
        assertTrue(callbackInvoked)
    }

    @Test
    fun loadCaregiverPatients_success_setsPatientsAndSelectedPatient() = runTest(testDispatcher) {
        viewModel.loadCaregiverPatients()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals(1, state.caregiverPatients.size)
        assertEquals("Elena Vance", state.selectedPatient?.patientName)
    }

    // =========================================================================
    // Fake ApiService for ViewModel Testing
    // =========================================================================

    private class FakeCaregiverApiService : ApiService {
        override suspend fun checkHealth(): ApiResponse<HealthCheckData> =
            ApiResponse(success = true, message = "OK", data = HealthCheckData())

        override suspend fun getCareCircle(): ApiResponse<CareCircleData> =
            ApiResponse(
                success = true,
                message = "CareCircle",
                data = CareCircleData(
                    connectedCaregivers = listOf(
                        CaregiverRelationshipData(id = 1, relationshipId = 1, caregiverName = "Marcus Vance", accessStatus = "approved")
                    ),
                    pendingRequests = listOf(
                        CaregiverRelationshipData(id = 2, relationshipId = 2, caregiverName = "Priya Sharma", accessStatus = "pending")
                    ),
                    activeInvitations = listOf(
                        CaregiverInvitationResponseData(id = 3, invitationCode = "SMA-INVITE-1234")
                    )
                )
            )

        override suspend fun createCaregiverInvitation(request: CreateCaregiverInvitationRequest): ApiResponse<CaregiverInvitationResponseData> =
            ApiResponse(
                success = true,
                message = "Invitation created",
                data = CaregiverInvitationResponseData(
                    id = 10,
                    invitationCode = "SMA-INVITE-1234",
                    caregiverName = request.caregiverName,
                    caregiverContact = request.caregiverContact,
                    relationshipType = request.relationshipType
                )
            )

        override suspend fun validateCaregiverInvitation(request: ValidateInvitationRequest): ApiResponse<InvitationPreviewData> =
            ApiResponse(
                success = true,
                message = "Invitation valid",
                data = InvitationPreviewData(
                    invitationCode = request.invitationCode,
                    patientName = "Elena Vance",
                    relationshipType = "Primary Family Caregiver"
                )
            )

        override suspend fun acceptCaregiverInvitation(request: AcceptInvitationRequest): ApiResponse<CaregiverRelationshipData> =
            ApiResponse(
                success = true,
                message = "Accepted",
                data = CaregiverRelationshipData(
                    id = 20,
                    relationshipId = 20,
                    accessStatus = "approved"
                )
            )

        override suspend fun declineCaregiverInvitation(request: DeclineInvitationRequest): ApiResponse<Unit> =
            ApiResponse(success = true, message = "Declined", data = Unit)

        override suspend fun cancelCaregiverInvitation(request: CancelInvitationRequest): ApiResponse<Unit> =
            ApiResponse(success = true, message = "Cancelled", data = Unit)

        override suspend fun approveCaregiverRequest(request: ApproveCaregiverRequest): ApiResponse<CaregiverRelationshipData> =
            ApiResponse(
                success = true,
                message = "Approved",
                data = CaregiverRelationshipData(
                    id = request.relationshipId,
                    relationshipId = request.relationshipId,
                    accessStatus = if (request.action == "approve") "approved" else "rejected",
                    canEditAssistance = request.canEditAssistance
                )
            )

        override suspend fun revokeCaregiverAccess(request: RevokeCaregiverAccessRequest): ApiResponse<Unit> =
            ApiResponse(success = true, message = "Revoked", data = Unit)

        override suspend fun getCaregiverPatients(all: String?): ApiResponse<CaregiverPatientsListData> =
            ApiResponse(
                success = true,
                message = "Patients",
                data = CaregiverPatientsListData(
                    total = 1,
                    patients = listOf(
                        CaregiverPatientItemData(
                            relationshipId = 1,
                            patientUserId = 42,
                            patientName = "Elena Vance",
                            accessStatus = "approved",
                            canViewCarePlan = true
                        )
                    )
                )
            )

        override suspend fun getCaregiverPatientSummary(patientId: Int): ApiResponse<CaregiverPatientSummaryData> =
            ApiResponse(
                success = true,
                message = "Summary",
                data = CaregiverPatientSummaryData(
                    patientId = patientId,
                    patientName = "Elena Vance",
                    relationshipType = "Primary Family Caregiver",
                    accessStatus = "approved"
                )
            )

        override suspend fun getCareTasks(date: String?, patientId: Int?): ApiResponse<CarePlanResponseData> =
            ApiResponse(
                success = true,
                message = "Tasks",
                data = CarePlanResponseData(
                    date = date ?: "2026-11-19",
                    summary = CarePlanSummaryData(totalTasks = 1, completedTasks = 1, progressPercent = 100),
                    tasks = listOf(
                        CareTaskData(id = 1, title = "Morning Stretches", isCompleted = true)
                    )
                )
            )

        override suspend fun getLatestJournalEntry(patientId: Int?): ApiResponse<JournalEntryData> =
            ApiResponse(
                success = true,
                message = "Journal",
                data = JournalEntryData(
                    id = 1,
                    patientUserId = 42,
                    mood = "Good",
                    comfortLevel = "Stable",
                    fatigueLevel = "Low"
                )
            )

        // Unused stubs
        override suspend fun login(request: LoginRequest): ApiResponse<LoginData> = TODO()
        override suspend fun signup(request: SignupRequest): ApiResponse<UserData> = TODO()
        override suspend fun verifyEmail(request: VerifyEmailRequest): ApiResponse<Unit> = TODO()
        override suspend fun getCurrentUser(): ApiResponse<UserData> = TODO()
        override suspend fun logout(): ApiResponse<Unit> = TODO()
        override suspend fun getCareTaskDetails(taskId: Int, date: String?, patientId: Int?): ApiResponse<CareTaskData> = TODO()
        override suspend fun toggleCareTask(request: ToggleTaskRequest): ApiResponse<ToggleTaskData> = TODO()
        override suspend fun getAppointments(patientId: Int?): ApiResponse<AppointmentListData> = TODO()
        override suspend fun getAppointmentDetails(id: Int): ApiResponse<AppointmentData> = TODO()
        override suspend fun createAppointment(request: CreateAppointmentRequest): ApiResponse<AppointmentData> = TODO()
        override suspend fun updateAppointmentStatus(request: UpdateAppointmentStatusRequest): ApiResponse<AppointmentData> = TODO()
        override suspend fun getJournalEntries(patientId: Int?): ApiResponse<List<JournalEntryData>> = TODO()
        override suspend fun createJournalEntry(request: CreateJournalRequest): ApiResponse<CreateJournalResponseData> = TODO()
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
