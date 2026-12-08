
package com.smamove.android.core.network
import com.smamove.android.core.network.dto.AppointmentListData
import com.smamove.android.core.network.dto.*
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query
import retrofit2.http.Streaming
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody

/**
 * Retrofit contract for SMA-Move backend endpoints.
 *
 * All responses use the standard ApiResponse envelope.
 * Authentication is handled by the configured OkHttp interceptor.
 */
interface ApiService {

    // --------------------------------------------------
    // HEALTH & INFRASTRUCTURE
    // --------------------------------------------------

    @GET("health.php")
    suspend fun checkHealth(): ApiResponse<HealthCheckData>

    // --------------------------------------------------
    // AUTHENTICATION
    // --------------------------------------------------

    @POST("auth/login.php")
    suspend fun login(
        @Body request: LoginRequest
    ): ApiResponse<LoginData>

    @POST("auth/signup.php")
    suspend fun signup(
        @Body request: SignupRequest
    ): ApiResponse<UserData>

    @POST("auth/verify_email.php")
    suspend fun verifyEmail(
        @Body request: VerifyEmailRequest
    ): ApiResponse<Unit>

    @GET("auth/me.php")
    suspend fun getCurrentUser(): ApiResponse<UserData>

    @POST("auth/logout.php")
    suspend fun logout(): ApiResponse<Unit>

    @POST("auth/forgot_password.php")
    suspend fun forgotPassword(
        @Body request: ForgotPasswordRequest
    ): ApiResponse<ForgotPasswordData>

    @POST("auth/reset_password.php")
    suspend fun resetPassword(
        @Body request: ResetPasswordRequest
    ): ApiResponse<Unit>


    // --------------------------------------------------
    // PATIENT DASHBOARD
    // --------------------------------------------------

    @GET("patient/dashboard.php")
    suspend fun getPatientDashboard(
        @Query("patient_id") patientId: Int? = null
    ): ApiResponse<PatientDashboardResponseData>


    // --------------------------------------------------
    // CARE PLAN
    // --------------------------------------------------

    @GET("careplan/tasks.php")
    suspend fun getCareTasks(
        @Query("date") date: String? = null,
        @Query("patient_id") patientId: Int? = null
    ): ApiResponse<CarePlanResponseData>

    @GET("careplan/task_details.php")
    suspend fun getCareTaskDetails(
        @Query("task_id") taskId: Int,
        @Query("date") date: String? = null,
        @Query("patient_id") patientId: Int? = null
    ): ApiResponse<CareTaskData>

    @POST("careplan/toggle_task.php")
    suspend fun toggleCareTask(
        @Body request: ToggleTaskRequest
    ): ApiResponse<ToggleTaskData>

    @POST("careplan/create_task.php")
    suspend fun scheduleCareTask(
        @Body request: ScheduleCareTaskRequest
    ): ApiResponse<CareTaskMutationResponseData>

    @POST("careplan/update_task.php")
    suspend fun updateCareTask(
        @Body request: UpdateCareTaskRequest
    ): ApiResponse<CareTaskMutationResponseData>

    @POST("careplan/cancel_task.php")
    suspend fun cancelCareTask(
        @Body request: CancelCareTaskRequest
    ): ApiResponse<Unit>

    @POST("careplan/update_status.php")
    suspend fun updateCareTaskStatus(
        @Body request: UpdateTaskStatusRequest
    ): ApiResponse<CareTaskMutationResponseData>

    @GET("careplan/recommendations.php")
    suspend fun getCareRecommendations(
        @Query("patient_id") patientId: Int? = null
    ): ApiResponse<CareRecommendationsListData>

    @POST("careplan/recommend_task.php")
    suspend fun recommendCareTask(
        @Body request: RecommendCareTaskRequest
    ): ApiResponse<CareRecommendationMutationData>

    @POST("careplan/respond_recommendation.php")
    suspend fun respondToRecommendation(
        @Body request: RespondRecommendationRequest
    ): ApiResponse<CareRecommendationMutationData>

    @GET("careplan/history.php")
    suspend fun getCareTaskHistory(
        @Query("patient_id") patientId: Int? = null,
        @Query("task_id") taskId: Int? = null
    ): ApiResponse<CareTaskHistoryResponseData>


    // --------------------------------------------------
    // APPOINTMENTS
    // --------------------------------------------------

    @GET("appointments/list.php")
    suspend fun getAppointments(
        @Query("patient_id") patientId: Int? = null
    ): ApiResponse<AppointmentListData>

    @GET("appointments/details.php")
    suspend fun getAppointmentDetails(
        @Query("id") id: Int
    ): ApiResponse<AppointmentData>

    @POST("appointments/create.php")
    suspend fun createAppointment(
        @Body request: CreateAppointmentRequest
    ): ApiResponse<AppointmentData>

    @POST("appointments/update_status.php")
    suspend fun updateAppointmentStatus(
        @Body request: UpdateAppointmentStatusRequest
    ): ApiResponse<AppointmentData>


    // --------------------------------------------------
    // WELLBEING JOURNAL
    // --------------------------------------------------

    @GET("journal/list.php")
    suspend fun getJournalEntries(
        @Query("patient_id") patientId: Int? = null
    ): ApiResponse<List<JournalEntryData>>

    @POST("journal/create.php")
    suspend fun createJournalEntry(
        @Body request: CreateJournalRequest
    ): ApiResponse<CreateJournalResponseData>

    @GET("journal/latest.php")
    suspend fun getLatestJournalEntry(
        @Query("patient_id") patientId: Int? = null
    ): ApiResponse<JournalEntryData>


    // --------------------------------------------------
    // CONSENT GOVERNANCE
    // --------------------------------------------------

    @GET("consent/get_consent.php")
    suspend fun getConsents(): ApiResponse<ConsentPreferencesData>

    @POST("consent/update_consent.php")
    suspend fun updateConsent(
        @Body request: UpdateConsentRequest
    ): ApiResponse<ConsentPreferencesData>


    // --------------------------------------------------
    // MOVETRACK SESSION MANAGEMENT
    // --------------------------------------------------

    /**
     * Start a patient-owned MoveTrack session.
     *
     * Backend:
     * POST movetrack/start_session.php
     *
     * The PHP endpoint currently validates an empty request.
     * Camera-tracking consent is enforced by the backend.
     */
    @POST("movetrack/start_session.php")
    suspend fun startMoveTrackSession(
        @Body request: StartSessionRequest = StartSessionRequest()
    ): ApiResponse<StartSessionData>


    /**
     * Complete a MoveTrack session.
     *
     * Backend:
     * POST movetrack/complete_session.php
     *
     * Only patients can complete their own sessions.
     * Duration must be between 1 and 86400 seconds.
     *
     * Optional measurement fields must be omitted
     * when actual measurements are unavailable.
     */
    @POST("movetrack/complete_session.php")
    suspend fun completeMoveTrackSession(
        @Body request: CompleteSessionRequest
    ): ApiResponse<MoveTrackSessionData>


    /**
     * Abort an in-progress MoveTrack session.
     *
     * Backend:
     * POST movetrack/abort_session.php
     */
    @POST("movetrack/abort_session.php")
    suspend fun abortMoveTrackSession(
        @Body request: AbortSessionRequest
    ): ApiResponse<MoveTrackSessionData>


    /**
     * Retrieve MoveTrack session history.
     *
     * Backend:
     * GET movetrack/sessions.php
     *
     * Patient:
     * No patient_id required.
     *
     * Professional:
     * patient_id required and authorization verified.
     *
     * Caregiver:
     * patient_id required and caregiver permissions verified.
     *
     * Backend returns:
     * total, sessions, disclaimer.
     */
    @GET("movetrack/sessions.php")
    suspend fun getMoveTrackSessions(
        @Query("patient_id") patientId: Long? = null,
        @Query("limit") limit: Int = 20
    ): ApiResponse<MoveTrackSessionsListData>


    /**
     * Retrieve an individual MoveTrack session.
     *
     * Backend:
     * GET movetrack/session_details.php
     *
     * session_uuid is mandatory.
     * patient_id is required for professional/caregiver access.
     */
    @GET("movetrack/session_details.php")
    suspend fun getMoveTrackSessionDetails(
        @Query("session_uuid") sessionUuid: String,
        @Query("patient_id") patientId: Long? = null
    ): ApiResponse<MoveTrackSessionData>


    // --------------------------------------------------
    // CAREGIVER COORDINATION
    // --------------------------------------------------

    @POST("caregiver/invite.php")
    suspend fun createCaregiverInvitation(
        @Body request: CreateCaregiverInvitationRequest
    ): ApiResponse<CaregiverInvitationResponseData>

    @POST("caregiver/invite.php")
    suspend fun inviteCaregiver(
        @Body request: InviteCaregiverRequest
    ): ApiResponse<InvitationCodeData>

    @POST("caregiver/validate_invitation.php")
    suspend fun validateCaregiverInvitation(
        @Body request: ValidateInvitationRequest
    ): ApiResponse<InvitationPreviewData>

    @POST("caregiver/accept_invitation.php")
    suspend fun acceptCaregiverInvitation(
        @Body request: AcceptInvitationRequest
    ): ApiResponse<CaregiverRelationshipData>

    @POST("caregiver/decline_invitation.php")
    suspend fun declineCaregiverInvitation(
        @Body request: DeclineInvitationRequest
    ): ApiResponse<Unit>

    @POST("caregiver/cancel_invitation.php")
    suspend fun cancelCaregiverInvitation(
        @Body request: CancelInvitationRequest
    ): ApiResponse<Unit>

    @POST("caregiver/request_access.php")
    suspend fun requestCaregiverAccess(
        @Body request: RequestCaregiverAccessRequest
    ): ApiResponse<CaregiverRelationshipData>

    @GET("caregiver/incoming_invitations.php")
    suspend fun getIncomingCaregiverInvitations(): ApiResponse<IncomingInvitationsListData>

    @GET("caregiver/review_requests.php")
    suspend fun getCareCircle(): ApiResponse<CareCircleData>

    @GET("caregiver/review_requests.php")
    suspend fun reviewCaregiverRequests():
            ApiResponse<List<CaregiverRelationshipData>>

    @POST("caregiver/approve_request.php")
    suspend fun approveCaregiverRequest(
        @Body request: ApproveCaregiverRequest
    ): ApiResponse<CaregiverRelationshipData>

    @POST("caregiver/revoke_access.php")
    suspend fun revokeCaregiverAccess(
        @Body request: RevokeCaregiverAccessRequest
    ): ApiResponse<Unit>

    @POST("caregiver/update_permissions.php")
    suspend fun updateCaregiverPermissions(
        @Body request: UpdateCaregiverPermissionsRequest
    ): ApiResponse<Unit>

    @GET("caregiver/patients.php")
    suspend fun getCaregiverPatients(
        @Query("all") all: String? = null
    ): ApiResponse<CaregiverPatientsListData>

    @GET("caregiver/patient_summary.php")
    suspend fun getCaregiverPatientSummary(
        @Query("patient_id") patientId: Int
    ): ApiResponse<CaregiverPatientSummaryData>


    // --------------------------------------------------
    // MEDICAL RECORDS & DOCUMENTS
    // --------------------------------------------------

    @GET("documents/list.php")
    suspend fun getMedicalDocuments(
        @Query("category") category: String? = null,
        @Query("patient_id") patientId: Int? = null
    ): ApiResponse<MedicalDocumentListData>

    @POST("documents/upload.php")
    suspend fun uploadMedicalDocument(
        @Body request: CreateDocumentRequest
    ): ApiResponse<DocumentUploadResponseData>

    @POST("documents/delete.php")
    suspend fun deleteMedicalDocument(
        @Body request: DeleteDocumentRequest
    ): ApiResponse<Unit>


    // --------------------------------------------------
    // HEALTHCARE PROFESSIONAL VERIFICATION & CLINICAL ACCESS
    // --------------------------------------------------

    @GET("professional/verification_status.php")
    suspend fun getProfessionalVerificationStatus(): ApiResponse<ProfessionalVerificationStatusData>

    @POST("professional/submit_verification.php")
    suspend fun submitProfessionalVerification(
        @Body request: SubmitProfessionalVerificationRequest
    ): ApiResponse<ProfessionalVerificationStatusData>

    @Multipart
    @POST("professional/upload_document.php")
    suspend fun uploadProfessionalDocument(
        @Part("document_type") documentType: RequestBody,
        @Part document: MultipartBody.Part
    ): ApiResponse<ProfessionalDocumentUploadResponse>

    @GET("professional/patients.php")
    suspend fun getProfessionalPatients(): ApiResponse<ProfessionalPatientsListData>

    @GET("professional/patient_clinical_data.php")
    suspend fun getAuthorizedPatientClinicalData(
        @Query("patient_id") patientId: Int
    ): ApiResponse<PatientClinicalDataResponse>

    @GET("professional/search.php")
    suspend fun searchProfessionals(
        @Query("q") query: String
    ): ApiResponse<ProfessionalDirectoryResponseData>

    @POST("professional/respond_request.php")
    suspend fun respondToPatientRequest(
        @Body request: RespondProfessionalRequestPayload
    ): ApiResponse<Unit>

    @POST("professional/authorize_patient.php")
    suspend fun authorizeHealthcareProfessional(
        @Body request: AuthorizeProfessionalRequest
    ): ApiResponse<Unit>

    // --------------------------------------------------
    // PROFILE PICTURE MANAGEMENT & CLOUD SYNCHRONIZATION
    // --------------------------------------------------

    @GET("profile/avatar.php")
    suspend fun getAvatarMetadata(
        @Query("user_id") targetUserId: Int? = null
    ): ApiResponse<AvatarMetadataDto>

    @Multipart
    @POST("profile/avatar.php")
    suspend fun uploadAvatar(
        @Part avatar: MultipartBody.Part,
        @Query("expected_revision") expectedRevision: Int? = null,
        @Query("force") force: Int? = null
    ): ApiResponse<AvatarMetadataDto>

    @DELETE("profile/avatar.php")
    suspend fun deleteAvatar(): ApiResponse<Unit>

    @Streaming
    @GET("profile/avatar.php")
    suspend fun downloadAvatarImage(
        @Query("raw") raw: Int = 1,
        @Query("user_id") targetUserId: Int? = null
    ): ResponseBody

}
