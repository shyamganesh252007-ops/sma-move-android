
package com.smamove.android.core.network

import com.smamove.android.core.network.dto.LoginRequest
import com.smamove.android.core.network.dto.SignupRequest
import com.smamove.android.core.security.InMemoryTokenStorage
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import retrofit2.Response

class NetworkFoundationTest {

    private lateinit var mockWebServer: MockWebServer
    private lateinit var tokenStorage: InMemoryTokenStorage

    @Before
    fun setUp() {
        mockWebServer = MockWebServer()
        mockWebServer.start()
        tokenStorage = InMemoryTokenStorage()
        ApiConfig.resetBaseUrl()
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
        ApiConfig.resetBaseUrl()
    }

    // =========================================================================
    // 1. ApiConfig Tests
    // =========================================================================

    @Test
    fun apiConfig_defaultUrl_hasTrailingSlash() {
        val baseUrl = ApiConfig.getBaseUrl()
        assertTrue("Base URL should start with http", baseUrl.startsWith("http"))
        assertTrue("Base URL must end with trailing slash", baseUrl.endsWith("/"))
    }

    @Test
    fun apiConfig_customUrl_normalizedWithTrailingSlash() {
        val testUrl = "http://192.168.1.50:8000/sma-move-backend/api"
        ApiConfig.setCustomBaseUrl(testUrl)
        assertEquals(
            "http://192.168.1.50:8000/sma-move-backend/api/",
            ApiConfig.getBaseUrl()
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun apiConfig_invalidScheme_throwsException() {
        ApiConfig.setCustomBaseUrl("ftp://invalidscheme.com/api/")
    }

    @Test
    fun apiConfig_reset_revertsToDefault() {
        val defaultUrl = ApiConfig.getBaseUrl()
        ApiConfig.setCustomBaseUrl("http://192.168.1.99/api/")
        assertNotEquals(defaultUrl, ApiConfig.getBaseUrl())

        ApiConfig.resetBaseUrl()
        assertEquals(defaultUrl, ApiConfig.getBaseUrl())
    }

    // =========================================================================
    // 2. AuthInterceptor Tests
    // =========================================================================

    @Test
    fun authInterceptor_protectedEndpoint_attachesBearerToken() {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"success":true,"message":"OK"}""")
        )
        tokenStorage.saveTokens(
            accessToken = "test_bearer_token_xyz",
            refreshToken = "refresh_xyz"
        )

        val client = ApiClient.createOkHttpClient(
            tokenStorage = tokenStorage,
            enableDebugLogging = false
        )

        val request = Request.Builder()
            .url(mockWebServer.url("/sma-move-backend/api/patient/dashboard.php"))
            .build()

        val response = client.newCall(request).execute()
        response.close()

        val recorded = mockWebServer.takeRequest()
        assertEquals(
            "Bearer test_bearer_token_xyz",
            recorded.getHeader("Authorization")
        )
        assertEquals("application/json", recorded.getHeader("Accept"))
    }

    @Test
    fun authInterceptor_publicLoginEndpoint_excludesBearerToken() {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"success":true,"message":"OK"}""")
        )
        tokenStorage.saveTokens(
            accessToken = "should_not_be_sent",
            refreshToken = "refresh_xyz"
        )

        val client = ApiClient.createOkHttpClient(
            tokenStorage = tokenStorage,
            enableDebugLogging = false
        )

        val request = Request.Builder()
            .url(mockWebServer.url("/sma-move-backend/api/auth/login.php"))
            .build()

        val response = client.newCall(request).execute()
        response.close()

        val recorded = mockWebServer.takeRequest()
        assertNull(
            "Public login endpoint must NOT receive Authorization header",
            recorded.getHeader("Authorization")
        )
    }

    @Test
    fun authInterceptor_publicSignupEndpoint_excludesBearerToken() {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"success":true,"message":"OK"}""")
        )
        tokenStorage.saveTokens(
            accessToken = "should_not_be_sent",
            refreshToken = "refresh_xyz"
        )

        val client = ApiClient.createOkHttpClient(
            tokenStorage = tokenStorage,
            enableDebugLogging = false
        )

        val request = Request.Builder()
            .url(mockWebServer.url("/sma-move-backend/api/auth/signup.php"))
            .build()

        val response = client.newCall(request).execute()
        response.close()

        val recorded = mockWebServer.takeRequest()
        assertNull(
            "Public signup endpoint must NOT receive Authorization header",
            recorded.getHeader("Authorization")
        )
    }

    @Test
    fun authInterceptor_noTokenStored_sendsNoAuthorizationHeader() {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"success":true,"message":"OK"}""")
        )

        val client = ApiClient.createOkHttpClient(
            tokenStorage = tokenStorage,
            enableDebugLogging = false
        )

        val request = Request.Builder()
            .url(mockWebServer.url("/sma-move-backend/api/careplan/tasks.php"))
            .build()

        val response = client.newCall(request).execute()
        response.close()

        val recorded = mockWebServer.takeRequest()
        assertNull(recorded.getHeader("Authorization"))
    }

    @Test
    fun authInterceptor_401Unauthorized_clearsTokensAndTriggersCallback() {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody(
                    """{"success":false,"message":"Session expired or invalid token"}"""
                )
        )

        tokenStorage.saveTokens(
            accessToken = "expired_token",
            refreshToken = "expired_refresh"
        )
        var sessionExpiredCallbackFired = false

        val client = ApiClient.createOkHttpClient(
            tokenStorage = tokenStorage,
            onSessionExpired = { sessionExpiredCallbackFired = true },
            enableDebugLogging = false
        )

        val request = Request.Builder()
            .url(mockWebServer.url("/sma-move-backend/api/patient/dashboard.php"))
            .build()

        val response = client.newCall(request).execute()
        response.close()

        assertTrue(
            "Session expired callback should be fired on 401",
            sessionExpiredCallbackFired
        )
        assertNull("Access token should be cleared on 401", tokenStorage.getAccessToken())
        assertNull("Refresh token should be cleared on 401", tokenStorage.getRefreshToken())
    }

    // =========================================================================
    // 3. ApiErrorParser Tests
    // =========================================================================

    @Test
    fun apiErrorParser_extractsMessage_fromStandardErrorJson() {
        val errorJson =
            """{"success":false,"message":"User not authorized to access this record."}"""

        val message = ApiErrorParser.extractMessage(errorJson)
        assertEquals("User not authorized to access this record.", message)
    }

    @Test
    fun apiErrorParser_extractsValidationErrors() {
        val errorJson = """
            {
                "success": false,
                "message": "Validation failed",
                "errors": {
                    "email": "Invalid email address format",
                    "password": "Password must be at least 8 characters"
                }
            }
        """.trimIndent()

        val message = ApiErrorParser.extractMessage(errorJson)
        assertNotNull(message)
        assertTrue(message!!.contains("Validation failed"))
        assertTrue(message.contains("email: Invalid email address format"))
        assertTrue(message.contains("password: Password must be at least 8 characters"))
    }

    @Test
    fun apiErrorParser_extractsValidationErrors_withArraysOfStrings() {
        val errorJson = """
            {
                "success": false,
                "message": "Validation failed for one or more fields.",
                "errors": {
                    "email": ["The email field is required."],
                    "password": [
                        "The password must be at least 8 characters long.",
                        "The password must contain at least one uppercase letter."
                    ]
                }
            }
        """.trimIndent()

        val message = ApiErrorParser.extractMessage(errorJson)
        assertNotNull(message)
        assertTrue(
            message!!.contains("Validation failed for one or more fields.")
        )
        assertTrue(message.contains("email: The email field is required."))
        assertTrue(
            message.contains(
                "password: The password must be at least 8 characters long., " +
                        "The password must contain at least one uppercase letter."
            )
        )
    }

    @Test
    fun apiErrorParser_extractsMessage_fromInvalidCredentialsResponse() {
        val errorJson =
            """{"success":false,"message":"Invalid email or password.","data":null}"""

        val message = ApiErrorParser.extractMessage(errorJson)
        assertEquals("Invalid email or password.", message)
    }

    @Test
    fun apiErrorParser_nullOrMalformedJson_fallsBackToDefaultMessage() {
        val malformedJson = "{ malformed json"

        assertNull(ApiErrorParser.extractMessage(malformedJson))
        assertNull(ApiErrorParser.extractMessage(null))

        val error403 = ApiErrorParser.parseError(
            Response.error<Unit>(
                403,
                okhttp3.ResponseBody.create(null, malformedJson)
            )
        )

        assertEquals(403, error403.statusCode)
        assertEquals(
            "Access denied. You do not have permission for this resource.",
            error403.message
        )
    }

    @Test
    fun apiErrorParser_mapsThrowables() {
        val connectErr = ApiErrorParser.parseThrowable(
            java.net.ConnectException("Failed to connect")
        )
        assertTrue(connectErr.message.contains("Unable to connect"))

        val timeoutErr = ApiErrorParser.parseThrowable(
            java.net.SocketTimeoutException("Read timed out")
        )
        assertTrue(timeoutErr.message.contains("Connection timed out"))

        val ioErr = ApiErrorParser.parseThrowable(
            java.io.IOException("Stream closed")
        )
        assertTrue(ioErr.message.contains("Network communication error"))
    }

    // =========================================================================
    // 4. Retrofit & Serialization Integration Tests
    // =========================================================================

    @Test
    fun retrofit_login_serializesRequestAndDeserializesResponse() = runTest {
        val loginResponseJson = """
            {
                "success": true,
                "message": "Login successful.",
                "data": {
                    "tokens": {
                        "access_token": "mock_jwt_access_token_123",
                        "refresh_token": "mock_jwt_refresh_token_456",
                        "token_type": "Bearer",
                        "expires_in": 86400
                    },
                    "user": {
                        "id": 42,
                        "full_name": "Eleanor Vance",
                        "email": "eleanor.vance@smamove.com",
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
                .setBody(loginResponseJson)
        )

        val client = ApiClient.createOkHttpClient(
            tokenStorage,
            enableDebugLogging = false
        )
        val retrofit = ApiClient.createRetrofit(
            client,
            mockWebServer.url("/").toString()
        )
        val apiService = retrofit.create(ApiService::class.java)

        val response = apiService.login(
            LoginRequest("eleanor.vance@smamove.com", "Password@123")
        )

        assertTrue(response.success)
        assertEquals("Login successful.", response.message)
        assertNotNull(response.data)

        val data = response.data!!
        assertEquals("mock_jwt_access_token_123", data.tokens.accessToken)
        assertEquals("mock_jwt_access_token_123", data.resolvedAccessToken)
        assertEquals("mock_jwt_refresh_token_456", data.tokens.refreshToken)
        assertEquals("mock_jwt_refresh_token_456", data.resolvedRefreshToken)
        assertEquals(42, data.user.id)
        assertEquals("Eleanor Vance", data.user.fullName)
        assertEquals("patient", data.user.role)

        val recordedRequest = mockWebServer.takeRequest()
        assertEquals("/auth/login.php", recordedRequest.path)

        val bodyText = recordedRequest.body.readUtf8()
        assertTrue(bodyText.contains("\"email\":\"eleanor.vance@smamove.com\""))
        assertTrue(bodyText.contains("\"password\":\"Password@123\""))
    }

    @Test
    fun retrofit_login_actualBackendFormat_deserializesTopLevelTokens() = runTest {
        val actualBackendLoginJson = """
            {
                "success": true,
                "message": "Authentication successful.",
                "data": {
                    "token_type": "Bearer",
                    "access_token": "actual_backend_access_token_789",
                    "refresh_token": "actual_backend_refresh_token_012",
                    "expires_at": "2026-11-05 08:18:00",
                    "user": {
                        "id": 1,
                        "full_name": "Eleanor Vance",
                        "email": "eleanor.vance@smamove.com",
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
                .setBody(actualBackendLoginJson)
        )

        val client = ApiClient.createOkHttpClient(
            tokenStorage,
            enableDebugLogging = false
        )
        val retrofit = ApiClient.createRetrofit(
            client,
            mockWebServer.url("/").toString()
        )
        val apiService = retrofit.create(ApiService::class.java)

        val response = apiService.login(
            LoginRequest("eleanor.vance@smamove.com", "Password@123")
        )

        assertTrue(response.success)
        assertEquals("Authentication successful.", response.message)
        assertNotNull(response.data)

        val data = response.data!!
        assertEquals("actual_backend_access_token_789", data.resolvedAccessToken)
        assertEquals("actual_backend_refresh_token_012", data.resolvedRefreshToken)

        // Also verify the backward-compatible tokens getter.
        assertEquals("actual_backend_access_token_789", data.tokens.accessToken)
        assertEquals("actual_backend_refresh_token_012", data.tokens.refreshToken)

        assertEquals(1, data.user.id)
        assertEquals("Eleanor Vance", data.user.fullName)
        assertEquals("patient", data.user.role)
        assertTrue(data.user.isEmailVerified)
    }

    @Test
    fun retrofit_signup_actualBackendResponse_deserializesCorrectly() = runTest {
        val signupResponseJson = """
            {
                "success": true,
                "message": "Registration successful. Account created.",
                "data": {
                    "id": 10,
                    "full_name": "Dr. Eleanor Vance",
                    "email": "dr.vance@smamove.com",
                    "role": "professional",
                    "account_status": "active",
                    "email_verified": true,
                    "activation_notice": "Account created.",
                    "dev_verification_code": "123456"
                }
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setHeader("Content-Type", "application/json; charset=UTF-8")
                .setBody(signupResponseJson)
        )

        val client = ApiClient.createOkHttpClient(
            tokenStorage,
            enableDebugLogging = false
        )
        val retrofit = ApiClient.createRetrofit(
            client,
            mockWebServer.url("/").toString()
        )
        val apiService = retrofit.create(ApiService::class.java)

        val response = apiService.signup(
            SignupRequest(
                fullName = "Dr. Eleanor Vance",
                email = "dr.vance@smamove.com",
                password = "Password@123",
                role = "professional"
            )
        )

        assertTrue(response.success)
        assertEquals(
            "Registration successful. Account created.",
            response.message
        )
        assertNotNull(response.data)

        val user = response.data!!
        assertEquals(10, user.id)
        assertEquals("Dr. Eleanor Vance", user.fullName)
        assertEquals("dr.vance@smamove.com", user.email)
        assertEquals("professional", user.role)
        assertEquals("active", user.accountStatus)
        assertTrue(user.isEmailVerified)
        assertEquals(true, user.emailVerified)
        assertEquals("123456", user.devVerificationCode)
        assertNull(user.emailVerifiedAt)
    }

    @Test
    fun retrofit_logout_actualBackendResponse_withNullData_deserializesCorrectly() = runTest {
        val logoutResponseJson = """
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
                .setBody(logoutResponseJson)
        )

        val client = ApiClient.createOkHttpClient(
            tokenStorage,
            enableDebugLogging = false
        )
        val retrofit = ApiClient.createRetrofit(
            client,
            mockWebServer.url("/").toString()
        )
        val apiService = retrofit.create(ApiService::class.java)

        val response = apiService.logout()

        assertTrue(response.success)
        assertEquals(
            "Successfully logged out. Authentication token revoked.",
            response.message
        )
        assertNull(response.data)
    }

    @Test
    fun retrofit_login_invalidCredentials_returns401AndParsesError() {
        val invalidCredentialsJson = """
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
                .setBody(invalidCredentialsJson)
        )

        val client = ApiClient.createOkHttpClient(
            tokenStorage,
            enableDebugLogging = false
        )

        val request = Request.Builder()
            .url(mockWebServer.url("/sma-move-backend/api/auth/login.php"))
            .post("{}".toRequestBody("application/json".toMediaType()))
            .build()

        val response = client.newCall(request).execute()
        assertEquals(401, response.code)

        val bodyString = response.body?.string()
        val message = ApiErrorParser.extractMessage(bodyString)

        assertEquals("Invalid email or password.", message)
        response.close()
    }

    @Test
    fun retrofit_careTasks_deserializesNestedSteps() = runTest {
        val tasksResponseJson = """
            {
                "success": true,
                "message": "Care tasks retrieved.",
                "data": {
                    "date": "2026-11-04",
                    "summary": {
                        "total_tasks": 1,
                        "completed_tasks": 0,
                        "completion_percentage": 0
                    },
                    "tasks": [
                        {
                            "id": 1,
                            "patient_user_id": 42,
                            "title": "Morning BiPAP Protocol",
                            "description": "Respiratory ventilation check",
                            "category": "respiratory",
                            "duration_text": "20 mins",
                            "scheduled_time": "08:00:00",
                            "is_active": 1,
                            "is_completed": 0,
                            "steps": [
                                {
                                    "id": 101,
                                    "task_id": 1,
                                    "step_number": 1,
                                    "instruction": "Check mask seal and cushion alignment"
                                },
                                {
                                    "id": 102,
                                    "task_id": 1,
                                    "step_number": 2,
                                    "instruction": "Power on device and verify pressure settings"
                                }
                            ]
                        }
                    ]
                }
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json; charset=UTF-8")
                .setBody(tasksResponseJson)
        )

        val client = ApiClient.createOkHttpClient(
            tokenStorage,
            enableDebugLogging = false
        )
        val retrofit = ApiClient.createRetrofit(
            client,
            mockWebServer.url("/").toString()
        )
        val apiService = retrofit.create(ApiService::class.java)

        val response = apiService.getCareTasks(date = "2026-11-04")

        assertTrue(response.success)

        val carePlan = response.data
        assertNotNull(carePlan)
        val tasks = carePlan!!.tasks
        assertEquals(1, tasks.size)

        val task = tasks[0]
        assertEquals("Morning BiPAP Protocol", task.title)
        assertEquals("20 mins", task.durationText)
        assertEquals(2, task.steps.size)
        assertEquals(1, task.steps[0].stepNumber)
        assertEquals(
            "Check mask seal and cushion alignment",
            task.steps[0].instruction
        )
        assertEquals(2, task.steps[1].stepNumber)
    }

    @Test
    fun retrofit_moveTrack_startSession() = runTest {
        val startSessionJson = """
            {
                "success": true,
                "message": "MoveTrack session initialized.",
                "data": {
                    "session_uuid": "e838b0f1-4db5-4b0d-b4b6-a4c3756317b3",
                    "session_type": "Posture Guidance Evaluation",
                    "session_status": "in_progress",
                    "start_time": "2026-11-04 12:00:00",
                    "model_version": "on-device-v1.0",
                    "privacy_notice": "Camera processing happens on your device.",
                    "disclaimer": "MoveTrack is not a diagnostic tool."
                }
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setHeader("Content-Type", "application/json; charset=UTF-8")
                .setBody(startSessionJson)
        )

        val client = ApiClient.createOkHttpClient(
            tokenStorage,
            enableDebugLogging = false
        )
        val retrofit = ApiClient.createRetrofit(
            client,
            mockWebServer.url("/").toString()
        )
        val apiService = retrofit.create(ApiService::class.java)

        val response = apiService.startMoveTrackSession()

        assertTrue(response.success)

        val data = response.data
        assertNotNull(data)

        assertEquals(
            "e838b0f1-4db5-4b0d-b4b6-a4c3756317b3",
            data!!.sessionUuid
        )
        assertEquals("Posture Guidance Evaluation", data.sessionType)
        assertEquals("in_progress", data.sessionStatus)
        assertEquals("2026-11-04 12:00:00", data.startTime)
        assertEquals("on-device-v1.0", data.modelVersion)
        assertEquals(
            "Camera processing happens on your device.",
            data.privacyNotice
        )
        assertEquals(
            "MoveTrack is not a diagnostic tool.",
            data.disclaimer
        )
    }

    // =========================================================================
    // 5. TokenStorage Unit Tests
    // =========================================================================

    @Test
    fun tokenStorage_saveReadAndClear_operatesCorrectly() {
        assertFalse(tokenStorage.hasValidToken())
        assertNull(tokenStorage.getAccessToken())
        assertNull(tokenStorage.getRefreshToken())

        tokenStorage.saveTokens(
            "access_token_123",
            "refresh_token_456"
        )

        assertTrue(tokenStorage.hasValidToken())
        assertEquals("access_token_123", tokenStorage.getAccessToken())
        assertEquals("refresh_token_456", tokenStorage.getRefreshToken())

        tokenStorage.saveUserSession(
            userId = 7,
            email = "patient@test.com",
            role = "patient",
            fullName = "Alex Mercer"
        )

        assertEquals(7, tokenStorage.getUserId())
        assertEquals("patient@test.com", tokenStorage.getUserEmail())
        assertEquals("patient", tokenStorage.getUserRole())
        assertEquals("Alex Mercer", tokenStorage.getUserFullName())

        tokenStorage.clearTokens()

        assertFalse(tokenStorage.hasValidToken())
        assertNull(tokenStorage.getAccessToken())
        assertNull(tokenStorage.getRefreshToken())

        // User session info remains until clearSession() is called.
        assertEquals(7, tokenStorage.getUserId())

        tokenStorage.clearSession()

        assertNull(tokenStorage.getUserId())
        assertNull(tokenStorage.getUserEmail())
    }
}
