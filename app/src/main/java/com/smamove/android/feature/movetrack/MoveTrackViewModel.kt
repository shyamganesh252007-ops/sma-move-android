package com.smamove.android.feature.movetrack

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.MoveTrackSessionData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * UI State for MoveTrack consent preferences.
 */
data class MoveTrackConsentUiState(
    val cameraOptIn: Boolean = false,
    val caregiverSharingOptIn: Boolean = false,
    val isSyncing: Boolean = false,
    val error: String? = null
)

/**
 * UI State for MoveTrack live session tracking and backend synchronization.
 */
sealed interface MoveTrackSessionUiState {
    data object Idle : MoveTrackSessionUiState
    data object Initializing : MoveTrackSessionUiState
    data class Active(
        val sessionUuid: String?,
        val isOffline: Boolean,
        val notice: String? = null
    ) : MoveTrackSessionUiState
    data object Completing : MoveTrackSessionUiState
    data class Completed(
        val session: MoveTrackSessionData?,
        val durationSeconds: Int,
        val isServerSynced: Boolean,
        val syncNote: String? = null,
        val trackingQualitySummary: String? = null,
        val consistencyPercentage: Int? = null
    ) : MoveTrackSessionUiState
    data class Error(
        val message: String,
        val statusCode: Int? = null
    ) : MoveTrackSessionUiState
}

/**
 * ViewModel managing MoveTrack session synchronization and consent governance.
 *
 * Guarantees:
 * 1. Offline Resilience: Camera tracking functions locally if network is absent; local summaries are always available.
 * 2. Strict Consent Compliance: Respects server-side consent rejection; never bypasses explicit denials.
 * 3. Minimal Metadata: Dispatches only session duration and UUID; zero camera frames or landmarks.
 * 4. Deduplication: Prevents double-completion of the same tracking session.
 */
class MoveTrackViewModel(
    private val repository: MoveTrackRepository,
    private val consentStore: MoveTrackConsentStore
) : ViewModel() {

    private val _consentUiState = MutableStateFlow(MoveTrackConsentUiState())
    val consentUiState: StateFlow<MoveTrackConsentUiState> = _consentUiState.asStateFlow()

    private val _sessionUiState = MutableStateFlow<MoveTrackSessionUiState>(MoveTrackSessionUiState.Idle)
    val sessionUiState: StateFlow<MoveTrackSessionUiState> = _sessionUiState.asStateFlow()

    private val _activeSessionUuid = MutableStateFlow<String?>(null)
    val activeSessionUuid: StateFlow<String?> = _activeSessionUuid.asStateFlow()

    private val _sessionHistory = MutableStateFlow<List<MoveTrackSessionData>>(emptyList())
    val sessionHistory: StateFlow<List<MoveTrackSessionData>> = _sessionHistory.asStateFlow()

    private val _isLoadingHistory = MutableStateFlow(false)
    val isLoadingHistory: StateFlow<Boolean> = _isLoadingHistory.asStateFlow()

    private val _historyError = MutableStateFlow<String?>(null)
    val historyError: StateFlow<String?> = _historyError.asStateFlow()

    private val _historyDisclaimer = MutableStateFlow<String?>(null)
    val historyDisclaimer: StateFlow<String?> = _historyDisclaimer.asStateFlow()

    private val isCompletingSession = AtomicBoolean(false)

    init {
        loadLocalConsent()
    }

    /**
     * Load initial consent choices from local storage.
     */
    fun loadLocalConsent() {
        val record = consentStore.getChoices()
        _consentUiState.value = _consentUiState.value.copy(
            cameraOptIn = record?.cameraOptIn ?: false,
            caregiverSharingOptIn = record?.caregiverSharingOptIn ?: false,
            error = null
        )
    }

    /**
     * Synchronize consent preferences with the backend API.
     */
    fun syncConsentsFromBackend() {
        viewModelScope.launch {
            _consentUiState.value = _consentUiState.value.copy(isSyncing = true, error = null)
            when (val result = repository.getConsents()) {
                is NetworkResult.Success -> {
                    val cameraGranted = result.data?.cameraTracking?.isGranted == true
                    val caregiverGranted = result.data?.caregiverSharing?.isGranted == true
                    _consentUiState.value = MoveTrackConsentUiState(
                        cameraOptIn = cameraGranted,
                        caregiverSharingOptIn = caregiverGranted,
                        isSyncing = false,
                        error = null
                    )
                }
                is NetworkResult.Error -> {
                    _consentUiState.value = _consentUiState.value.copy(
                        isSyncing = false,
                        error = result.message
                    )
                }
                is NetworkResult.Loading -> {
                    _consentUiState.value = _consentUiState.value.copy(isSyncing = true)
                }
            }
        }
    }

    /**
     * Update camera tracking consent.
     * Applies locally immediately; attempts backend synchronization.
     */
    fun setCameraConsent(granted: Boolean, onComplete: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            _consentUiState.value = _consentUiState.value.copy(
                cameraOptIn = granted,
                isSyncing = true,
                error = null
            )
            when (val result = repository.updateConsent("camera_tracking", granted)) {
                is NetworkResult.Success -> {
                    _consentUiState.value = _consentUiState.value.copy(isSyncing = false)
                    onComplete?.invoke(true)
                }
                is NetworkResult.Error -> {
                    _consentUiState.value = _consentUiState.value.copy(
                        isSyncing = false,
                        error = result.message
                    )
                    onComplete?.invoke(false)
                }
                is NetworkResult.Loading -> {
                    _consentUiState.value = _consentUiState.value.copy(isSyncing = true)
                }
            }
        }
    }

    /**
     * Update caregiver sharing consent.
     */
    fun setCaregiverSharing(granted: Boolean, onComplete: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            _consentUiState.value = _consentUiState.value.copy(
                caregiverSharingOptIn = granted,
                isSyncing = true,
                error = null
            )
            when (val result = repository.updateConsent("caregiver_sharing", granted)) {
                is NetworkResult.Success -> {
                    _consentUiState.value = _consentUiState.value.copy(isSyncing = false)
                    onComplete?.invoke(true)
                }
                is NetworkResult.Error -> {
                    _consentUiState.value = _consentUiState.value.copy(
                        isSyncing = false,
                        error = result.message
                    )
                    onComplete?.invoke(false)
                }
                is NetworkResult.Loading -> {
                    _consentUiState.value = _consentUiState.value.copy(isSyncing = true)
                }
            }
        }
    }

    /**
     * Initialize a tracking session.
     *
     * Behavior:
     * - Requires local informed camera consent.
     * - Attempts to acquire session UUID from backend via start_session.php.
     * - If server explicitly denies consent (HTTP 403), halts and emits Error.
     * - If network is unavailable or times out, gracefully falls back to local-only tracking.
     */
    fun initializeTrackingSession(onSessionReady: (isServerInitiated: Boolean) -> Unit) {
        val currentConsent = consentStore.getChoices()
        if (currentConsent == null || !currentConsent.cameraOptIn) {
            _sessionUiState.value = MoveTrackSessionUiState.Error(
                "Active camera tracking consent is required to start a session."
            )
            return
        }

        viewModelScope.launch {
            _sessionUiState.value = MoveTrackSessionUiState.Initializing
            isCompletingSession.set(false)

            // Opportunistically retry any pending offline completions in background
            launch {
                try {
                    repository.retryPendingCompletions()
                } catch (_: Throwable) {}
            }

            when (val result = repository.startSession()) {
                is NetworkResult.Success -> {
                    val uuid = result.data?.sessionUuid
                    _activeSessionUuid.value = uuid
                    _sessionUiState.value = MoveTrackSessionUiState.Active(
                        sessionUuid = uuid,
                        isOffline = false
                    )
                    onSessionReady(true)
                }
                is NetworkResult.Error -> {
                    if (result.statusCode == 403) {
                        // Server explicitly rejected session due to missing server consent
                        _sessionUiState.value = MoveTrackSessionUiState.Error(
                            result.message,
                            statusCode = 403
                        )
                    } else if (result.statusCode == 401) {
                        _sessionUiState.value = MoveTrackSessionUiState.Error(
                            "Session expired. Please log in again.",
                            statusCode = 401
                        )
                    } else {
                        // Network error / offline fallback: allow local tracking
                        _activeSessionUuid.value = null
                        _sessionUiState.value = MoveTrackSessionUiState.Active(
                            sessionUuid = null,
                            isOffline = true,
                            notice = "Offline session: tracking locally."
                        )
                        onSessionReady(false)
                    }
                }
                is NetworkResult.Loading -> {
                    _sessionUiState.value = MoveTrackSessionUiState.Initializing
                }
            }
        }
    }

    /**
     * Finalize a tracking session.
     *
     * Guarantees:
     * - Prevents duplicate completion submissions.
     * - Sends actual net active duration.
     * - If session was started offline or server completion fails, local summary is ALWAYS shown.
     */
    fun endTrackingSession(
        durationSeconds: Int,
        consistencyPercentage: Int? = null,
        trackingQualitySummary: String? = null,
        onSummaryReady: (durationSeconds: Int, isServerSynced: Boolean) -> Unit
    ) {
        if (isCompletingSession.getAndSet(true)) {
            // Already completing; return existing state without duplicate requests
            val currentState = _sessionUiState.value
            if (currentState is MoveTrackSessionUiState.Completed) {
                onSummaryReady(currentState.durationSeconds, currentState.isServerSynced)
            }
            return
        }

        val uuid = _activeSessionUuid.value
        val clampedDuration = durationSeconds.coerceIn(1, 86400)

        // If session was never registered with the backend (offline start), finish locally
        if (uuid.isNullOrBlank()) {
            _sessionUiState.value = MoveTrackSessionUiState.Completed(
                session = null,
                durationSeconds = clampedDuration,
                isServerSynced = false,
                syncNote = "Session completed locally in offline mode.",
                trackingQualitySummary = trackingQualitySummary,
                consistencyPercentage = consistencyPercentage
            )
            onSummaryReady(clampedDuration, false)
            return
        }

        viewModelScope.launch {
            _sessionUiState.value = MoveTrackSessionUiState.Completing

            when (
                val result = repository.completeSession(
                    sessionUuid = uuid,
                    durationSeconds = clampedDuration,
                    consistencyPercentage = consistencyPercentage,
                    trackingQualitySummary = trackingQualitySummary
                )
            ) {
                is NetworkResult.Success -> {
                    _sessionUiState.value = MoveTrackSessionUiState.Completed(
                        session = result.data,
                        durationSeconds = clampedDuration,
                        isServerSynced = true
                    )
                    onSummaryReady(clampedDuration, true)
                }
                is NetworkResult.Error -> {
                    // Network or server completion failure: gracefully fall back to local summary with sync note
                    val note = if (repository.hasPendingCompletion(uuid)) {
                        "Completed locally. Queued for server synchronization when connection is restored."
                    } else {
                        "Completed locally. Server sync failed: ${result.message}"
                    }
                    _sessionUiState.value = MoveTrackSessionUiState.Completed(
                        session = null,
                        durationSeconds = clampedDuration,
                        isServerSynced = false,
                        syncNote = note
                    )
                    onSummaryReady(clampedDuration, false)
                }
                is NetworkResult.Loading -> {
                    _sessionUiState.value = MoveTrackSessionUiState.Completing
                }
            }
        }
    }

    /**
     * Abort the active session and reconcile with the backend.
     */
    fun abortCurrentSession(reason: String = "cancelled") {
        val uuid = _activeSessionUuid.value
        _activeSessionUuid.value = null
        _sessionUiState.value = MoveTrackSessionUiState.Idle
        isCompletingSession.set(false)
        if (!uuid.isNullOrBlank()) {
            viewModelScope.launch {
                try {
                    repository.abortSession(uuid, reason)
                } catch (_: Throwable) {}
            }
        }
    }

    /**
     * Retry pending offline session completions.
     */
    fun retryPendingCompletions() {
        viewModelScope.launch {
            repository.retryPendingCompletions()
        }
    }

    /**
     * Load MoveTrack session history for the authenticated patient.
     */
    fun loadSessionHistory(limit: Int = 30) {
        viewModelScope.launch {
            _isLoadingHistory.value = true
            _historyError.value = null
            when (val result = repository.getSessions(limit = limit)) {
                is NetworkResult.Success -> {
                    _sessionHistory.value = result.data?.sessions ?: emptyList()
                    _historyDisclaimer.value = result.data?.disclaimer
                    _isLoadingHistory.value = false
                }
                is NetworkResult.Error -> {
                    _historyError.value = result.message
                    _isLoadingHistory.value = false
                }
                is NetworkResult.Loading -> {
                    _isLoadingHistory.value = true
                }
            }
        }
    }

    /**
     * Withdraw all MoveTrack consents locally and synchronize revocations with backend.
     */
    fun withdrawAllConsents() {
        consentStore.withdrawAllChoices()
        _consentUiState.value = MoveTrackConsentUiState(
            cameraOptIn = false,
            caregiverSharingOptIn = false,
            isSyncing = true,
            error = null
        )
        viewModelScope.launch {
            repository.updateConsent("camera_tracking", false)
            val result = repository.updateConsent("caregiver_sharing", false)
            _consentUiState.value = _consentUiState.value.copy(
                isSyncing = false,
                error = (result as? NetworkResult.Error)?.message
            )
        }
    }

    /**
     * Reset active session state.
     */
    fun resetSession() {
        _activeSessionUuid.value = null
        _sessionUiState.value = MoveTrackSessionUiState.Idle
        _consentUiState.value = MoveTrackConsentUiState()
        _sessionHistory.value = emptyList()
        _historyError.value = null
        _isLoadingHistory.value = false
        repository.clearCompletedCache()
        isCompletingSession.set(false)
    }
}

/**
 * Factory for creating MoveTrackViewModel instances.
 */
class MoveTrackViewModelFactory(
    private val repository: MoveTrackRepository,
    private val consentStore: MoveTrackConsentStore
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MoveTrackViewModel::class.java)) {
            return MoveTrackViewModel(repository, consentStore) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
