package com.smamove.android.core.security

/**
 * Interface defining secure authentication token and user session persistence.
 */
interface TokenStorage {
    fun saveTokens(accessToken: String, refreshToken: String)
    fun getAccessToken(): String?
    fun getRefreshToken(): String?
    fun clearTokens()
    fun hasValidToken(): Boolean

    fun saveUserSession(userId: Int, email: String, role: String, fullName: String)
    fun getUserId(): Int?
    fun getUserEmail(): String?
    fun getUserRole(): String?
    fun getUserFullName(): String?
    fun clearSession()
}
