package com.smamove.android.core.network

import com.smamove.android.BuildConfig
import com.smamove.android.core.security.TokenStorage
import com.smamove.android.navigation.SessionExpiryHandler
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Factory and builder for OkHttpClient and Retrofit instances.
 *
 * Configured with:
 * - 15-second connect, read, and write timeouts.
 * - Kotlinx Serialization JSON converter with lenient parsing.
 * - AuthInterceptor for Bearer token injection and 401 session expiration handling.
 * - Redacted HTTP logging: sensitive tokens and passwords are never logged.
 */
object ApiClient {

    private const val TIMEOUT_SECONDS = 15L
    private val JSON_MEDIA_TYPE = "application/json; charset=UTF-8".toMediaType()

    val jsonConfiguration = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        coerceInputValues = true
    }

    /**
     * Creates a configured OkHttpClient instance.
     */
    fun createOkHttpClient(
        tokenStorage: TokenStorage,
        onSessionExpired: (() -> Unit)? = null,
        enableDebugLogging: Boolean = BuildConfig.DEBUG,
        customLogger: ((String) -> Unit)? = null
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(
                AuthInterceptor(
                    tokenStorage = tokenStorage,
                    onSessionExpiredWithEpoch = { epoch ->
                        SessionExpiryHandler.notifySessionExpired(epoch)
                        onSessionExpired?.invoke()
                    }
                )
            )

        if (enableDebugLogging) {
            val loggingInterceptor = HttpLoggingInterceptor { message ->
                // Ensure sensitive tokens or password patterns are redacted in logs
                val sanitized = message
                    .replace(Regex("Bearer [a-zA-Z0-9_-]+"), "Bearer [REDACTED]")
                    .replace(Regex("\"password\"\\s*:\\s*\"[^\"]+\""), "\"password\":\"[REDACTED]\"")
                if (customLogger != null) {
                    customLogger(sanitized)
                } else {
                    try {
                        android.util.Log.d("SMA-Move-Http", sanitized)
                    } catch (_: Throwable) {
                        // Fallback when running in pure JVM unit tests without android.util.Log mock
                    }
                }
            }.apply {
                level = HttpLoggingInterceptor.Level.HEADERS
            }
            builder.addInterceptor(loggingInterceptor)
        }

        return builder.build()
    }

    /**
     * Creates a configured Retrofit instance pointing to ApiConfig.getBaseUrl().
     */
    fun createRetrofit(
        okHttpClient: OkHttpClient,
        baseUrl: String = ApiConfig.getBaseUrl()
    ): Retrofit {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(jsonConfiguration.asConverterFactory(JSON_MEDIA_TYPE))
            .build()
    }
}
