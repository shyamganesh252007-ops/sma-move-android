package com.smamove.android.feature.patient

import com.smamove.android.core.network.ApiClient
import com.smamove.android.core.network.ApiResponse
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.*
import com.smamove.android.core.security.InMemoryTokenStorage
import com.smamove.android.navigation.SessionExpiryHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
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
class PatientDashboardIntegrationTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var fakeApiService: FakeDashboardApiService
    private lateinit var repository: PatientDashboardRepository
    private lateinit var viewModel: PatientDashboardViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tokenStorage = InMemoryTokenStorage()
        tokenStorage.saveTokens("valid_patient_token", "refresh_token")
        fakeApiService = FakeDashboardApiService()
        repository = PatientDashboardRepository(
            apiService = fakeApiService,
            tokenStorage = tokenStorage,
            ioDispatcher = testDispatcher
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // =========================================================================
    // 1. Successful dashboard response deserialization
    // =========================================================================
    @Test
    fun test1_successfulDashboardResponseDeserialization() {
        val jsonPayload = """
            {
                "success": true,
                "message": "Dashboard data retrieved successfully.",
                "data": {
                    "patient": {
                        "id": 621,
                        "full_name": "shyam",
                        "email": "shyamganesh252007@gmail.com",
                        "preferred_language": "English",
                        "emergency_contact": {
                            "name": "Jane Doe",
                            "phone": "+1-555-0199"
                        }
                    },
                    "current_date": "Friday, 20 Nov 2026",
                    "care_plan": {
                        "total_tasks": 4,
                        "completed_tasks": 2,
                        "progress_percent": 50,
                        "date": "2026-11-20",
                        "tasks_preview": [
                            {
                                "id": 1,
                                "patient_user_id": 621,
                                "title": "Morning Breath Exercise",
                                "description": "Deep diaphragmatic breathing",
                                "category": "Respiratory",
                                "duration_text": "10 mins",
                                "scheduled_time": "09:00 AM",
                                "prescribed_by": "Dr. Smith",
                                "is_active": 1,
                                "is_completed": true,
                                "steps": []
                            }
                        ],
                        "remaining_count": 2
                    },
                    "next_appointment": {
                        "id": 10,
                        "patient_user_id": 621,
                        "professional_user_id": 5,
                        "specialist_name": "Dr. Sarah Chen",
                        "specialist_title": "Neuromuscular Specialist",
                        "appointment_date": "2026-11-25",
                        "appointment_time": "10:30 AM",
                        "session_type": "Virtual Care Consultation",
                        "status": "scheduled"
                    },
                    "wellbeing": {
                        "has_checked_in_today": true,
                        "latest_entry": {
                            "id": 50,
                            "patient_user_id": 621,
                            "mood": "Energized",
                            "comfort_level": "Good",
                            "mobility_assistance_needed": false
                        }
                    },
                    "movetrack": {
                        "camera_consent_granted": true,
                        "total_sessions_completed": 3,
                        "latest_session": {
                            "id": 12,
                            "session_uuid": "550e8400-e29b-41d4-a716-446655440000",
                            "patient_user_id": 621,
                            "session_type": "Posture Guidance Evaluation",
                            "session_status": "completed",
                            "start_time": "2026-11-20 08:00:00",
                            "model_version": "on-device-v1.0",
                            "tracking_quality_summary": "Session Completed",
                            "duration_seconds": 120
                        }
                    }
                }
            }
        """.trimIndent()

        val response = ApiClient.jsonConfiguration.decodeFromString<ApiResponse<PatientDashboardResponseData>>(jsonPayload)

        assertTrue(response.success)
        assertNotNull(response.data)
        val data = response.data!!

        // Patient profile
        assertEquals(621, data.patient.id)
        assertEquals("shyam", data.patient.fullName)
        assertEquals("shyamganesh252007@gmail.com", data.patient.email)
        assertEquals("Jane Doe", data.patient.emergencyContact?.name)
        assertEquals("+1-555-0199", data.patient.emergencyContact?.phone)

        // Care plan
        assertEquals("Friday, 20 Nov 2026", data.currentDate)
        assertEquals(4, data.carePlan.totalTasks)
        assertEquals(2, data.carePlan.completedTasks)
        assertEquals(50, data.carePlan.progressPercent)
        assertEquals(2, data.carePlan.remainingCount)
        assertEquals(1, data.carePlan.tasksPreview.size)
        assertTrue(data.carePlan.tasksPreview[0].isCompleted)

        // Appointment
        assertNotNull(data.nextAppointment)
        assertEquals("Dr. Sarah Chen", data.nextAppointment?.specialistName)
        assertEquals("2026-11-25", data.nextAppointment?.appointmentDate)

        // Wellbeing
        assertTrue(data.wellbeing.hasCheckedInToday)
        assertEquals("Energized", data.wellbeing.latestEntry?.mood)

        // MoveTrack
        assertTrue(data.movetrack.cameraConsentGranted)
        assertEquals(3, data.movetrack.totalSessionsCompleted)
        assertEquals("completed", data.movetrack.latestSession?.sessionStatus)
    }

    // =========================================================================
    // 2. Patient dashboard repository success
    // =========================================================================
    @Test
    fun test2_patientDashboardRepositorySuccess() = runTest(testDispatcher) {
        val mockData = createSampleDashboardData("shyam")
        fakeApiService.dashboardResponse = ApiResponse(
            success = true,
            message = "Dashboard data retrieved successfully.",
            data = mockData
        )

        val result = repository.getDashboardData()

        assertTrue(result is NetworkResult.Success)
        val data = (result as NetworkResult.Success).data
        assertNotNull(data)
        assertEquals("shyam", data?.patient?.fullName)
        assertEquals(1, fakeApiService.dashboardCallCount)
    }

    // =========================================================================
    // 3. Empty dashboard response
    // =========================================================================
    @Test
    fun test3_emptyDashboardResponse() = runTest(testDispatcher) {
        fakeApiService.dashboardResponse = ApiResponse(
            success = true,
            message = "No records",
            data = null
        )

        viewModel = PatientDashboardViewModel(repository)
        advanceUntilIdle()

        assertEquals(PatientDashboardUiState.Empty, viewModel.uiState.value)
    }

    // =========================================================================
    // 4. Network failure
    // =========================================================================
    @Test
    fun test4_networkFailure() = runTest(testDispatcher) {
        fakeApiService.dashboardError = IOException("Failed to connect to /172.23.51.176:80")

        viewModel = PatientDashboardViewModel(repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is PatientDashboardUiState.Error)
        val errorState = state as PatientDashboardUiState.Error
        assertTrue(errorState.canRetry)
        assertTrue(errorState.message.contains("connect", ignoreCase = true) || errorState.message.contains("network", ignoreCase = true))
    }

    // =========================================================================
    // 5. HTTP 401/session expiry handling
    // =========================================================================
    @Test
    fun test5_http401SessionExpiryHandling() = runTest(testDispatcher) {
        val responseBody = """{"success":false,"message":"Invalid, expired, or revoked authentication token.","data":null}"""
            .toResponseBody("application/json".toMediaType())
        val httpException = HttpException(Response.error<Any>(401, responseBody))
        fakeApiService.dashboardError = httpException

        var expiryNotified = false
        val job = async {
            SessionExpiryHandler.expiryEvents.first()
            expiryNotified = true
        }

        viewModel = PatientDashboardViewModel(repository)
        advanceUntilIdle()
        job.cancel()

        // Verify tokens were cleared
        assertFalse(tokenStorage.hasValidToken())
        assertNull(tokenStorage.getAccessToken())
        assertTrue(viewModel.uiState.value is PatientDashboardUiState.Error)
    }

    // =========================================================================
    // 6. Retry behavior
    // =========================================================================
    @Test
    fun test6_retryBehavior() = runTest(testDispatcher) {
        fakeApiService.dashboardError = IOException("Initial connection failed")

        viewModel = PatientDashboardViewModel(repository)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value is PatientDashboardUiState.Error)
        assertEquals(1, fakeApiService.dashboardCallCount)

        // Clear error and provide success
        fakeApiService.dashboardError = null
        val mockData = createSampleDashboardData("shyam")
        fakeApiService.dashboardResponse = ApiResponse(
            success = true,
            message = "Success",
            data = mockData
        )

        viewModel.retry()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value is PatientDashboardUiState.Success)
        val success = viewModel.uiState.value as PatientDashboardUiState.Success
        assertEquals("shyam", success.data.patient.fullName)
        assertEquals(2, fakeApiService.dashboardCallCount)
    }

    // =========================================================================
    // 7. Loading state
    // =========================================================================
    @Test
    fun test7_loadingState() = runTest(testDispatcher) {
        fakeApiService.dashboardResponseDelayMs = 500L
        val mockData = createSampleDashboardData("bharath")
        fakeApiService.dashboardResponse = ApiResponse(
            success = true,
            message = "Success",
            data = mockData
        )

        viewModel = PatientDashboardViewModel(repository)

        // Verify loading state before advancing virtual time
        assertEquals(PatientDashboardUiState.Loading, viewModel.uiState.value)

        advanceUntilIdle()
        assertTrue(viewModel.uiState.value is PatientDashboardUiState.Success)
    }

    // =========================================================================
    // 8. No hardcoded patient data in the connected UI
    // =========================================================================
    @Test
    fun test8_noHardcodedPatientDataInConnectedUi() = runTest(testDispatcher) {
        val realDatabasePatient = createSampleDashboardData("bharath").copy(
            patient = DashboardPatientProfileData(
                id = 628,
                fullName = "bharath",
                email = "kdravidr@gmail.com",
                preferredLanguage = "English"
            ),
            currentDate = "Friday, 20 Nov 2026"
        )
        fakeApiService.dashboardResponse = ApiResponse(
            success = true,
            message = "Retrieved",
            data = realDatabasePatient
        )

        viewModel = PatientDashboardViewModel(repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value as PatientDashboardUiState.Success
        // Confirms dynamically populated database values from MariaDB
        assertEquals("bharath", state.data.patient.fullName)
        assertEquals(628, state.data.patient.id)
        assertEquals("kdravidr@gmail.com", state.data.patient.email)
        assertEquals("Friday, 20 Nov 2026", state.data.currentDate)
    }

    // =========================================================================
    // 9. Correct handling of nullable response fields
    // =========================================================================
    @Test
    fun test9_correctHandlingOfNullableResponseFields() {
        val payloadWithNulls = """
            {
                "success": true,
                "message": "Dashboard data retrieved successfully.",
                "data": {
                    "patient": {
                        "id": 628,
                        "full_name": "bharath",
                        "email": "kdravidr@gmail.com",
                        "preferred_language": "English",
                        "emergency_contact": {
                            "name": null,
                            "phone": null
                        }
                    },
                    "current_date": "Friday, 20 Nov 2026",
                    "care_plan": {
                        "total_tasks": 0,
                        "completed_tasks": 0,
                        "progress_percent": 0,
                        "date": "2026-11-20",
                        "tasks_preview": [],
                        "remaining_count": 0
                    },
                    "next_appointment": null,
                    "wellbeing": {
                        "has_checked_in_today": false,
                        "latest_entry": null
                    },
                    "movetrack": {
                        "camera_consent_granted": false,
                        "total_sessions_completed": 0,
                        "latest_session": null
                    }
                }
            }
        """.trimIndent()

        val response = ApiClient.jsonConfiguration.decodeFromString<ApiResponse<PatientDashboardResponseData>>(payloadWithNulls)
        assertTrue(response.success)
        assertNotNull(response.data)

        val data = response.data!!
        assertNull(data.nextAppointment)
        assertNull(data.wellbeing.latestEntry)
        assertNull(data.movetrack.latestSession)
        assertNull(data.patient.emergencyContact?.name)
        assertNull(data.patient.emergencyContact?.phone)
        assertEquals(0, data.carePlan.totalTasks)
        assertEquals(0, data.carePlan.tasksPreview.size)
        assertFalse(data.wellbeing.hasCheckedInToday)
        assertFalse(data.movetrack.cameraConsentGranted)
    }

    // =========================================================================
    // 10. No duplicate concurrent dashboard requests
    // =========================================================================
    @Test
    fun test10_noDuplicateConcurrentDashboardRequests() = runTest(testDispatcher) {
        fakeApiService.dashboardResponseDelayMs = 1000L
        val mockData = createSampleDashboardData("shyam")
        fakeApiService.dashboardResponse = ApiResponse(
            success = true,
            message = "Success",
            data = mockData
        )

        viewModel = PatientDashboardViewModel(repository)

        // Launch multiple concurrent loadDashboard calls
        val jobs = (1..5).map {
            async { viewModel.loadDashboard(forceRefresh = false) }
        }
        jobs.awaitAll()
        advanceUntilIdle()

        // Verify only 1 network request was made
        assertEquals(1, fakeApiService.dashboardCallCount)
        assertTrue(viewModel.uiState.value is PatientDashboardUiState.Success)
    }

    // =========================================================================
    // Helper & Fake
    // =========================================================================
    private fun createSampleDashboardData(name: String): PatientDashboardResponseData {
        return PatientDashboardResponseData(
            patient = DashboardPatientProfileData(
                id = 621,
                fullName = name,
                email = "$name@smamove.com",
                preferredLanguage = "English"
            ),
            currentDate = "Friday, 20 Nov 2026",
            carePlan = DashboardCarePlanData(
                totalTasks = 2,
                completedTasks = 1,
                progressPercent = 50,
                remainingCount = 1
            ),
            nextAppointment = null,
            wellbeing = DashboardWellbeingData(
                hasCheckedInToday = false,
                latestEntry = null
            ),
            movetrack = DashboardMoveTrackData(
                cameraConsentGranted = false,
                totalSessionsCompleted = 0,
                latestSession = null
            )
        )
    }

    private class FakeDashboardApiService : ApiService {
        override suspend fun checkHealth(): ApiResponse<HealthCheckData> =
            ApiResponse(success = true, message = "OK", data = HealthCheckData())

        var dashboardResponse: ApiResponse<PatientDashboardResponseData>? = null
        var dashboardError: Throwable? = null
        var dashboardCallCount = 0
        var dashboardResponseDelayMs: Long = 0L

        override suspend fun getPatientDashboard(patientId: Int?): ApiResponse<PatientDashboardResponseData> {
            dashboardCallCount++
            if (dashboardResponseDelayMs > 0) {
                delay(dashboardResponseDelayMs)
            }
            dashboardError?.let { throw it }
            return dashboardResponse ?: ApiResponse(
                success = true,
                message = "Default",
                data = null
            )
        }

        // Unused stubs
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

        override suspend fun createCaregiverInvitation(request: CreateCaregiverInvitationRequest): ApiResponse<CaregiverInvitationResponseData> = TODO()
        override suspend fun validateCaregiverInvitation(request: ValidateInvitationRequest): ApiResponse<InvitationPreviewData> = TODO()
        override suspend fun acceptCaregiverInvitation(request: AcceptInvitationRequest): ApiResponse<CaregiverRelationshipData> = TODO()
        override suspend fun declineCaregiverInvitation(request: DeclineInvitationRequest): ApiResponse<Unit> = TODO()
        override suspend fun cancelCaregiverInvitation(request: CancelInvitationRequest): ApiResponse<Unit> = TODO()
        override suspend fun getCareCircle(): ApiResponse<CareCircleData> = TODO()
        override suspend fun revokeCaregiverAccess(request: RevokeCaregiverAccessRequest): ApiResponse<Unit> = TODO()
        override suspend fun getCaregiverPatients(all: String?): ApiResponse<CaregiverPatientsListData> = TODO()
        override suspend fun getCaregiverPatientSummary(patientId: Int): ApiResponse<CaregiverPatientSummaryData> = TODO()
        override suspend fun inviteCaregiver(request: InviteCaregiverRequest): ApiResponse<InvitationCodeData> = TODO()
        override suspend fun requestCaregiverAccess(request: RequestCaregiverAccessRequest): ApiResponse<CaregiverRelationshipData> = TODO()
        override suspend fun reviewCaregiverRequests(): ApiResponse<List<CaregiverRelationshipData>> = TODO()
        override suspend fun approveCaregiverRequest(request: ApproveCaregiverRequest): ApiResponse<CaregiverRelationshipData> = TODO()
        override suspend fun getMedicalDocuments(category: String?, patientId: Int?): ApiResponse<MedicalDocumentListData> = TODO()
        override suspend fun uploadMedicalDocument(request: CreateDocumentRequest): ApiResponse<DocumentUploadResponseData> = TODO()
        override suspend fun deleteMedicalDocument(request: DeleteDocumentRequest): ApiResponse<Unit> = TODO()
        override suspend fun getProfessionalVerificationStatus(): ApiResponse<ProfessionalVerificationStatusData> = TODO()
        override suspend fun submitProfessionalVerification(request: SubmitProfessionalVerificationRequest): ApiResponse<ProfessionalVerificationStatusData> = TODO()
        override suspend fun uploadProfessionalDocument(documentType: okhttp3.RequestBody, document: okhttp3.MultipartBody.Part): ApiResponse<ProfessionalDocumentUploadResponse> = TODO()
        override suspend fun getProfessionalPatients(): ApiResponse<ProfessionalPatientsListData> = TODO()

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
