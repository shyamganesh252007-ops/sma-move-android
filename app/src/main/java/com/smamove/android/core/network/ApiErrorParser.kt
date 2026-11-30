package com.smamove.android.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import retrofit2.Response
import java.io.IOException

/**
 * Utility for extracting structured error messages from Retrofit and OkHttp error bodies.
 */
object ApiErrorParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Serializable
    private data class ErrorEnvelope(
        @SerialName("success") val success: Boolean = false,
        @SerialName("message") val message: String = "",
        @SerialName("errors") val errors: JsonElement? = null,
        @SerialName("data") val data: JsonElement? = null
    )

    /**
     * Parses an error response body from a Retrofit Response object.
     */
    fun parseError(response: Response<*>): NetworkResult.Error {
        val statusCode = response.code()
        val errorBody = response.errorBody()?.string()

        val parsedMessage = extractMessage(errorBody) ?: getDefaultMessage(statusCode)

        return NetworkResult.Error(
            message = parsedMessage,
            statusCode = statusCode
        )
    }

    /**
     * Maps Throwables (network disconnection, timeouts, JSON parsing errors) to NetworkResult.Error.
     */
    fun parseThrowable(throwable: Throwable): NetworkResult.Error {
        val message = when (throwable) {
            is java.net.ConnectException, is java.net.UnknownHostException ->
                "Unable to connect to SMA-Move server. Please check your internet connection."
            is java.net.SocketTimeoutException ->
                "Connection timed out. The server took too long to respond."
            is IOException ->
                "Network communication error: ${throwable.message ?: "Connection failure"}"
            is kotlinx.serialization.SerializationException ->
                "Failed to parse server response. Data structure may be incompatible."
            else ->
                throwable.message ?: "An unexpected error occurred."
        }

        return NetworkResult.Error(
            message = message,
            throwable = throwable
        )
    }

    fun extractMessage(errorJson: String?): String? {
        if (errorJson.isNullOrBlank()) return null
        return try {
            val envelope = json.decodeFromString<ErrorEnvelope>(errorJson)
            val formattedErrors = formatErrors(envelope.errors)
            when {
                !formattedErrors.isNullOrBlank() -> {
                    if (envelope.message.isNotBlank()) {
                        "${envelope.message} ($formattedErrors)"
                    } else {
                        formattedErrors
                    }
                }
                envelope.message.isNotBlank() -> envelope.message
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun formatErrors(errorsElement: JsonElement?): String? {
        if (errorsElement == null) return null
        return when (errorsElement) {
            is JsonObject -> {
                val list = mutableListOf<String>()
                for ((key, value) in errorsElement) {
                    when (value) {
                        is JsonArray -> {
                            val messages = value.mapNotNull {
                                (it as? JsonPrimitive)?.contentOrNull
                            }.filter { it.isNotBlank() }
                            if (messages.isNotEmpty()) {
                                list.add("$key: ${messages.joinToString(", ")}")
                            }
                        }
                        is JsonPrimitive -> {
                            val content = value.contentOrNull
                            if (!content.isNullOrBlank()) {
                                list.add("$key: $content")
                            }
                        }
                        else -> Unit
                    }
                }
                if (list.isNotEmpty()) list.joinToString("; ") else null
            }
            is JsonArray -> {
                val messages = errorsElement.mapNotNull {
                    (it as? JsonPrimitive)?.contentOrNull
                }.filter { it.isNotBlank() }
                if (messages.isNotEmpty()) messages.joinToString("; ") else null
            }
            is JsonPrimitive -> {
                errorsElement.contentOrNull
            }
        }
    }

    fun getDefaultMessage(code: Int): String = when (code) {
        400 -> "Bad request. Please verify your submission."
        401 -> "Session expired or authentication failed. Please sign in again."
        403 -> "Access denied. You do not have permission for this resource."
        404 -> "Requested clinical resource not found."
        409 -> "Conflict: Record has been modified by another process."
        422 -> "Validation failed. Please check the submitted fields."
        500, 502, 503 -> "SMA-Move backend service error. Please try again later."
        else -> "Server returned HTTP status $code."
    }
}
