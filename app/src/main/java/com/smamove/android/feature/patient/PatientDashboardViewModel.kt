package com.smamove.android.feature.patient

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.PatientDashboardResponseData
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * UI state for the patient dashboard.
 */
sealed interface PatientDashboardUiState {
    data object Loading : PatientDashboardUiState
    data class Success(val data: PatientDashboardResponseData) : PatientDashboardUiState
    data object Empty : PatientDashboardUiState
    data class Error(val message: String, val canRetry: Boolean = true) : PatientDashboardUiState
}

/**
 * ViewModel managing the Patient Dashboard lifecycle and network coordination.
 *
 * Enforces:
 * - Single-flight fetching (prevents duplicate simultaneous calls).
 * - Retry capability on network or server errors.
 * - Privacy protection (no sensitive patient health data logged).
 */
class PatientDashboardViewModel(
    private val repository: PatientDashboardRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<PatientDashboardUiState>(PatientDashboardUiState.Loading)
    val uiState: StateFlow<PatientDashboardUiState> = _uiState.asStateFlow()

    @Volatile
    private var isFetching = false
    private val fetchLock = Any()
    private var activeJob: Job? = null

    init {
        loadDashboard()
    }

    /**
     * Load or refresh dashboard data from the repository.
     *
     * @param forceRefresh Set to true to override active job in progress or retry after failure.
     */
    fun loadDashboard(forceRefresh: Boolean = false): Job? {
        synchronized(fetchLock) {
            if (isFetching && !forceRefresh) {
                return null // Guard against duplicate concurrent requests
            }
            isFetching = true
        }

        activeJob?.cancel()
        val job = viewModelScope.launch {
            _uiState.value = PatientDashboardUiState.Loading
            try {
                when (val result = repository.getDashboardData()) {
                    is NetworkResult.Success -> {
                        _uiState.value = if (result.data != null) {
                            PatientDashboardUiState.Success(result.data)
                        } else {
                            PatientDashboardUiState.Empty
                        }
                    }
                    is NetworkResult.Error -> {
                        _uiState.value = PatientDashboardUiState.Error(
                            message = result.message.ifBlank { "Unable to load patient dashboard." },
                            canRetry = true
                        )
                    }
                    is NetworkResult.Loading -> {
                        _uiState.value = PatientDashboardUiState.Loading
                    }
                }
            } finally {
                synchronized(fetchLock) {
                    isFetching = false
                }
            }
        }
        activeJob = job
        return job
    }

    /**
     * User-triggered retry action on recoverable errors.
     */
    fun retry() {
        loadDashboard(forceRefresh = true)
    }

    /**
     * Refresh dashboard data after state changes.
     */
    fun refresh() {
        loadDashboard(forceRefresh = true)
    }

    fun clearInMemorySession() {
        activeJob?.cancel()
        activeJob = null
        isFetching = false
        _uiState.value = PatientDashboardUiState.Loading
    }
}

/**
 * Factory for creating PatientDashboardViewModel instances.
 */
class PatientDashboardViewModelFactory(
    private val repository: PatientDashboardRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PatientDashboardViewModel::class.java)) {
            return PatientDashboardViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
