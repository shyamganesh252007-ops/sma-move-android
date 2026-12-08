
package com.smamove.android.feature.appointments

import com.smamove.android.core.network.ApiErrorParser
import com.smamove.android.core.network.ApiResponse
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.AppointmentData
import com.smamove.android.core.network.dto.AppointmentListData
import com.smamove.android.core.network.dto.CreateAppointmentRequest
import com.smamove.android.core.network.dto.UpdateAppointmentStatusRequest
import com.smamove.android.core.security.TokenStorage
import com.smamove.android.navigation.SessionExpiryHandler
import retrofit2.HttpException

/**
 * Handles appointment communication with the SMA-Move PHP backend.
 *
 * Responsibilities:
 * - Retrieve appointment lists.
 * - Retrieve individual appointment details.
 * - Create appointments.
 * - Update appointment status.
 *
 * Authentication and authorization are enforced by the backend.
 */
class AppointmentRepository(
    private val apiService: ApiService,
    private val tokenStorage: TokenStorage? = null
) {

    suspend fun getAppointments(): NetworkResult<AppointmentListData> {
        return safeApiCall {
            apiService.getAppointments()
        }
    }

    suspend fun getAppointmentDetails(
        appointmentId: Int
    ): NetworkResult<AppointmentData> {

        if (appointmentId <= 0) {
            return NetworkResult.Error("Invalid appointment ID.")
        }

        return safeApiCall {
            apiService.getAppointmentDetails(appointmentId)
        }
    }

    suspend fun createAppointment(
        request: CreateAppointmentRequest
    ): NetworkResult<AppointmentData> {

        if (request.specialistName.isBlank()) {
            return NetworkResult.Error("Specialist name is required.")
        }

        if (request.appointmentDate.isBlank()) {
            return NetworkResult.Error("Appointment date is required.")
        }

        if (request.appointmentTime.isBlank()) {
            return NetworkResult.Error("Appointment time is required.")
        }

        return safeApiCall {
            apiService.createAppointment(request)
        }
    }

    suspend fun updateAppointmentStatus(
        request: UpdateAppointmentStatusRequest
    ): NetworkResult<AppointmentData> {

        if (request.appointmentId <= 0) {
            return NetworkResult.Error("Invalid appointment ID.")
        }

        val allowedStatuses = setOf(
            "scheduled",
            "completed",
            "cancelled",
            "rescheduled"
        )

        if (request.status !in allowedStatuses) {
            return NetworkResult.Error("Invalid appointment status.")
        }

        return safeApiCall {
            apiService.updateAppointmentStatus(request)
        }
    }

    /**
     * Common API response and exception handling.
     */
    private suspend fun <T : Any> safeApiCall(
        apiCall: suspend () -> ApiResponse<T>
    ): NetworkResult<T> {
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        return try {
            val response = apiCall()

            if (response.success && response.data != null) {
                NetworkResult.Success(
                    data = response.data,
                    message = response.message
                )
            } else {
                NetworkResult.Error(
                    message = response.message.ifBlank {
                        "The appointment request could not be completed."
                    }
                )
            }

        } catch (exception: HttpException) {
            if (exception.code() == 401 && requestEpoch == SessionExpiryHandler.currentEpoch()) {
                tokenStorage?.clearTokens()
                tokenStorage?.clearSession()
                SessionExpiryHandler.notifySessionExpired(requestEpoch)
            }

            val error = exception.response()?.let {
                ApiErrorParser.parseError(it)
            }

            error ?: NetworkResult.Error(
                message = ApiErrorParser.getDefaultMessage(exception.code()),
                statusCode = exception.code(),
                throwable = exception
            )

        } catch (throwable: Throwable) {

            ApiErrorParser.parseThrowable(throwable)
        }
    }
}
