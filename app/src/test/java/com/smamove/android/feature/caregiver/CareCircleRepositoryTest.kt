package com.smamove.android.feature.caregiver

import com.smamove.android.core.network.ApiResponse
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.*
import com.smamove.android.core.security.InMemoryTokenStorage
import com.smamove.android.navigation.SessionExpiryHandler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class CareCircleRepositoryTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var fakeApiService: FakeCaregiverApiService
    private lateinit var repository: CareCircleRepository

    @Before
    fun setUp() {
        tokenStorage = InMemoryTokenStorage()
        tokenStorage.saveTokens("valid_access_token", "valid_refresh_token")
        tokenStorage.saveUserSession(42, "patient@smamove.com", "patient", "Test Patient")
        fakeApiService = FakeCaregiverApiService()
        repository = CareCircleRepository(fakeApiService, tokenStorage, testDispatcher)
        SessionExpiryHandler.resetForTesting()
    }

    @After
    fun tearDown() {
        SessionExpiryHandler.resetForTesting()
    }

    @Test
    fun createInvitation_success_returnsCreatedInvitationData() = runTest(testDispatcher) {
        val request = CreateCaregiverInvitationRequest(
            caregiverName = "Marcus Caregiver",
            caregiverContact = "+91 98765 43210",
            relationshipType = "Primary Family Caregiver",
            canViewCarePlan = true,
            canReceiveSummaries = true
        )

        val result = repository.createInvitation(request)

        assertTrue(result is NetworkResult.Success)
        val data = (result as NetworkResult.Success).data
        assertEquals("SMA-TEST-CODE", data.invitationCode)
        assertEquals("Marcus Caregiver", data.caregiverName)
    }

    @Test
    fun createInvitation_unauthenticated_returns401Error() = runTest(testDispatcher) {
        tokenStorage.clearTokens()
        val request = CreateCaregiverInvitationRequest(
            caregiverName = "Marcus Caregiver",
            caregiverContact = "+91 98765 43210",
            relationshipType = "Primary Family Caregiver"
        )

        val result = repository.createInvitation(request)

        assertTrue(result is NetworkResult.Error)
        assertEquals(401, (result as NetworkResult.Error).statusCode)
    }

    @Test
    fun getCareCircle_success_returnsCareCircleData() = runTest(testDispatcher) {
        val result = repository.getCareCircle()

        assertTrue(result is NetworkResult.Success)
        val data = (result as NetworkResult.Success).data
        assertEquals(1, data.connectedCaregivers.size)
        assertEquals(1, data.pendingRequests.size)
    }

    @Test
    fun validateInvitation_success_returnsInvitationPreview() = runTest(testDispatcher) {
        val result = repository.validateInvitation("SMA-TEST-CODE")

        assertTrue(result is NetworkResult.Success)
        val preview = (result as NetworkResult.Success).data
        assertEquals("SMA-TEST-CODE", preview.invitationCode)
        assertEquals("Test Patient", preview.patientName)
    }

    @Test
    fun acceptInvitation_success_returnsApprovedRelationship() = runTest(testDispatcher) {
        val result = repository.acceptInvitation("SMA-TEST-CODE")

        assertTrue(result is NetworkResult.Success)
        val relationship = (result as NetworkResult.Success).data
        assertEquals("approved", relationship.accessStatus)
    }

    @Test
    fun declineInvitation_success_returnsUnit() = runTest(testDispatcher) {
        val result = repository.declineInvitation("SMA-TEST-CODE")

        assertTrue(result is NetworkResult.Success)
    }

    @Test
    fun cancelInvitation_success_returnsUnit() = runTest(testDispatcher) {
        val result = repository.cancelInvitation(101)

        assertTrue(result is NetworkResult.Success)
    }

    @Test
    fun approveRequest_success_returnsApprovedRelationship() = runTest(testDispatcher) {
        val result = repository.approveRequest(
            relationshipId = 55,
            canViewCarePlan = true,
            canReceiveSummaries = true,
            canEditAssistance = true
        )

        assertTrue(result is NetworkResult.Success)
        val data = (result as NetworkResult.Success).data
        assertEquals("approved", data.accessStatus)
        assertTrue(data.canEditAssistance)
    }

    @Test
    fun rejectRequest_success_returnsRejectedRelationship() = runTest(testDispatcher) {
        val result = repository.rejectRequest(relationshipId = 55)

        assertTrue(result is NetworkResult.Success)
        val data = (result as NetworkResult.Success).data
        assertEquals("rejected", data.accessStatus)
    }

    @Test
    fun revokeAccess_success_returnsUnit() = runTest(testDispatcher) {
        val result = repository.revokeAccess(relationshipId = 55)

        assertTrue(result is NetworkResult.Success)
    }

    @Test
    fun getCaregiverPatients_success_returnsPatientsList() = runTest(testDispatcher) {
        val result = repository.getCaregiverPatients()

        assertTrue(result is NetworkResult.Success)
        val data = (result as NetworkResult.Success).data
        assertEquals(1, data.total)
        assertEquals("Test Patient", data.patients[0].patientName)
    }

    @Test
    fun getPatientSummary_success_returnsSummary() = runTest(testDispatcher) {
        val result = repository.getPatientSummary(42)

        assertTrue(result is NetworkResult.Success)
        val summary = (result as NetworkResult.Success).data
        assertEquals(42, summary.patientId)
        assertEquals("Test Patient", summary.patientName)
    }

    @Test
    fun http401_triggersSessionExpiryHandler() = runTest(testDispatcher) {
        fakeApiService.throw401OnGetCareCircle = true

        val result = repository.getCareCircle()

        assertTrue(result is NetworkResult.Error)
        assertEquals(401, (result as NetworkResult.Error).statusCode)
        assertFalse(tokenStorage.hasValidToken())
    }

    // =========================================================================
    // Fake ApiService
    // =========================================================================

    private class FakeCaregiverApiService : ApiService {
        override suspend fun checkHealth(): ApiResponse<HealthCheckData> =
            ApiResponse(success = true, message = "OK", data = HealthCheckData())

        var throw401OnGetCareCircle = false

        override suspend fun getCareCircle(): ApiResponse<CareCircleData> {
            if (throw401OnGetCareCircle) {
                val errorBody = """{"success":false,"message":"Session expired"}""".toResponseBody("application/json".toMediaType())
                throw HttpException(Response.error<CareCircleData>(401, errorBody))
            }
            return ApiResponse(
                success = true,
                message = "CareCircle",
                data = CareCircleData(
                    connectedCaregivers = listOf(
                        CaregiverRelationshipData(id = 1, relationshipId = 1, caregiverName = "Marcus", accessStatus = "approved")
                    ),
                    pendingRequests = listOf(
                        CaregiverRelationshipData(id = 2, relationshipId = 2, caregiverName = "Priya", accessStatus = "pending")
                    ),
                    activeInvitations = listOf(
                        CaregiverInvitationResponseData(id = 3, invitationCode = "SMA-ACTIVE-CODE")
                    )
                )
            )
        }

        override suspend fun createCaregiverInvitation(request: CreateCaregiverInvitationRequest): ApiResponse<CaregiverInvitationResponseData> =
            ApiResponse(
                success = true,
                message = "Invitation created",
                data = CaregiverInvitationResponseData(
                    id = 10,
                    invitationCode = "SMA-TEST-CODE",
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
                    patientName = "Test Patient",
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
                            patientName = "Test Patient",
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
                    patientName = "Test Patient",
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
