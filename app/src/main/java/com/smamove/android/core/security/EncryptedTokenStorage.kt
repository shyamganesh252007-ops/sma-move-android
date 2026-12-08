
package com.smamove.android.core.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Android Keystore-backed secure token and session storage.
 *
 * Uses AES-256-GCM encryption for values and AES-256-SIV for keys.
 *
 * Security policy:
 * If encrypted storage cannot initialize, initialization fails.
 * There is NO plaintext SharedPreferences fallback.
 */
class EncryptedTokenStorage(context: Context) : TokenStorage {

    private val preferences: SharedPreferences =
        createEncryptedPreferences(context.applicationContext)

    override fun saveTokens(accessToken: String, refreshToken: String) {
        preferences.edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putString(KEY_REFRESH_TOKEN, refreshToken)
            .apply()
    }

    override fun getAccessToken(): String? {
        return preferences.getString(KEY_ACCESS_TOKEN, null)
    }

    override fun getRefreshToken(): String? {
        return preferences.getString(KEY_REFRESH_TOKEN, null)
    }

    override fun clearTokens() {
        preferences.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .apply()
    }

    override fun hasValidToken(): Boolean {
        return !getAccessToken().isNullOrBlank()
    }

    override fun saveUserSession(
        userId: Int,
        email: String,
        role: String,
        fullName: String
    ) {
        preferences.edit()
            .putInt(KEY_USER_ID, userId)
            .putString(KEY_USER_EMAIL, email)
            .putString(KEY_USER_ROLE, role)
            .putString(KEY_USER_FULL_NAME, fullName)
            .apply()
    }

    override fun getUserId(): Int? {
        val id = preferences.getInt(KEY_USER_ID, -1)
        return if (id != -1) id else null
    }

    override fun getUserEmail(): String? {
        return preferences.getString(KEY_USER_EMAIL, null)
    }

    override fun getUserRole(): String? {
        return preferences.getString(KEY_USER_ROLE, null)
    }

    override fun getUserFullName(): String? {
        return preferences.getString(KEY_USER_FULL_NAME, null)
    }

    override fun clearSession() {
        preferences.edit()
            .remove(KEY_USER_ID)
            .remove(KEY_USER_EMAIL)
            .remove(KEY_USER_ROLE)
            .remove(KEY_USER_FULL_NAME)
            .apply()
    }

    companion object {
        internal const val SECURE_PREFS_FILE =
            "sma_move_secure_keystore_prefs"

        @Volatile
        private var cachedPreferences: SharedPreferences? = null

        fun createEncryptedPreferences(
            context: Context
        ): SharedPreferences {
            cachedPreferences?.let { return it }
            return synchronized(this) {
                cachedPreferences?.let { return@synchronized it }
                val appContext = context.applicationContext
                val masterKey = MasterKey.Builder(appContext)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()

                EncryptedSharedPreferences.create(
                    appContext,
                    SECURE_PREFS_FILE,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                ).also { cachedPreferences = it }
            }
        }

        private const val KEY_ACCESS_TOKEN = "auth_access_token"
        private const val KEY_REFRESH_TOKEN = "auth_refresh_token"
        private const val KEY_USER_ID = "auth_user_id"
        private const val KEY_USER_EMAIL = "auth_user_email"
        private const val KEY_USER_ROLE = "auth_user_role"
        private const val KEY_USER_FULL_NAME = "auth_user_full_name"
    }
}
