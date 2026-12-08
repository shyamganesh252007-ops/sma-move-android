
package com.smamove.android.feature.appointments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.AppointmentData
import com.smamove.android.core.network.dto.CreateAppointmentRequest
import com.smamove.android.core.network.dto.UpdateAppointmentStatusRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppointmentUiState(
    val appointments: List<AppointmentData> = emptyList(),
    val selectedAppointment: AppointmentData? = null,
    val isLoadingAppointments: Boolean = false,
    val isLoadingDetails: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class AppointmentViewModel(
    private val repository: AppointmentRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppointmentUiState())
    val uiState: StateFlow<AppointmentUiState> = _uiState.asStateFlow()

    init {
        loadAppointments()
    }

    /**
     * Retrieve appointments belonging to the authenticated user
     * or otherwise permitted by backend authorization.
     */
    fun loadAppointments() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingAppointments = true,
                    errorMessage = null
                )
            }

            when (val result = repository.getAppointments()) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            appointments = result.data.appointments,
                            isLoadingAppointments = false,
                            errorMessage = null
                        )
                    }
                }

                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingAppointments = false,
                            errorMessage = result.message
                        )
                    }
                }

                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Retrieve one appointment using its backend ID.
     */
    fun loadAppointmentDetails(appointmentId: Int) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingDetails = true,
                    selectedAppointment = null,
                    errorMessage = null
                )
            }

            when (val result =
                repository.getAppointmentDetails(appointmentId)) {

                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            selectedAppointment = result.data,
                            isLoadingDetails = false,
                            errorMessage = null
                        )
                    }
                }

                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingDetails = false,
                            errorMessage = result.message
                        )
                    }
                }

                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Create an appointment through the PHP backend.
     */
    fun createAppointment(request: CreateAppointmentRequest) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSaving = true,
                    errorMessage = null,
                    successMessage = null
                )
            }

            when (val result = repository.createAppointment(request)) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            selectedAppointment = result.data,
                            successMessage = "Appointment created successfully."
                        )
                    }

                    refreshAppointmentList()
                }

                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = result.message
                        )
                    }
                }

                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Update an appointment's status through the PHP backend.
     */
    fun updateAppointmentStatus(
        request: UpdateAppointmentStatusRequest
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSaving = true,
                    errorMessage = null,
                    successMessage = null
                )
            }

            when (val result =
                repository.updateAppointmentStatus(request)) {

                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            selectedAppointment = result.data,
                            successMessage = "Appointment updated successfully."
                        )
                    }

                    refreshAppointmentList()
                }

                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = result.message
                        )
                    }
                }

                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Refresh the list after a successful create or update.
     */
    private suspend fun refreshAppointmentList() {
        when (val result = repository.getAppointments()) {
            is NetworkResult.Success -> {
                _uiState.update {
                    it.copy(
                        appointments = result.data.appointments
                    )
                }
            }

            is NetworkResult.Error -> {
                // Keep the successful create/update result.
                // Report that refreshing the list failed.
                _uiState.update {
                    it.copy(
                        errorMessage =
                            "Appointment was saved, but the list could not be refreshed: ${result.message}"
                    )
                }
            }

            is NetworkResult.Loading -> Unit
        }
    }

    /**
     * Clear displayed feedback after the UI has handled it.
     */
    fun clearMessages() {
        _uiState.update {
            it.copy(
                errorMessage = null,
                successMessage = null
            )
        }
    }

    /**
     * Clear the currently selected appointment.
     */
    fun clearSelectedAppointment() {
        _uiState.update {
            it.copy(selectedAppointment = null)
        }
    }

    /**
     * Clear all in-memory appointment data on logout or session expiry.
     */
    fun clearInMemorySession() {
        _uiState.value = AppointmentUiState()
    }
}
