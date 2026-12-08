package com.smamove.android.feature.caregiver

import com.smamove.android.core.network.ApiErrorParser
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.*
import com.smamove.android.core.security.TokenStorage
import com.smamove.android.navigation.SessionExpiryHandler
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException

/**
 * Repository coordinating patient-caregiver invitations, CareCircle management,
 * authorization governance, and caregiver view of patient care plan data.
 */
class CareCircleRepository(
    private val apiService: ApiService,
    private val tokenStorage: TokenStorage,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    /**
     * Patient creates a secure caregiver invitation code (Workflow A).
     */
    suspend fun createInvitation(
        request: CreateCaregiverInvitationRequest
    ): NetworkResult<CaregiverInvitationResponseData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.createCaregiverInvitation(request)
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to generate caregiver invitation." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Patient retrieves connected caregivers, pending approval requests, and active invitations.
     */
    suspend fun getCareCircle(): NetworkResult<CareCircleData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.getCareCircle()
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load CareCircle." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Caregiver validates an invitation code and previews patient identity & permissions.
     */
    suspend fun validateInvitation(
        code: String
    ): NetworkResult<InvitationPreviewData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.validateCaregiverInvitation(
                ValidateInvitationRequest(invitationCode = code.trim().uppercase())
            )
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Invalid invitation code." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Caregiver accepts a patient invitation (Workflow B).
     */
    suspend fun acceptInvitation(
        code: String
    ): NetworkResult<CaregiverRelationshipData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.acceptCaregiverInvitation(
                AcceptInvitationRequest(invitationCode = code.trim().uppercase())
            )
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to accept invitation." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Caregiver declines a patient invitation.
     */
    suspend fun declineInvitation(
        code: String
    ): NetworkResult<Unit> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.declineCaregiverInvitation(
                DeclineInvitationRequest(invitationCode = code.trim().uppercase())
            )
            if (response.success) {
                NetworkResult.Success(Unit, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to decline invitation." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Patient cancels an unaccepted outgoing invitation.
     */
    suspend fun cancelInvitation(
        invitationId: Int
    ): NetworkResult<Unit> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.cancelCaregiverInvitation(
                CancelInvitationRequest(invitationId = invitationId)
            )
            if (response.success) {
                NetworkResult.Success(Unit, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to cancel invitation." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Patient approves a pending caregiver request with defined permissions (Workflow C).
     */
    suspend fun approveRequest(
        relationshipId: Int,
        canViewCarePlan: Boolean = true,
        canReceiveSummaries: Boolean = true,
        canEditAssistance: Boolean = false
    ): NetworkResult<CaregiverRelationshipData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.approveCaregiverRequest(
                ApproveCaregiverRequest(
                    relationshipId = relationshipId,
                    action = "approve",
                    canViewCarePlan = canViewCarePlan,
                    canReceiveSummaries = canReceiveSummaries,
                    canEditAssistance = canEditAssistance
                )
            )
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to approve caregiver." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Patient declines a pending caregiver request.
     */
    suspend fun rejectRequest(
        relationshipId: Int
    ): NetworkResult<CaregiverRelationshipData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.approveCaregiverRequest(
                ApproveCaregiverRequest(
                    relationshipId = relationshipId,
                    action = "reject"
                )
            )
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to reject caregiver request." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Revoke caregiver access relationship.
     */
    suspend fun revokeAccess(
        relationshipId: Int
    ): NetworkResult<Unit> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.revokeCaregiverAccess(
                RevokeCaregiverAccessRequest(relationshipId = relationshipId)
            )
            if (response.success) {
                NetworkResult.Success(Unit, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to revoke caregiver access." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Identity-aware search for registered healthcare professionals.
     */
    suspend fun searchProfessionals(query: String): NetworkResult<List<DirectoryProfessionalItem>> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.searchProfessionals(query)
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data.professionals, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to search healthcare professionals." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Patient sends a pending connection request to a selected healthcare professional.
     */
    suspend fun requestProfessionalConnection(
        professionalUserId: Int,
        clinicalScope: String = "Physical Therapy & Respiratory Monitoring"
    ): NetworkResult<Unit> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.authorizeHealthcareProfessional(
                AuthorizeProfessionalRequest(
                    professionalUserId = professionalUserId,
                    action = "request",
                    clinicalScope = clinicalScope
                )
            )
            if (response.success) {
                NetworkResult.Success(Unit, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to send connection request." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Caregiver retrieves incoming active invitations addressed to them.
     */
    suspend fun getIncomingInvitations(): NetworkResult<List<InvitationPreviewData>> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.getIncomingCaregiverInvitations()
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data.invitations, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load incoming invitations." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Patient authorizes a healthcare professional for clinical monitoring.
     */
    suspend fun authorizeProfessional(
        professionalUserId: Int,
        clinicalScope: String = "Physical Therapy & Respiratory Monitoring",
        clinicalNotesAccess: Boolean = false,
        carePlanManageAccess: Boolean = false
    ): NetworkResult<Unit> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.authorizeHealthcareProfessional(
                AuthorizeProfessionalRequest(
                    professionalUserId = professionalUserId,
                    action = "authorize",
                    clinicalScope = clinicalScope,
                    clinicalNotesAccess = clinicalNotesAccess,
                    carePlanManageAccess = carePlanManageAccess
                )
            )
            if (response.success) {
                NetworkResult.Success(Unit, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to authorize healthcare professional." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Patient revokes clinical access for a healthcare professional.
     */
    suspend fun revokeProfessional(
        professionalUserId: Int,
        reason: String? = null
    ): NetworkResult<Unit> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.authorizeHealthcareProfessional(
                AuthorizeProfessionalRequest(
                    professionalUserId = professionalUserId,
                    action = "revoke",
                    reason = reason
                )
            )
            if (response.success) {
                NetworkResult.Success(Unit, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to revoke clinical access." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Caregiver retrieves authorized patients list (GET /api/caregiver/patients.php).
     */
    suspend fun getCaregiverPatients(): NetworkResult<CaregiverPatientsListData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.getCaregiverPatients()
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load authorized patients." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Caregiver retrieves authorized patient summary (GET /api/caregiver/patient_summary.php).
     */
    suspend fun getPatientSummary(
        patientId: Int
    ): NetworkResult<CaregiverPatientSummaryData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.getCaregiverPatientSummary(patientId)
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load patient summary." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Caregiver retrieves patient care tasks when can_view_care_plan is permitted.
     */
    suspend fun getPatientCareTasks(
        patientId: Int,
        date: String? = null
    ): NetworkResult<List<CareTaskData>> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.getCareTasks(date = date, patientId = patientId)
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data.tasks, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load care plan tasks." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Caregiver retrieves patient latest wellbeing entry when permitted.
     */
    suspend fun getPatientLatestJournal(
        patientId: Int
    ): NetworkResult<JournalEntryData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.getLatestJournalEntry(patientId = patientId)
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load wellbeing updates." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Caregiver assists/toggles a permitted care task for an authorized patient.
     */
    suspend fun assistPatientTask(
        patientId: Int,
        taskId: Int,
        isCompleted: Boolean
    ): NetworkResult<ToggleTaskData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.toggleCareTask(
                ToggleTaskRequest(
                    taskId = taskId,
                    isCompleted = isCompleted,
                    patientId = patientId
                )
            )
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to update patient task." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    suspend fun getPatientCarePlanFull(
        patientId: Int,
        date: String? = null
    ): NetworkResult<CarePlanResponseData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.getCareTasks(date = date, patientId = patientId)
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load patient care plan." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    suspend fun scheduleCareTask(
        request: ScheduleCareTaskRequest
    ): NetworkResult<CareTaskData?> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.scheduleCareTask(request)
            if (response.success) {
                NetworkResult.Success(response.data?.task, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to schedule care task." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    suspend fun updateCareTask(
        request: UpdateCareTaskRequest
    ): NetworkResult<CareTaskData?> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.updateCareTask(request)
            if (response.success) {
                NetworkResult.Success(response.data?.task, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to update care task." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    suspend fun cancelCareTask(
        request: CancelCareTaskRequest
    ): NetworkResult<Unit> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.cancelCareTask(request)
            if (response.success) {
                NetworkResult.Success(Unit, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to cancel care task." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    suspend fun markAssistanceProvided(
        patientId: Int,
        taskId: Int,
        occurrenceDate: String? = null,
        note: String? = null
    ): NetworkResult<Unit> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.updateCareTaskStatus(
                UpdateTaskStatusRequest(
                    taskId = taskId,
                    status = "assistance_provided",
                    occurrenceDate = occurrenceDate,
                    patientId = patientId,
                    note = note?.takeIf { it.isNotBlank() }
                )
            )
            if (response.success) {
                NetworkResult.Success(Unit, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to record assistance provided." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    suspend fun updateCaregiverPermissions(
        request: UpdateCaregiverPermissionsRequest
    ): NetworkResult<Unit> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.updateCaregiverPermissions(request)
            if (response.success) {
                NetworkResult.Success(Unit, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to update caregiver permissions." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    suspend fun getConsents(): NetworkResult<ConsentPreferencesData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.getConsents()
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load consent preferences." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    suspend fun updateConsent(
        consentType: String,
        isGranted: Boolean
    ): NetworkResult<ConsentPreferencesData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.updateConsent(
                UpdateConsentRequest(consentType = consentType, isGranted = isGranted)
            )
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to update consent preference." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    suspend fun getPatientAppointments(
        patientId: Int
    ): NetworkResult<AppointmentListData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.getAppointments(patientId = patientId)
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load patient appointments." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    suspend fun getPatientMoveTrackSessions(
        patientId: Int,
        limit: Int = 10
    ): NetworkResult<MoveTrackSessionsListData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.getMoveTrackSessions(
                patientId = patientId.toLong(),
                limit = limit.coerceIn(1, 50)
            )
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load MoveTrack summaries." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    private fun <T> handleHttpException(e: HttpException, requestEpoch: Long): NetworkResult<T> {
        if (e.code() == 401) {
            val isStillCurrent = (requestEpoch == SessionExpiryHandler.currentEpoch())
            if (isStillCurrent) {
                tokenStorage.clearTokens()
                tokenStorage.clearSession()
                SessionExpiryHandler.notifySessionExpired(requestEpoch)
            }
        }
        val parsed = e.response()?.let { ApiErrorParser.parseError(it) }
        return NetworkResult.Error(
            message = parsed?.message ?: ApiErrorParser.getDefaultMessage(e.code()),
            statusCode = e.code(),
            throwable = e
        )
    }
}
