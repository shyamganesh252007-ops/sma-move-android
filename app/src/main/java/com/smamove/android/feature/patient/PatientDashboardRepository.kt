package com.smamove.android.feature.patient

import com.smamove.android.core.network.ApiErrorParser
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.PatientDashboardResponseData
import com.smamove.android.core.security.TokenStorage
import com.smamove.android.navigation.SessionExpiryHandler
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException

/**
 * Repository responsible for retrieving live patient dashboard data from the PHP/MariaDB backend.
 *
 * Adheres strictly to security and clinical safety principles:
 * 1. Strictly relies on TokenStorage authentication; never trusts arbitrary patient IDs from the UI.
 * 2. Never logs sensitive patient health observations, care notes, or personal identifiers.
 * 3. Gracefully propagates network failures and session expiry via SessionExpiryHandler.
 */
class PatientDashboardRepository(
    private val apiService: ApiService,
    private val tokenStorage: TokenStorage,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    /**
     * Retrieve aggregated dashboard information for the authenticated patient.
     */
    suspend fun getDashboardData(): NetworkResult<PatientDashboardResponseData?> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }

        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.getPatientDashboard()
            if (response.success) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load patient dashboard." })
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
