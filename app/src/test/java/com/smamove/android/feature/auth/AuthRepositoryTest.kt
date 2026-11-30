package com.smamove.android.feature.auth

import com.smamove.android.core.network.ApiClient
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.security.InMemoryTokenStorage
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class AuthRepositoryTest {

    private lateinit var mockWebServer: MockWebServer
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var apiService: ApiService
    private lateinit var repository: AuthRepository

    @Before
    fun setUp() {
        mockWebServer = MockWebServer()
        mockWebServer.start()
        tokenStorage = InMemoryTokenStorage()

        val okHttpClient = ApiClient.createOkHttpClient(tokenStorage, enableDebugLogging = false)
        val retrofit = ApiClient.createRetrofit(okHttpClient, mockWebServer.url("/").toString())
        apiService = retrofit.create(ApiService::class.java)

        repository = AuthRepository(apiService, tokenStorage)
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
    }

    // =========================================================================
    // 1. Login Tests
    // =========================================================================

    @Test
    fun login_successful_persistsTokensAndSession() = runTest {
        val responseJson = """
            {
                "success": true,
                "message": "Authentication successful.",
                "data": {
                    "token_type": "Bearer",
                    "access_token": "acc_token_real_123",
                    "refresh_token": "ref_token_real_456",
                    "expires_at": "2026-11-05 10:00:00",
                    "user": {
                        "id": 42,
                        "full_name": "Eleanor Vance",
                        "email": "eleanor@example.com",
                        "role": "patient",
                        "account_status": "active",
                        "email_verified_at": "2026-11-04 10:00:00"
                    }
                }
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json; charset=UTF-8")
                .setBody(responseJson)
        )

        val result = repository.login("eleanor@example.com", "Password@123")

        assertTrue(result.isSuccess)
        val data = result.getOrNull()
        assertNotNull(data)
        assertEquals("acc_token_real_123", data!!.resolvedAccessToken)
        assertEquals("ref_token_real_456", data.resolvedRefreshToken)
        assertEquals("Eleanor Vance", data.user.fullName)

        // Verify tokens persisted in TokenStorage
        assertTrue(tokenStorage.hasValidToken())
        assertEquals("acc_token_real_123", tokenStorage.getAccessToken())
        assertEquals("ref_token_real_456", tokenStorage.getRefreshToken())

        // Verify user session persisted
        assertEquals(42, tokenStorage.getUserId())
        assertEquals("eleanor@example.com", tokenStorage.getUserEmail())
        assertEquals("patient", tokenStorage.getUserRole())
        assertEquals("Eleanor Vance", tokenStorage.getUserFullName())
    }

    @Test
    fun login_invalidCredentials_returns401AndDoesNotPersistTokens() = runTest {
        val errorJson = """
            {
                "success": false,
                "message": "Invalid email or password.",
                "data": null
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setHeader("Content-Type", "application/json; charset=UTF-8")
                .setBody(errorJson)
        )

        val result = repository.login("wrong@example.com", "BadPassword")

        assertTrue(result.isError)
        val error = result as NetworkResult.Error
        assertEquals(401, error.statusCode)
        assertEquals("Invalid email or password.", error.message)

        // Tokens and session must NOT be persisted
        assertFalse(tokenStorage.hasValidToken())
        assertNull(tokenStorage.getAccessToken())
        assertNull(tokenStorage.getUserId())
    }

    @Test
    fun login_rateLimited_returns429() = runTest {
        val errorJson = """
            {
                "success": false,
                "message": "Too many failed login attempts. Please try again in 15 minutes.",
                "data": null
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(429)
                .setHeader("Content-Type", "application/json; charset=UTF-8")
                .setBody(errorJson)
        )

        val result = repository.login("user@example.com", "Password@123")

        assertTrue(result.isError)
        val error = result as NetworkResult.Error
        assertEquals(429, error.statusCode)
        assertTrue(error.message.contains("Too many failed login attempts"))
    }

    @Test
    fun login_pendingAccount_returns403() = runTest {
        val errorJson = """
            {
                "success": false,
                "message": "Account is pending activation. Please verify your email before logging in.",
                "data": null
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(403)
                .setHeader("Content-Type", "application/json; charset=UTF-8")
                .setBody(errorJson)
        )

        val result = repository.login("pending@example.com", "Password@123")

        assertTrue(result.isError)
        val error = result as NetworkResult.Error
        assertEquals(403, error.statusCode)
        assertTrue(error.message.contains("pending activation"))
        assertFalse(tokenStorage.hasValidToken())
    }

    // =========================================================================
    // 2. Signup Tests
    // =========================================================================

    @Test
    fun signup_successful_returnsCreatedUserData() = runTest {
        val responseJson = """
            {
                "success": true,
                "message": "Registration successful. Account created.",
                "data": {
                    "id": 10,
                    "full_name": "Rohan Caregiver",
                    "email": "rohan@example.com",
                    "role": "caregiver",
                    "account_status": "active",
                    "email_verified": true
                }
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setHeader("Content-Type", "application/json; charset=UTF-8")
                .setBody(responseJson)
        )

        val result = repository.signup("Rohan Caregiver", "rohan@example.com", "SecurePass@123", "caregiver")

        assertTrue(result.isSuccess)
        val user = result.getOrNull()
        assertNotNull(user)
        assertEquals(10, user!!.id)
        assertEquals("Rohan Caregiver", user.fullName)
        assertEquals("caregiver", user.role)
        assertTrue(user.isEmailVerified)
    }

    @Test
    fun signup_duplicateEmail_returns409Conflict() = runTest {
        val errorJson = """
            {
                "success": false,
                "message": "An account with this email address already exists.",
                "data": null
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(409)
                .setHeader("Content-Type", "application/json; charset=UTF-8")
                .setBody(errorJson)
        )

        val result = repository.signup("Duplicate User", "existing@example.com", "Password@123", "patient")

        assertTrue(result.isError)
        val error = result as NetworkResult.Error
        assertEquals(409, error.statusCode)
        assertEquals("An account with this email address already exists.", error.message)
    }

    @Test
    fun signup_validationErrors_returns422WithFieldErrors() = runTest {
        val errorJson = """
            {
                "success": false,
                "message": "Validation failed for one or more fields.",
                "errors": {
                    "password": ["The password must be at least 8 characters long."]
                }
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(422)
                .setHeader("Content-Type", "application/json; charset=UTF-8")
                .setBody(errorJson)
        )

        val result = repository.signup("Short Pass", "user@example.com", "short", "patient")

        assertTrue(result.isError)
        val error = result as NetworkResult.Error
        assertEquals(422, error.statusCode)
        assertTrue(error.message.contains("password: The password must be at least 8 characters long."))
    }

    @Test
    fun signup_doesNotCreateSessionOrPersistTokens() = runTest {
        val responseJson = """
            {
                "success": true,
                "message": "Registration successful. Account created.",
                "data": {
                    "id": 15,
                    "full_name": "New User",
                    "email": "new@example.com",
                    "role": "patient",
                    "account_status": "active",
                    "email_verified": true
                }
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setHeader("Content-Type", "application/json; charset=UTF-8")
                .setBody(responseJson)
        )

        val result = repository.signup("New User", "new@example.com", "Password@123", "patient")
        assertTrue(result.isSuccess)

        // Signup must NOT issue tokens or create an active session
        assertFalse(tokenStorage.hasValidToken())
        assertNull(tokenStorage.getAccessToken())
        assertNull(tokenStorage.getUserId())
    }

    // =========================================================================
    // 3. Current User (/me.php) Tests
    // =========================================================================

    @Test
    fun getCurrentUser_successful_updatesUserSession() = runTest {
        val responseJson = """
            {
                "success": true,
                "message": "User profile retrieved successfully.",
                "data": {
                    "id": 42,
                    "full_name": "Eleanor Vance Updated",
                    "email": "eleanor@example.com",
                    "role": "patient",
                    "account_status": "active",
                    "email_verified_at": "2026-11-04 10:00:00"
                }
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json; charset=UTF-8")
                .setBody(responseJson)
        )

        val result = repository.getCurrentUser()

        assertTrue(result.isSuccess)
        val user = result.getOrNull()
        assertNotNull(user)
        assertEquals("Eleanor Vance Updated", user!!.fullName)

        // Authoritative details should be updated in storage
        assertEquals("Eleanor Vance Updated", tokenStorage.getUserFullName())
        assertEquals(42, tokenStorage.getUserId())
    }

    @Test
    fun getCurrentUser_expiredSession401_clearsTokens() = runTest {
        tokenStorage.saveTokens("expired_token", "expired_refresh")
        tokenStorage.saveUserSession(42, "user@example.com", "patient", "Old Name")

        val errorJson = """
            {
                "success": false,
                "message": "Authentication required. Missing or malformed Bearer token.",
                "data": null
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setHeader("Content-Type", "application/json; charset=UTF-8")
                .setBody(errorJson)
        )

        val result = repository.getCurrentUser()

        assertTrue(result.isError)
        val error = result as NetworkResult.Error
        assertEquals(401, error.statusCode)

        // Session and tokens must be cleared
        assertFalse(tokenStorage.hasValidToken())
        assertNull(tokenStorage.getAccessToken())
        assertNull(tokenStorage.getUserId())
    }

    // =========================================================================
    // 4. Logout Tests
    // =========================================================================

    @Test
    fun logout_successful_clearsTokensAndSession() = runTest {
        tokenStorage.saveTokens("active_token", "active_refresh")
        tokenStorage.saveUserSession(42, "user@example.com", "patient", "Active User")

        val responseJson = """
            {
                "success": true,
                "message": "Successfully logged out. Authentication token revoked.",
                "data": null
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json; charset=UTF-8")
                .setBody(responseJson)
        )

        val result = repository.logout()

        assertTrue(result.isSuccess)
        assertFalse(tokenStorage.hasValidToken())
        assertNull(tokenStorage.getAccessToken())
        assertNull(tokenStorage.getUserId())
    }

    @Test
    fun logout_networkFailure_stillClearsTokensAndSession() = runTest {
        tokenStorage.saveTokens("active_token", "active_refresh")
        tokenStorage.saveUserSession(42, "user@example.com", "patient", "Active User")

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(500)
                .setBody("""{"success":false,"message":"Server error"}""")
        )

        val result = repository.logout()

        // Even though backend returned an error, local state MUST be cleared
        assertTrue(result.isError)
        assertFalse(tokenStorage.hasValidToken())
        assertNull(tokenStorage.getAccessToken())
        assertNull(tokenStorage.getUserId())
    }

    // =========================================================================
    // 5. Session Restoration Tests
    // =========================================================================

    @Test
    fun restoreSession_withValidStoredToken_validatesWithBackendAndSucceeds() = runTest {
        tokenStorage.saveTokens("valid_token", "valid_refresh")
        tokenStorage.saveUserSession(42, "user@example.com", "patient", "Valid User")

        val responseJson = """
            {
                "success": true,
                "message": "User profile retrieved successfully.",
                "data": {
                    "id": 42,
                    "full_name": "Valid User",
                    "email": "user@example.com",
                    "role": "patient",
                    "account_status": "active",
                    "email_verified_at": "2026-11-04 10:00:00"
                }
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json; charset=UTF-8")
                .setBody(responseJson)
        )

        val result = repository.restoreSession()

        assertTrue(result.isSuccess)
        val user = result.getOrNull()
        assertNotNull(user)
        assertEquals("patient", user!!.role)
        assertTrue(tokenStorage.hasValidToken())
    }

    @Test
    fun restoreSession_backendUnavailable_returnsNetworkErrorWithoutFakeSession() = runTest {
        tokenStorage.saveTokens("valid_token", "valid_refresh")
        tokenStorage.saveUserSession(42, "user@example.com", "patient", "Valid User")

        // Shut down the server to simulate connection failure
        mockWebServer.shutdown()

        val result = repository.restoreSession()

        // Must report network failure, NEVER return a fake authenticated session
        assertTrue(result.isError)
        val error = result as NetworkResult.Error
        assertTrue(error.throwable != null)
        assertTrue(error.message.contains("connect") || error.message.contains("communication error"))
    }
}
