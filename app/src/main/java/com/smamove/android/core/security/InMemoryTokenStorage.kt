package com.smamove.android.core.security

/**
 * In-memory implementation of [TokenStorage] for testing, previews, and isolated sessions.
 */
class InMemoryTokenStorage : TokenStorage {
    private var accessToken: String? = null
    private var refreshToken: String? = null
    private var userId: Int? = null
    private var userEmail: String? = null
    private var userRole: String? = null
    private var userFullName: String? = null

    override fun saveTokens(accessToken: String, refreshToken: String) {
        this.accessToken = accessToken
        this.refreshToken = refreshToken
    }

    override fun getAccessToken(): String? = accessToken

    override fun getRefreshToken(): String? = refreshToken

    override fun clearTokens() {
        accessToken = null
        refreshToken = null
    }

    override fun hasValidToken(): Boolean = !accessToken.isNullOrBlank()

    override fun saveUserSession(userId: Int, email: String, role: String, fullName: String) {
        this.userId = userId
        this.userEmail = email
        this.userRole = role
        this.userFullName = fullName
    }

    override fun getUserId(): Int? = userId

    override fun getUserEmail(): String? = userEmail

    override fun getUserRole(): String? = userRole

    override fun getUserFullName(): String? = userFullName

    override fun clearSession() {
        accessToken = null
        refreshToken = null
        userId = null
        userEmail = null
        userRole = null
        userFullName = null
    }
}
