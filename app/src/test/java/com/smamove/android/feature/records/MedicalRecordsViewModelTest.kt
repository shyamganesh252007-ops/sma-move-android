package com.smamove.android.feature.records

import android.net.Uri
import com.smamove.android.core.network.ApiResponse
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.*
import com.smamove.android.core.security.InMemoryTokenStorage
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
class MedicalRecordsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var fakeApiService: FakeApiService
    private lateinit var repository: MedicalRecordsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tokenStorage = InMemoryTokenStorage()
        tokenStorage.saveTokens("test-jwt-token", "test-refresh-token")
        fakeApiService = FakeApiService()
        repository = MedicalRecordsRepository(fakeApiService, tokenStorage, testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val sampleDocuments = listOf(
        MedicalDocumentDto(
            id = "doc-1",
            patientId = 42,
            title = "Nusinersen Prescription",
            category = "prescriptions",
            fileName = "prescription_nusinersen.pdf",
            mimeType = "application/pdf",
            fileSizeBytes = 500_000L,
            uploadedAt = "2026-11-01 10:00:00",
            notes = "Dosage instructions from AIIMS New Delhi"
        ),
        MedicalDocumentDto(
            id = "doc-2",
            patientId = 42,
            title = "Spine Range of Motion Assessment",
            category = "clinical_reports",
            fileName = "physio_evaluation.pdf",
            mimeType = "application/pdf",
            fileSizeBytes = 1_200_000L,
            uploadedAt = "2026-11-10 14:30:00",
            notes = "Annual pediatric physiotherapy review"
        ),
        MedicalDocumentDto(
            id = "doc-3",
            patientId = 42,
            title = "Chest X-Ray Digital Copy",
            category = "imaging_reports",
            fileName = "chest_xray.png",
            mimeType = "image/png",
            fileSizeBytes = 2_500_000L,
            uploadedAt = "2026-11-15 09:15:00",
            notes = "Respiratory clearance report"
        )
    )

    // =========================================================================
    // 1. Initial Load Success & Category Filter
    // =========================================================================

    @Test
    fun initialLoad_success_populatesDocumentsAndAppliesCategoryFilter() = runTest(testDispatcher) {
        fakeApiService.getDocumentsHandler = {
            ApiResponse(
                success = true,
                data = MedicalDocumentListData(documents = sampleDocuments, total = 3)
            )
        }

        val viewModel = MedicalRecordsViewModel(repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue("Expected Success state but got $state", state is MedicalRecordsUiState.Success)
        val successState = state as MedicalRecordsUiState.Success
        assertEquals(3, successState.allDocuments.size)
        assertEquals(3, successState.filteredDocuments.size)
        assertNull(successState.selectedCategory)

        // Filter by Prescriptions
        viewModel.selectCategory(DocumentCategory.PRESCRIPTIONS)
        val filteredState = viewModel.uiState.value as MedicalRecordsUiState.Success
        assertEquals(1, filteredState.filteredDocuments.size)
        assertEquals("doc-1", filteredState.filteredDocuments.first().id)
        assertEquals(DocumentCategory.PRESCRIPTIONS, filteredState.selectedCategory)

        // Filter back to all
        viewModel.selectCategory(null)
        val allState = viewModel.uiState.value as MedicalRecordsUiState.Success
        assertEquals(3, allState.filteredDocuments.size)
    }

    // =========================================================================
    // 2. Initial Load Empty Records
    // =========================================================================

    @Test
    fun initialLoad_emptyList_setsStateToEmpty() = runTest(testDispatcher) {
        fakeApiService.getDocumentsHandler = {
            ApiResponse(
                success = true,
                data = MedicalDocumentListData(documents = emptyList(), total = 0)
            )
        }

        val viewModel = MedicalRecordsViewModel(repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue("Expected Empty state but got $state", state is MedicalRecordsUiState.Empty)
        val emptyState = state as MedicalRecordsUiState.Empty
        assertTrue(emptyState.message.contains("No medical records", ignoreCase = true))
    }

    // =========================================================================
    // 3. Backend Unavailable (HTTP 404 / 501)
    // =========================================================================

    @Test
    fun initialLoad_backendUnavailable404_setsStateToBackendUnavailableWithoutMockData() = runTest(testDispatcher) {
        fakeApiService.getDocumentsHandler = {
            val response = Response.error<MedicalDocumentListData>(
                404,
                """{"error":"Endpoint not found"}""".toResponseBody("application/json".toMediaType())
            )
            throw HttpException(response)
        }

        val viewModel = MedicalRecordsViewModel(repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue("Expected BackendUnavailable state but got $state", state is MedicalRecordsUiState.BackendUnavailable)
        val unavailState = state as MedicalRecordsUiState.BackendUnavailable
        assertTrue("Must clearly mention server status", unavailState.message.contains("404") || unavailState.message.contains("pending"))
    }

    // =========================================================================
    // 4. Session Expiration (HTTP 401)
    // =========================================================================

    @Test
    fun initialLoad_401Unauthorized_notifiesSessionExpiryAndSetsErrorState() = runTest(testDispatcher) {
        fakeApiService.getDocumentsHandler = {
            val response = Response.error<MedicalDocumentListData>(
                401,
                """{"error":"Unauthenticated"}""".toResponseBody("application/json".toMediaType())
            )
            throw HttpException(response)
        }

        var expiryNotified = false
        val job = launch {
            SessionExpiryHandler.expiryEvents.first()
            expiryNotified = true
        }

        val viewModel = MedicalRecordsViewModel(repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue("Expected Error state", state is MedicalRecordsUiState.Error)
        val errorState = state as MedicalRecordsUiState.Error
        assertTrue("isSessionExpired must be true", errorState.isSessionExpired)
        assertTrue("Session expiry event must fire", expiryNotified)

        job.cancel()
    }

    // =========================================================================
    // 5. Network IO Error
    // =========================================================================

    @Test
    fun initialLoad_networkError_setsStateToError() = runTest(testDispatcher) {
        fakeApiService.getDocumentsHandler = {
            throw IOException("Connection timed out")
        }

        val viewModel = MedicalRecordsViewModel(repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue("Expected Error state", state is MedicalRecordsUiState.Error)
        val errorState = state as MedicalRecordsUiState.Error
        assertFalse(errorState.isSessionExpired)
        assertTrue(errorState.message.contains("Network connection failed"))
    }

    // =========================================================================
    // 6. Search Query Filtering
    // =========================================================================

    @Test
    fun searchQuery_filtersByTitleAndNotes() = runTest(testDispatcher) {
        fakeApiService.getDocumentsHandler = {
            ApiResponse(
                success = true,
                data = MedicalDocumentListData(documents = sampleDocuments, total = 3)
            )
        }

        val viewModel = MedicalRecordsViewModel(repository)
        advanceUntilIdle()

        // Search by title keyword "Range"
        viewModel.updateSearchQuery("Range")
        val result1 = viewModel.uiState.value as MedicalRecordsUiState.Success
        assertEquals(1, result1.filteredDocuments.size)
        assertEquals("doc-2", result1.filteredDocuments.first().id)

        // Search by notes keyword "AIIMS"
        viewModel.updateSearchQuery("AIIMS")
        val result2 = viewModel.uiState.value as MedicalRecordsUiState.Success
        assertEquals(1, result2.filteredDocuments.size)
        assertEquals("doc-1", result2.filteredDocuments.first().id)

        // Search non-existent
        viewModel.updateSearchQuery("nonexistent query")
        assertTrue(viewModel.uiState.value is MedicalRecordsUiState.Empty)
    }

    // =========================================================================
    // 7. Document Upload
    // =========================================================================

    @Test
    fun submitUpload_success_triggersRepositoryAndReloadsList() = runTest(testDispatcher) {
        var callCount = 0
        fakeApiService.getDocumentsHandler = {
            callCount++
            ApiResponse(
                success = true,
                data = MedicalDocumentListData(documents = sampleDocuments, total = 3)
            )
        }

        val newDoc = MedicalDocumentDto(
            id = "doc-new",
            patientId = 42,
            title = "Sleep Study Report",
            category = "clinical_reports",
            fileName = "sleep_study.pdf",
            mimeType = "application/pdf",
            fileSizeBytes = 800_000L,
            uploadedAt = "2026-11-18 10:00:00"
        )

        fakeApiService.uploadDocumentHandler = {
            ApiResponse(
                success = true,
                data = DocumentUploadResponseData(document = newDoc, message = "Uploaded successfully")
            )
        }

        val viewModel = MedicalRecordsViewModel(repository)
        advanceUntilIdle()
        assertEquals(1, callCount)

        val file = SelectedDocumentFile(
            uri = null,
            fileName = "sleep_study.pdf",
            mimeType = "application/pdf",
            sizeBytes = 800_000L
        )

        viewModel.onValidatedFileReady(file)
        viewModel.submitUpload(
            title = "Sleep Study Report",
            category = DocumentCategory.CLINICAL_REPORTS,
            notes = "Nocturnal oximetry record"
        )
        advanceUntilIdle()

        assertTrue(viewModel.uploadState.value is UploadUiState.UploadSuccess)
        // Verify document list was refreshed
        assertEquals(2, callCount)
    }

    @Test
    fun submitUpload_backendUnavailable404_setsUploadErrorTransparently() = runTest(testDispatcher) {
        fakeApiService.getDocumentsHandler = {
            ApiResponse(
                success = true,
                data = MedicalDocumentListData(documents = emptyList(), total = 0)
            )
        }

        fakeApiService.uploadDocumentHandler = {
            val response = Response.error<DocumentUploadResponseData>(
                404,
                """{"error":"Endpoint not found"}""".toResponseBody("application/json".toMediaType())
            )
            throw HttpException(response)
        }

        val viewModel = MedicalRecordsViewModel(repository)
        advanceUntilIdle()

        val file = SelectedDocumentFile(
            uri = null,
            fileName = "test.pdf",
            mimeType = "application/pdf",
            sizeBytes = 100_000L
        )
        viewModel.onValidatedFileReady(file)
        viewModel.submitUpload("Test Doc", DocumentCategory.OTHER)
        advanceUntilIdle()

        val uploadState = viewModel.uploadState.value
        assertTrue("Upload state should be UploadError", uploadState is UploadUiState.UploadError)
        val errorMsg = (uploadState as UploadUiState.UploadError).message
        assertTrue("Error message should mention backend status", errorMsg.contains("HTTP 404") || errorMsg.contains("not yet available"))
    }

    // =========================================================================
    // 8. Document Deletion
    // =========================================================================

    @Test
    fun deleteDocument_success_removesDocumentFromState() = runTest(testDispatcher) {
        fakeApiService.getDocumentsHandler = {
            ApiResponse(
                success = true,
                data = MedicalDocumentListData(documents = sampleDocuments, total = 3)
            )
        }

        fakeApiService.deleteDocumentHandler = {
            ApiResponse(success = true, message = "Deleted")
        }

        val viewModel = MedicalRecordsViewModel(repository)
        advanceUntilIdle()

        var successCallbackCalled = false
        viewModel.deleteDocument(
            documentId = "doc-1",
            onSuccess = { successCallbackCalled = true },
            onError = { fail("Should not call onError") }
        )
        advanceUntilIdle()

        assertTrue(successCallbackCalled)
        val state = viewModel.uiState.value as MedicalRecordsUiState.Success
        assertEquals(2, state.allDocuments.size)
        assertNull(state.allDocuments.firstOrNull { it.id == "doc-1" })
    }

    @Test
    fun deleteDocument_403Forbidden_callsOnError() = runTest(testDispatcher) {
        fakeApiService.getDocumentsHandler = {
            ApiResponse(
                success = true,
                data = MedicalDocumentListData(documents = sampleDocuments, total = 3)
            )
        }

        fakeApiService.deleteDocumentHandler = {
            val response = Response.error<Unit>(
                403,
                """{"error":"Forbidden"}""".toResponseBody("application/json".toMediaType())
            )
            throw HttpException(response)
        }

        val viewModel = MedicalRecordsViewModel(repository)
        advanceUntilIdle()

        var errorMessage = ""
        viewModel.deleteDocument(
            documentId = "doc-1",
            onSuccess = { fail("Should not call onSuccess") },
            onError = { errorMessage = it }
        )
        advanceUntilIdle()

        assertTrue(errorMessage.contains("authorization", ignoreCase = true))
        // Verify document is preserved in the list
        val state = viewModel.uiState.value as MedicalRecordsUiState.Success
        assertEquals(3, state.allDocuments.size)
    }

    // =========================================================================
    // 9. Unauthenticated Boundaries
    // =========================================================================

    @Test
    fun unauthenticated_rejectsOperationsImmediately() = runTest(testDispatcher) {
        tokenStorage.clearTokens()
        val result = repository.getMedicalDocuments()
        assertTrue(result is NetworkResult.Error)
        assertEquals(401, (result as NetworkResult.Error).statusCode)
    }

    // =========================================================================
    // Fake ApiService
    // =========================================================================

    private class FakeApiService : ApiService {
        override suspend fun checkHealth(): ApiResponse<HealthCheckData> =
            ApiResponse(success = true, message = "OK", data = HealthCheckData())

        var getDocumentsHandler: (suspend () -> ApiResponse<MedicalDocumentListData>)? = null
        var uploadDocumentHandler: (suspend (CreateDocumentRequest) -> ApiResponse<DocumentUploadResponseData>)? = null
        var deleteDocumentHandler: (suspend (DeleteDocumentRequest) -> ApiResponse<Unit>)? = null

        override suspend fun getMedicalDocuments(category: String?, patientId: Int?): ApiResponse<MedicalDocumentListData> {
            return getDocumentsHandler?.invoke() ?: throw IllegalStateException("getDocumentsHandler not set")
        }

        override suspend fun uploadMedicalDocument(request: CreateDocumentRequest): ApiResponse<DocumentUploadResponseData> {
            return uploadDocumentHandler?.invoke(request) ?: throw IllegalStateException("uploadDocumentHandler not set")
        }

        override suspend fun deleteMedicalDocument(request: DeleteDocumentRequest): ApiResponse<Unit> {
            return deleteDocumentHandler?.invoke(request) ?: throw IllegalStateException("deleteDocumentHandler not set")
        }

        override suspend fun login(request: LoginRequest): ApiResponse<LoginData> = TODO()
        override suspend fun signup(request: SignupRequest): ApiResponse<UserData> = TODO()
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
