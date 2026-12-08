package com.smamove.android.feature.careplan

import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.CareTaskActivityItemData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data class CarePlanStep(
    val stepNumber: Int,
    val title: String,
    val instruction: String
)

@Serializable
data class CarePlanTask(
    val id: Int,
    val title: String,
    val description: String = "",
    val category: String = "General",
    val duration: String = "15 mins",
    val scheduledTime: String = "09:00 AM",
    val verifiedBy: String = "Prescribed Regimen",
    val steps: List<CarePlanStep> = emptyList(),
    val isCompleted: Boolean = false,
    val taskSource: String = "patient",
    val recommendationStatus: String = "none",
    val safetyInstructions: String? = null,
    val recommendedByName: String? = null,
    val scheduleType: String = "daily",
    val scheduledDate: String? = null,
    val recurrenceDays: String? = null,
    val reminderEnabled: Boolean = false,
    val occurrenceStatus: String = if (isCompleted) "completed" else "pending",
    val occurrenceDate: String? = null,
    val assistanceNote: String? = null,
    val assistanceProviderNote: String? = null,
    val skipReason: String? = null,
    val postponedToDate: String? = null
)

/**
 * CarePlanViewModel serving as the single source of truth for:
 * 1. Patient Home "Today's Progress" card.
 * 2. Daily Care Plan screen and Task Details.
 * 3. Caregiver shared updates view.
 *
 * Adheres strictly to clinical content rules:
 * Does not fabricate or seed universal respiratory/BiPAP instructions.
 * If backend has no legitimate prescribed tasks, it honestly remains empty.
 */
class CarePlanViewModel @JvmOverloads constructor(
    private val repository: CarePlanRepository? = null,
    initialTasks: List<CarePlanTask>? = null
) : ViewModel() {

    constructor(initialTasks: List<CarePlanTask>) : this(null, initialTasks)

    private val _tasks = mutableStateListOf<CarePlanTask>().apply {
        if (initialTasks != null) {
            addAll(initialTasks)
        }
    }

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _upcomingTasks = MutableStateFlow<List<CarePlanTask>>(emptyList())
    val upcomingTasks: StateFlow<List<CarePlanTask>> = _upcomingTasks.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _taskHistory = MutableStateFlow<List<CareTaskActivityItemData>>(emptyList())
    val taskHistory: StateFlow<List<CareTaskActivityItemData>> = _taskHistory.asStateFlow()

    private val _isLoadingHistory = MutableStateFlow(false)
    val isLoadingHistory: StateFlow<Boolean> = _isLoadingHistory.asStateFlow()

    private val _historyError = MutableStateFlow<String?>(null)
    val historyError: StateFlow<String?> = _historyError.asStateFlow()

    private val _recommendations = MutableStateFlow<List<CarePlanTask>>(emptyList())
    val recommendations: StateFlow<List<CarePlanTask>> = _recommendations.asStateFlow()

    private val _isLoadingRecommendations = MutableStateFlow(false)
    val isLoadingRecommendations: StateFlow<Boolean> = _isLoadingRecommendations.asStateFlow()

    private val _recommendationsError = MutableStateFlow<String?>(null)
    val recommendationsError: StateFlow<String?> = _recommendationsError.asStateFlow()

    private val _isRespondingRecommendation = MutableStateFlow(false)
    val isRespondingRecommendation: StateFlow<Boolean> = _isRespondingRecommendation.asStateFlow()

    private var hasLoadedRecommendations = false

    val syncStatus: StateFlow<CarePlanSyncStatus> =
        repository?.syncStatus ?: MutableStateFlow(CarePlanSyncStatus.Synced).asStateFlow()

    init {
        if (initialTasks == null && repository != null) {
            loadTasks()
        }
    }

    val tasks: List<CarePlanTask>
        get() = _tasks

    val totalCount: Int
        get() = _tasks.size

    val completedCount: Int
        get() = _tasks.count { it.isCompleted }

    val remainingCount: Int
        get() = _tasks.count { !it.isCompleted }

    val progressFraction: Float
        get() = if (_tasks.isEmpty()) 0f else completedCount.toFloat() / _tasks.size

    val progressPercent: Int
        get() = (progressFraction * 100).toInt()

    val hasTasks: Boolean
        get() = _tasks.isNotEmpty()

    val isAllCompleted: Boolean
        get() = _tasks.isNotEmpty() && completedCount == _tasks.size

    fun getEncouragingMessage(): String {
        return when {
            _tasks.isEmpty() -> "No care tasks scheduled today."
            completedCount == _tasks.size -> "All care tasks completed today. Well done taking care of your rhythm!"
            completedCount.toFloat() / _tasks.size >= 0.5f -> "Over halfway there! Great momentum on today's routine."
            completedCount > 0 -> "A positive start! Take things at your own comfortable pace."
            else -> "Ready when you are. Take your care rhythm one step at a time."
        }
    }

    fun getTask(taskId: Int): CarePlanTask? {
        return _tasks.find { it.id == taskId }
    }

    /**
     * Loads tasks: restores from local secure cache immediately (non-blocking),
     * then refreshes and reconciles with server.
     */
    fun loadTasks(date: String? = null) {
        val repo = repository ?: return
        val targetDate = date ?: repo.getTodayDate()

        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null

            // 1. Immediately restore cached tasks from local secure storage
            val cached = repo.getCachedTasks(targetDate)
            if (cached.isNotEmpty()) {
                _tasks.clear()
                _tasks.addAll(cached)
            }

            // 2. Fetch remote tasks and reconcile with pending changes
            when (val result = repo.getCareTasks(targetDate)) {
                is NetworkResult.Success -> {
                    _tasks.clear()
                    _tasks.addAll(result.data)
                    _errorMessage.value = null
                }
                is NetworkResult.Error -> {
                    if (_tasks.isEmpty()) {
                        _errorMessage.value = result.message
                    }
                }
                is NetworkResult.Loading -> Unit
            }

            // 3. Attempt to drain any pending offline sync queue
            repo.syncPendingToggles()

            _isLoading.value = false
        }
    }

    /**
     * Optimistically toggles a task locally and launches background synchronization.
     */
    fun toggleTask(taskId: Int, onComplete: (() -> Unit)? = null) {
        val index = _tasks.indexOfFirst { it.id == taskId }
        if (index >= 0) {
            val task = _tasks[index]
            val nextState = !task.isCompleted
            _tasks[index] = task.copy(isCompleted = nextCompletedState(task.isCompleted))

            val repo = repository
            if (repo != null) {
                viewModelScope.launch {
                    repo.toggleTask(
                        taskId = taskId,
                        isCompleted = nextState,
                        date = repo.getTodayDate()
                    )
                    onComplete?.invoke()
                }
            } else {
                onComplete?.invoke()
            }
        }
    }

    private fun nextCompletedState(current: Boolean): Boolean = !current

    /**
     * Sets task completed state optimistically and triggers background persistence.
     */
    fun setTaskCompleted(taskId: Int, completed: Boolean) {
        val index = _tasks.indexOfFirst { it.id == taskId }
        if (index >= 0) {
            val task = _tasks[index]
            if (task.isCompleted != completed) {
                _tasks[index] = task.copy(isCompleted = completed)

                repository?.let { repo ->
                    viewModelScope.launch {
                        repo.toggleTask(
                            taskId = taskId,
                            isCompleted = completed,
                            date = repo.getTodayDate()
                        )
                    }
                }
            }
        }
    }

    fun retryPendingSync() {
        repository?.let { repo ->
            viewModelScope.launch {
                repo.syncPendingToggles()
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun clearInMemorySession() {
        _tasks.clear()
        _upcomingTasks.value = emptyList()
        _taskHistory.value = emptyList()
        _historyError.value = null
        _isLoadingHistory.value = false
        _recommendations.value = emptyList()
        hasLoadedRecommendations = false
        _recommendationsError.value = null
        _isLoadingRecommendations.value = false
        _isRespondingRecommendation.value = false
        _errorMessage.value = null
        _isLoading.value = false
    }

    fun updateTaskStatus(
        taskId: Int,
        status: String,
        note: String? = null,
        postponedToDate: String? = null,
        onComplete: (() -> Unit)? = null
    ) {
        val repo = repository ?: return
        viewModelScope.launch {
            _isLoading.value = true
            when (
                val res = repo.updateTaskStatus(
                    taskId = taskId,
                    status = status,
                    date = repo.getTodayDate(),
                    note = note,
                    postponedToDate = postponedToDate
                )
            ) {
                is NetworkResult.Success -> {
                    loadTasks()
                    onComplete?.invoke()
                }
                is NetworkResult.Error -> {
                    _errorMessage.value = res.message
                }
                is NetworkResult.Loading -> Unit
            }
            _isLoading.value = false
        }
    }

    fun refreshUpcomingTasks() {
        val repo = repository ?: return
        viewModelScope.launch {
            val res = repo.getUpcomingTasks(repo.getTodayDate())
            if (res is NetworkResult.Success) {
                _upcomingTasks.value = res.data
            }
        }
    }

    fun loadTaskHistory(taskId: Int) {
        val repo = repository ?: return
        viewModelScope.launch {
            _isLoadingHistory.value = true
            _historyError.value = null
            when (val res = repo.getTaskHistory(taskId = taskId)) {
                is NetworkResult.Success -> {
                    _taskHistory.value = res.data
                    _isLoadingHistory.value = false
                }
                is NetworkResult.Error -> {
                    _historyError.value = res.message
                    _isLoadingHistory.value = false
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun loadRecommendations(forceRefresh: Boolean = false) {
        val repo = repository ?: return
        if (_isLoadingRecommendations.value) return
        if (hasLoadedRecommendations && !forceRefresh && _recommendationsError.value == null) return
        viewModelScope.launch {
            _isLoadingRecommendations.value = true
            _recommendationsError.value = null
            when (val res = repo.getRecommendations()) {
                is NetworkResult.Success -> {
                    _recommendations.value = res.data
                    hasLoadedRecommendations = true
                    _isLoadingRecommendations.value = false
                }
                is NetworkResult.Error -> {
                    _recommendationsError.value = res.message
                    _isLoadingRecommendations.value = false
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Refresh both today's care tasks and clinician recommendations,
     * skipping any request that is already in progress.
     */
    fun refreshAll() {
        if (!_isLoading.value) {
            loadTasks()
        }
        if (!_isLoadingRecommendations.value) {
            loadRecommendations(forceRefresh = true)
        }
    }

    fun respondToRecommendation(
        taskId: Int,
        action: String,
        note: String? = null,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val repo = repository ?: return
        if (_isRespondingRecommendation.value) return
        viewModelScope.launch {
            _isRespondingRecommendation.value = true
            when (val res = repo.respondToRecommendation(taskId, action, note)) {
                is NetworkResult.Success -> {
                    _isRespondingRecommendation.value = false
                    loadRecommendations()
                    loadTasks()
                    onComplete?.invoke(true, res.message.ifBlank { "Recommendation updated." })
                }
                is NetworkResult.Error -> {
                    _isRespondingRecommendation.value = false
                    _recommendationsError.value = res.message
                    onComplete?.invoke(false, res.message)
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    companion object {
        val DEFAULT_TASKS: List<CarePlanTask> = emptyList()
    }
}
