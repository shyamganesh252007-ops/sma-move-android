package com.smamove.android.navigation

import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.UserData
import com.smamove.android.feature.auth.AuthRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Observable session event bus coordinating 401 session expiration from AuthInterceptor
 * with the Jetpack Compose navigation graph.
 *
 * Employs a monotonic session epoch (generation ID) to guarantee that stale 401
 * responses from previous sessions or unauthenticated requests cannot corrupt or
 * expire a newly authenticated session.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
object SessionExpiryHandler {
    @Volatile
    private var currentSessionEpoch: Long = 1L

    private val _sessionEpochFlow = MutableStateFlow(1L)
    val sessionEpochFlow: StateFlow<Long> = _sessionEpochFlow.asStateFlow()

    private val _expiryEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val expiryEvents: SharedFlow<Unit> = _expiryEvents.asSharedFlow()

    /**
     * Returns the active session generation ID.
     */
    fun currentEpoch(): Long = currentSessionEpoch

    /**
     * Advances the session generation epoch, invalidating any pending or delayed 401
     * events from previous sessions and clearing the replay cache.
     *
     * @return The newly assigned session epoch.
     */
    fun startNewSession(): Long {
        synchronized(this) {
            currentSessionEpoch++
            _expiryEvents.resetReplayCache()
            _sessionEpochFlow.value = currentSessionEpoch
            return currentSessionEpoch
        }
    }

    /**
     * Resets the active session state and advances generation epoch.
     */
    fun resetSession(): Long {
        return startNewSession()
    }

    /**
     * Broadcasts a session expiration event if and only if the event matches the active session epoch.
     * Stale events from obsolete session generations are discarded.
     *
     * @param epoch The generation ID of the session that generated the 401 response.
     * @return True if the event was accepted and emitted, false if dropped as obsolete.
     */
    fun notifySessionExpired(epoch: Long = currentSessionEpoch): Boolean {
        synchronized(this) {
            if (epoch == currentSessionEpoch) {
                return _expiryEvents.tryEmit(Unit)
            }
            return false
        }
    }

    /**
     * Clears cached expiry events without modifying epoch.
     */
    fun clearEvents() {
        synchronized(this) {
            _expiryEvents.resetReplayCache()
        }
    }

    /**
     * Test isolation helper: resets generation epoch and event buffers to initial state.
     */
    fun resetForTesting() {
        synchronized(this) {
            currentSessionEpoch = 1L
            _expiryEvents.resetReplayCache()
            _sessionEpochFlow.value = 1L
        }
    }
}

/**
 * Lifecycle states during startup session validation.
 */
sealed interface SessionRestorationState {
    data object Checking : SessionRestorationState
    data object Unauthenticated : SessionRestorationState
    data class Authenticated(val role: String, val user: UserData) : SessionRestorationState
    data class NetworkUnavailable(val message: String) : SessionRestorationState
}

/**
 * Handles backend session restoration, role-based start destination routing,
 * and authenticated logout operations for AppNavigation.
 */
class SessionRestorationManager(
    private val authRepository: AuthRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    /**
     * Inspects stored token and validates authority against GET /api/auth/me.php.
     * Never trusts local cached roles without backend validation.
     */
    suspend fun resolveInitialSession(): SessionRestorationState {
        if (!authRepository.hasValidToken()) {
            return SessionRestorationState.Unauthenticated
        }

        return withContext(ioDispatcher) {
            when (val result = authRepository.restoreSession()) {
                is NetworkResult.Success -> {
                    val user = result.data
                    val role = user.role.lowercase().trim()
                    SessionRestorationState.Authenticated(role, user)
                }
                is NetworkResult.Error -> {
                    if (result.statusCode == 401) {
                        SessionRestorationState.Unauthenticated
                    } else {
                        // Verify backend infrastructure health before displaying Care Service Unavailable
                        val healthResult = authRepository.checkHealth()
                        if (healthResult is NetworkResult.Error) {
                            SessionRestorationState.NetworkUnavailable(
                                healthResult.message.ifBlank {
                                    result.message.ifBlank {
                                        "Unable to connect to SMA-Move care server. Please check your network connection."
                                    }
                                }
                            )
                        } else {
                            // Backend is operational, but this specific stored session is invalid or rejected.
                            // Fall back cleanly to Unauthenticated instead of blocking the app with service unavailable.
                            SessionRestorationState.Unauthenticated
                        }
                    }
                }
                is NetworkResult.Loading -> SessionRestorationState.Checking
            }
        }
    }

    /**
     * Maps verified backend role to the appropriate dashboard start destination.
     */
    fun resolveStartDestination(state: SessionRestorationState): String {
        return when (state) {
            is SessionRestorationState.Authenticated -> when (state.role.lowercase().trim()) {
                "patient" -> Routes.PATIENT_DASHBOARD
                "caregiver" -> Routes.CAREGIVER_DASHBOARD
                "professional" -> Routes.PROFESSIONAL_PROFILE
                else -> Routes.ROLE_SELECTION
            }
            else -> Routes.ROLE_SELECTION
        }
    }

    /**
     * Executes backend logout and ensures local tokens and session metadata are purged.
     */
    suspend fun performLogout(): NetworkResult<Unit> {
        return withContext(ioDispatcher) {
            authRepository.logout()
        }
    }
}
