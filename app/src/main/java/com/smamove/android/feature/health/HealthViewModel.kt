package com.smamove.android.feature.health

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface HealthUiState {
    data object Idle : HealthUiState
    data object Loading : HealthUiState
    data object Saving : HealthUiState
    data object Saved : HealthUiState
    data class Error(val message: String) : HealthUiState
}

class HealthViewModel(
    private val repository: HealthRepository? = null
) : ViewModel() {

    private val _observations = MutableStateFlow<List<HealthObservation>>(emptyList())
    val observations: StateFlow<List<HealthObservation>> = _observations.asStateFlow()

    private val _uiState = MutableStateFlow<HealthUiState>(HealthUiState.Idle)
    val uiState: StateFlow<HealthUiState> = _uiState.asStateFlow()

    private val _selectedDateRange = MutableStateFlow(ProgressDateRange.WEEK)
    val selectedDateRange: StateFlow<ProgressDateRange> = _selectedDateRange.asStateFlow()

    init {
        if (repository != null) {
            loadObservations()
        }
    }

    fun loadObservations() {
        val repo = repository ?: return
        viewModelScope.launch {
            _uiState.value = HealthUiState.Loading
            try {
                _observations.value = repo.getObservations()
                _uiState.value = HealthUiState.Idle
            } catch (e: Exception) {
                _uiState.value = HealthUiState.Error(e.message ?: "Unable to load local health observations.")
            }
        }
    }

    fun saveObservation(
        observation: HealthObservation,
        onComplete: (() -> Unit)? = null
    ) {
        val now = if (observation.timestamp <= 0L) System.currentTimeMillis() else observation.timestamp
        val dateStr = observation.calendarDate.ifBlank {
            SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date(now))
        }
        val prepared = observation.copy(
            id = if (observation.id <= 0L) now else observation.id,
            timestamp = now,
            calendarDate = dateStr
        )

        val repo = repository
        if (repo == null) {
            val updated = _observations.value.toMutableList()
            val idx = updated.indexOfFirst { it.id == prepared.id }
            if (idx >= 0) updated[idx] = prepared else updated.add(0, prepared)
            _observations.value = updated.sortedByDescending { it.timestamp }
            _uiState.value = HealthUiState.Saved
            onComplete?.invoke()
            return
        }

        viewModelScope.launch {
            _uiState.value = HealthUiState.Saving
            try {
                val saved = repo.saveObservation(prepared)
                val updated = _observations.value.toMutableList()
                val idx = updated.indexOfFirst { it.id == saved.id }
                if (idx >= 0) updated[idx] = saved else updated.add(0, saved)
                _observations.value = updated.sortedByDescending { it.timestamp }
                _uiState.value = HealthUiState.Saved
                onComplete?.invoke()
            } catch (e: Exception) {
                _uiState.value = HealthUiState.Error(e.message ?: "Could not save observation locally.")
            }
        }
    }

    fun deleteObservation(id: Long) {
        val repo = repository
        viewModelScope.launch {
            try {
                repo?.deleteObservation(id)
                _observations.value = _observations.value.filterNot { it.id == id }
            } catch (e: Exception) {
                _uiState.value = HealthUiState.Error(e.message ?: "Could not delete observation.")
            }
        }
    }

    fun setDateRange(range: ProgressDateRange) {
        _selectedDateRange.value = range
    }

    fun resetSavedState() {
        if (_uiState.value is HealthUiState.Saved || _uiState.value is HealthUiState.Error) {
            _uiState.value = HealthUiState.Idle
        }
    }

    fun filteredObservations(range: ProgressDateRange = _selectedDateRange.value): List<HealthObservation> {
        val days = range.days ?: return _observations.value
        val cutoff = System.currentTimeMillis() - (days * 24L * 60L * 60L * 1000L)
        return _observations.value.filter { it.timestamp >= cutoff }
    }

    fun clearInMemorySession() {
        _observations.value = emptyList()
        _uiState.value = HealthUiState.Idle
    }
}
