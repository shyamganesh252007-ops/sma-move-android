package com.smamove.android.feature.avatar

import com.smamove.android.core.network.ApiErrorParser
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.core.network.dto.AvatarMetadataDto
import com.smamove.android.feature.auth.AuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.HttpException
import java.io.File

/**
 * Production Repository coordinating authenticated profile picture cloud operations
 * with the SMA-Move PHP backend:
 * - Metadata queries (GET /api/profile/avatar.php)
 * - Multipart image upload (POST /api/profile/avatar.php)
 * - Remote avatar deletion (DELETE /api/profile/avatar.php)
 * - Authenticated binary image stream download (GET /api/profile/avatar.php?raw=1)
 */
class AvatarRepository(
    private val apiService: ApiService
) {
    /**
     * Secondary constructor resolving default ApiService singleton from AuthRepository.
     */
    constructor() : this(
        apiService = AuthRepository.getDefaultApiService()
            ?: throw IllegalStateException("AuthRepository must be initialized before creating AvatarRepository.")
    )

    /**
     * Retrieve avatar metadata for the authenticated user or an authorized target.
     */
    suspend fun getAvatarMetadata(targetUserId: Int? = null): NetworkResult<AvatarMetadataDto> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getAvatarMetadata(targetUserId)
                if (response.success && response.data != null) {
                    NetworkResult.Success(response.data, response.message)
                } else {
                    NetworkResult.Error(response.message.ifBlank { "Failed to retrieve avatar metadata." })
                }
            } catch (e: HttpException) {
                val parsed = e.response()?.let { ApiErrorParser.parseError(it) }
                NetworkResult.Error(
                    message = parsed?.message ?: ApiErrorParser.getDefaultMessage(e.code()),
                    statusCode = e.code(),
                    throwable = e
                )
            } catch (t: Throwable) {
                ApiErrorParser.parseThrowable(t)
            }
        }
    }

    /**
     * Upload cropped avatar file to cloud storage via multipart/form-data.
     * Supports optimistic concurrency via expectedRevision and force overwrite.
     */
    suspend fun uploadAvatar(
        imageFile: File,
        mimeType: String = "image/png",
        expectedRevision: Int? = null,
        force: Boolean = false
    ): NetworkResult<AvatarMetadataDto> {
        return withContext(Dispatchers.IO) {
            try {
                val requestBody = imageFile.asRequestBody(mimeType.toMediaTypeOrNull())
                val part = MultipartBody.Part.createFormData("avatar", imageFile.name, requestBody)
                val forceParam = if (force) 1 else null
                val response = apiService.uploadAvatar(part, expectedRevision, forceParam)
                if (response.success && response.data != null) {
                    NetworkResult.Success(response.data, response.message)
                } else {
                    NetworkResult.Error(response.message.ifBlank { "Avatar upload failed." })
                }
            } catch (e: HttpException) {
                val parsed = e.response()?.let { ApiErrorParser.parseError(it) }
                NetworkResult.Error(
                    message = parsed?.message ?: ApiErrorParser.getDefaultMessage(e.code()),
                    statusCode = e.code(),
                    throwable = e
                )
            } catch (t: Throwable) {
                ApiErrorParser.parseThrowable(t)
            }
        }
    }

    /**
     * Remove authenticated user's avatar from cloud storage.
     */
    suspend fun deleteAvatar(): NetworkResult<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.deleteAvatar()
                if (response.success) {
                    NetworkResult.Success(Unit, response.message)
                } else {
                    NetworkResult.Error(response.message.ifBlank { "Avatar deletion failed." })
                }
            } catch (e: HttpException) {
                val parsed = e.response()?.let { ApiErrorParser.parseError(it) }
                NetworkResult.Error(
                    message = parsed?.message ?: ApiErrorParser.getDefaultMessage(e.code()),
                    statusCode = e.code(),
                    throwable = e
                )
            } catch (t: Throwable) {
                ApiErrorParser.parseThrowable(t)
            }
        }
    }

    /**
     * Download binary raw avatar image bytes from authenticated streaming endpoint.
     */
    suspend fun downloadAvatarImage(targetUserId: Int? = null): NetworkResult<ByteArray> {
        return withContext(Dispatchers.IO) {
            try {
                val responseBody = apiService.downloadAvatarImage(raw = 1, targetUserId = targetUserId)
                val bytes = responseBody.byteStream().use { it.readBytes() }
                if (bytes.isNotEmpty()) {
                    NetworkResult.Success(bytes, "Avatar image downloaded.")
                } else {
                    NetworkResult.Error("Downloaded avatar image is empty.")
                }
            } catch (e: HttpException) {
                val parsed = e.response()?.let { ApiErrorParser.parseError(it) }
                NetworkResult.Error(
                    message = parsed?.message ?: ApiErrorParser.getDefaultMessage(e.code()),
                    statusCode = e.code(),
                    throwable = e
                )
            } catch (t: Throwable) {
                ApiErrorParser.parseThrowable(t)
            }
        }
    }
}
