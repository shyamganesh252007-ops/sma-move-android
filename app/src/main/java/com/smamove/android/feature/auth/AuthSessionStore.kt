package com.smamove.android.feature.auth

import android.content.Context
import com.smamove.android.core.security.EncryptedTokenStorage
import com.smamove.android.core.security.TokenStorage
import com.smamove.android.navigation.SessionExpiryHandler

/**
 * Secure session store backed by [TokenStorage] (Android Keystore AES-256-GCM encryption).
 *
 * Replaces the legacy plaintext SharedPreferences implementation (`sma_move_session_preferences.xml`).
 *
 * Security policy:
 * - A session is active ONLY when a valid cryptographic token is present in secure storage.
 * - Locally cached role data is informational and does not constitute server authorization.
 * - Clearing the session unconditionally wipes both access/refresh tokens and user metadata.
 */
class AuthSessionStore(
    private val tokenStorage: TokenStorage,
    private val context: Context? = null
) {

    /**
     * Compatibility constructor accepting [Context].
     * Uses [EncryptedTokenStorage] backed by Android Keystore.
     */
    constructor(context: Context) : this(
        tokenStorage = EncryptedTokenStorage(context.applicationContext),
        context = context.applicationContext
    )

    /**
     * Determines whether an active authenticated session exists.
     * Requires both a valid bearer token in secure storage and a non-blank user role.
     */
    fun hasActiveSession(): Boolean {
        return tokenStorage.hasValidToken() && !getSessionRole().isNullOrBlank()
    }

    /**
     * Returns the cached user role from secure Keystore-backed storage.
     * Note: Authorization must always be validated against backend responses.
     */
    fun getSessionRole(): String? {
        return tokenStorage.getUserRole()
    }

    /**
     * Stores user role metadata in secure storage.
     * Retained for compatibility with existing caller interfaces.
     */
    fun saveSession(role: String) {
        val currentId = tokenStorage.getUserId() ?: 0
        val currentEmail = tokenStorage.getUserEmail() ?: ""
        val currentName = tokenStorage.getUserFullName() ?: ""
        tokenStorage.saveUserSession(
            userId = currentId,
            email = currentEmail,
            role = role,
            fullName = currentName
        )
    }

    /**
     * Clears all authentication tokens and user session metadata unconditionally.
     * Also removes any legacy plaintext SharedPreferences file if present.
     */
    fun clearSession() {
        tokenStorage.clearTokens()
        tokenStorage.clearSession()
        SessionExpiryHandler.resetSession()
        cleanupLegacyPreferences()
    }

    /**
     * Helper accessors exposing secure session metadata without plaintext storage.
     */
    fun getUserId(): Int? = tokenStorage.getUserId()
    fun getUserEmail(): String? = tokenStorage.getUserEmail()
    fun getUserFullName(): String? = tokenStorage.getUserFullName()
    fun getAccessToken(): String? = tokenStorage.getAccessToken()

    private fun cleanupLegacyPreferences() {
        context?.let { ctx ->
            try {
                ctx.getSharedPreferences(LEGACY_SESSION_PREFERENCES, Context.MODE_PRIVATE)
                    .edit()
                    .clear()
                    .apply()
            } catch (_: Throwable) {
                // Silently ignore if running in test environment without Android Context
            }
        }
    }

    companion object {
        private const val LEGACY_SESSION_PREFERENCES = "sma_move_session_preferences"

        const val ROLE_PATIENT = "patient"
        const val ROLE_CAREGIVER = "caregiver"
        const val ROLE_PROFESSIONAL = "professional"
    }
}
