package com.smamove.android.feature.auth

import android.content.Context
import com.smamove.android.core.network.ApiClient
import com.smamove.android.core.network.ApiErrorParser
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.ForgotPasswordData
import com.smamove.android.core.network.dto.ForgotPasswordRequest
import com.smamove.android.core.network.dto.HealthCheckData
import com.smamove.android.core.network.dto.LoginData
import com.smamove.android.core.network.dto.LoginRequest
import com.smamove.android.core.network.dto.ResetPasswordRequest
import com.smamove.android.core.network.dto.SignupRequest
import com.smamove.android.core.network.dto.UserData
import com.smamove.android.core.network.dto.VerifyEmailRequest
import com.smamove.android.core.security.EncryptedTokenStorage
import com.smamove.android.core.security.InMemoryTokenStorage
import com.smamove.android.core.security.TokenStorage
import com.smamove.android.navigation.SessionExpiryHandler
import kotlinx.coroutines.flow.StateFlow
import retrofit2.HttpException

/**
 * Real repository implementation providing authenticated API communication
 * with the SMA-Move PHP backend and token persistence via [TokenStorage].
 */
class AuthRepository(
    private val apiService: ApiService,
    private val tokenStorage: TokenStorage
) {

    /**
     * Default constructor for parameterless instantiation (retaining compatibility with [AuthViewModel]).
     */
    constructor() : this(
        apiService = defaultApiService ?: createDefaultApiService(defaultTokenStorage ?: InMemoryTokenStorage()),
        tokenStorage = defaultTokenStorage ?: InMemoryTokenStorage()
    )

    /**
     * Observable session stream tracking generation epochs. Emits when sessions change or reset.
     */
    val sessionUpdates: StateFlow<Long> get() = SessionExpiryHandler.sessionEpochFlow

    /**
     * Verify care server availability and database connectivity via GET /api/health.php.
     */
    suspend fun checkHealth(): NetworkResult<HealthCheckData> {
        return try {
            val response = apiService.checkHealth()
            if (response.success && response.data != null) {
                val healthData = response.data
                if (healthData.database != null && !healthData.database.connected) {
                    NetworkResult.Error(
                        message = "Care server is operational, but the database connection is currently unavailable.",
                        statusCode = 503
                    )
                } else {
                    NetworkResult.Success(healthData, response.message)
                }
            } else {
                NetworkResult.Error(
                    message = response.message.ifBlank { "Care server reported an unhealthy foundation state." }
                )
            }
        } catch (e: HttpException) {
            val parsed = e.response()?.let { ApiErrorParser.parseError(it) }
            val message = when (e.code()) {
                500, 502, 503, 504 -> parsed?.message ?: "Care server is currently unavailable (${e.code()}). Please try again shortly."
                else -> parsed?.message ?: ApiErrorParser.getDefaultMessage(e.code())
            }
            NetworkResult.Error(
                message = message,
                statusCode = e.code(),
                throwable = e
            )
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Authenticate against POST /api/auth/login.php.
     * Persists tokens and user metadata securely only upon success.
     */
    suspend fun login(email: String, pass: String): NetworkResult<LoginData> {
        return try {
            val response = apiService.login(LoginRequest(email = email.trim(), password = pass))
            if (response.success && response.data != null) {
                val loginData = response.data
                val accessToken = loginData.resolvedAccessToken
                val refreshToken = loginData.resolvedRefreshToken
                val user = loginData.user

                if (accessToken.isNotBlank()) {
                    tokenStorage.saveTokens(accessToken, refreshToken)
                    tokenStorage.saveUserSession(
                        userId = user.id,
                        email = user.email,
                        role = user.role,
                        fullName = user.fullName
                    )
                    // Advance generation epoch and invalidate stale expiry events from previous sessions
                    SessionExpiryHandler.startNewSession()
                    NetworkResult.Success(loginData, response.message)
                } else {
                    NetworkResult.Error("Authentication succeeded but server returned empty tokens.")
                }
            } else {
                NetworkResult.Error(
                    message = response.message.ifBlank { "Authentication failed." }
                )
            }
        } catch (e: HttpException) {
            val parsed = e.response()?.let { ApiErrorParser.parseError(it) }
            NetworkResult.Error(
                message = parsed?.message ?: ApiErrorParser.getDefaultMessage(e.code()),
                statusCode = e.code(),
                throwable = e
            )
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Register a new account against POST /api/auth/signup.php.
     * Note: Registration creates an account; it does not issue tokens until login.
     */
    suspend fun signup(
        fullName: String,
        email: String,
        pass: String,
        role: String
    ): NetworkResult<UserData> {
        return try {
            val request = SignupRequest(
                fullName = fullName.trim(),
                email = email.trim(),
                password = pass,
                role = role.trim().lowercase()
            )
            val response = apiService.signup(request)
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(
                    message = response.message.ifBlank { "Registration failed." }
                )
            }
        } catch (e: HttpException) {
            val parsed = e.response()?.let { ApiErrorParser.parseError(it) }
            NetworkResult.Error(
                message = parsed?.message ?: ApiErrorParser.getDefaultMessage(e.code()),
                statusCode = e.code(),
                throwable = e
            )
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Submit email verification code to POST /api/auth/verify_email.php.
     */
    suspend fun verifyEmail(email: String, code: String): NetworkResult<Unit> {
        return try {
            val response = apiService.verifyEmail(
                VerifyEmailRequest(
                    email = email.trim(),
                    code = code.trim()
                )
            )
            if (response.success) {
                NetworkResult.Success(Unit, response.message)
            } else {
                NetworkResult.Error(
                    message = response.message.ifBlank { "Email verification failed." }
                )
            }
        } catch (e: HttpException) {
            val parsed = e.response()?.let { ApiErrorParser.parseError(it) }
            NetworkResult.Error(
                message = parsed?.message ?: ApiErrorParser.getDefaultMessage(e.code()),
                statusCode = e.code(),
                throwable = e
            )
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    suspend fun requestPasswordReset(email: String): NetworkResult<ForgotPasswordData> {
        return try {
            val response = apiService.forgotPassword(ForgotPasswordRequest(email = email.trim()))
            if (response.success && response.data != null) {
                NetworkResult.Success(response.data, response.message)
            } else {
                NetworkResult.Error(message = response.message.ifBlank { "Unable to request password reset." })
            }
        } catch (e: HttpException) {
            val parsed = e.response()?.let { ApiErrorParser.parseError(it) }
            NetworkResult.Error(
                message = parsed?.message ?: ApiErrorParser.getDefaultMessage(e.code()),
                statusCode = e.code(),
                throwable = e
            )
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    suspend fun resetPassword(token: String, newPassword: String): NetworkResult<Unit> {
        return try {
            val response = apiService.resetPassword(
                ResetPasswordRequest(token = token.trim(), newPassword = newPassword)
            )
            if (response.success) {
                NetworkResult.Success(Unit, response.message)
            } else {
                NetworkResult.Error(message = response.message.ifBlank { "Unable to reset password." })
            }
        } catch (e: HttpException) {
            val parsed = e.response()?.let { ApiErrorParser.parseError(it) }
            NetworkResult.Error(
                message = parsed?.message ?: ApiErrorParser.getDefaultMessage(e.code()),
                statusCode = e.code(),
                throwable = e
            )
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Retrieve the authenticated user's authoritative profile via GET /api/auth/me.php.
     * Automatically keeps local session metadata synchronized with the backend.
     */
    suspend fun getCurrentUser(): NetworkResult<UserData> {
        val requestEpoch = SessionExpiryHandler.currentEpoch()
        return try {
            val response = apiService.getCurrentUser()
            if (response.success && response.data != null) {
                val user = response.data
                tokenStorage.saveUserSession(
                    userId = user.id,
                    email = user.email,
                    role = user.role,
                    fullName = user.fullName
                )
                NetworkResult.Success(user, response.message)
            } else {
                NetworkResult.Error(
                    message = response.message.ifBlank { "Failed to retrieve user profile." }
                )
            }
        } catch (e: HttpException) {
            val is401 = e.code() == 401
            if (is401) {
                val isStillCurrent = (requestEpoch == SessionExpiryHandler.currentEpoch())
                if (isStillCurrent) {
                    tokenStorage.clearTokens()
                    tokenStorage.clearSession()
                    SessionExpiryHandler.notifySessionExpired(requestEpoch)
                }
            }
            val parsed = e.response()?.let { ApiErrorParser.parseError(it) }
            NetworkResult.Error(
                message = parsed?.message ?: ApiErrorParser.getDefaultMessage(e.code()),
                statusCode = e.code(),
                throwable = e
            )
        } catch (t: Throwable) {
            ApiErrorParser.parseThrowable(t)
        }
    }

    /**
     * Terminate session via POST /api/auth/logout.php and clear stored tokens unconditionally.
     */
    suspend fun logout(): NetworkResult<Unit> {
        var networkError: NetworkResult.Error? = null
        try {
            if (tokenStorage.hasValidToken()) {
                apiService.logout()
            }
        } catch (e: HttpException) {
            val parsed = e.response()?.let { ApiErrorParser.parseError(it) }
            networkError = NetworkResult.Error(
                message = parsed?.message ?: ApiErrorParser.getDefaultMessage(e.code()),
                statusCode = e.code(),
                throwable = e
            )
        } catch (t: Throwable) {
            networkError = ApiErrorParser.parseThrowable(t)
        } finally {
            // Unconditionally revoke local authentication state and advance epoch
            tokenStorage.clearTokens()
            tokenStorage.clearSession()
            SessionExpiryHandler.resetSession()
            try {
                com.smamove.android.feature.avatar.ProfilePictureStorage.clearGlobalCache()
            } catch (t: Throwable) {
                // Ignore cache clear error in unit test harnesses
            }
        }
        return networkError ?: NetworkResult.Success(Unit, "Successfully logged out.")
    }

    /**
     * Validate an existing session using /api/auth/me.php.
     * Never trusts cached local data; verifies with the server.
     */
    suspend fun restoreSession(): NetworkResult<UserData> {
        if (!tokenStorage.hasValidToken()) {
            tokenStorage.clearSession()
            return NetworkResult.Error(
                message = "No active authentication session found.",
                statusCode = 401
            )
        }

        return when (val result = getCurrentUser()) {
            is NetworkResult.Success -> {
                SessionExpiryHandler.startNewSession()
                result
            }
            is NetworkResult.Error -> {
                if (result.statusCode == 401) {
                    tokenStorage.clearTokens()
                    tokenStorage.clearSession()
                }
                result
            }
            is NetworkResult.Loading -> result
        }
    }

    // --- Session & Token State Helpers ---

    fun hasValidToken(): Boolean = tokenStorage.hasValidToken()
    fun getUserId(): Int? = tokenStorage.getUserId()
    fun getUserEmail(): String? = tokenStorage.getUserEmail()
    fun getUserRole(): String? = tokenStorage.getUserRole()
    fun getUserFullName(): String? = tokenStorage.getUserFullName()
    fun getAccessToken(): String? = tokenStorage.getAccessToken()

    // --- Legacy Bridge Methods for AuthViewModel Compatibility ---

    suspend fun loginPatient(email: String, pass: String): Result<Unit> {
        return when (val result = login(email, pass)) {
            is NetworkResult.Success -> Result.success(Unit)
            is NetworkResult.Error -> Result.failure(Exception(result.message))
            is NetworkResult.Loading -> Result.failure(Exception("Operation pending"))
        }
    }

    suspend fun validateInvitationCode(code: String): Result<Unit> {
        return Result.failure(
            Exception("Caregiver access requires authenticated account. Please log in first.")
        )
    }

    suspend fun verifyProfessional(email: String, hprId: String): Result<Unit> {
        return Result.failure(
            Exception("Clinical verification requires authenticated submission of registration documents.")
        )
    }

    companion object {
        private var defaultApiService: ApiService? = null
        private var defaultTokenStorage: TokenStorage? = null

        fun getDefaultApiService(): ApiService? = defaultApiService
        fun getDefaultTokenStorage(): TokenStorage? = defaultTokenStorage

        fun initialize(apiService: ApiService, tokenStorage: TokenStorage) {
            defaultApiService = apiService
            defaultTokenStorage = tokenStorage
        }

        fun initializeWithContext(context: Context) {
            val storage = EncryptedTokenStorage(context.applicationContext)
            defaultTokenStorage = storage
            defaultApiService = ApiClient.createRetrofit(
                ApiClient.createOkHttpClient(storage)
            ).create(ApiService::class.java)
        }

        fun createDefaultApiService(tokenStorage: TokenStorage): ApiService {
            return ApiClient.createRetrofit(
                ApiClient.createOkHttpClient(tokenStorage)
            ).create(ApiService::class.java)
        }
    }
}
