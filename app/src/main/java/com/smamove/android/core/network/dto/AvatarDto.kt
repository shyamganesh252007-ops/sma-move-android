package com.smamove.android.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Metadata representation of a user's cloud-synchronized profile picture.
 *
 * Returned by GET /api/profile/avatar.php and POST /api/profile/avatar.php.
 */
@Serializable
data class AvatarMetadataDto(
    @SerialName("user_id") val userId: Int = 0,
    @SerialName("role") val role: String = "",
    @SerialName("has_avatar") val hasAvatar: Boolean = false,
    @SerialName("revision") val revision: Int = 0,
    @SerialName("mime_type") val mimeType: String? = null,
    @SerialName("file_size") val fileSize: Long = 0L,
    @SerialName("width") val width: Int = 0,
    @SerialName("height") val height: Int = 0,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null
)

/**
 * Structured response payload returned when an upload conflict occurs (HTTP 409).
 */
@Serializable
data class AvatarConflictDataDto(
    @SerialName("conflict") val conflict: Boolean = true,
    @SerialName("server_revision") val serverRevision: Int = 0,
    @SerialName("client_expected_revision") val clientExpectedRevision: Int = 0,
    @SerialName("avatar_url") val avatarUrl: String? = null
)
