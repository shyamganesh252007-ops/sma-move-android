package com.smamove.android.feature.professional

import com.smamove.android.core.network.ApiErrorParser
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.*
import com.smamove.android.core.security.InMemoryTokenStorage
import com.smamove.android.core.security.TokenStorage
import com.smamove.android.feature.auth.AuthRepository
import com.smamove.android.navigation.SessionExpiryHandler
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.io.File

/**
 * Repository coordinating healthcare professional credential verification,
 * document submissions, and authorized clinical patient access.
 */
class ProfessionalRepository(
    private val apiService: ApiService,
    private val tokenStorage: TokenStorage,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    constructor() : this(
        apiService = AuthRepository.getDefaultApiService()
            ?: AuthRepository.createDefaultApiService(AuthRepository.getDefaultTokenStorage() ?: InMemoryTokenStorage()),
        tokenStorage = AuthRepository.getDefaultTokenStorage() ?: InMemoryTokenStorage()
    )

    /**
     * Retrieves the authoritative verification status from the backend.
     */
    suspend fun getVerificationStatus(): NetworkResult<ProfessionalVerificationStatusData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.getProfessionalVerificationStatus()
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load professional verification status." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Submits credential metadata for administrative verification review.
     */
    suspend fun submitVerification(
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
    ): NetworkResult<ProfessionalVerificationStatusData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val request = SubmitProfessionalVerificationRequest(
                registrationNumber = registrationNumber.trim(),
                institutionName = institutionName.trim(),
                professionCategory = professionCategory?.trim()?.takeIf { it.isNotBlank() },
                councilName = councilName?.trim()?.takeIf { it.isNotBlank() },
                stateJurisdiction = stateJurisdiction?.trim()?.takeIf { it.isNotBlank() },
                hprId = hprId?.trim()?.takeIf { it.isNotBlank() },
                nmrId = nmrId?.trim()?.takeIf { it.isNotBlank() },
                specialty = specialty?.trim()?.takeIf { it.isNotBlank() },
                professionalTitle = professionalTitle?.trim()?.takeIf { it.isNotBlank() },
                qualification = qualification?.trim()?.takeIf { it.isNotBlank() }
            )
            val response = apiService.submitProfessionalVerification(request)
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to submit verification credentials." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Uploads a genuine verification document (PDF, PNG, JPG).
     */
    suspend fun uploadVerificationDocument(
        documentType: String,
        file: File,
        mimeType: String
    ): NetworkResult<ProfessionalDocumentUploadResponse> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val typeBody = documentType.toRequestBody("text/plain".toMediaTypeOrNull())
            val fileBody = file.asRequestBody(mimeType.toMediaTypeOrNull())
            val part = MultipartBody.Part.createFormData("document", file.name, fileBody)
            val response = apiService.uploadProfessionalDocument(typeBody, part)
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to upload document." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Retrieves the list of authorized patients assigned to this professional.
     */
    suspend fun getAuthorizedPatients(): NetworkResult<ProfessionalPatientsListData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.getProfessionalPatients()
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load assigned patients." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    suspend fun respondToPatientRequest(
        patientUserId: Int,
        action: String
    ): NetworkResult<Unit> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.respondToPatientRequest(
                com.smamove.android.core.network.dto.RespondProfessionalRequestPayload(
                    patientUserId = patientUserId,
                    action = action
                )
            )
            if (response.success) {
                NetworkResult.Success(Unit, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to respond to request." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    suspend fun getAuthorizedPatientClinicalData(
        patientId: Int
    ): NetworkResult<com.smamove.android.core.network.dto.PatientClinicalDataResponse> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.getAuthorizedPatientClinicalData(patientId)
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load patient clinical workspace." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    suspend fun getPatientRecommendations(
        patientId: Int
    ): NetworkResult<List<com.smamove.android.core.network.dto.CareTaskData>> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.getCareRecommendations(patientId = patientId)
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data.recommendations, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load care recommendations." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    suspend fun recommendCareTask(
        request: com.smamove.android.core.network.dto.RecommendCareTaskRequest
    ): NetworkResult<com.smamove.android.core.network.dto.CareTaskData?> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.recommendCareTask(request)
            if (response.success) {
                NetworkResult.Success(response.data?.recommendation, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to submit care recommendation." })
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
