package com.smamove.android.feature.health

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WellbeingHubViewModel(
    private val repository: WellbeingHubRepository
) : ViewModel() {

    private val _energyLevel = MutableStateFlow("")
    val energyLevel: StateFlow<String> = _energyLevel.asStateFlow()

    private val _pacingItems = MutableStateFlow<List<EnergyPacingItem>>(emptyList())
    val pacingItems: StateFlow<List<EnergyPacingItem>> = _pacingItems.asStateFlow()

    private val _helpItems = MutableStateFlow<List<HelpMeTodayItem>>(emptyList())
    val helpItems: StateFlow<List<HelpMeTodayItem>> = _helpItems.asStateFlow()

    private val _reminders = MutableStateFlow<List<CareReminderItem>>(emptyList())
    val reminders: StateFlow<List<CareReminderItem>> = _reminders.asStateFlow()

    private val _visitPrep = MutableStateFlow(VisitPrepData())
    val visitPrep: StateFlow<VisitPrepData> = _visitPrep.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        loadAll()
    }

    fun loadAll() {
        viewModelScope.launch {
            runCatching {
                _energyLevel.value = repository.getSelfReportedEnergyLevel()
                _pacingItems.value = repository.getPacingItems()
                _helpItems.value = repository.getHelpItems()
                _reminders.value = repository.getReminders()
                _visitPrep.value = repository.getVisitPrepData()
            }.onFailure { err ->
                _error.value = err.message ?: "Unable to load local wellbeing data."
            }
        }
    }

    fun updateEnergyLevel(level: String) {
        viewModelScope.launch {
            runCatching {
                repository.setSelfReportedEnergyLevel(level)
                _energyLevel.value = level
            }.onFailure { err ->
                _error.value = err.message ?: "Unable to save energy level."
            }
        }
    }

    fun savePacingItem(item: EnergyPacingItem, onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            runCatching {
                _pacingItems.value = repository.savePacingItem(item)
                onDone?.invoke()
            }.onFailure { err ->
                _error.value = err.message ?: "Unable to save activity."
            }
        }
    }

    fun deletePacingItem(id: Long) {
        viewModelScope.launch {
            runCatching {
                _pacingItems.value = repository.deletePacingItem(id)
            }.onFailure { err ->
                _error.value = err.message ?: "Unable to delete activity."
            }
        }
    }

    fun saveHelpItem(item: HelpMeTodayItem, onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            runCatching {
                _helpItems.value = repository.saveHelpItem(item)
                onDone?.invoke()
            }.onFailure { err ->
                _error.value = err.message ?: "Unable to save support preference."
            }
        }
    }

    fun deleteHelpItem(id: Long) {
        viewModelScope.launch {
            runCatching {
                _helpItems.value = repository.deleteHelpItem(id)
            }.onFailure { err ->
                _error.value = err.message ?: "Unable to delete support preference."
            }
        }
    }

    fun saveReminder(item: CareReminderItem, onSaved: ((CareReminderItem) -> Unit)? = null) {
        viewModelScope.launch {
            runCatching {
                _reminders.value = repository.saveReminder(item)
                onSaved?.invoke(item)
            }.onFailure { err ->
                _error.value = err.message ?: "Unable to save reminder."
            }
        }
    }

    fun deleteReminder(id: Long, onDeleted: (() -> Unit)? = null) {
        viewModelScope.launch {
            runCatching {
                _reminders.value = repository.deleteReminder(id)
                onDeleted?.invoke()
            }.onFailure { err ->
                _error.value = err.message ?: "Unable to delete reminder."
            }
        }
    }

    fun saveVisitPrep(data: VisitPrepData) {
        viewModelScope.launch {
            runCatching {
                repository.saveVisitPrepData(data)
                _visitPrep.value = data
            }.onFailure { err ->
                _error.value = err.message ?: "Unable to save visit preparation notes."
            }
        }
    }

    fun clearError() {
        _error.value = null
    }

    fun clearInMemorySession() {
        _energyLevel.value = ""
        _pacingItems.value = emptyList()
        _helpItems.value = emptyList()
        _reminders.value = emptyList()
        _visitPrep.value = VisitPrepData()
        _error.value = null
    }
}
