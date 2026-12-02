package com.smamove.android.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Structured response payload from GET /api/health.php.
 */
@Serializable
data class HealthCheckData(
    @SerialName("status") val status: String = "operational",
    @SerialName("api_name") val apiName: String = "",
    @SerialName("environment") val environment: String = "",
    @SerialName("timestamp") val timestamp: String = "",
    @SerialName("database") val database: DatabaseHealthData? = null
)

@Serializable
data class DatabaseHealthData(
    @SerialName("connected") val connected: Boolean = false,
    @SerialName("database") val database: String = "",
    @SerialName("user") val user: String = ""
)
