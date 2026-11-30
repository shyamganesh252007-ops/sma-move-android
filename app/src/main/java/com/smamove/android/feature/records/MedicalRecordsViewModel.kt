package com.smamove.android.feature.records

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.DocumentCategory
import com.smamove.android.core.network.dto.MedicalDocumentDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Observable UI state representation for the Medical Records module.
 */
sealed interface MedicalRecordsUiState {
    data object Loading : MedicalRecordsUiState

    data class Success(
        val allDocuments: List<MedicalDocumentDto>,
        val filteredDocuments: List<MedicalDocumentDto>,
        val selectedCategory: DocumentCategory?,
        val searchQuery: String
    ) : MedicalRecordsUiState

    data class Empty(
        val selectedCategory: DocumentCategory?,
        val message: String
    ) : MedicalRecordsUiState

    data class BackendUnavailable(
        val message: String
    ) : MedicalRecordsUiState

    data class Error(
        val message: String,
        val isSessionExpired: Boolean = false
    ) : MedicalRecordsUiState
}

sealed interface UploadUiState {
    data object Idle : UploadUiState
    data class Validating(val message: String = "Validating file...") : UploadUiState
    data class FileReady(val file: SelectedDocumentFile) : UploadUiState
    data class Uploading(val progress: Float = 0.5f) : UploadUiState
    data class UploadSuccess(val document: MedicalDocumentDto) : UploadUiState
    data class UploadError(val message: String) : UploadUiState
}

class MedicalRecordsViewModel(
    private val repository: MedicalRecordsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<MedicalRecordsUiState>(MedicalRecordsUiState.Loading)
    val uiState: StateFlow<MedicalRecordsUiState> = _uiState.asStateFlow()

    private val _uploadState = MutableStateFlow<UploadUiState>(UploadUiState.Idle)
    val uploadState: StateFlow<UploadUiState> = _uploadState.asStateFlow()

    private var activeCategory: DocumentCategory? = null
    private var activeSearchQuery: String = ""
    private var cachedDocuments: List<MedicalDocumentDto> = emptyList()

    private var isFetchInProgress = false

    init {
        loadDocuments()
    }

    /**
     * Loads patient medical records from the authoritative care server.
     */
    fun loadDocuments(forceRefresh: Boolean = false) {
        if (isFetchInProgress && !forceRefresh) return

        viewModelScope.launch {
            isFetchInProgress = true
            _uiState.value = MedicalRecordsUiState.Loading

            when (val result = repository.getMedicalDocuments(activeCategory)) {
                is NetworkResult.Success -> {
                    cachedDocuments = result.data
                    applyFilters()
                }
                is NetworkResult.Error -> {
                    if (result.statusCode == 404 || result.statusCode == 501) {
                        _uiState.value = MedicalRecordsUiState.BackendUnavailable(
                            result.message.ifBlank {
                                "Medical record storage is currently undergoing server configuration. No mock records are shown."
                            }
                        )
                    } else {
                        _uiState.value = MedicalRecordsUiState.Error(
                            message = result.message.ifBlank { "Unable to load medical records." },
                            isSessionExpired = result.statusCode == 401
                        )
                    }
                }
                is NetworkResult.Loading -> {
                    _uiState.value = MedicalRecordsUiState.Loading
                }
            }
            isFetchInProgress = false
        }
    }

    /**
     * Filters documents by category.
     */
    fun selectCategory(category: DocumentCategory?) {
        activeCategory = category
        applyFilters()
    }

    /**
     * Filters documents by search query across title and notes.
     */
    fun updateSearchQuery(query: String) {
        activeSearchQuery = query
        applyFilters()
    }

    private fun applyFilters() {
        if (_uiState.value is MedicalRecordsUiState.BackendUnavailable) {
            return
        }

        val filtered = cachedDocuments.filter { doc ->
            val matchesCategory = activeCategory == null || doc.resolvedCategory == activeCategory
            val matchesSearch = activeSearchQuery.isBlank() ||
                    doc.title.contains(activeSearchQuery, ignoreCase = true) ||
                    (doc.notes?.contains(activeSearchQuery, ignoreCase = true) == true)
            matchesCategory && matchesSearch
        }

        if (filtered.isEmpty()) {
            val emptyMsg = if (cachedDocuments.isEmpty()) {
                "No medical records or clinical documents on file yet. Tap 'Upload Record' to store prescriptions and reports."
            } else if (activeSearchQuery.isNotBlank()) {
                "No documents matching \"$activeSearchQuery\"."
            } else {
                "No documents found in ${activeCategory?.displayName}."
            }
            _uiState.value = MedicalRecordsUiState.Empty(
                selectedCategory = activeCategory,
                message = emptyMsg
            )
        } else {
            _uiState.value = MedicalRecordsUiState.Success(
                allDocuments = cachedDocuments,
                filteredDocuments = filtered,
                selectedCategory = activeCategory,
                searchQuery = activeSearchQuery
            )
        }
    }

    // =========================================================================
    // Document Upload Workflow via Storage Access Framework
    // =========================================================================

    /**
     * Validates a Uri returned from [androidx.activity.result.contract.ActivityResultContracts.OpenDocument].
     */
    fun onFileSelected(context: Context, uri: Uri) {
        _uploadState.value = UploadUiState.Validating()
        when (val result = DocumentFileValidator.validateSelectedUri(context, uri)) {
            is DocumentValidationResult.Success -> {
                _uploadState.value = UploadUiState.FileReady(result.file)
            }
            is DocumentValidationResult.Failure -> {
                _uploadState.value = UploadUiState.UploadError(result.reason)
            }
        }
    }

    /**
     * Directly set validated file (useful for unit tests and direct callers).
     */
    fun onValidatedFileReady(file: SelectedDocumentFile) {
        _uploadState.value = UploadUiState.FileReady(file)
    }

    fun clearUploadState() {
        _uploadState.value = UploadUiState.Idle
    }

    /**
     * Submits validated document upload.
     */
    fun submitUpload(
        title: String,
        category: DocumentCategory,
        documentDate: String? = null,
        notes: String? = null
    ) {
        val readyFile = (_uploadState.value as? UploadUiState.FileReady)?.file
        if (readyFile == null) {
            _uploadState.value = UploadUiState.UploadError("Please select a document file first.")
            return
        }

        if (title.isBlank()) {
            _uploadState.value = UploadUiState.UploadError("Please enter a title for the document.")
            return
        }

        viewModelScope.launch {
            _uploadState.value = UploadUiState.Uploading(0.5f)

            when (val result = repository.uploadMedicalDocument(
                title = title,
                category = category,
                file = readyFile,
                documentDate = documentDate,
                notes = notes
            )) {
                is NetworkResult.Success -> {
                    _uploadState.value = UploadUiState.UploadSuccess(result.data)
                    // Refresh records list
                    loadDocuments(forceRefresh = true)
                }
                is NetworkResult.Error -> {
                    _uploadState.value = UploadUiState.UploadError(result.message)
                }
                is NetworkResult.Loading -> {
                    _uploadState.value = UploadUiState.Uploading()
                }
            }
        }
    }

    // =========================================================================
    // Document Deletion
    // =========================================================================

    /**
     * Deletes a document after explicit user confirmation.
     */
    fun deleteDocument(
        documentId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            when (val result = repository.deleteMedicalDocument(documentId)) {
                is NetworkResult.Success -> {
                    cachedDocuments = cachedDocuments.filterNot { it.id == documentId }
                    applyFilters()
                    onSuccess()
                }
                is NetworkResult.Error -> {
                    onError(result.message)
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun retry() {
        loadDocuments(forceRefresh = true)
    }
}

class MedicalRecordsViewModelFactory(
    private val repository: MedicalRecordsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MedicalRecordsViewModel::class.java)) {
            return MedicalRecordsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
