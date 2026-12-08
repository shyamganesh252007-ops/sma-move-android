package com.smamove.android.feature.professional

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.AuthorizedPatientItem
import com.smamove.android.core.network.dto.CareTaskData
import com.smamove.android.core.network.dto.PatientClinicalDataResponse
import com.smamove.android.core.network.dto.PendingProfessionalRequestItem
import com.smamove.android.core.network.dto.RecommendCareTaskRequest
import com.smamove.android.core.network.dto.ProfessionalConnectionHistoryItem
import com.smamove.android.core.network.dto.ProfessionalDocumentData
import com.smamove.android.feature.auth.AuthRepository
import com.smamove.android.feature.records.DocumentFileValidator
import com.smamove.android.feature.records.DocumentValidationResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ProfessionalUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val verificationStatus: String = "not_submitted",
    val isVerified: Boolean = false,
    val isDemoAccount: Boolean = false,
    val canAccessClinicalRecords: Boolean = false,
    val professionCategory: String? = null,
    val registrationNumber: String? = null,
    val councilName: String? = null,
    val stateJurisdiction: String? = null,
    val hprId: String? = null,
    val nmrId: String? = null,
    val institutionName: String? = null,
    val specialty: String? = null,
    val professionalTitle: String? = null,
    val qualification: String? = null,
    val verifiedAt: String? = null,
    val verificationNotes: String? = null,
    val verificationRejectionReason: String? = null,
    val submittedAt: String? = null,
    val documents: List<ProfessionalDocumentData> = emptyList(),
    val authorizedPatients: List<AuthorizedPatientItem> = emptyList(),
    val pendingRequests: List<PendingProfessionalRequestItem> = emptyList(),
    val connectionHistory: List<ProfessionalConnectionHistoryItem> = emptyList(),
    val patientsNotice: String? = null,
    val patientsError: String? = null,
    val selectedPatient: AuthorizedPatientItem? = null,
    val selectedPatientClinicalData: PatientClinicalDataResponse? = null,
    val isLoadingClinicalData: Boolean = false,
    val clinicalDataError: String? = null,
    val patientRecommendations: List<CareTaskData> = emptyList(),
    val isLoadingRecommendations: Boolean = false,
    val isSubmittingRecommendation: Boolean = false,
    val recommendationError: String? = null,
    val isUploadingDocument: Boolean = false,
    val uploadingDocType: String? = null,
    val submissionSuccess: Boolean = false,
    val userFullName: String? = null,
    val userEmail: String? = null,
    val error: String? = null,
    val message: String? = null
)

/**
 * Production ViewModel managing professional credentials, authoritative verification states,
 * SAF document uploads, and authorized patient clinical access.
 */
class ProfessionalViewModel(
    private val professionalRepository: ProfessionalRepository = ProfessionalRepository(),
    private val authRepository: AuthRepository = AuthRepository(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfessionalUiState(isLoading = true))
    val uiState: StateFlow<ProfessionalUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    /**
     * Refreshes verification status, profile metadata, and authorized patient assignments.
     */
    fun loadData(showLoadingIndicator: Boolean = true) {
        viewModelScope.launch {
            if (showLoadingIndicator) {
                _uiState.update { it.copy(isLoading = true, error = null) }
            } else {
                _uiState.update { it.copy(isRefreshing = true, error = null) }
            }

            // 1. Load user profile for identity details
            val userRes = withContext(ioDispatcher) { authRepository.getCurrentUser() }
            val (fullName, email) = if (userRes is NetworkResult.Success) {
                Pair(userRes.data.fullName, userRes.data.email)
            } else {
                Pair(_uiState.value.userFullName, _uiState.value.userEmail)
            }

            // 2. Load verification status
            val statusRes = withContext(ioDispatcher) { professionalRepository.getVerificationStatus() }
            when (statusRes) {
                is NetworkResult.Success -> {
                    val statusData = statusRes.data
                    val isVerified = statusData.verificationStatus == "verified"
                    val isDemo = (email?.equals("professional.demo@smamove.test", ignoreCase = true) == true) ||
                        (statusData.verificationNotes?.contains("DEMO / SANDBOX", ignoreCase = true) == true) ||
                        (statusData.professionalTitle?.contains("DEMO / SANDBOX", ignoreCase = true) == true)

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            userFullName = fullName,
                            userEmail = email,
                            verificationStatus = statusData.verificationStatus,
                            isVerified = isVerified,
                            isDemoAccount = isDemo,
                            canAccessClinicalRecords = statusData.canAccessClinicalRecords,
                            professionCategory = statusData.professionCategory,
                            registrationNumber = statusData.registrationNumber,
                            councilName = statusData.councilName,
                            stateJurisdiction = statusData.stateJurisdiction,
                            hprId = statusData.hprId,
                            nmrId = statusData.nmrId,
                            institutionName = statusData.institutionName,
                            specialty = statusData.specialty,
                            professionalTitle = statusData.professionalTitle,
                            qualification = statusData.qualification,
                            verifiedAt = statusData.verifiedAt,
                            verificationNotes = statusData.verificationNotes,
                            verificationRejectionReason = statusData.verificationRejectionReason,
                            submittedAt = statusData.submittedAt,
                            documents = statusData.documents,
                            error = null
                        )
                    }

                    // 3. If verified, load authorized patient assignments
                    loadPatients()
                }

                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            userFullName = fullName,
                            userEmail = email,
                            error = statusRes.message
                        )
                    }
                }

                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Loads authorized patient assignments from authoritative backend.
     */
    fun loadPatients() {
        viewModelScope.launch {
            _uiState.update { it.copy(patientsError = null) }
            val patientsRes = withContext(ioDispatcher) { professionalRepository.getAuthorizedPatients() }
            when (patientsRes) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            authorizedPatients = patientsRes.data.patients,
                            pendingRequests = patientsRes.data.pendingRequests,
                            connectionHistory = patientsRes.data.connectionHistory,
                            patientsNotice = patientsRes.data.notice,
                            patientsError = null
                        )
                    }
                }

                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            patientsError = patientsRes.message
                        )
                    }
                }

                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Submits credential metadata for administrative verification review.
     */
    fun submitVerification(
        registrationNumber: String,
        institutionName: String,
        professionCategory: String? = null,
        councilName: String? = null,
        stateJurisdiction: String? = null,
        hprId: String? = null,
        nmrId: String? = null,
        specialty: String? = null,
        professionalTitle: String? = null,
        qualification: String? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, message = null) }

            val res = withContext(ioDispatcher) {
                professionalRepository.submitVerification(
                    registrationNumber = registrationNumber,
                    institutionName = institutionName,
                    professionCategory = professionCategory,
                    councilName = councilName,
                    stateJurisdiction = stateJurisdiction,
                    hprId = hprId,
                    nmrId = nmrId,
                    specialty = specialty,
                    professionalTitle = professionalTitle,
                    qualification = qualification
                )
            }

            when (res) {
                is NetworkResult.Success -> {
                    val data = res.data
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            verificationStatus = data.verificationStatus,
                            isVerified = data.verificationStatus == "verified",
                            canAccessClinicalRecords = data.canAccessClinicalRecords,
                            professionCategory = data.professionCategory,
                            registrationNumber = data.registrationNumber,
                            councilName = data.councilName,
                            stateJurisdiction = data.stateJurisdiction,
                            institutionName = data.institutionName,
                            hprId = data.hprId,
                            nmrId = data.nmrId,
                            specialty = data.specialty,
                            submissionSuccess = true,
                            message = res.message.ifBlank { "Credentials submitted for review." },
                            error = null
                        )
                    }
                }

                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            submissionSuccess = false,
                            error = res.message
                        )
                    }
                }

                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Validates and uploads a document selected through Android's Storage Access Framework.
     */
    fun uploadDocument(context: Context, uri: Uri, documentType: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isUploadingDocument = true,
                    uploadingDocType = documentType,
                    error = null,
                    message = null
                )
            }

            // 1. Validate URI
            val validation = DocumentFileValidator.validateSelectedUri(context, uri)
            if (validation is DocumentValidationResult.Failure) {
                _uiState.update {
                    it.copy(
                        isUploadingDocument = false,
                        uploadingDocType = null,
                        error = validation.reason
                    )
                }
                return@launch
            }

            val validatedFile = (validation as DocumentValidationResult.Success).file

            // 2. Read stream into temporary cache file
            val tempFile = try {
                withContext(ioDispatcher) {
                    val cacheDir = context.cacheDir
                    val file = File(cacheDir, "upload_${System.currentTimeMillis()}_${validatedFile.fileName}")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(file).use { output ->
                            input.copyTo(output)
                        }
                    }
                    file
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isUploadingDocument = false,
                        uploadingDocType = null,
                        error = "Failed to read selected file: ${t.message}"
                    )
                }
                return@launch
            }

            // 3. Upload to backend
            val res = withContext(ioDispatcher) {
                try {
                    professionalRepository.uploadVerificationDocument(
                        documentType = documentType,
                        file = tempFile,
                        mimeType = validatedFile.mimeType
                    )
                } finally {
                    tempFile.delete()
                }
            }

            when (res) {
                is NetworkResult.Success -> {
                    val uploadedDoc = res.data
                    val newDoc = ProfessionalDocumentData(
                        id = uploadedDoc.id,
                        documentType = uploadedDoc.documentType,
                        fileName = uploadedDoc.fileName,
                        fileSize = uploadedDoc.fileSize,
                        mimeType = uploadedDoc.mimeType,
                        status = uploadedDoc.status,
                        uploadedAt = uploadedDoc.uploadedAt
                    )

                    val updatedDocs = _uiState.value.documents
                        .filter { it.documentType != documentType } + newDoc

                    val newStatus = if (_uiState.value.verificationStatus == "not_submitted") {
                        "pending_documents"
                    } else {
                        _uiState.value.verificationStatus
                    }

                    _uiState.update {
                        it.copy(
                            isUploadingDocument = false,
                            uploadingDocType = null,
                            documents = updatedDocs,
                            verificationStatus = newStatus,
                            message = "${validatedFile.fileName} uploaded successfully.",
                            error = null
                        )
                    }
                }

                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isUploadingDocument = false,
                            uploadingDocType = null,
                            error = res.message
                        )
                    }
                }

                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun resetSubmissionSuccess() {
        _uiState.update { it.copy(submissionSuccess = false, message = null) }
    }

    fun respondToPatientRequest(patientUserId: Int, action: String) {
        viewModelScope.launch {
            val res = withContext(ioDispatcher) {
                professionalRepository.respondToPatientRequest(patientUserId, action)
            }
            when (res) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            message = if (action == "accept") "Patient connection accepted." else "Patient request declined.",
                            error = null
                        )
                    }
                    loadPatients()
                }
                is NetworkResult.Error -> {
                    _uiState.update { it.copy(error = res.message) }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun openPatientWorkspace(patient: AuthorizedPatientItem) {
        _uiState.update {
            it.copy(
                selectedPatient = patient,
                selectedPatientClinicalData = null,
                patientRecommendations = emptyList(),
                recommendationError = null,
                isLoadingClinicalData = true,
                clinicalDataError = null
            )
        }
        loadPatientClinicalData(patient.patientUserId)
        loadPatientRecommendations(patient.patientUserId)
    }

    fun closePatientWorkspace() {
        _uiState.update {
            it.copy(
                selectedPatient = null,
                selectedPatientClinicalData = null,
                patientRecommendations = emptyList(),
                recommendationError = null,
                isLoadingClinicalData = false,
                clinicalDataError = null
            )
        }
    }

    fun loadPatientRecommendations(patientId: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingRecommendations = true, recommendationError = null) }
            val res = withContext(ioDispatcher) {
                professionalRepository.getPatientRecommendations(patientId)
            }
            if (_uiState.value.selectedPatient?.patientUserId != patientId) return@launch
            when (res) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingRecommendations = false,
                            patientRecommendations = res.data,
                            recommendationError = null
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingRecommendations = false,
                            recommendationError = res.message
                        )
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun submitCareRecommendation(
        patientId: Int,
        title: String,
        description: String,
        safetyInstructions: String?,
        category: String,
        scheduleType: String,
        scheduledTime: String,
        recurrenceDays: String? = null,
        onComplete: (Boolean, String) -> Unit
    ) {
        if (_uiState.value.isSubmittingRecommendation) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingRecommendation = true, recommendationError = null) }
            val res = withContext(ioDispatcher) {
                professionalRepository.recommendCareTask(
                    RecommendCareTaskRequest(
                        patientId = patientId,
                        title = title.trim(),
                        description = description.trim(),
                        safetyInstructions = safetyInstructions?.trim()?.ifBlank { null },
                        category = category,
                        scheduledTime = scheduledTime.ifBlank { "09:00 AM" },
                        scheduleType = scheduleType,
                        recurrenceDays = recurrenceDays
                    )
                )
            }
            when (res) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmittingRecommendation = false,
                            message = res.message.ifBlank { "Care recommendation sent to patient for approval." }
                        )
                    }
                    loadPatientRecommendations(patientId)
                    onComplete(true, res.message.ifBlank { "Care recommendation sent to patient for approval." })
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmittingRecommendation = false,
                            recommendationError = res.message
                        )
                    }
                    onComplete(false, res.message)
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun loadPatientClinicalData(patientId: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingClinicalData = true, clinicalDataError = null) }
            val res = withContext(ioDispatcher) {
                professionalRepository.getAuthorizedPatientClinicalData(patientId)
            }
            if (_uiState.value.selectedPatient?.patientUserId != patientId) return@launch
            when (res) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingClinicalData = false,
                            selectedPatientClinicalData = res.data,
                            clinicalDataError = null
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingClinicalData = false,
                            selectedPatientClinicalData = null,
                            clinicalDataError = res.message
                        )
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun cacheDraftCredentials(
        professionCategory: String,
        registrationNumber: String,
        councilName: String,
        stateJurisdiction: String,
        nmrId: String,
        hprId: String,
        institutionName: String,
        specialty: String
    ) {
        _uiState.update {
            it.copy(
                professionCategory = professionCategory.ifBlank { it.professionCategory },
                registrationNumber = registrationNumber.ifBlank { it.registrationNumber },
                councilName = councilName.ifBlank { it.councilName },
                stateJurisdiction = stateJurisdiction.ifBlank { it.stateJurisdiction },
                nmrId = nmrId.ifBlank { it.nmrId },
                hprId = hprId.ifBlank { it.hprId },
                institutionName = institutionName.ifBlank { it.institutionName },
                specialty = specialty.ifBlank { it.specialty }
            )
        }
    }

    fun clearInMemorySession() {
        _uiState.value = ProfessionalUiState(isLoading = false)
    }
}
