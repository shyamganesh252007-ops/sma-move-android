package com.smamove.android.feature.caregiver

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.*
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * State representation for CareCircle coordination, caregiver invitations,
 * patient approvals, and caregiver patient dashboards.
 */
data class CareCircleUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val refreshWarning: String? = null,
    val successMessage: String? = null,
    val careCircle: CareCircleData = CareCircleData(),
    val lastCreatedInvitation: CaregiverInvitationResponseData? = null,
    val invitationPreview: InvitationPreviewData? = null,
    val isInvitationAccepted: Boolean = false,
    val caregiverPatients: List<CaregiverPatientItemData> = emptyList(),
    val selectedPatient: CaregiverPatientItemData? = null,
    val selectedPatientSummary: CaregiverPatientSummaryData? = null,
    val selectedPatientTasks: List<CareTaskData> = emptyList(),
    val selectedPatientUpcomingTasks: List<CareTaskData> = emptyList(),
    val selectedPatientAssistanceRequests: List<CareTaskData> = emptyList(),
    val selectedPatientRecentActivity: List<CareTaskActivityItemData> = emptyList(),
    val selectedPatientTaskSummary: CarePlanSummaryData? = null,
    val selectedPatientJournal: JournalEntryData? = null,
    val selectedPatientMoveTrackSessions: List<MoveTrackSessionData> = emptyList(),
    val selectedPatientMoveTrackNotice: String? = null,
    val selectedPatientAppointments: List<AppointmentData> = emptyList(),
    val isLoadingAppointments: Boolean = false,
    val appointmentsError: String? = null,
    val selectedPendingRequest: CaregiverRelationshipData? = null,
    val directoryProfessionals: List<DirectoryProfessionalItem> = emptyList(),
    val isSearchingProfessionals: Boolean = false,
    val incomingInvitations: List<InvitationPreviewData> = emptyList(),
    val isLoadingInvitations: Boolean = false,
    val invitationsError: String? = null,
    val isLoadingPatientDetails: Boolean = false,
    val patientDetailsError: String? = null,
    val clinicalSharingGranted: Boolean = false,
    val isUpdatingConsent: Boolean = false
)

/**
 * Production ViewModel managing CareCircle workflows.
 */
class CareCircleViewModel(
    private val repository: CareCircleRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _uiState = MutableStateFlow(CareCircleUiState())
    val uiState: StateFlow<CareCircleUiState> = _uiState.asStateFlow()

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(error = null, successMessage = null) }
    }

    fun dismissCreatedInvitationDialog() {
        _uiState.update { it.copy(lastCreatedInvitation = null) }
    }

    fun clearInvitationPreview() {
        _uiState.update { it.copy(invitationPreview = null, isInvitationAccepted = false) }
    }

    fun setSelectedPendingRequest(request: CaregiverRelationshipData?) {
        _uiState.update { it.copy(selectedPendingRequest = request) }
    }

    fun setClinicalSharingConsent(granted: Boolean) {
        _uiState.update { it.copy(isUpdatingConsent = true, error = null, successMessage = null) }
        viewModelScope.launch {
            when (val res = withContext(ioDispatcher) { repository.updateConsent("clinical_sharing", granted) }) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isUpdatingConsent = false,
                            clinicalSharingGranted = res.data.clinicalSharing?.isGranted ?: granted,
                            successMessage = if (granted) {
                                "Clinical information sharing consent granted."
                            } else {
                                "Clinical information sharing consent revoked."
                            }
                        )
                    }
                    loadCareCircle(forceRefresh = true)
                }
                is NetworkResult.Error -> {
                    _uiState.update { it.copy(isUpdatingConsent = false, error = res.message) }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    // ==========================================
    // PATIENT WORKFLOWS
    // ==========================================

    /**
     * Load the patient's CareCircle (connected caregivers, pending requests, active invitations).
     */
    fun loadCareCircle(forceRefresh: Boolean = false) {
        if (_uiState.value.isLoading && !forceRefresh) return

        _uiState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                repository.getCareCircle()
            }

            when (result) {
                is NetworkResult.Success -> {
                    val consentRes = withContext(ioDispatcher) { repository.getConsents() }
                    val clinicalGranted = if (consentRes is NetworkResult.Success) {
                        consentRes.data.clinicalSharing?.isGranted == true
                    } else {
                        _uiState.value.clinicalSharingGranted
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            careCircle = result.data,
                            clinicalSharingGranted = clinicalGranted,
                            error = null,
                            refreshWarning = null
                        )
                    }
                }
                is NetworkResult.Error -> {
                    val hasExistingData = _uiState.value.careCircle.connectedCaregivers.isNotEmpty() ||
                            _uiState.value.careCircle.activeInvitations.isNotEmpty() ||
                            _uiState.value.careCircle.pendingRequests.isNotEmpty() ||
                            _uiState.value.careCircle.connectedProfessionals.isNotEmpty()
                    if (hasExistingData) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                refreshWarning = "Unable to refresh CareCircle: ${result.message}",
                                error = null
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                error = result.message,
                                refreshWarning = null
                            )
                        }
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Patient creates a caregiver invitation code (Workflow A).
     */
    fun createInvitation(
        caregiverName: String,
        caregiverContact: String,
        relationshipType: String,
        canViewCarePlan: Boolean,
        canReceiveSummaries: Boolean,
        canEditAssistance: Boolean = false,
        onSuccess: ((CaregiverInvitationResponseData) -> Unit)? = null
    ) {
        if (_uiState.value.isLoading) return

        val trimmedName = caregiverName.trim()
        val trimmedContact = caregiverContact.trim()

        if (trimmedName.isBlank() || trimmedContact.isBlank()) {
            _uiState.update {
                it.copy(error = "Please enter both caregiver name and contact details.")
            }
            return
        }

        _uiState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val request = CreateCaregiverInvitationRequest(
                caregiverName = trimmedName,
                caregiverContact = trimmedContact,
                relationshipType = relationshipType.ifBlank { "Primary Family Member / Caregiver" },
                canViewCarePlan = canViewCarePlan,
                canReceiveSummaries = canReceiveSummaries,
                canEditAssistance = canEditAssistance
            )

            val result = withContext(ioDispatcher) {
                repository.createInvitation(request)
            }

            when (result) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            lastCreatedInvitation = result.data,
                            successMessage = "Invitation code generated successfully.",
                            error = null
                        )
                    }
                    onSuccess?.invoke(result.data)
                    // Refresh care circle state in background
                    loadCareCircle(forceRefresh = true)
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = result.message
                        )
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Patient cancels an active invitation.
     */
    fun cancelInvitation(invitationId: Int) {
        _uiState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                repository.cancelInvitation(invitationId)
            }

            when (result) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            successMessage = "Invitation cancelled successfully."
                        )
                    }
                    loadCareCircle(forceRefresh = true)
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = result.message
                        )
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Patient approves a pending caregiver request (Workflow C).
     */
    fun approvePendingRequest(
        relationshipId: Int,
        canViewCarePlan: Boolean,
        canReceiveSummaries: Boolean,
        canEditAssistance: Boolean = false,
        onSuccess: (() -> Unit)? = null
    ) {
        _uiState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                repository.approveRequest(
                    relationshipId = relationshipId,
                    canViewCarePlan = canViewCarePlan,
                    canReceiveSummaries = canReceiveSummaries,
                    canEditAssistance = canEditAssistance
                )
            }

            when (result) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            selectedPendingRequest = null,
                            successMessage = "Caregiver approved and connected to CareCircle."
                        )
                    }
                    onSuccess?.invoke()
                    loadCareCircle(forceRefresh = true)
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = result.message
                        )
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Patient declines a pending caregiver request.
     */
    fun rejectPendingRequest(
        relationshipId: Int,
        onSuccess: (() -> Unit)? = null
    ) {
        _uiState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                repository.rejectRequest(relationshipId)
            }

            when (result) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            selectedPendingRequest = null,
                            successMessage = "Caregiver request declined."
                        )
                    }
                    onSuccess?.invoke()
                    loadCareCircle(forceRefresh = true)
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = result.message
                        )
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Patient or caregiver revokes an active relationship.
     */
    fun revokeAccess(relationshipId: Int) {
        _uiState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                repository.revokeAccess(relationshipId)
            }

            when (result) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            successMessage = "Caregiver access revoked."
                        )
                    }
                    loadCareCircle(forceRefresh = true)
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = result.message
                        )
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Patient authorizes a healthcare professional for clinical monitoring.
     */
    fun authorizeProfessional(
        professionalUserId: Int,
        clinicalScope: String = "Physical Therapy & Respiratory Monitoring",
        clinicalNotesAccess: Boolean = false,
        carePlanManageAccess: Boolean = false,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                repository.authorizeProfessional(
                    professionalUserId = professionalUserId,
                    clinicalScope = clinicalScope,
                    clinicalNotesAccess = clinicalNotesAccess,
                    carePlanManageAccess = carePlanManageAccess
                )
            }
            when (result) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            successMessage = result.message.ifBlank { "Specialist clinical access authorized." }
                        )
                    }
                    loadCareCircle(forceRefresh = true)
                    onComplete?.invoke(true)
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = result.message
                        )
                    }
                    onComplete?.invoke(false)
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Patient revokes clinical access for a healthcare professional.
     */
    fun revokeProfessional(
        professionalUserId: Int,
        reason: String? = null,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                repository.revokeProfessional(
                    professionalUserId = professionalUserId,
                    reason = reason
                )
            }
            when (result) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            successMessage = result.message.ifBlank { "Clinical access revoked." }
                        )
                    }
                    loadCareCircle(forceRefresh = true)
                    onComplete?.invoke(true)
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = result.message
                        )
                    }
                    onComplete?.invoke(false)
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    // ==========================================
    // CAREGIVER WORKFLOWS
    // ==========================================

    /**
     * Caregiver validates an invitation code to preview patient name and permissions.
     */
    fun validateInvitationCode(code: String) {
        val trimmed = code.trim().uppercase()
        if (trimmed.isBlank()) {
            _uiState.update {
                it.copy(error = "Please enter an invitation code (e.g. SMA-8A1F).")
            }
            return
        }

        _uiState.update {
            it.copy(isLoading = true, error = null, invitationPreview = null)
        }

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                repository.validateInvitation(trimmed)
            }

            when (result) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            invitationPreview = result.data,
                            error = null
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = result.message
                        )
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Caregiver accepts the validated patient invitation (Workflow B).
     */
    fun acceptInvitation(
        code: String,
        onSuccess: (() -> Unit)? = null
    ) {
        val trimmed = code.trim().uppercase()
        if (trimmed.isBlank()) return

        _uiState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                repository.acceptInvitation(trimmed)
            }

            when (result) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isInvitationAccepted = true,
                            invitationPreview = null,
                            successMessage = "CareCircle connection active! You now have access to your loved one's schedule."
                        )
                    }
                    onSuccess?.invoke()
                    loadIncomingInvitations()
                    loadCaregiverPatients(forceRefresh = true)
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = result.message
                        )
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Caregiver declines the patient invitation.
     */
    fun declineInvitation(
        code: String,
        onSuccess: (() -> Unit)? = null
    ) {
        val trimmed = code.trim().uppercase()
        if (trimmed.isBlank()) return

        _uiState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                repository.declineInvitation(trimmed)
            }

            when (result) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            invitationPreview = null,
                            successMessage = "Invitation declined."
                        )
                    }
                    onSuccess?.invoke()
                    loadIncomingInvitations()
                    loadCaregiverPatients(forceRefresh = true)
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = result.message
                        )
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Load list of authorized patients for authenticated caregiver.
     */
    fun loadCaregiverPatients(forceRefresh: Boolean = false) {
        if (_uiState.value.isLoading && !forceRefresh) return

        _uiState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                repository.getCaregiverPatients()
            }

            when (result) {
                is NetworkResult.Success -> {
                    val patients = result.data.patients
                    val currentSelectedId = _uiState.value.selectedPatient?.patientUserId
                    // Preserve currently selected patient if still present; otherwise prioritize approved patient
                    val selected = patients.firstOrNull { it.patientUserId == currentSelectedId }
                        ?: patients.firstOrNull { it.accessStatus == "approved" }
                        ?: patients.firstOrNull()

                    val shouldClearDetails = selected == null || selected.accessStatus != "approved"
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            caregiverPatients = patients,
                            selectedPatient = selected,
                            selectedPatientSummary = if (shouldClearDetails) null else it.selectedPatientSummary,
                            selectedPatientTasks = if (shouldClearDetails) emptyList() else it.selectedPatientTasks,
                            selectedPatientUpcomingTasks = if (shouldClearDetails) emptyList() else it.selectedPatientUpcomingTasks,
                            selectedPatientAssistanceRequests = if (shouldClearDetails) emptyList() else it.selectedPatientAssistanceRequests,
                            selectedPatientRecentActivity = if (shouldClearDetails) emptyList() else it.selectedPatientRecentActivity,
                            selectedPatientTaskSummary = if (shouldClearDetails) null else it.selectedPatientTaskSummary,
                            selectedPatientJournal = if (shouldClearDetails) null else it.selectedPatientJournal,
                            patientDetailsError = null,
                            error = null
                        )
                    }

                    if (selected != null && selected.accessStatus == "approved") {
                        loadPatientDetails(selected.patientUserId)
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = result.message
                        )
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun selectPatient(patient: CaregiverPatientItemData) {
        _uiState.update {
            it.copy(
                selectedPatient = patient,
                selectedPatientSummary = null,
                selectedPatientTasks = emptyList(),
                selectedPatientUpcomingTasks = emptyList(),
                selectedPatientAssistanceRequests = emptyList(),
                selectedPatientRecentActivity = emptyList(),
                selectedPatientTaskSummary = null,
                selectedPatientJournal = null,
                selectedPatientMoveTrackSessions = emptyList(),
                selectedPatientMoveTrackNotice = null,
                selectedPatientAppointments = emptyList(),
                isLoadingAppointments = false,
                appointmentsError = null,
                patientDetailsError = null
            )
        }
        if (patient.accessStatus == "approved") {
            loadPatientDetails(patient.patientUserId)
        }
    }

    /**
     * Load clinical details (tasks and summary) for selected patient.
     */
    fun loadPatientDetails(patientId: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPatientDetails = true, patientDetailsError = null) }

            // Load summary
            when (val summaryResult = withContext(ioDispatcher) { repository.getPatientSummary(patientId) }) {
                is NetworkResult.Success -> {
                    if (_uiState.value.selectedPatient?.patientUserId == patientId) {
                        _uiState.update { it.copy(selectedPatientSummary = summaryResult.data) }
                    }
                }
                is NetworkResult.Error -> Unit
                is NetworkResult.Loading -> Unit
            }

            // Load full care plan (today, upcoming, assistance requests, recent activity) if permitted
            when (val fullPlan = withContext(ioDispatcher) { repository.getPatientCarePlanFull(patientId) }) {
                is NetworkResult.Success -> {
                    if (_uiState.value.selectedPatient?.patientUserId == patientId) {
                        _uiState.update {
                            it.copy(
                                selectedPatientTasks = fullPlan.data.tasks,
                                selectedPatientUpcomingTasks = fullPlan.data.upcomingTasks,
                                selectedPatientAssistanceRequests = fullPlan.data.assistanceRequests,
                                selectedPatientRecentActivity = fullPlan.data.recentActivity,
                                selectedPatientTaskSummary = fullPlan.data.summary,
                                patientDetailsError = null
                            )
                        }
                    }
                }
                is NetworkResult.Error -> {
                    if (_uiState.value.selectedPatient?.patientUserId == patientId) {
                        _uiState.update { it.copy(patientDetailsError = fullPlan.message) }
                    }
                }
                is NetworkResult.Loading -> Unit
            }

            // Load latest wellbeing journal
            when (val journalResult = withContext(ioDispatcher) { repository.getPatientLatestJournal(patientId) }) {
                is NetworkResult.Success -> {
                    if (_uiState.value.selectedPatient?.patientUserId == patientId) {
                        _uiState.update { it.copy(selectedPatientJournal = journalResult.data) }
                    }
                }
                is NetworkResult.Error -> Unit
                is NetworkResult.Loading -> Unit
            }

            // Load MoveTrack summaries if patient allows summaries
            if (_uiState.value.selectedPatient?.canReceiveSummaries == true) {
                when (val mtResult = withContext(ioDispatcher) { repository.getPatientMoveTrackSessions(patientId, limit = 5) }) {
                    is NetworkResult.Success -> {
                        if (_uiState.value.selectedPatient?.patientUserId == patientId) {
                            _uiState.update {
                                it.copy(
                                    selectedPatientMoveTrackSessions = mtResult.data.sessions,
                                    selectedPatientMoveTrackNotice = null
                                )
                            }
                        }
                    }
                    is NetworkResult.Error -> {
                        if (_uiState.value.selectedPatient?.patientUserId == patientId) {
                            val notice = if (mtResult.statusCode == 403) {
                                "Patient has not enabled MoveTrack caregiver sharing in Privacy Settings."
                            } else {
                                mtResult.message
                            }
                            _uiState.update {
                                it.copy(
                                    selectedPatientMoveTrackSessions = emptyList(),
                                    selectedPatientMoveTrackNotice = notice
                                )
                            }
                        }
                    }
                    is NetworkResult.Loading -> Unit
                }
            }

            // Load Appointments if patient granted can_assist_appointments
            if (_uiState.value.selectedPatient?.canAssistAppointments == true) {
                fetchPatientAppointments(patientId)
            }

            if (_uiState.value.selectedPatient?.patientUserId == patientId) {
                _uiState.update { it.copy(isLoadingPatientDetails = false) }
            }
        }
    }

    fun retryLoadPatientAppointments() {
        val patient = _uiState.value.selectedPatient ?: return
        if (patient.accessStatus == "approved" && patient.canAssistAppointments) {
            viewModelScope.launch {
                fetchPatientAppointments(patient.patientUserId)
            }
        }
    }

    private suspend fun fetchPatientAppointments(patientId: Int) {
        _uiState.update { it.copy(isLoadingAppointments = true, appointmentsError = null) }
        when (val apptResult = withContext(ioDispatcher) { repository.getPatientAppointments(patientId) }) {
            is NetworkResult.Success -> {
                if (_uiState.value.selectedPatient?.patientUserId == patientId) {
                    _uiState.update {
                        it.copy(
                            selectedPatientAppointments = apptResult.data.appointments,
                            isLoadingAppointments = false,
                            appointmentsError = null
                        )
                    }
                }
            }
            is NetworkResult.Error -> {
                if (_uiState.value.selectedPatient?.patientUserId == patientId) {
                    _uiState.update {
                        it.copy(
                            selectedPatientAppointments = emptyList(),
                            isLoadingAppointments = false,
                            appointmentsError = apptResult.message
                        )
                    }
                }
            }
            is NetworkResult.Loading -> Unit
        }
    }

    fun searchProfessionals(query: String) {
        _uiState.update { it.copy(isSearchingProfessionals = true, error = null) }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                repository.searchProfessionals(query)
            }
            when (result) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSearchingProfessionals = false,
                            directoryProfessionals = result.data
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSearchingProfessionals = false,
                            error = result.message
                        )
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun requestProfessionalConnection(
        professionalUserId: Int,
        clinicalScope: String = "Physical Therapy & Respiratory Monitoring",
        onComplete: (() -> Unit)? = null
    ) {
        _uiState.update { it.copy(isLoading = true, error = null, successMessage = null) }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                repository.requestProfessionalConnection(professionalUserId, clinicalScope)
            }
            when (result) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            successMessage = result.message.ifBlank { "Connection request sent to healthcare professional." }
                        )
                    }
                    loadCareCircle(forceRefresh = true)
                    onComplete?.invoke()
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = result.message
                        )
                    }
                    onComplete?.invoke()
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun loadIncomingInvitations() {
        _uiState.update { it.copy(isLoadingInvitations = true, invitationsError = null) }
        viewModelScope.launch {
            when (val result = withContext(ioDispatcher) { repository.getIncomingInvitations() }) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingInvitations = false,
                            incomingInvitations = result.data,
                            invitationsError = null
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingInvitations = false,
                            invitationsError = result.message
                        )
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun loadInvitationCentre() {
        loadIncomingInvitations()
        loadCaregiverPatients(forceRefresh = true)
    }

    fun cancelCaregiverRelationship(
        relationshipId: Int,
        onSuccess: (() -> Unit)? = null
    ) {
        _uiState.update { it.copy(isLoading = true, error = null, successMessage = null) }
        viewModelScope.launch {
            when (val result = withContext(ioDispatcher) { repository.revokeAccess(relationshipId) }) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            successMessage = result.message.ifBlank { "Caregiver connection updated." }
                        )
                    }
                    loadCaregiverPatients(forceRefresh = true)
                    onSuccess?.invoke()
                }
                is NetworkResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, error = result.message) }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun assistPatientTask(
        patientId: Int,
        taskId: Int,
        isCompleted: Boolean = true,
        onSuccess: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (
                val result = withContext(ioDispatcher) {
                    repository.assistPatientTask(patientId, taskId, isCompleted)
                }
            ) {
                is NetworkResult.Success -> {
                    loadPatientDetails(patientId)
                    _uiState.update { it.copy(isLoading = false, error = null) }
                    onSuccess?.invoke()
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = result.message
                        )
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun scheduleCareTask(
        request: ScheduleCareTaskRequest,
        onSuccess: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, successMessage = null) }
            when (val res = withContext(ioDispatcher) { repository.scheduleCareTask(request) }) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, successMessage = res.message ?: "Care task scheduled.") }
                    request.patientId?.let { loadPatientDetails(it) }
                    onSuccess?.invoke()
                }
                is NetworkResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, error = res.message) }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun updateCareTask(
        request: UpdateCareTaskRequest,
        onSuccess: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, successMessage = null) }
            when (val res = withContext(ioDispatcher) { repository.updateCareTask(request) }) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, successMessage = res.message ?: "Care task updated.") }
                    request.patientId?.let { loadPatientDetails(it) }
                    onSuccess?.invoke()
                }
                is NetworkResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, error = res.message) }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun cancelCareTask(
        patientId: Int,
        taskId: Int,
        reason: String? = null,
        onSuccess: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (
                val res = withContext(ioDispatcher) {
                    repository.cancelCareTask(CancelCareTaskRequest(taskId = taskId, patientId = patientId, reason = reason))
                }
            ) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, successMessage = "Scheduled task cancelled.") }
                    loadPatientDetails(patientId)
                    onSuccess?.invoke()
                }
                is NetworkResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, error = res.message) }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun markAssistanceProvided(
        patientId: Int,
        taskId: Int,
        occurrenceDate: String? = null,
        note: String? = null,
        onSuccess: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (
                val res = withContext(ioDispatcher) {
                    repository.markAssistanceProvided(patientId, taskId, occurrenceDate, note)
                }
            ) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, successMessage = "Assistance recorded.") }
                    loadPatientDetails(patientId)
                    onSuccess?.invoke()
                }
                is NetworkResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, error = res.message) }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun updateCaregiverPermissions(
        relationshipId: Int,
        canViewCarePlan: Boolean? = null,
        canReceiveSummaries: Boolean? = null,
        canEditAssistance: Boolean? = null,
        canViewHealthObservations: Boolean? = null,
        canAssistAppointments: Boolean? = null,
        canScheduleCareTasks: Boolean? = null,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        viewModelScope.launch {
            when (
                val res = withContext(ioDispatcher) {
                    repository.updateCaregiverPermissions(
                        UpdateCaregiverPermissionsRequest(
                            relationshipId = relationshipId,
                            canViewCarePlan = canViewCarePlan,
                            canReceiveSummaries = canReceiveSummaries,
                            canEditAssistance = canEditAssistance,
                            canViewHealthObservations = canViewHealthObservations,
                            canAssistAppointments = canAssistAppointments,
                            canScheduleCareTasks = canScheduleCareTasks
                        )
                    )
                }
            ) {
                is NetworkResult.Success -> {
                    loadCareCircle()
                    onComplete?.invoke(true, "Permissions updated.")
                }
                is NetworkResult.Error -> {
                    onComplete?.invoke(false, res.message)
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun clearInMemorySession() {
        _uiState.value = CareCircleUiState()
    }
}

/**
 * Factory for creating [CareCircleViewModel] with injected [CareCircleRepository].
 */
class CareCircleViewModelFactory(
    private val repository: CareCircleRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CareCircleViewModel::class.java)) {
            return CareCircleViewModel(repository, ioDispatcher) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
