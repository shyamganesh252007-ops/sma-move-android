
package com.smamove.android.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.UserData
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AuthUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSuccess: Boolean = false,
    val user: UserData? = null,
    val message: String? = null
)

class AuthViewModel(
    private val repository: AuthRepository = AuthRepository(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun resetState() {
        _uiState.value = AuthUiState()
    }

    fun clearError() {
        _uiState.update {
            it.copy(error = null)
        }
    }

    /**
     * Submit login credentials to the backend, optionally enforcing that the server-verified
     * account role matches the portal the user is signing into.
     */
    fun submitLogin(email: String, pass: String, expectedRole: String? = null) {
        if (_uiState.value.isLoading) return

        val trimmedEmail = email.trim()

        if (trimmedEmail.isBlank() || pass.isBlank()) {
            _uiState.update {
                it.copy(
                    error = "Email and password are required.",
                    isSuccess = false
                )
            }
            return
        }

        if (!isValidEmail(trimmedEmail)) {
            _uiState.update {
                it.copy(
                    error = "Please enter a valid email address.",
                    isSuccess = false
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isLoading = true,
                error = null,
                isSuccess = false,
                message = null
            )
        }

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                repository.login(trimmedEmail, pass)
            }

            when (result) {
                is NetworkResult.Success -> {
                    val actualRole = result.data.user.role.trim().lowercase()
                    val requiredRole = expectedRole?.trim()?.lowercase()
                    if (requiredRole != null && actualRole != requiredRole) {
                        withContext(ioDispatcher) {
                            repository.logout()
                        }
                        val actualLabel = when (actualRole) {
                            "patient" -> "Patient"
                            "caregiver" -> "Family / Caregiver"
                            "professional" -> "Healthcare Professional"
                            else -> actualRole.ifBlank { "different" }
                        }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isSuccess = false,
                                user = null,
                                error = "This account is registered as a $actualLabel account. Please sign in through the $actualLabel portal."
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isSuccess = true,
                                user = result.data.user,
                                message = result.message,
                                error = null
                            )
                        }
                    }
                }

                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isSuccess = false,
                            error = result.message
                        )
                    }
                }

                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Register a new account using the PHP signup endpoint.
     * Registration does not automatically create a login session.
     */
    fun submitSignup(
        fullName: String,
        email: String,
        pass: String,
        role: String
    ) {
        if (_uiState.value.isLoading) return

        val trimmedName = fullName.trim()
        val trimmedEmail = email.trim()
        val trimmedRole = role.trim().lowercase()

        if (trimmedName.length < 2) {
            _uiState.update {
                it.copy(
                    error = "Please enter your full name.",
                    isSuccess = false
                )
            }
            return
        }

        if (trimmedEmail.isBlank()) {
            _uiState.update {
                it.copy(
                    error = "Email address is required.",
                    isSuccess = false
                )
            }
            return
        }

        if (!isValidEmail(trimmedEmail)) {
            _uiState.update {
                it.copy(
                    error = "Please enter a valid email address.",
                    isSuccess = false
                )
            }
            return
        }

        if (pass.isBlank()) {
            _uiState.update {
                it.copy(
                    error = "Password is required.",
                    isSuccess = false
                )
            }
            return
        }

        val passwordValid =
            pass.length >= 8 &&
                    pass.any { it.isUpperCase() } &&
                    pass.any { it.isLowerCase() } &&
                    pass.any { it.isDigit() } &&
                    pass.any { !it.isLetterOrDigit() }

        if (!passwordValid) {
            _uiState.update {
                it.copy(
                    error = "Password must contain at least 8 characters, uppercase and lowercase letters, a number and a special character.",
                    isSuccess = false
                )
            }
            return
        }

        if (trimmedRole !in listOf(
                "patient",
                "caregiver",
                "professional"
            )
        ) {
            _uiState.update {
                it.copy(
                    error = "Invalid account role.",
                    isSuccess = false
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isLoading = true,
                error = null,
                isSuccess = false,
                message = null
            )
        }

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                repository.signup(
                    trimmedName,
                    trimmedEmail,
                    pass,
                    trimmedRole
                )
            }

            when (result) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isSuccess = true,
                            user = result.data,
                            message = result.message,
                            error = null
                        )
                    }
                }

                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isSuccess = false,
                            error = result.message
                        )
                    }
                }

                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun submitPatientLogin(email: String, pass: String) {
        submitLogin(email, pass)
    }

    /**
     * Submit email verification code to activate account.
     */
    fun submitEmailVerification(email: String, code: String) {
        if (_uiState.value.isLoading) return
        val trimmedEmail = email.trim()
        val trimmedCode = code.trim()

        if (trimmedEmail.isBlank() || trimmedCode.isBlank()) {
            _uiState.update {
                it.copy(
                    error = "Email address and 6-digit verification code are required.",
                    isSuccess = false
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isLoading = true,
                error = null,
                isSuccess = false,
                message = null
            )
        }

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                repository.verifyEmail(trimmedEmail, trimmedCode)
            }

            when (result) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isSuccess = true,
                            message = result.message,
                            error = null
                        )
                    }
                }
                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isSuccess = false,
                            error = result.message
                        )
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun submitInvitationCode(code: String) {
        if (code.isBlank()) {
            _uiState.update {
                it.copy(
                    error = "Invitation code is required.",
                    isSuccess = false
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isLoading = false,
                isSuccess = false,
                error = "Caregiver access requires an authenticated account. Invitation-code linking must be completed within your caregiver profile after sign-in."
            )
        }
    }

    fun submitProfessionalDetails(
        email: String,
        pass: String,
        fullName: String,
        hprId: String
    ) {
        if (
            email.isBlank() ||
            pass.isBlank() ||
            fullName.isBlank() ||
            hprId.isBlank()
        ) {
            _uiState.update {
                it.copy(
                    error = "All fields are required for clinical registration.",
                    isSuccess = false
                )
            }
            return
        }

        submitSignup(
            fullName = fullName,
            email = email,
            pass = pass,
            role = "professional"
        )
    }

    fun requestPasswordReset(
        email: String,
        onResult: (success: Boolean, message: String, devToken: String?) -> Unit
    ) {
        val trimmed = email.trim()
        if (!isValidEmail(trimmed)) {
            onResult(false, "Please enter a valid email address.", null)
            return
        }
        viewModelScope.launch {
            val res = withContext(ioDispatcher) { repository.requestPasswordReset(trimmed) }
            when (res) {
                is NetworkResult.Success -> onResult(
                    true,
                    res.data.message.ifBlank { res.message },
                    res.data.devResetToken
                )
                is NetworkResult.Error -> onResult(false, res.message, null)
                is NetworkResult.Loading -> Unit
            }
        }
    }

    fun resetPassword(
        token: String,
        newPassword: String,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        if (token.isBlank()) {
            onResult(false, "Reset token is required.")
            return
        }
        val passwordValid = newPassword.length >= 8 &&
            newPassword.any { it.isUpperCase() } &&
            newPassword.any { it.isLowerCase() } &&
            newPassword.any { it.isDigit() } &&
            newPassword.any { !it.isLetterOrDigit() }
        if (!passwordValid) {
            onResult(false, "Password must contain 8+ chars with upper, lower, number, and symbol.")
            return
        }
        viewModelScope.launch {
            val res = withContext(ioDispatcher) { repository.resetPassword(token, newPassword) }
            when (res) {
                is NetworkResult.Success -> onResult(true, res.message.ifBlank { "Password updated. You can now sign in." })
                is NetworkResult.Error -> onResult(false, res.message)
                is NetworkResult.Loading -> Unit
            }
        }
    }

    private fun isValidEmail(email: String): Boolean {
        return try {
            val pattern = android.util.Patterns.EMAIL_ADDRESS
            if (pattern != null) {
                pattern.matcher(email).matches()
            } else {
                EMAIL_REGEX.matches(email)
            }
        } catch (_: Throwable) {
            EMAIL_REGEX.matches(email)
        }
    }

    companion object {
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}

/**
 * Factory creating [AuthViewModel] instances with shared [AuthRepository] singleton/instance.
 */
class AuthViewModelFactory(
    private val repository: AuthRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
            return AuthViewModel(repository, ioDispatcher) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
