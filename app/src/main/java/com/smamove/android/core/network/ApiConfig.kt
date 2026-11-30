package com.smamove.android.core.network

import com.smamove.android.BuildConfig

/**
 * Manages environment-aware API base URL configuration.
 *
 * Defaults:
 * - Development Emulator: http://10.0.2.2/sma-move-backend/api/
 * - Release / Production: https://api.smamove.org/api/
 *
 * Allows dynamic override for physical device testing on local LAN without recompilation.
 */
object ApiConfig {

    private var customBaseUrl: String? = null

    /**
     * Get the active base URL ensuring a trailing slash for Retrofit.
     */
    fun getBaseUrl(): String {
        val rawUrl = customBaseUrl ?: BuildConfig.API_BASE_URL
        return normalizeBaseUrl(rawUrl)
    }

    /**
     * Set a custom development LAN base URL (e.g. http://192.168.1.50/sma-move-backend/api/).
     */
    fun setCustomBaseUrl(url: String?) {
        if (url.isNullOrBlank()) {
            customBaseUrl = null
            return
        }
        val normalized = normalizeBaseUrl(url)
        require(normalized.startsWith("http://") || normalized.startsWith("https://")) {
            "Base URL must begin with http:// or https://"
        }
        customBaseUrl = normalized
    }

    /**
     * Resets custom base URL to default BuildConfig value.
     */
    fun resetBaseUrl() {
        customBaseUrl = null
    }

    /**
     * Ensures consistent trailing slash required by Retrofit relative endpoints.
     */
    fun normalizeBaseUrl(url: String): String {
        val trimmed = url.trim()
        return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    }
}
