package com.smamove.android.feature.records

import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.CreateDocumentRequest
import com.smamove.android.core.network.dto.DeleteDocumentRequest
import com.smamove.android.core.network.dto.DocumentCategory
import com.smamove.android.core.network.dto.MedicalDocumentDto
import com.smamove.android.core.security.TokenStorage
import com.smamove.android.navigation.SessionExpiryHandler
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException

/**
 * Manages clinical medical records, Storage Access Framework upload requests,
 * and document lifecycle operations.
 *
 * Adheres strictly to healthcare ethics:
 * 1. Never fabricates fake medical records or simulated prescriptions.
 * 2. Never claims an upload or deletion succeeded without authoritative backend confirmation.
 * 3. Enforces patient authentication boundaries and handles 401 session expiration.
 */
class MedicalRecordsRepository(
    private val apiService: ApiService,
    private val tokenStorage: TokenStorage,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    /**
     * Retrieves the authenticated patient's medical records.
     *
     * @param category Optional category filter.
     * @return [NetworkResult] containing the list of authentic records, or an informative error.
     */
    suspend fun getMedicalDocuments(
        category: DocumentCategory? = null,
        patientId: Int? = null
    ): NetworkResult<List<MedicalDocumentDto>> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error(
                message = "Authentication required to access medical records.",
                statusCode = 401
            )
        }

        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            // Note: When calling the backend where documents/list.php is not yet deployed,
            // Retrofit returns an HTTP 404/501, which is caught and surfaced transparently.
            val response = apiService.getMedicalDocuments(category = category?.id, patientId = patientId)
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data.documents)
            } else {
                NetworkResult.Error(
                    message = response.message.ifBlank { "Unable to load medical records from care server." }
                )
            }
        } catch (e: HttpException) {
            val code = e.code()
            if (code == 401) {
                val isStillCurrent = (requestEpoch == SessionExpiryHandler.currentEpoch())
                if (isStillCurrent) {
                    tokenStorage.clearTokens()
                    SessionExpiryHandler.notifySessionExpired(requestEpoch)
                }
                NetworkResult.Error(
                    message = "Your session has expired. Please sign in again.",
                    statusCode = 401
                )
            } else if (code == 404 || code == 501) {
                NetworkResult.Error(
                    message = "Clinical vault service is currently offline or pending server activation (HTTP $code). On-device document validation remains functional.",
                    statusCode = code
                )
            } else if (code == 400) {
                NetworkResult.Error(
                    message = "Unable to load medical records (HTTP 400). Please check patient access permissions.",
                    statusCode = 400
                )
            } else {
                NetworkResult.Error(
                    message = "Care server error (HTTP $code) while loading documents.",
                    statusCode = code
                )
            }
        } catch (e: IOException) {
            NetworkResult.Error(
                message = "Network connection failed. Please check your connectivity and retry."
            )
        } catch (t: Throwable) {
            NetworkResult.Error(
                message = t.localizedMessage ?: "An unexpected error occurred while loading medical records."
            )
        }
    }

    /**
     * Submits a validated document upload to the backend.
     *
     * @param title User-provided document title.
     * @param category Clinical category.
     * @param file Validated file from Storage Access Framework.
     * @param documentDate Optional clinical encounter date.
     * @param notes Optional patient/caregiver notes.
     */
    suspend fun uploadMedicalDocument(
        title: String,
        category: DocumentCategory,
        file: SelectedDocumentFile,
        documentDate: String? = null,
        notes: String? = null
    ): NetworkResult<MedicalDocumentDto> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error(
                message = "Authentication required to upload medical records.",
                statusCode = 401
            )
        }

        if (title.isBlank()) {
            return@withContext NetworkResult.Error(
                message = "Please provide a document title."
            )
        }

        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.uploadMedicalDocument(
                CreateDocumentRequest(
                    title = title.trim(),
                    category = category.id,
                    fileName = file.fileName,
                    mimeType = file.mimeType,
                    fileSizeBytes = file.sizeBytes,
                    documentDate = documentDate,
                    notes = notes?.trim()
                )
            )

            if (response.success && response.data != null) {
                NetworkResult.Success(response.data.document)
            } else {
                NetworkResult.Error(
                    message = response.message.ifBlank { "Server rejected document upload." }
                )
            }
        } catch (e: HttpException) {
            val code = e.code()
            if (code == 401) {
                val isStillCurrent = (requestEpoch == SessionExpiryHandler.currentEpoch())
                if (isStillCurrent) {
                    tokenStorage.clearTokens()
                    SessionExpiryHandler.notifySessionExpired(requestEpoch)
                }
                NetworkResult.Error(
                    message = "Your session has expired. Please sign in again.",
                    statusCode = 401
                )
            } else if (code == 404 || code == 501) {
                NetworkResult.Error(
                    message = "Medical document upload is not yet available on the backend server (HTTP $code). Your document was not uploaded.",
                    statusCode = code
                )
            } else {
                NetworkResult.Error(
                    message = "Upload failed with server error (HTTP $code).",
                    statusCode = code
                )
            }
        } catch (e: IOException) {
            NetworkResult.Error(
                message = "Network connection failed during document upload. Please check your connectivity and retry."
            )
        } catch (t: Throwable) {
            NetworkResult.Error(
                message = t.localizedMessage ?: "An unexpected error occurred during document upload."
            )
        }
    }

    /**
     * Requests permanent deletion of an authorized medical document on the server.
     * Deletion is never simulated locally.
     */
    suspend fun deleteMedicalDocument(
        documentId: String
    ): NetworkResult<Unit> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error(
                message = "Authentication required to delete records.",
                statusCode = 401
            )
        }

        if (documentId.isBlank()) {
            return@withContext NetworkResult.Error(
                message = "Invalid document identifier."
            )
        }

        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.deleteMedicalDocument(DeleteDocumentRequest(documentId))
            if (response.success) {
                NetworkResult.Success(Unit)
            } else {
                NetworkResult.Error(
                    message = response.message.ifBlank { "Server refused document deletion." }
                )
            }
        } catch (e: HttpException) {
            val code = e.code()
            if (code == 401) {
                val isStillCurrent = (requestEpoch == SessionExpiryHandler.currentEpoch())
                if (isStillCurrent) {
                    tokenStorage.clearTokens()
                    SessionExpiryHandler.notifySessionExpired(requestEpoch)
                }
                NetworkResult.Error(
                    message = "Your session has expired. Please sign in again.",
                    statusCode = 401
                )
            } else if (code == 403) {
                NetworkResult.Error(
                    message = "You do not have authorization to delete this document.",
                    statusCode = 403
                )
            } else if (code == 404 || code == 501) {
                NetworkResult.Error(
                    message = "Document deletion service is not yet supported by the server (HTTP $code). Record remains untouched.",
                    statusCode = code
                )
            } else {
                NetworkResult.Error(
                    message = "Server error (HTTP $code) while deleting document.",
                    statusCode = code
                )
            }
        } catch (e: IOException) {
            NetworkResult.Error(
                message = "Network failure while communicating deletion request. The document has not been deleted."
            )
        } catch (t: Throwable) {
            NetworkResult.Error(
                message = t.localizedMessage ?: "Unexpected error during document deletion."
            )
        }
    }
}
