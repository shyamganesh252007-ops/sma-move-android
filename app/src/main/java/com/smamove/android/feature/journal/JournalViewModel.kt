package com.smamove.android.feature.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface JournalUiState {
    data object Idle : JournalUiState
    data object Loading : JournalUiState
    data object Saving : JournalUiState
    data object Saved : JournalUiState
    data class Error(val message: String) : JournalUiState
}

class JournalViewModel @JvmOverloads constructor(
    private val repository: JournalRepository? = null,
    initialEntries: List<JournalEntry>? = null
) : ViewModel() {

    constructor(initialEntries: List<JournalEntry>) : this(null, initialEntries)

    private val _entriesState = MutableStateFlow<List<JournalEntry>>(
        initialEntries ?: emptyList()
    )
    val entriesState: StateFlow<List<JournalEntry>> = _entriesState.asStateFlow()

    // Preserved for direct Compose collection / property access
    val entries: List<JournalEntry>
        get() = _entriesState.value

    val latestEntry: JournalEntry?
        get() = _entriesState.value.firstOrNull()

    private val _uiState = MutableStateFlow<JournalUiState>(JournalUiState.Idle)
    val uiState: StateFlow<JournalUiState> = _uiState.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var activeSaveJob: Job? = null

    init {
        if (initialEntries == null && repository != null) {
            loadEntries()
        }
    }

    /**
     * Restore journal entries for the current patient from encrypted storage.
     */
    fun loadEntries() {
        val repo = repository ?: return
        viewModelScope.launch {
            _isLoading.value = true
            _uiState.value = JournalUiState.Loading
            _errorMessage.value = null
            try {
                val loaded = repo.getJournalEntries()
                _entriesState.value = loaded.sortedByDescending { it.timestamp }
                _uiState.value = JournalUiState.Idle
            } catch (e: Exception) {
                val msg = e.message ?: "Unable to load reflections."
                _errorMessage.value = msg
                _uiState.value = JournalUiState.Error(msg)
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Persist a harmonized journal entry asynchronously with loading and error states.
     */
    fun saveEntry(
        id: Long? = null,
        energyLevel: String = "",
        fatigueLevel: String = "",
        comfortLevel: String = "",
        mobilityObservation: String = "",
        respiratoryComfortObservation: String = "",
        upperBodyTensionObservation: String = "",
        symptomNotes: String = "",
        personalNotes: String = "",
        mobilityAssistanceNeeded: Boolean = false,
        timestamp: Long? = null,
        // Legacy parameter overloads
        mood: String = "",
        notes: String = "",
        onSuccess: ((JournalEntry) -> Unit)? = null,
        onError: ((String) -> Unit)? = null
    ): JournalEntry {
        val effectiveEnergy = if (energyLevel.isNotBlank()) energyLevel else mood
        val effectivePersonalNotes = if (personalNotes.isNotBlank()) personalNotes else notes.trim()
        val now = timestamp ?: System.currentTimeMillis()
        val entryId = id ?: now
        val calendarDate = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date(now))

        val entry = JournalEntry(
            id = entryId,
            energyLevel = effectiveEnergy,
            fatigueLevel = fatigueLevel,
            comfortLevel = comfortLevel,
            mobilityObservation = mobilityObservation,
            respiratoryComfortObservation = respiratoryComfortObservation,
            upperBodyTensionObservation = upperBodyTensionObservation,
            symptomNotes = symptomNotes.trim(),
            personalNotes = effectivePersonalNotes,
            timestamp = now,
            calendarDate = calendarDate,
            mobilityAssistanceNeeded = mobilityAssistanceNeeded,
            mood = effectiveEnergy,
            notes = effectivePersonalNotes
        )

        if (repository == null) {
            // In-memory test / preview mode
            _entriesState.value = listOf(entry) + _entriesState.value.filter { it.id != entry.id }
            _uiState.value = JournalUiState.Saved
            onSuccess?.invoke(entry)
            return entry
        }

        activeSaveJob?.cancel()
        activeSaveJob = viewModelScope.launch {
            _uiState.value = JournalUiState.Saving
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val saved = repository.saveJournalEntry(entry)
                _entriesState.value = listOf(saved) + _entriesState.value.filter { it.id != saved.id }
                _uiState.value = JournalUiState.Saved
                onSuccess?.invoke(saved)
            } catch (e: Exception) {
                val msg = e.message ?: "Failed to save reflection"
                _errorMessage.value = msg
                _uiState.value = JournalUiState.Error(msg)
                onError?.invoke(msg)
            } finally {
                _isLoading.value = false
            }
        }

        return entry
    }

    /**
     * Suspending version of saveEntry for coroutine-based callers.
     */
    suspend fun saveEntrySuspending(entry: JournalEntry): Result<JournalEntry> {
        val repo = repository ?: run {
            _entriesState.value = listOf(entry) + _entriesState.value.filter { it.id != entry.id }
            return Result.success(entry)
        }
        return try {
            _uiState.value = JournalUiState.Saving
            val saved = repo.saveJournalEntry(entry)
            _entriesState.value = listOf(saved) + _entriesState.value.filter { it.id != saved.id }
            _uiState.value = JournalUiState.Saved
            Result.success(saved)
        } catch (e: Exception) {
            val msg = e.message ?: "Failed to save reflection"
            _uiState.value = JournalUiState.Error(msg)
            Result.failure(e)
        }
    }

    /**
     * Update an existing entry.
     */
    fun updateEntry(
        entry: JournalEntry,
        onSuccess: ((JournalEntry) -> Unit)? = null,
        onError: ((String) -> Unit)? = null
    ) {
        val repo = repository
        if (repo == null) {
            _entriesState.value = _entriesState.value.map { if (it.id == entry.id) entry else it }
            onSuccess?.invoke(entry)
            return
        }
        viewModelScope.launch {
            _uiState.value = JournalUiState.Saving
            try {
                val updated = repo.updateJournalEntry(entry)
                _entriesState.value = _entriesState.value.map { if (it.id == updated.id) updated else it }
                _uiState.value = JournalUiState.Saved
                onSuccess?.invoke(updated)
            } catch (e: Exception) {
                val msg = e.message ?: "Failed to update reflection"
                _uiState.value = JournalUiState.Error(msg)
                onError?.invoke(msg)
            }
        }
    }

    /**
     * Delete an individual entry by ID.
     */
    fun deleteEntry(
        entryId: Long,
        onSuccess: (() -> Unit)? = null,
        onError: ((String) -> Unit)? = null
    ) {
        val repo = repository
        if (repo == null) {
            _entriesState.value = _entriesState.value.filter { it.id != entryId }
            onSuccess?.invoke()
            return
        }
        viewModelScope.launch {
            try {
                val removed = repo.deleteJournalEntry(entryId)
                if (removed) {
                    _entriesState.value = _entriesState.value.filter { it.id != entryId }
                    onSuccess?.invoke()
                } else {
                    onError?.invoke("Reflection not found.")
                }
            } catch (e: Exception) {
                val msg = e.message ?: "Failed to delete reflection"
                _uiState.value = JournalUiState.Error(msg)
                onError?.invoke(msg)
            }
        }
    }

    /**
     * Immediately clears active ViewModel memory and cancels any pending background save job.
     * Invoked upon patient logout, role change, or session expiry.
     * NEVER deletes persistent encrypted records on disk.
     */
    fun clearInMemorySession() {
        activeSaveJob?.cancel()
        activeSaveJob = null
        _entriesState.value = emptyList()
        _uiState.value = JournalUiState.Idle
        _errorMessage.value = null
        _isLoading.value = false
    }

    /**
     * Explicitly wipes the authenticated patient's stored journal history on demand.
     * Clears both disk storage and active in-memory state.
     */
    fun clearPatientJournal(
        onSuccess: (() -> Unit)? = null,
        onError: ((String) -> Unit)? = null
    ) {
        val repo = repository
        if (repo == null) {
            _entriesState.value = emptyList()
            onSuccess?.invoke()
            return
        }
        viewModelScope.launch {
            try {
                repo.clearPatientJournal()
                _entriesState.value = emptyList()
                _uiState.value = JournalUiState.Idle
                onSuccess?.invoke()
            } catch (e: Exception) {
                val msg = e.message ?: "Failed to clear reflections"
                _uiState.value = JournalUiState.Error(msg)
                onError?.invoke(msg)
            }
        }
    }

    fun formatDate(timestamp: Long): String {
        return repository?.formatDate(timestamp) ?: SimpleDateFormat(
            "dd MMM yyyy, hh:mm a",
            Locale.ENGLISH
        ).format(Date(timestamp))
    }

    fun clearError() {
        _errorMessage.value = null
        _uiState.value = JournalUiState.Idle
    }
}
