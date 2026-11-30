package com.smamove.android.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.UserData
import com.smamove.android.feature.auth.AuthRepository
import com.smamove.android.navigation.SessionExpiryHandler
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Observable UI state representation for the authenticated Profile experience.
 */
sealed interface ProfileUiState {
    /**
     * Initial or active network fetch in progress.
     */
    data object Loading : ProfileUiState

    /**
     * Authenticated profile loaded from authoritative backend response.
     *
     * @param user Real user data returned by GET /api/auth/me.php.
     * @param isProfileEmpty Indicates whether optional role-specific details are unpopulated.
     */
    data class Success(
        val user: UserData,
        val isProfileEmpty: Boolean = false
    ) : ProfileUiState

    /**
     * Authenticated account exists, but profile records are completely uninitialized.
     */
    data class Empty(
        val message: String = "No profile details found on record."
    ) : ProfileUiState

    /**
     * Network, parsing, or authentication error during profile resolution.
     */
    data class Error(
        val message: String,
        val isSessionExpired: Boolean = false
    ) : ProfileUiState
}

/**
 * Production ViewModel managing authenticated profile retrieval, lifecycle caching,
 * error recovery, and session synchronization with [AuthRepository].
 */
class ProfileViewModel(
    private val authRepository: AuthRepository = AuthRepository(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _uiState = MutableStateFlow<ProfileUiState>(ProfileUiState.Loading)
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private var isFetchInProgress = false
    private var lastLoadedEpoch: Long = 0L

    init {
        // Observe application-wide session epoch transitions
        viewModelScope.launch {
            authRepository.sessionUpdates.collect { _ ->
                if (authRepository.hasValidToken()) {
                    loadProfile(forceRefresh = true)
                } else {
                    _uiState.value = ProfileUiState.Empty("Please sign in to view your profile.")
                }
            }
        }
    }

    /**
     * Load the current user's authoritative profile from the backend via [AuthRepository.getCurrentUser].
     *
     * @param forceRefresh When true, bypasses in-memory caching to fetch fresh data from the server.
     */
    fun loadProfile(forceRefresh: Boolean = false) {
        val currentEpoch = SessionExpiryHandler.currentEpoch()

        // Prevent redundant network requests if already populated in Success for this epoch
        if (!forceRefresh && _uiState.value is ProfileUiState.Success && lastLoadedEpoch == currentEpoch) {
            return
        }

        // Prevent duplicate concurrent requests
        if (isFetchInProgress) {
            return
        }

        // If unauthenticated, do not trigger network calls that produce erroneous 401 session expired errors
        if (!authRepository.hasValidToken()) {
            _uiState.value = ProfileUiState.Empty("Please sign in to view your profile.")
            return
        }

        viewModelScope.launch {
            isFetchInProgress = true
            _uiState.value = ProfileUiState.Loading

            try {
                val requestEpoch = SessionExpiryHandler.currentEpoch()
                val result = withContext(ioDispatcher) {
                    authRepository.getCurrentUser()
                }

                // If session changed while request was in flight, ignore the delayed response
                if (requestEpoch != SessionExpiryHandler.currentEpoch()) {
                    return@launch
                }

                when (result) {
                    is NetworkResult.Success -> {
                        val user = result.data
                        // Verify if user object is meaningful
                        if (user.id <= 0 && user.email.isBlank()) {
                            _uiState.value = ProfileUiState.Empty("User profile details are unavailable.")
                        } else {
                            val hasNoRoleDetails = when (user.role.lowercase().trim()) {
                                "patient" -> user.patientProfile == null
                                "caregiver" -> user.caregiverProfile == null
                                "professional" -> user.professionalProfile == null
                                else -> user.rawProfile == null || user.rawProfile.isEmpty()
                            }
                            lastLoadedEpoch = requestEpoch
                            _uiState.value = ProfileUiState.Success(
                                user = user,
                                isProfileEmpty = hasNoRoleDetails
                            )
                        }
                    }

                    is NetworkResult.Error -> {
                        val is401 = result.statusCode == 401
                        if (is401) {
                            SessionExpiryHandler.notifySessionExpired(requestEpoch)
                        }
                        _uiState.value = ProfileUiState.Error(
                            message = if (is401) {
                                "Your session has expired. Please sign in again."
                            } else {
                                result.message.ifBlank { "Unable to load profile. Please check your connection." }
                            },
                            isSessionExpired = is401
                        )
                    }

                    is NetworkResult.Loading -> {
                        _uiState.value = ProfileUiState.Loading
                    }
                }
            } catch (t: Throwable) {
                _uiState.value = ProfileUiState.Error(
                    message = t.localizedMessage ?: "An unexpected error occurred while loading profile.",
                    isSessionExpired = false
                )
            } finally {
                isFetchInProgress = false
            }
        }
    }

    /**
     * Retry loading profile after an error or network drop.
     */
    fun retry() {
        loadProfile(forceRefresh = true)
    }

    /**
     * Refresh profile data unconditionally (e.g. pull-to-refresh or explicit refresh button).
     */
    fun refresh() {
        loadProfile(forceRefresh = true)
    }
}

class ProfileViewModelFactory(
    private val authRepository: AuthRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ProfileViewModel::class.java)) {
            return ProfileViewModel(authRepository, ioDispatcher) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
