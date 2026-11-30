
package com.smamove.android.core.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Instrumented tests for EncryptedTokenStorage.
 * Runs on an Android device or emulator (androidTest source set).
 */
@RunWith(AndroidJUnit4::class)
class EncryptedTokenStorageTest {

    private val context: Context =
        ApplicationProvider.getApplicationContext()

    private val storage = EncryptedTokenStorage(context)

    @Test
    fun tokens_are_saved_and_persisted_across_instances() {
        // Ensure clean state
        storage.clearTokens()
        storage.clearSession()

        storage.saveTokens(
            "access_token_abc123",
            "refresh_token_xyz456"
        )

        assertTrue(storage.hasValidToken())
        assertEquals("access_token_abc123", storage.getAccessToken())
        assertEquals("refresh_token_xyz456", storage.getRefreshToken())

        // Recreate storage to simulate app process restart
        val newStorage = EncryptedTokenStorage(context)

        assertEquals("access_token_abc123", newStorage.getAccessToken())
        assertEquals("refresh_token_xyz456", newStorage.getRefreshToken())
        assertTrue(newStorage.hasValidToken())

        // Cleanup
        newStorage.clearTokens()
    }

    @Test
    fun tokens_are_not_stored_in_plaintext_in_shared_prefs_file() {
        storage.clearTokens()
        storage.saveTokens("plain_access", "plain_refresh")

        // Locate the actual Android SharedPreferences XML file
        val prefFile = File(
            context.applicationInfo.dataDir,
            "shared_prefs/${EncryptedTokenStorage.SECURE_PREFS_FILE}.xml"
        )

        assertTrue(
            "Encrypted prefs file should exist at: ${prefFile.absolutePath}",
            prefFile.exists()
        )

        val content = prefFile.readText()

        // Encrypted values must not expose the original token strings
        assertFalse(
            "File must not contain raw access token",
            content.contains("plain_access")
        )

        assertFalse(
            "File must not contain raw refresh token",
            content.contains("plain_refresh")
        )

        // Cleanup
        storage.clearTokens()
    }

    @Test
    fun logout_clears_tokens_and_user_session() {
        storage.saveTokens("t1", "t2")

        storage.saveUserSession(
            42,
            "user@example.com",
            "patient",
            "John Doe"
        )

        // Verify stored information
        assertNotNull(storage.getAccessToken())
        assertEquals(42, storage.getUserId())

        // Perform logout cleanup
        storage.clearTokens()
        storage.clearSession()

        // Verify everything is cleared
        assertNull(storage.getAccessToken())
        assertNull(storage.getRefreshToken())
        assertNull(storage.getUserId())
        assertNull(storage.getUserEmail())
        assertNull(storage.getUserRole())
        assertNull(storage.getUserFullName())
    }
}
