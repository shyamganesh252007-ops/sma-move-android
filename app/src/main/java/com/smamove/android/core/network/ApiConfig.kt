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
     *
     * In Debug builds:
     * - Returns emulator loopback (http://10.0.2.2/sma-move-backend/api/) when running on an emulator.
     * - Returns lab development PC (http://172.23.52.48/sma-move-backend/api/) when running on a physical device.
     *
     * In Release builds:
     * - Strictly returns the production URL (https://api.smamove.org/api/).
     */
    fun getBaseUrl(): String {
        if (!customBaseUrl.isNullOrBlank()) {
            return normalizeBaseUrl(customBaseUrl!!)
        }

        val rawUrl = if (BuildConfig.DEBUG && isRunningOnEmulator()) {
            BuildConfig.EMULATOR_API_BASE_URL
        } else {
            BuildConfig.API_BASE_URL
        }
        return normalizeBaseUrl(rawUrl)
    }

    /**
     * Safe heuristic detection of Android emulator environments.
     * Evaluates hardware and build fingerprint properties without throwing exceptions,
     * maintaining compatibility with both Android runtimes and JVM unit test runners.
     */
    fun isRunningOnEmulator(): Boolean {
        return try {
            val fingerprint = android.os.Build.FINGERPRINT ?: ""
            val model = android.os.Build.MODEL ?: ""
            val manufacturer = android.os.Build.MANUFACTURER ?: ""
            val brand = android.os.Build.BRAND ?: ""
            val device = android.os.Build.DEVICE ?: ""
            val product = android.os.Build.PRODUCT ?: ""
            val hardware = android.os.Build.HARDWARE ?: ""

            fingerprint.startsWith("generic")
                    || fingerprint.startsWith("unknown")
                    || model.contains("google_sdk", ignoreCase = true)
                    || model.contains("Emulator", ignoreCase = true)
                    || model.contains("Android SDK built for x86", ignoreCase = true)
                    || manufacturer.contains("Genymotion", ignoreCase = true)
                    || (brand.startsWith("generic") && device.startsWith("generic"))
                    || product.contains("sdk_gphone", ignoreCase = true)
                    || product.contains("google_sdk", ignoreCase = true)
                    || hardware.contains("goldfish", ignoreCase = true)
                    || hardware.contains("ranchu", ignoreCase = true)
        } catch (_: Throwable) {
            false
        }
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
