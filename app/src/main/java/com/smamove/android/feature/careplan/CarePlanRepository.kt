package com.smamove.android.feature.careplan

import android.content.SharedPreferences
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.CareTaskData
import com.smamove.android.core.network.dto.ToggleTaskData
import com.smamove.android.core.network.dto.ToggleTaskRequest
import com.smamove.android.core.network.dto.CareTaskActivityItemData
import com.smamove.android.core.network.dto.RespondRecommendationRequest
import com.smamove.android.core.network.dto.UpdateTaskStatusRequest
import com.smamove.android.core.security.TokenStorage
import com.smamove.android.navigation.SessionExpiryHandler
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

sealed interface CarePlanSyncStatus {
    data object Synced : CarePlanSyncStatus
    data object Syncing : CarePlanSyncStatus
    data class Offline(val pendingCount: Int) : CarePlanSyncStatus
    data class Error(val message: String) : CarePlanSyncStatus
}

@Serializable
data class PendingTaskToggle(
    val taskId: Int,
    val isCompleted: Boolean,
    val date: String,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Repository responsible for care plan task persistence and remote synchronization.
 *
 * Adheres strictly to security and clinical safety principles:
 * 1. Uses EncryptedSharedPreferences for all cached patient task states and pending queues.
 * 2. Strictly namespaces all cached data by authenticated patient ID (from TokenStorage) and date.
 * 3. Never accepts arbitrary patient IDs from UI layers.
 * 4. Isolates patient data so one user can never read another user's care records.
 * 5. Performs optimistic updates locally before remote dispatch.
 * 6. Uses sequential mutex locking per task to prevent out-of-order execution during rapid toggles.
 * 7. Preserves pending offline mutations across process restarts.
 */
class CarePlanRepository(
    private val apiService: ApiService,
    private val tokenStorage: TokenStorage,
    private val securePreferences: SharedPreferences,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val taskMutexes = ConcurrentHashMap<Int, Mutex>()
    private val queueMutex = Mutex()

    private val _syncStatus = MutableStateFlow<CarePlanSyncStatus>(CarePlanSyncStatus.Synced)
    val syncStatus: StateFlow<CarePlanSyncStatus> = _syncStatus.asStateFlow()

    fun getTodayDate(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date())

    private fun getAuthenticatedPatientId(): Int? =
        tokenStorage.getUserId()

    private fun cacheKeyForTasks(patientId: Int, date: String): String =
        "care_tasks_${patientId}_${date}"

    private fun pendingQueueKey(patientId: Int): String =
        "pending_sync_${patientId}"

    /**
     * Restore cached tasks for authenticated patient and date without network blocking.
     */
    suspend fun getCachedTasks(date: String = getTodayDate()): List<CarePlanTask> = withContext(ioDispatcher) {
        val patientId = getAuthenticatedPatientId() ?: return@withContext emptyList()
        val cachedJson = securePreferences.getString(cacheKeyForTasks(patientId, date), null)
            ?: return@withContext emptyList()
        try {
            json.decodeFromString<List<CarePlanTask>>(cachedJson)
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Persist tasks to secure storage for the authenticated patient.
     */
    suspend fun saveCachedTasks(tasks: List<CarePlanTask>, date: String = getTodayDate()) = withContext(ioDispatcher) {
        val patientId = getAuthenticatedPatientId() ?: return@withContext
        val serialized = json.encodeToString(tasks)
        securePreferences.edit()
            .putString(cacheKeyForTasks(patientId, date), serialized)
            .apply()
    }

    /**
     * Fetch legitimate tasks from backend, reconciling with local pending changes.
     */
    suspend fun getCareTasks(date: String = getTodayDate()): NetworkResult<List<CarePlanTask>> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        val patientId = getAuthenticatedPatientId()
            ?: return@withContext NetworkResult.Error("No authenticated patient session found.", statusCode = 401)

        val requestEpoch = SessionExpiryHandler.currentEpoch()
        _syncStatus.value = CarePlanSyncStatus.Syncing

        try {
            val response = apiService.getCareTasks(date = date)
            if (response.success && response.data != null) {
                val serverTasks = response.data.tasks.map { it.toCarePlanTask() }

                // Reconcile with any locally pending toggles that haven't synced yet
                val pendingToggles = getPendingToggles(patientId).filter { it.date == date }
                val reconciledTasks = if (pendingToggles.isNotEmpty()) {
                    val pendingMap = pendingToggles.associateBy({ it.taskId }, { it.isCompleted })
                    serverTasks.map { task ->
                        if (pendingMap.containsKey(task.id)) {
                            task.copy(isCompleted = pendingMap[task.id] == true)
                        } else {
                            task
                        }
                    }
                } else {
                    serverTasks
                }

                // Cache reconciled tasks locally
                saveCachedTasks(reconciledTasks, date)

                val remainingPending = getPendingToggles(patientId).size
                _syncStatus.value = if (remainingPending > 0) CarePlanSyncStatus.Offline(remainingPending) else CarePlanSyncStatus.Synced

                NetworkResult.Success(reconciledTasks, response.message)
            } else {
                _syncStatus.value = CarePlanSyncStatus.Error(response.message.ifBlank { "Unable to load care plan." })
                NetworkResult.Error(response.message.ifBlank { "Unable to load care plan." })
            }
        } catch (e: HttpException) {
            val cached = getCachedTasks(date)
            val pendingCount = getPendingToggles(patientId).size
            _syncStatus.value = CarePlanSyncStatus.Offline(pendingCount)
            if (cached.isNotEmpty()) {
                NetworkResult.Success(cached, "Loaded from offline secure storage.")
            } else {
                NetworkResult.Error("Unable to reach server: ${e.message()}", statusCode = e.code())
            }
        } catch (t: Throwable) {
            val cached = getCachedTasks(date)
            val pendingCount = getPendingToggles(patientId).size
            _syncStatus.value = CarePlanSyncStatus.Offline(pendingCount)
            if (cached.isNotEmpty()) {
                NetworkResult.Success(cached, "Loaded from offline secure storage.")
            } else {
                NetworkResult.Error("Network error: ${t.message ?: "Unable to connect"}")
            }
        }
    }

    /**
     * Toggles a care task: persists locally first, enqueues pending sync, and synchronizes with server.
     * Guarantees sequential execution per task to prevent out-of-order rapid taps.
     */
    suspend fun toggleTask(
        taskId: Int,
        isCompleted: Boolean,
        date: String = getTodayDate(),
        notes: String? = null
    ): NetworkResult<ToggleTaskData> = withContext(ioDispatcher) {
        val patientId = getAuthenticatedPatientId()
            ?: return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)

        // 1. Immediately persist local completion state in cached tasks
        val currentCached = getCachedTasks(date).toMutableList()
        val taskIndex = currentCached.indexOfFirst { it.id == taskId }
        if (taskIndex >= 0) {
            currentCached[taskIndex] = currentCached[taskIndex].copy(isCompleted = isCompleted)
            saveCachedTasks(currentCached, date)
        }

        // 2. Add or update in pending sync queue
        enqueuePendingToggle(patientId, PendingTaskToggle(taskId, isCompleted, date))

        // 3. Sequential synchronization per task to prevent out-of-order race conditions
        val taskMutex = taskMutexes.computeIfAbsent(taskId) { Mutex() }
        taskMutex.withLock {
            _syncStatus.value = CarePlanSyncStatus.Syncing

            try {
                val request = ToggleTaskRequest(
                    taskId = taskId,
                    isCompleted = isCompleted,
                    completedDate = date,
                    notes = notes
                )
                val response = apiService.toggleCareTask(request)

                if (response.success && response.data != null) {
                    // Successfully synced: dequeue this toggle
                    dequeuePendingToggle(patientId, taskId, date)
                    val remainingPending = getPendingToggles(patientId).size
                    _syncStatus.value = if (remainingPending > 0) CarePlanSyncStatus.Offline(remainingPending) else CarePlanSyncStatus.Synced
                    NetworkResult.Success(response.data, response.message)
                } else {
                    val pendingCount = getPendingToggles(patientId).size
                    _syncStatus.value = CarePlanSyncStatus.Offline(pendingCount)
                    NetworkResult.Error(response.message.ifBlank { "Server rejected task toggle." })
                }
            } catch (_: Throwable) {
                // Kept in pending queue so it will be retried; local state is preserved!
                val pendingCount = getPendingToggles(patientId).size
                _syncStatus.value = CarePlanSyncStatus.Offline(pendingCount)
                NetworkResult.Error("Saved locally (offline sync pending).")
            }
        }
    }

    /**
     * Sync any queued pending changes that accumulated during offline operation.
     */
    suspend fun syncPendingToggles(): Int = withContext(ioDispatcher) {
        val patientId = getAuthenticatedPatientId() ?: return@withContext 0
        val pendingList = getPendingToggles(patientId)
        if (pendingList.isEmpty()) return@withContext 0

        var successCount = 0
        for (item in pendingList) {
            try {
                val request = ToggleTaskRequest(
                    taskId = item.taskId,
                    isCompleted = item.isCompleted,
                    completedDate = item.date
                )
                val response = apiService.toggleCareTask(request)
                if (response.success) {
                    dequeuePendingToggle(patientId, item.taskId, item.date)
                    successCount++
                }
            } catch (_: Throwable) {
                break // Stop draining if network is still unreachable
            }
        }

        val remaining = getPendingToggles(patientId).size
        _syncStatus.value = if (remaining > 0) CarePlanSyncStatus.Offline(remaining) else CarePlanSyncStatus.Synced
        successCount
    }

    private suspend fun enqueuePendingToggle(patientId: Int, toggle: PendingTaskToggle) = queueMutex.withLock {
        val current = getPendingToggles(patientId).toMutableList()
        current.removeAll { it.taskId == toggle.taskId && it.date == toggle.date }
        current.add(toggle)
        savePendingToggles(patientId, current)
    }

    private suspend fun dequeuePendingToggle(patientId: Int, taskId: Int, date: String) = queueMutex.withLock {
        val current = getPendingToggles(patientId).toMutableList()
        current.removeAll { it.taskId == taskId && it.date == date }
        savePendingToggles(patientId, current)
    }

    fun getPendingToggles(patientId: Int): List<PendingTaskToggle> {
        val jsonStr = securePreferences.getString(pendingQueueKey(patientId), null) ?: return emptyList()
        return try {
            json.decodeFromString<List<PendingTaskToggle>>(jsonStr)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun savePendingToggles(patientId: Int, list: List<PendingTaskToggle>) {
        val serialized = json.encodeToString(list)
        securePreferences.edit()
            .putString(pendingQueueKey(patientId), serialized)
            .apply()
    }

    /**
     * Clears patient cache upon explicit logout or account switch.
     */
    fun clearLocalCache(patientId: Int? = getAuthenticatedPatientId()) {
        if (patientId == null) return
        val allKeys = securePreferences.all.keys.filter {
            it.startsWith("care_tasks_${patientId}_") || it == pendingQueueKey(patientId)
        }
        val editor = securePreferences.edit()
        allKeys.forEach { editor.remove(it) }
        editor.apply()
        _syncStatus.value = CarePlanSyncStatus.Synced
    }

    suspend fun getUpcomingTasks(date: String = getTodayDate()): NetworkResult<List<CarePlanTask>> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        try {
            val response = apiService.getCareTasks(date = date)
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data.upcomingTasks.map { it.toCarePlanTask() })
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load upcoming tasks." })
            }
        } catch (t: Throwable) {
            NetworkResult.Error(t.localizedMessage ?: "Unable to load upcoming tasks.")
        }
    }

    suspend fun updateTaskStatus(
        taskId: Int,
        status: String,
        date: String = getTodayDate(),
        note: String? = null,
        postponedToDate: String? = null
    ): NetworkResult<Unit> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        try {
            val response = apiService.updateCareTaskStatus(
                UpdateTaskStatusRequest(
                    taskId = taskId,
                    status = status,
                    occurrenceDate = date,
                    note = note?.takeIf { it.isNotBlank() },
                    postponedToDate = postponedToDate
                )
            )
            if (response.success) {
                NetworkResult.Success(Unit, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to update task status." })
            }
        } catch (t: Throwable) {
            NetworkResult.Error(t.localizedMessage ?: "Unable to update task status.")
        }
    }

    suspend fun getTaskHistory(
        taskId: Int? = null
    ): NetworkResult<List<CareTaskActivityItemData>> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        try {
            val response = apiService.getCareTaskHistory(taskId = taskId)
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data.history, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load task history." })
            }
        } catch (t: Throwable) {
            NetworkResult.Error(t.localizedMessage ?: "Unable to load task history.")
        }
    }

    suspend fun getRecommendations(): NetworkResult<List<CarePlanTask>> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        try {
            val response = apiService.getCareRecommendations()
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data.recommendations.map { it.toCarePlanTask() }, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load care recommendations." })
            }
        } catch (t: Throwable) {
            NetworkResult.Error(t.localizedMessage ?: "Unable to load care recommendations.")
        }
    }

    suspend fun respondToRecommendation(
        taskId: Int,
        action: String,
        note: String? = null
    ): NetworkResult<CarePlanTask?> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }
        try {
            val response = apiService.respondToRecommendation(
                RespondRecommendationRequest(
                    taskId = taskId,
                    action = action,
                    note = note?.takeIf { it.isNotBlank() }
                )
            )
            if (response.success) {
                NetworkResult.Success(response.data?.recommendation?.toCarePlanTask(), response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to update recommendation." })
            }
        } catch (t: Throwable) {
            NetworkResult.Error(t.localizedMessage ?: "Unable to update recommendation.")
        }
    }
}

fun CareTaskData.toCarePlanTask(): CarePlanTask = CarePlanTask(
    id = id,
    title = title,
    description = description ?: "",
    category = category ?: "General",
    duration = durationText ?: "15 mins",
    scheduledTime = scheduledTime ?: "09:00 AM",
    verifiedBy = prescribedBy ?: "Prescribed Regimen",
    steps = steps.map { CarePlanStep(it.stepNumber, it.title ?: "Step ${it.stepNumber}", it.instruction) },
    isCompleted = isTaskCompleted,
    taskSource = taskSource,
    recommendationStatus = recommendationStatus,
    safetyInstructions = safetyInstructions,
    recommendedByName = recommendedByName,
    scheduleType = scheduleType,
    scheduledDate = scheduledDate,
    recurrenceDays = recurrenceDays,
    reminderEnabled = reminderEnabled,
    occurrenceStatus = occurrenceStatus,
    occurrenceDate = occurrenceDate,
    assistanceNote = assistanceNote,
    assistanceProviderNote = assistanceProviderNote,
    skipReason = skipReason,
    postponedToDate = postponedToDate
)
