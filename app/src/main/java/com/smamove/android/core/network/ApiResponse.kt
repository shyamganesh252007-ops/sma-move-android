package com.smamove.android.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Standard backend response envelope.
 *
 * All PHP API endpoints return this structured JSON format:
 * {
 *   "success": true|false,
 *   "message": "Human readable status description",
 *   "data": { ... } | null
 * }
 */
@Serializable
data class ApiResponse<T>(
    @SerialName("success") val success: Boolean,
    @SerialName("message") val message: String = "",
    @SerialName("data") val data: T? = null
)
