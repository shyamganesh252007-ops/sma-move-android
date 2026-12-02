package com.smamove.android.feature.careplan

import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smamove.android.core.network.NetworkResult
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
    val isCompleted: Boolean = false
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

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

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
        _errorMessage.value = null
        _isLoading.value = false
    }

    companion object {
        val DEFAULT_TASKS: List<CarePlanTask> = emptyList()
    }
}
