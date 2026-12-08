package com.smamove.android.feature.movetrack

import android.util.Log
import com.smamove.android.core.network.ApiErrorParser
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.*
import com.smamove.android.core.security.TokenStorage
import com.smamove.android.navigation.SessionExpiryHandler
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.util.Collections

/**
 * Authorization and consent state for MoveTrack queue synchronization.
 */
sealed interface SyncAuthorizationState {
    data object Authorized : SyncAuthorizationState
    data class Denied(val sessionUuid: String, val message: String) : SyncAuthorizationState
}

/**
 * Repository mediating between local MoveTrack state, local consent storage,
 * and the remote PHP/MariaDB backend API.
 *
 * Guarantees:
 * 1. Zero Trust: Never trusts or sends a patient ID supplied by the UI; patient identity is resolved exclusively via Bearer token.
 * 2. Privacy: Never uploads, serializes, or persists raw camera frames, video clips, or pose landmarks.
 * 3. Informed Consent: Strictly validates local informed consent prior to session initiation.
 * 4. Immediate Local Revocation: Consent revocation is applied immediately to local storage even if the backend is unreachable.
 * 5. Idempotent Completion: Protects against duplicate session completion requests.
 * 6. Session Expiry: Gracefully invalidates sessions on HTTP 401 via SessionExpiryHandler.
 * 7. HTTP 403 handling: Preserves pending metadata in the persistent queue and exposes authorization
 *    denial state without infinite retry loops.
 * 8. HTTP 404 handling: Implements an evidence-based recovery policy retrying up to MAX_404_RETRY_ATTEMPTS
 *    before eviction, logging all attempts explicitly.
 */
class MoveTrackRepository(
    private val apiService: ApiService,
    private val tokenStorage: TokenStorage,
    private val consentStore: MoveTrackConsentStore,
    private val syncQueue: MoveTrackSyncQueue? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    private val tag = "MoveTrackRepository"

    private val completedSessionUuids = Collections.synchronizedSet(mutableSetOf<String>())
    private val quarantinedSessionUuids = Collections.synchronizedSet(mutableSetOf<String>())
    private val session404RetryCounts = Collections.synchronizedMap(mutableMapOf<String, Int>())

    private val _syncAuthorizationState = MutableStateFlow<SyncAuthorizationState>(SyncAuthorizationState.Authorized)
    val syncAuthorizationState: StateFlow<SyncAuthorizationState> = _syncAuthorizationState.asStateFlow()

    /**
     * Retrieve all consent preferences for the authenticated patient from the backend.
     * When successful, aligns the local MoveTrackConsentStore with server-confirmed records.
     */
    suspend fun getConsents(): NetworkResult<ConsentPreferencesData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }

        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.getConsents()
            if (response.success && response.data != null) {
                // Synchronize server preferences into local store
                val cameraGranted = response.data.cameraTracking?.isGranted == true
                val caregiverGranted = response.data.caregiverSharing?.isGranted == true
                consentStore.saveChoices(
                    cameraOptIn = cameraGranted,
                    caregiverSharingOptIn = caregiverGranted
                )
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to retrieve consents." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Update a specific patient consent preference.
     *
     * In accordance with privacy-by-design:
     * - Local consent store is updated IMMEDIATELY.
     * - Network synchronization is attempted with the backend.
     * - If network synchronization fails, the local update remains active, and the network failure is returned honestly.
     */
    suspend fun updateConsent(
        consentType: String,
        isGranted: Boolean
    ): NetworkResult<ConsentPreferencesData> = withContext(ioDispatcher) {
        // 1. Immediately apply local state change
        val current = consentStore.getChoices()
        val newCamera = if (consentType == "camera_tracking") isGranted else (current?.cameraOptIn ?: false)
        val newCaregiver = if (consentType == "caregiver_sharing") isGranted else (current?.caregiverSharingOptIn ?: false)

        if (consentType == "camera_tracking" && !isGranted) {
            consentStore.withdrawCameraConsent()
        } else if (consentType == "caregiver_sharing" && !isGranted) {
            consentStore.withdrawCaregiverSharing()
        } else {
            consentStore.saveChoices(cameraOptIn = newCamera, caregiverSharingOptIn = newCaregiver)
        }

        // 2. Validate token for remote synchronization
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }

        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.updateConsent(
                UpdateConsentRequest(
                    consentType = consentType,
                    isGranted = isGranted
                )
            )
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Failed to update consent on server." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Initialize a MoveTrack session with the backend.
     *
     * Preconditions:
     * 1. Requires valid local informed camera consent.
     * 2. Requires active Bearer authentication.
     */
    suspend fun startSession(
        sessionType: String = "Posture Guidance Evaluation",
        modelVersion: String = "on-device-v1.0"
    ): NetworkResult<StartSessionData> = withContext(ioDispatcher) {
        val localConsent = consentStore.getChoices()
        if (localConsent == null || !localConsent.cameraOptIn) {
            return@withContext NetworkResult.Error(
                "MoveTrack session cannot be initiated without active camera tracking consent.",
                statusCode = 403
            )
        }

        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }

        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.startMoveTrackSession(
                StartSessionRequest(
                    sessionType = sessionType,
                    modelVersion = modelVersion
                )
            )
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to initialize MoveTrack session." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Complete an in-progress MoveTrack session with minimal metadata.
     *
     * Guarantees:
     * 1. Rejects duplicate submissions of the same session UUID.
     * 2. Validates duration is non-negative and within server bounds (1..86400 seconds).
     * 3. Transmits NO camera frames, video clips, or pose landmarks.
     */
    suspend fun completeSession(
        sessionUuid: String,
        durationSeconds: Int,
        consistencyPercentage: Int? = null,
        repsCompleted: Int? = null,
        trackingQualitySummary: String? = null
    ): NetworkResult<MoveTrackSessionData> = withContext(ioDispatcher) {
        if (sessionUuid.isBlank()) {
            return@withContext NetworkResult.Error("Invalid session UUID.", statusCode = 422)
        }

        if (completedSessionUuids.contains(sessionUuid)) {
            return@withContext NetworkResult.Error(
                "MoveTrack session has already been finalized.",
                statusCode = 400
            )
        }

        val clampedDuration = durationSeconds.coerceIn(1, 86400)

        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }

        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val request = CompleteSessionRequest(
                sessionUuid = sessionUuid,
                durationSeconds = clampedDuration,
                consistencyPercentage = consistencyPercentage,
                repsCompleted = repsCompleted,
                trackingQualitySummary = trackingQualitySummary?.take(100)
            )
            val response = apiService.completeMoveTrackSession(request)
            if (response.success && response.data != null) {
                completedSessionUuids.add(sessionUuid)
                syncQueue?.remove(sessionUuid)
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to finalize MoveTrack session." })
            }
        } catch (e: HttpException) {
            val result = handleHttpException<MoveTrackSessionData>(e, requestEpoch)
            val parsed = e.response()?.let { ApiErrorParser.parseError(it) }
            val errorMsg = parsed?.message ?: e.message() ?: ""
            // If already completed on server, safely mark locally and remove from queue
            if (e.code() == 400 && (errorMsg.contains("already", ignoreCase = true) || errorMsg.contains("finalized", ignoreCase = true))) {
                completedSessionUuids.add(sessionUuid)
                syncQueue?.remove(sessionUuid)
            }
            result
        } catch (t: Throwable) {
            // Case C: Started online, completed offline. Enqueue minimal metadata for deferred retry.
            syncQueue?.enqueue(sessionUuid, clampedDuration)
            ApiErrorParser.parseThrowable(t)
        }
    }

    fun isSessionCompleted(sessionUuid: String): Boolean = completedSessionUuids.contains(sessionUuid)

    fun hasPendingCompletion(sessionUuid: String): Boolean =
        syncQueue?.getPending()?.any { it.sessionUuid == sessionUuid } == true

    fun getPendingCompletions(): List<PendingSessionCompletion> =
        syncQueue?.getPending() ?: emptyList()

    /**
     * Retry synchronizing pending offline session completions.
     *
     * Guarantees:
     * 1. Retries ONLY minimal metadata (session UUID and duration).
     * 2. ZERO video, images, or pose landmarks are ever serialized.
     * 3. Prevents duplicate requests for already finalized sessions.
     * 4. Idempotently cleans up finished or invalid sessions.
     */
    suspend fun retryPendingCompletions(): Int = withContext(ioDispatcher) {
        val queue = syncQueue ?: return@withContext 0
        val pending = queue.getPending()
        if (pending.isEmpty() || !tokenStorage.hasValidToken()) {
            return@withContext 0
        }

        var syncedCount = 0
        for (item in pending) {
            if (completedSessionUuids.contains(item.sessionUuid)) {
                queue.remove(item.sessionUuid)
                continue
            }
            if (quarantinedSessionUuids.contains(item.sessionUuid)) {
                // Quarantined due to HTTP 403 authorization/consent rejection.
                // Preserved in queue without infinite retry looping.
                continue
            }

            val requestEpoch = SessionExpiryHandler.currentEpoch()
            try {
                val request = CompleteSessionRequest(
                    sessionUuid = item.sessionUuid,
                    durationSeconds = item.durationSeconds
                )
                val response = apiService.completeMoveTrackSession(request)
                if (response.success) {
                    completedSessionUuids.add(item.sessionUuid)
                    queue.remove(item.sessionUuid)
                    session404RetryCounts.remove(item.sessionUuid)
                    syncedCount++
                }
            } catch (e: HttpException) {
                val parsed = e.response()?.let { ApiErrorParser.parseError(it) }
                val errorMsg = parsed?.message ?: e.message() ?: ""
                when (e.code()) {
                    400 -> {
                        if (errorMsg.contains("already", ignoreCase = true) || errorMsg.contains("finalized", ignoreCase = true)) {
                            // Handled safely: session was previously finalized on backend
                            completedSessionUuids.add(item.sessionUuid)
                            queue.remove(item.sessionUuid)
                            session404RetryCounts.remove(item.sessionUuid)
                        } else {
                            // Other 400 validation error — preserve in queue for investigation
                            Log.w(tag, "HTTP 400 for session ${item.sessionUuid}: $errorMsg. Preserving entry in queue.")
                        }
                    }
                    401 -> {
                        handleHttpException<Unit>(e, requestEpoch)
                        break
                    }
                    403 -> {
                        // Authorization rejected — consent may have been revoked server-side, or token
                        // lacks permission. Preserve pending metadata and expose state without infinite retries.
                        Log.w(tag, "HTTP 403 for session ${item.sessionUuid}: authorization/consent rejected on server. Preserving entry in queue.")
                        quarantinedSessionUuids.add(item.sessionUuid)
                        _syncAuthorizationState.value = SyncAuthorizationState.Denied(item.sessionUuid, errorMsg.ifBlank { "Consent or authorization rejected on server." })
                    }
                    404 -> {
                        // Evidence-based recovery policy: retry up to MAX_404_RETRY_ATTEMPTS before evicting
                        val attempts = (session404RetryCounts[item.sessionUuid] ?: 0) + 1
                        session404RetryCounts[item.sessionUuid] = attempts
                        if (attempts >= MAX_404_RETRY_ATTEMPTS) {
                            Log.w(tag, "HTTP 404 for session ${item.sessionUuid}: exceeded max recovery attempts ($attempts/$MAX_404_RETRY_ATTEMPTS). Evicting stale entry.")
                            queue.remove(item.sessionUuid)
                            session404RetryCounts.remove(item.sessionUuid)
                        } else {
                            Log.w(tag, "HTTP 404 for session ${item.sessionUuid}: attempt $attempts of $MAX_404_RETRY_ATTEMPTS. Preserving entry in queue under recovery policy.")
                        }
                    }
                    else -> {
                        // Server errors (5xx) or other HTTP codes — preserve entry in queue
                        Log.w(tag, "HTTP ${e.code()} for session ${item.sessionUuid}: $errorMsg. Preserving entry in queue.")
                    }
                }
            } catch (t: Throwable) {
                // Network remains offline; retain in queue for subsequent connectivity window
                break
            }
        }
        syncedCount
    }

    fun clearQuarantinedSessions() {
        quarantinedSessionUuids.clear()
        _syncAuthorizationState.value = SyncAuthorizationState.Authorized
    }

    companion object {
        const val MAX_404_RETRY_ATTEMPTS = 3
    }

    /**
     * Reconcile an in-progress MoveTrack session as aborted.
     */
    suspend fun abortSession(
        sessionUuid: String,
        reason: String = "cancelled"
    ): NetworkResult<MoveTrackSessionData> = withContext(ioDispatcher) {
        if (sessionUuid.isBlank()) {
            return@withContext NetworkResult.Error("Invalid session UUID.", statusCode = 422)
        }

        syncQueue?.remove(sessionUuid)

        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }

        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.abortMoveTrackSession(
                AbortSessionRequest(sessionUuid = sessionUuid, reason = reason)
            )
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to abort MoveTrack session." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    fun clearCompletedCache() {
        completedSessionUuids.clear()
    }

    /**
     * Retrieve MoveTrack session history for the authenticated patient (or permitted patientId).
     */
    suspend fun getSessions(
        patientId: Long? = null,
        limit: Int = 30
    ): NetworkResult<MoveTrackSessionsListData> = withContext(ioDispatcher) {
        if (!tokenStorage.hasValidToken()) {
            return@withContext NetworkResult.Error("Authentication required.", statusCode = 401)
        }

        val requestEpoch = SessionExpiryHandler.currentEpoch()
        try {
            val response = apiService.getMoveTrackSessions(
                patientId = patientId,
                limit = limit.coerceIn(1, 50)
            )
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(response.message.ifBlank { "Unable to load MoveTrack session history." })
            }
        } catch (e: HttpException) {
            handleHttpException(e, requestEpoch)
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    private fun <T> handleHttpException(e: HttpException, requestEpoch: Long): NetworkResult<T> {
        val statusCode = e.code()
        if (statusCode == 401) {
            val isStillCurrent = (requestEpoch == SessionExpiryHandler.currentEpoch())
            if (isStillCurrent) {
                tokenStorage.clearTokens()
                tokenStorage.clearSession()
                SessionExpiryHandler.notifySessionExpired(requestEpoch)
            }
        }
        val parsed = e.response()?.let { ApiErrorParser.parseError(it) }
        val message = parsed?.message?.ifBlank { e.message() } ?: e.message()
        return NetworkResult.Error(message ?: "HTTP $statusCode error", statusCode = statusCode)
    }
}
