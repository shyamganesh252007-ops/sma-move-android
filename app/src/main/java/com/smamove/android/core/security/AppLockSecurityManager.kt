package com.smamove.android.core.security

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Result representation for PIN verification operations.
 */
sealed interface PinVerificationResult {
    data object Success : PinVerificationResult
    data class Incorrect(val attemptsRemaining: Int, val isNowLockedOut: Boolean) : PinVerificationResult
    data class LockedOut(val secondsRemaining: Long) : PinVerificationResult
    data class InvalidFormat(val message: String) : PinVerificationResult
}

/**
 * User-configurable auto-lock timeouts for application minimization.
 */
enum class AutoLockTimeout(val displayName: String, val durationMs: Long) {
    IMMEDIATE("Immediately upon backgrounding", 0L),
    ONE_MINUTE("After 1 minute", 60_000L),
    FIVE_MINUTES("After 5 minutes", 300_000L),
    FIFTEEN_MINUTES("After 15 minutes", 900_000L);

    companion object {
        fun fromDurationMs(durationMs: Long): AutoLockTimeout {
            return entries.firstOrNull { it.durationMs == durationMs } ?: IMMEDIATE
        }
    }
}

/**
 * Android Keystore-backed security manager governing application-level locking,
 * biometric preferences, salted PBKDF2 PIN hashing, rate-limiting, and auto-lock timeouts.
 *
 * Security guarantees:
 * 1. The raw PIN is never stored, persisted, or logged.
 * 2. Uses PBKDF2WithHmacSHA256 with 15,000 iterations and a 16-byte cryptographic salt.
 * 3. Compares hashes in constant time via [MessageDigest.isEqual] to prevent timing side-channels.
 * 4. Stored exclusively inside Keystore-backed [EncryptedSharedPreferences].
 * 5. Enforces a 30-second lockout after 5 consecutive incorrect attempts.
 */
class AppLockSecurityManager(
    private val preferences: SharedPreferences,
    private val secureRandom: SecureRandom = SecureRandom()
) {

    // =========================================================================
    // 1. App Lock & Biometric State
    // =========================================================================

    /**
     * Indicates whether application-level locking is enabled and an active PIN is configured.
     */
    fun isAppLockEnabled(): Boolean {
        return preferences.getBoolean(KEY_APP_LOCK_ENABLED, false) && isPinSet()
    }

    /**
     * Enables or disables application-level lock enforcement.
     */
    fun setAppLockEnabled(enabled: Boolean) {
        preferences.edit()
            .putBoolean(KEY_APP_LOCK_ENABLED, enabled)
            .apply()
    }

    /**
     * Indicates whether biometric authentication is enabled as the primary unlock method.
     */
    fun isBiometricEnabled(): Boolean {
        return preferences.getBoolean(KEY_BIOMETRIC_ENABLED, false)
    }

    /**
     * Enables or disables biometric authentication.
     */
    fun setBiometricEnabled(enabled: Boolean) {
        preferences.edit()
            .putBoolean(KEY_BIOMETRIC_ENABLED, enabled)
            .apply()
    }

    /**
     * Returns true if a valid salted PIN hash is stored.
     */
    fun isPinSet(): Boolean {
        return !preferences.getString(KEY_PIN_HASH, null).isNullOrBlank()
    }

    /**
     * Registers a listener for Keystore-backed preference changes.
     */
    fun registerChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        preferences.registerOnSharedPreferenceChangeListener(listener)
    }

    /**
     * Unregisters a preference change listener.
     */
    fun unregisterChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        preferences.unregisterOnSharedPreferenceChangeListener(listener)
    }

    /**
     * Returns the configured auto-lock timeout duration.
     */
    fun getAutoLockTimeout(): AutoLockTimeout {
        val ms = preferences.getLong(KEY_AUTO_LOCK_TIMEOUT_MS, AutoLockTimeout.IMMEDIATE.durationMs)
        return AutoLockTimeout.fromDurationMs(ms)
    }

    /**
     * Sets the auto-lock timeout duration.
     */
    fun setAutoLockTimeout(timeout: AutoLockTimeout) {
        preferences.edit()
            .putLong(KEY_AUTO_LOCK_TIMEOUT_MS, timeout.durationMs)
            .apply()
    }

    // =========================================================================
    // 2. Lockout & Rate-Limiting
    // =========================================================================

    /**
     * Returns the remaining lockout seconds, or 0 if the user is not locked out.
     */
    fun getLockoutRemainingSeconds(): Long {
        val lockoutUntil = preferences.getLong(KEY_PIN_LOCKOUT_UNTIL, 0L)
        val now = System.currentTimeMillis()
        return if (lockoutUntil > now) {
            ((lockoutUntil - now) / 1000) + 1
        } else {
            0L
        }
    }

    /**
     * Returns true if the app is currently in a temporary lockout cooldown.
     */
    fun isLockedOut(): Boolean = getLockoutRemainingSeconds() > 0L

    /**
     * Resets failed attempts upon successful biometric verification.
     */
    fun onBiometricSuccess() {
        preferences.edit()
            .putInt(KEY_PIN_FAILED_ATTEMPTS, 0)
            .putLong(KEY_PIN_LOCKOUT_UNTIL, 0L)
            .apply()
    }

    /**
     * Clears lockout state.
     */
    fun clearLockout() {
        preferences.edit()
            .putInt(KEY_PIN_FAILED_ATTEMPTS, 0)
            .putLong(KEY_PIN_LOCKOUT_UNTIL, 0L)
            .apply()
    }

    // =========================================================================
    // 3. PIN Management Operations
    // =========================================================================

    /**
     * Configures a new application PIN with cryptographic salt and PBKDF2 hashing.
     */
    fun setupPin(pin: String): PinVerificationResult {
        if (pin.length !in 4..6 || !pin.all { it.isDigit() }) {
            return PinVerificationResult.InvalidFormat("PIN must be 4 to 6 digits.")
        }

        val salt = ByteArray(SALT_LENGTH_BYTES)
        secureRandom.nextBytes(salt)

        val hash = computePbkdf2Hash(pin, salt, PBKDF2_ITERATIONS)

        val saltBase64 = Base64.getEncoder().encodeToString(salt)
        val hashBase64 = Base64.getEncoder().encodeToString(hash)

        preferences.edit()
            .putString(KEY_PIN_SALT, saltBase64)
            .putString(KEY_PIN_HASH, hashBase64)
            .putInt(KEY_PIN_ITERATIONS, PBKDF2_ITERATIONS)
            .putInt(KEY_PIN_FAILED_ATTEMPTS, 0)
            .putLong(KEY_PIN_LOCKOUT_UNTIL, 0L)
            .apply()

        return PinVerificationResult.Success
    }

    /**
     * Verifies an entered PIN against the stored PBKDF2 hash.
     * Enforces rate-limiting and temporary lockout after repeated failures.
     */
    fun verifyPin(pin: String): PinVerificationResult {
        val remainingLockout = getLockoutRemainingSeconds()
        if (remainingLockout > 0) {
            return PinVerificationResult.LockedOut(remainingLockout)
        }

        if (pin.length !in 4..6 || !pin.all { it.isDigit() }) {
            return PinVerificationResult.InvalidFormat("PIN must be 4 to 6 digits.")
        }

        val saltBase64 = preferences.getString(KEY_PIN_SALT, null)
        val hashBase64 = preferences.getString(KEY_PIN_HASH, null)
        val iterations = preferences.getInt(KEY_PIN_ITERATIONS, PBKDF2_ITERATIONS)

        if (saltBase64.isNullOrBlank() || hashBase64.isNullOrBlank()) {
            return PinVerificationResult.InvalidFormat("No PIN is currently configured.")
        }

        val salt = try {
            Base64.getDecoder().decode(saltBase64)
        } catch (_: Exception) {
            return PinVerificationResult.InvalidFormat("Stored security material is corrupted.")
        }

        val storedHash = try {
            Base64.getDecoder().decode(hashBase64)
        } catch (_: Exception) {
            return PinVerificationResult.InvalidFormat("Stored security material is corrupted.")
        }

        val computedHash = computePbkdf2Hash(pin, salt, iterations)
        val isMatch = MessageDigest.isEqual(computedHash, storedHash)

        return if (isMatch) {
            preferences.edit()
                .putInt(KEY_PIN_FAILED_ATTEMPTS, 0)
                .putLong(KEY_PIN_LOCKOUT_UNTIL, 0L)
                .apply()
            PinVerificationResult.Success
        } else {
            val failedCount = preferences.getInt(KEY_PIN_FAILED_ATTEMPTS, 0) + 1
            if (failedCount >= MAX_FAILED_ATTEMPTS) {
                val lockoutUntil = System.currentTimeMillis() + LOCKOUT_DURATION_MS
                preferences.edit()
                    .putInt(KEY_PIN_FAILED_ATTEMPTS, failedCount)
                    .putLong(KEY_PIN_LOCKOUT_UNTIL, lockoutUntil)
                    .apply()
                PinVerificationResult.Incorrect(
                    attemptsRemaining = 0,
                    isNowLockedOut = true
                )
            } else {
                preferences.edit()
                    .putInt(KEY_PIN_FAILED_ATTEMPTS, failedCount)
                    .apply()
                PinVerificationResult.Incorrect(
                    attemptsRemaining = MAX_FAILED_ATTEMPTS - failedCount,
                    isNowLockedOut = false
                )
            }
        }
    }

    /**
     * Changes an existing PIN after validating the current PIN.
     */
    fun changePin(currentPin: String, newPin: String): PinVerificationResult {
        val verification = verifyPin(currentPin)
        if (verification !is PinVerificationResult.Success) {
            return verification
        }
        return setupPin(newPin)
    }

    /**
     * Authenticates current PIN and permanently clears stored PIN credentials and disables app lock.
     */
    fun removePin(currentPin: String): PinVerificationResult {
        val verification = verifyPin(currentPin)
        if (verification !is PinVerificationResult.Success) {
            return verification
        }
        preferences.edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .remove(KEY_PIN_ITERATIONS)
            .remove(KEY_PIN_FAILED_ATTEMPTS)
            .remove(KEY_PIN_LOCKOUT_UNTIL)
            .putBoolean(KEY_APP_LOCK_ENABLED, false)
            .apply()
        return PinVerificationResult.Success
    }

    // =========================================================================
    // 4. Cryptographic Hashing Primitive
    // =========================================================================

    private fun computePbkdf2Hash(
        pin: String,
        salt: ByteArray,
        iterations: Int
    ): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, HASH_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
        return factory.generateSecret(spec).encoded
    }

    companion object {
        private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val SALT_LENGTH_BYTES = 16
        private const val HASH_LENGTH_BITS = 256
        private const val PBKDF2_ITERATIONS = 15_000

        const val MAX_FAILED_ATTEMPTS = 5
        const val LOCKOUT_DURATION_MS = 30_000L // 30 seconds

        const val KEY_APP_LOCK_ENABLED = "security_app_lock_enabled"
        const val KEY_BIOMETRIC_ENABLED = "security_biometric_enabled"
        const val KEY_PIN_SALT = "security_pin_salt"
        const val KEY_PIN_HASH = "security_pin_hash"
        const val KEY_PIN_ITERATIONS = "security_pin_iterations"
        const val KEY_PIN_FAILED_ATTEMPTS = "security_pin_failed_attempts"
        const val KEY_PIN_LOCKOUT_UNTIL = "security_pin_lockout_until"
        const val KEY_AUTO_LOCK_TIMEOUT_MS = "security_auto_lock_timeout_ms"

        /**
         * Factory function instantiating [AppLockSecurityManager] with Android Keystore-backed storage.
         */
        fun create(context: Context): AppLockSecurityManager {
            val prefs = EncryptedTokenStorage.createEncryptedPreferences(context.applicationContext)
            return AppLockSecurityManager(prefs)
        }
    }
}
