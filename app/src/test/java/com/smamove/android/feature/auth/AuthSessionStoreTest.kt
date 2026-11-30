package com.smamove.android.feature.auth

import com.smamove.android.core.security.InMemoryTokenStorage
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class AuthSessionStoreTest {

    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var sessionStore: AuthSessionStore

    @Before
    fun setUp() {
        tokenStorage = InMemoryTokenStorage()
        sessionStore = AuthSessionStore(tokenStorage)
    }

    // =========================================================================
    // 1. Session State With No Stored Token
    // =========================================================================

    @Test
    fun sessionState_noStoredToken_returnsInactiveSession() {
        assertFalse("Session must be inactive when tokenStorage is empty", sessionStore.hasActiveSession())
        assertNull("Role should be null when nothing is stored", sessionStore.getSessionRole())

        // Even if saveSession(role) was called without an authenticated token, session must NOT be active
        sessionStore.saveSession(AuthSessionStore.ROLE_PATIENT)
        assertEquals("patient", sessionStore.getSessionRole())
        assertFalse("Session cannot be active without a valid token", sessionStore.hasActiveSession())
    }

    // =========================================================================
    // 2. Session State With Stored Token
    // =========================================================================

    @Test
    fun sessionState_withStoredTokenAndRole_returnsActiveSession() {
        tokenStorage.saveTokens(accessToken = "real_bearer_token_xyz", refreshToken = "refresh_xyz")
        tokenStorage.saveUserSession(
            userId = 42,
            email = "patient@smamove.com",
            role = AuthSessionStore.ROLE_PATIENT,
            fullName = "Eleanor Vance"
        )

        assertTrue("Session must be active with valid token and role", sessionStore.hasActiveSession())
        assertEquals(AuthSessionStore.ROLE_PATIENT, sessionStore.getSessionRole())
        assertEquals("real_bearer_token_xyz", sessionStore.getAccessToken())
        assertEquals(42, sessionStore.getUserId())
        assertEquals("patient@smamove.com", sessionStore.getUserEmail())
        assertEquals("Eleanor Vance", sessionStore.getUserFullName())
    }

    @Test
    fun sessionState_withStoredTokenButBlankRole_returnsInactiveSession() {
        tokenStorage.saveTokens(accessToken = "token_with_no_role", refreshToken = "refresh_xyz")
        // No role stored
        assertFalse("Session must not be active without an assigned role", sessionStore.hasActiveSession())
    }

    // =========================================================================
    // 3. Role Retrieval From Stored Profile Metadata
    // =========================================================================

    @Test
    fun getSessionRole_retrievesAccurateRolesFromSecureStorage() {
        // Patient role
        tokenStorage.saveUserSession(1, "p@test.com", AuthSessionStore.ROLE_PATIENT, "Patient User")
        assertEquals(AuthSessionStore.ROLE_PATIENT, sessionStore.getSessionRole())

        // Caregiver role
        tokenStorage.saveUserSession(2, "c@test.com", AuthSessionStore.ROLE_CAREGIVER, "Caregiver User")
        assertEquals(AuthSessionStore.ROLE_CAREGIVER, sessionStore.getSessionRole())

        // Professional role
        tokenStorage.saveUserSession(3, "d@test.com", AuthSessionStore.ROLE_PROFESSIONAL, "Dr. Specialist")
        assertEquals(AuthSessionStore.ROLE_PROFESSIONAL, sessionStore.getSessionRole())
    }

    // =========================================================================
    // 4. Clearing Session Metadata
    // =========================================================================

    @Test
    fun clearSession_clearsSessionMetadata() {
        sessionStore.saveSession(AuthSessionStore.ROLE_CAREGIVER)
        assertEquals(AuthSessionStore.ROLE_CAREGIVER, sessionStore.getSessionRole())

        sessionStore.clearSession()

        assertNull("Role must be null after clearSession()", sessionStore.getSessionRole())
        assertNull("User ID must be null after clearSession()", sessionStore.getUserId())
        assertNull("Email must be null after clearSession()", sessionStore.getUserEmail())
        assertFalse(sessionStore.hasActiveSession())
    }

    // =========================================================================
    // 5. Clearing Tokens and Session on Logout
    // =========================================================================

    @Test
    fun clearSession_clearsBothTokensAndSessionOnLogout() {
        tokenStorage.saveTokens("access_to_clear", "refresh_to_clear")
        tokenStorage.saveUserSession(99, "doc@test.com", AuthSessionStore.ROLE_PROFESSIONAL, "Dr. Vance")

        assertTrue(sessionStore.hasActiveSession())
        assertNotNull(sessionStore.getAccessToken())

        sessionStore.clearSession()

        assertFalse("Session must be inactive after logout cleanup", sessionStore.hasActiveSession())
        assertNull("Access token must be cleared", sessionStore.getAccessToken())
        assertNull("Access token in tokenStorage must be cleared", tokenStorage.getAccessToken())
        assertNull("Refresh token in tokenStorage must be cleared", tokenStorage.getRefreshToken())
        assertNull("Role must be cleared", sessionStore.getSessionRole())
        assertNull("User session in tokenStorage must be cleared", tokenStorage.getUserId())
    }

    // =========================================================================
    // 6. No Ordinary SharedPreferences Used For Session Storage
    // =========================================================================

    @Test
    fun sessionStore_delegatesDirectlyToTokenStorage_withoutOrdinarySharedPreferences() {
        // Direct operations through sessionStore must reflect directly in the underlying TokenStorage
        sessionStore.saveSession(AuthSessionStore.ROLE_PATIENT)
        assertEquals("patient", tokenStorage.getUserRole())

        tokenStorage.saveTokens("token_direct", "refresh_direct")
        assertTrue(sessionStore.hasActiveSession())

        sessionStore.clearSession()
        assertNull(tokenStorage.getUserRole())
        assertNull(tokenStorage.getAccessToken())
    }

    // =========================================================================
    // 7. Backward Compatibility with Existing Callers
    // =========================================================================

    @Test
    fun backwardCompatibility_roleConstantsAndPublicApiMatchExistingCallers() {
        assertEquals("patient", AuthSessionStore.ROLE_PATIENT)
        assertEquals("caregiver", AuthSessionStore.ROLE_CAREGIVER)
        assertEquals("professional", AuthSessionStore.ROLE_PROFESSIONAL)

        // Verify saveSession accepts all three roles
        sessionStore.saveSession(AuthSessionStore.ROLE_PATIENT)
        assertEquals("patient", sessionStore.getSessionRole())

        sessionStore.saveSession(AuthSessionStore.ROLE_CAREGIVER)
        assertEquals("caregiver", sessionStore.getSessionRole())

        sessionStore.saveSession(AuthSessionStore.ROLE_PROFESSIONAL)
        assertEquals("professional", sessionStore.getSessionRole())
    }
}
