package com.smamove.android.feature.professional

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
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class ProfessionalRepositoryTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var fakeApiService: FakeApiService
    private lateinit var repository: ProfessionalRepository

    @Before
    fun setUp() {
        tokenStorage = InMemoryTokenStorage()
        fakeApiService = FakeApiService()
        repository = ProfessionalRepository(
            apiService = fakeApiService,
            tokenStorage = tokenStorage,
            ioDispatcher = testDispatcher
        )
    }

    @Test
    fun `getVerificationStatus fails with 401 when unauthenticated`() = runTest(testDispatcher) {
        val result = repository.getVerificationStatus()
        assertTrue(result is NetworkResult.Error)
        assertEquals(401, (result as NetworkResult.Error).statusCode)
        assertEquals("Authentication required.", result.message)
    }

    @Test
    fun `getVerificationStatus succeeds when authenticated`() = runTest(testDispatcher) {
        tokenStorage.saveTokens("valid_token", "refresh_token")
        fakeApiService.statusHandler = {
            ApiResponse(
                success = true,
                message = "Verification status retrieved.",
                data = ProfessionalVerificationStatusData(
                    verificationStatus = "pending",
                    registrationNumber = "STATE-MED-1234",
                    institutionName = "Memorial Hospital"
                )
            )
        }

        val result = repository.getVerificationStatus()
        assertTrue(result is NetworkResult.Success)
        val data = (result as NetworkResult.Success).data
        assertEquals("pending", data.verificationStatus)
        assertEquals("STATE-MED-1234", data.registrationNumber)
    }

    @Test
    fun `submitVerification passes metadata and returns pending status`() = runTest(testDispatcher) {
        tokenStorage.saveTokens("valid_token", "refresh_token")
        var capturedRequest: SubmitProfessionalVerificationRequest? = null
        fakeApiService.submitHandler = { req ->
            capturedRequest = req
            ApiResponse(
                success = true,
                message = "Credentials submitted.",
                data = ProfessionalVerificationStatusData(
                    verificationStatus = "pending",
                    registrationNumber = req.registrationNumber,
                    institutionName = req.institutionName,
                    hprId = req.hprId,
                    specialty = req.specialty
                )
            )
        }

        val result = repository.submitVerification(
            registrationNumber = "DMC-2026-9999",
            institutionName = "Apollo Specialty Clinic",
            hprId = "HPR-9999",
            specialty = "Pediatric Pulmonology"
        )

        assertTrue(result is NetworkResult.Success)
        assertNotNull(capturedRequest)
        assertEquals("DMC-2026-9999", capturedRequest?.registrationNumber)
        assertEquals("Apollo Specialty Clinic", capturedRequest?.institutionName)
        assertEquals("Pediatric Pulmonology", capturedRequest?.specialty)
        assertEquals("pending", (result as NetworkResult.Success).data.verificationStatus)
    }

    @Test
    fun `getAuthorizedPatients returns authorized patients for verified professional`() = runTest(testDispatcher) {
        tokenStorage.saveTokens("valid_token", "refresh_token")
        val testPatients = listOf(
            AuthorizedPatientItem(
                accessId = 1,
                patientUserId = 10,
                patientName = "Real Patient One",
                clinicalScope = "Physical Therapy Monitoring"
            )
        )

        fakeApiService.patientsHandler = {
            ApiResponse(
                success = true,
                message = "Authorized patients retrieved.",
                data = ProfessionalPatientsListData(
                    verificationStatus = "verified",
                    isVerified = true,
                    patients = testPatients,
                    totalCount = 1
                )
            )
        }

        val result = repository.getAuthorizedPatients()
        assertTrue(result is NetworkResult.Success)
        val data = (result as NetworkResult.Success).data
        assertTrue(data.isVerified)
        assertEquals(1, data.patients.size)
        assertEquals("Real Patient One", data.patients[0].patientName)
    }

    @Test
    fun `401 HTTP response clears tokens and triggers session expiry`() = runTest(testDispatcher) {
        tokenStorage.saveTokens("stale_token", "refresh")
        fakeApiService.statusHandler = {
            throw HttpException(
                Response.error<ProfessionalVerificationStatusData>(
                    401,
                    """{"success":false,"message":"Session expired or invalid token."}"""
                        .toResponseBody("application/json".toMediaType())
                )
            )
        }

        val result = repository.getVerificationStatus()
        assertTrue(result is NetworkResult.Error)
        assertEquals(401, (result as NetworkResult.Error).statusCode)
        assertFalse(tokenStorage.hasValidToken())
    }

    private class FakeApiService : ApiService {
        override suspend fun checkHealth(): ApiResponse<HealthCheckData> =
            ApiResponse(success = true, message = "OK", data = HealthCheckData())

        var statusHandler: (suspend () -> ApiResponse<ProfessionalVerificationStatusData>)? = null
        var submitHandler: (suspend (SubmitProfessionalVerificationRequest) -> ApiResponse<ProfessionalVerificationStatusData>)? = null
        var patientsHandler: (suspend () -> ApiResponse<ProfessionalPatientsListData>)? = null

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
