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
    val selectedPatientJournal: JournalEntryData? = null,
    val selectedPendingRequest: CaregiverRelationshipData? = null,
    val directoryProfessionals: List<DirectoryProfessionalItem> = emptyList(),
    val isSearchingProfessionals: Boolean = false,
    val incomingInvitations: List<InvitationPreviewData> = emptyList()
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
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            careCircle = result.data,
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
                    // Prioritize active approved patient; fallback to pending/revoked for transparent lifecycle UI
                    val selected = patients.firstOrNull { it.accessStatus == "approved" } ?: patients.firstOrNull()

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            caregiverPatients = patients,
                            selectedPatient = selected,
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
        _uiState.update { it.copy(selectedPatient = patient) }
        loadPatientDetails(patient.patientUserId)
    }

    /**
     * Load clinical details (tasks and summary) for selected patient.
     */
    fun loadPatientDetails(patientId: Int) {
        viewModelScope.launch {
            // Load summary
            when (val summaryResult = withContext(ioDispatcher) { repository.getPatientSummary(patientId) }) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(selectedPatientSummary = summaryResult.data) }
                }
                is NetworkResult.Error -> Unit
                is NetworkResult.Loading -> Unit
            }

            // Load tasks if permitted
            when (val tasksResult = withContext(ioDispatcher) { repository.getPatientCareTasks(patientId) }) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(selectedPatientTasks = tasksResult.data) }
                }
                is NetworkResult.Error -> Unit
                is NetworkResult.Loading -> Unit
            }

            // Load latest wellbeing journal
            when (val journalResult = withContext(ioDispatcher) { repository.getPatientLatestJournal(patientId) }) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(selectedPatientJournal = journalResult.data) }
                }
                is NetworkResult.Error -> Unit
                is NetworkResult.Loading -> Unit
            }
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
        viewModelScope.launch {
            when (val result = withContext(ioDispatcher) { repository.getIncomingInvitations() }) {
                is NetworkResult.Success -> {
                    _uiState.update { it.copy(incomingInvitations = result.data) }
                }
                else -> Unit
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
                    loadPatientDetails(patientId) {
                        _uiState.update { it.copy(isLoading = false, error = null) }
                        onSuccess?.invoke()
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
