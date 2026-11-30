package com.smamove.android.core.network

import com.smamove.android.core.security.TokenStorage
import com.smamove.android.navigation.SessionExpiryHandler
import okhttp3.Interceptor
import okhttp3.Response

/**
 * OkHttp Interceptor responsible for:
 * 1. Attaching `Authorization: Bearer <token>` to protected endpoints.
 * 2. Excluding public authentication endpoints from token attachment.
 * 3. Detecting HTTP 401 Unauthorized responses to notify the application session layer.
 * 4. Filtering out obsolete 401 responses from older session epochs or unauthenticated calls.
 * 5. Never logging sensitive tokens.
 */
class AuthInterceptor(
    private val tokenStorage: TokenStorage,
    private val onSessionExpiredWithEpoch: ((Long) -> Unit)? = null
) : Interceptor {

    /**
     * Compatibility constructor accepting a parameterless session expiration callback.
     */
    constructor(
        tokenStorage: TokenStorage,
        onSessionExpired: (() -> Unit)?
    ) : this(
        tokenStorage = tokenStorage,
        onSessionExpiredWithEpoch = onSessionExpired?.let { callback -> { _ -> callback() } }
    )

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val path = originalRequest.url.encodedPath

        val isPublicAuthEndpoint = PUBLIC_ENDPOINTS.any { endpoint ->
            path.endsWith(endpoint) || path.contains(endpoint)
        }

        val requestBuilder = originalRequest.newBuilder()
            .header("Accept", "application/json")
            .header("X-Requested-With", "XMLHttpRequest")

        val originalAuthHeader = originalRequest.header(HEADER_AUTHORIZATION)
        val tokenAtRequest = if (!originalAuthHeader.isNullOrBlank() && originalAuthHeader.startsWith("Bearer ")) {
            originalAuthHeader.removePrefix("Bearer ").trim()
        } else {
            tokenStorage.getAccessToken()
        }

        val epochAtRequest = SessionExpiryHandler.currentEpoch()
        val wasAuthenticated = !tokenAtRequest.isNullOrBlank()

        if (!isPublicAuthEndpoint && wasAuthenticated && originalAuthHeader.isNullOrBlank()) {
            requestBuilder.header(HEADER_AUTHORIZATION, "Bearer $tokenAtRequest")
        }

        val response = chain.proceed(requestBuilder.build())

        // Handle 401 Unauthorized (Expired or Revoked Token)
        if (response.code == 401 && !isPublicAuthEndpoint) {
            val currentToken = tokenStorage.getAccessToken()
            val currentEpoch = SessionExpiryHandler.currentEpoch()

            // Session expiration should ONLY be triggered if:
            // 1. This request was actually sent with authentication credentials (not unauthenticated)
            // 2. The token sent with this request matches the current stored token
            // 3. The session epoch has not advanced (no newer login/session occurred in the interim)
            val isCurrentSession = wasAuthenticated &&
                    (tokenAtRequest == currentToken) &&
                    (epochAtRequest == currentEpoch)

            if (isCurrentSession) {
                tokenStorage.clearTokens()
                if (onSessionExpiredWithEpoch != null) {
                    onSessionExpiredWithEpoch.invoke(epochAtRequest)
                } else {
                    SessionExpiryHandler.notifySessionExpired(epochAtRequest)
                }
            }
        }

        return response
    }

    companion object {
        const val HEADER_AUTHORIZATION = "Authorization"

        val PUBLIC_ENDPOINTS = listOf(
            "/auth/login.php",
            "/auth/signup.php",
            "/auth/forgot_password.php",
            "/auth/reset_password.php",
            "/auth/verify_email.php"
        )
    }
}
