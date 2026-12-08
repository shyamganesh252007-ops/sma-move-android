package com.smamove.android.feature.avatar

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.media.ExifInterface
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.LinkedHashMap

/**
 * Synchronization state of a user's profile picture with the SMA-Move cloud backend.
 */
enum class AvatarSyncStatus {
    IDLE,
    SYNCED,
    UPLOADING,
    SAVED_LOCALLY_OFFLINE,
    SYNC_PENDING,
    UPLOAD_FAILED,
    CONFLICT
}

/**
 * Result representation for profile image file validation.
 */
sealed interface ImageValidationResult {
    data class Valid(val mimeType: String, val sizeBytes: Long) : ImageValidationResult
    data class FileTooLarge(val sizeBytes: Long, val maxAllowedBytes: Long) : ImageValidationResult
    data class UnsupportedFormat(val detectedMimeType: String?) : ImageValidationResult
    data class ReadError(val reason: String) : ImageValidationResult
}

/**
 * In-memory LRU cache ensuring role and account isolated caching of Bitmaps.
 */
class ProfilePictureMemoryCache(private val maxEntries: Int = 20) {
    private val map = object : LinkedHashMap<String, Bitmap>(maxEntries, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean {
            return size > maxEntries
        }
    }

    @Synchronized
    fun get(key: String): Bitmap? = map[key]

    @Synchronized
    fun put(key: String, bitmap: Bitmap) {
        map[key] = bitmap
    }

    @Synchronized
    fun remove(key: String): Bitmap? = map.remove(key)

    @Synchronized
    fun evictAll() {
        map.clear()
    }

    @Synchronized
    fun size(): Int = map.size

    @Synchronized
    fun containsKey(key: String): Boolean = map.containsKey(key)
}

/**
 * Secure, role-aware, on-device Profile Picture Storage Manager.
 *
 * Enforces strict account and role isolation:
 * - Patient, Caregiver, and Professional avatars are stored under dedicated filenames partitioned by userId and role.
 * - Enforces a strict 5 MB file size limit and whitelisted MIME types (JPEG, PNG, WebP).
 * - Crops and scales images into a square avatar format (max 512x512) before writing to volatile disk to conserve memory.
 * - In-memory LRU cache with deterministic composite keys ("${userId}_${role}").
 * - Does not store binary or image paths inside authentication token preferences.
 */
class ProfilePictureStorage(
    private val avatarsDir: File,
    private val memoryCache: ProfilePictureMemoryCache = ProfilePictureMemoryCache(MAX_CACHE_ENTRIES),
    private val sharedPreferences: SharedPreferences? = null
) {
    companion object {
        const val MAX_FILE_SIZE_BYTES: Long = 5 * 1024 * 1024L // 5 MB
        const val TARGET_AVATAR_DIMENSION: Int = 512 // 512x512 px
        const val AVATARS_DIR_NAME = "avatars"
        private const val MAX_CACHE_ENTRIES = 20

        private val sharedMemoryCache = ProfilePictureMemoryCache(MAX_CACHE_ENTRIES)

        val ALLOWED_MIME_TYPES = setOf(
            "image/jpeg",
            "image/jpg",
            "image/png",
            "image/webp"
        )

        /**
         * Factory method creating a storage instance backed by the application's internal filesDir
         * and Keystore-backed EncryptedSharedPreferences for revision and sync metadata.
         */
        @Volatile
        private var cachedInstance: ProfilePictureStorage? = null

        fun create(context: Context): ProfilePictureStorage {
            cachedInstance?.let { return it }
            return synchronized(this) {
                cachedInstance?.let { return@synchronized it }
                val appContext = context.applicationContext
                val dir = File(appContext.filesDir, AVATARS_DIR_NAME)
                if (!dir.exists()) {
                    dir.mkdirs()
                }
                val prefs = try {
                    val masterKey = MasterKey.Builder(appContext)
                        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                        .build()
                    EncryptedSharedPreferences.create(
                        appContext,
                        "sma_avatar_sync_encrypted_prefs",
                        masterKey,
                        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                    )
                } catch (e: Exception) {
                    try {
                        appContext.getSharedPreferences("sma_avatar_sync_prefs", Context.MODE_PRIVATE)
                    } catch (e2: Exception) {
                        null
                    }
                }
                ProfilePictureStorage(dir, sharedMemoryCache, sharedPreferences = prefs)
                    .also { cachedInstance = it }
            }
        }

        /**
         * Clears global in-memory avatar cache during user sign-out or account switch.
         */
        fun clearGlobalCache() {
            sharedMemoryCache.evictAll()
        }

        /**
         * Resolves safe isolated file naming pattern for a user and role.
         */
        fun resolveFileName(userId: Int, role: String): String {
            val safeRole = role.trim().lowercase().replace(Regex("[^a-z0-9_]"), "")
            return "avatar_user_${userId}_${safeRole}.png"
        }

        /**
         * Resolves composite cache key guaranteeing role and account isolation.
         */
        fun resolveCacheKey(userId: Int, role: String): String {
            val safeRole = role.trim().lowercase().replace(Regex("[^a-z0-9_]"), "")
            return "${userId}_${safeRole}"
        }

        /**
         * Extracts 1 or 2 uppercase initials from a full name for avatar fallback.
         */
        fun extractInitials(fullName: String?): String {
            if (fullName.isNullOrBlank()) return "U"
            val parts = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            return when {
                parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
                parts.isNotEmpty() -> "${parts[0].first().uppercaseChar()}"
                else -> "U"
            }
        }

        /**
         * Validates image format and byte size metadata against CalmCare safety limits.
         */
        fun validateMetadata(mimeType: String?, sizeBytes: Long): ImageValidationResult {
            if (sizeBytes <= 0) {
                return ImageValidationResult.ReadError("Selected image file is empty.")
            }
            if (sizeBytes > MAX_FILE_SIZE_BYTES) {
                return ImageValidationResult.FileTooLarge(sizeBytes, MAX_FILE_SIZE_BYTES)
            }
            val normalizedMime = mimeType?.lowercase()?.trim()
            if (normalizedMime == null || !ALLOWED_MIME_TYPES.contains(normalizedMime)) {
                return ImageValidationResult.UnsupportedFormat(normalizedMime)
            }
            return ImageValidationResult.Valid(normalizedMime, sizeBytes)
        }
    }

    /**
     * Inspects and validates an image Uri from SAF or Photo Picker before processing.
     */
    fun validateImageUri(context: Context, uri: Uri): ImageValidationResult {
        val contentResolver = context.contentResolver
        val mimeType = contentResolver.getType(uri)?.lowercase()

        // 1. Check MIME type if available from resolver
        if (mimeType != null && !ALLOWED_MIME_TYPES.contains(mimeType)) {
            return ImageValidationResult.UnsupportedFormat(mimeType)
        }

        // 2. Measure actual byte stream size to avoid spoofed headers
        var byteCount = 0L
        try {
            contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArray(8192)
                var read: Int
                while (stream.read(buffer).also { read = it } != -1) {
                    byteCount += read
                    if (byteCount > MAX_FILE_SIZE_BYTES) {
                        return ImageValidationResult.FileTooLarge(byteCount, MAX_FILE_SIZE_BYTES)
                    }
                }
            } ?: return ImageValidationResult.ReadError("Unable to open image stream.")
        } catch (e: Exception) {
            return ImageValidationResult.ReadError(e.message ?: "Failed reading image stream.")
        }

        // 3. Inspect image bounds with BitmapFactory.Options to verify decodable image content
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }
            if (options.outWidth <= 0 || options.outHeight <= 0) {
                return ImageValidationResult.UnsupportedFormat(options.outMimeType)
            }
            val resolvedMime = options.outMimeType?.lowercase() ?: mimeType
            if (resolvedMime != null && !ALLOWED_MIME_TYPES.contains(resolvedMime)) {
                return ImageValidationResult.UnsupportedFormat(resolvedMime)
            }
            return ImageValidationResult.Valid(resolvedMime ?: "image/png", byteCount)
        } catch (e: Exception) {
            return ImageValidationResult.ReadError("Corrupt image content: ${e.message}")
        }
    }

    /**
     * Decodes, auto-rotates via EXIF, center-crops into a 1:1 square, and scales to target avatar size.
     */
    fun decodeAndCropSquare(context: Context, uri: Uri): Result<Bitmap> {
        val validation = validateImageUri(context, uri)
        if (validation !is ImageValidationResult.Valid) {
            val errorMsg = when (validation) {
                is ImageValidationResult.FileTooLarge ->
                    "Image exceeds 5 MB limit (${String.format("%.1f", validation.sizeBytes / (1024.0 * 1024.0))} MB)."
                is ImageValidationResult.UnsupportedFormat ->
                    "Unsupported image format (${validation.detectedMimeType ?: "unknown"}). Allowed: JPG, PNG, WebP."
                is ImageValidationResult.ReadError -> validation.reason
                is ImageValidationResult.Valid -> ""
            }
            return Result.failure(IllegalArgumentException(errorMsg))
        }

        val contentResolver = context.contentResolver

        // Calculate sample size to avoid OOM
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }

        var sampleSize = 1
        var halfWidth = boundsOptions.outWidth / 2
        var halfHeight = boundsOptions.outHeight / 2
        while (halfWidth / sampleSize >= TARGET_AVATAR_DIMENSION && halfHeight / sampleSize >= TARGET_AVATAR_DIMENSION) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val rawBitmap = contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return Result.failure(IllegalStateException("Failed decoding image bitmap."))

        // Inspect EXIF orientation
        val orientation = try {
            contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (e: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        }

        val rotatedBitmap = if (!matrix.isIdentity) {
            val rotated = Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
            if (rotated != rawBitmap) rawBitmap.recycle()
            rotated
        } else {
            rawBitmap
        }

        // Center crop to 1:1 aspect ratio
        val minDim = minOf(rotatedBitmap.width, rotatedBitmap.height)
        val cropX = (rotatedBitmap.width - minDim) / 2
        val cropY = (rotatedBitmap.height - minDim) / 2

        val squareBitmap = Bitmap.createBitmap(rotatedBitmap, cropX, cropY, minDim, minDim)
        if (squareBitmap != rotatedBitmap) {
            rotatedBitmap.recycle()
        }

        // Scale to standard dimension
        val finalAvatar = if (minDim > TARGET_AVATAR_DIMENSION) {
            val scaled = Bitmap.createScaledBitmap(squareBitmap, TARGET_AVATAR_DIMENSION, TARGET_AVATAR_DIMENSION, true)
            if (scaled != squareBitmap) squareBitmap.recycle()
            scaled
        } else {
            squareBitmap
        }

        return Result.success(finalAvatar)
    }

    /**
     * Saves the cropped avatar bitmap to private internal storage and caches it in memory.
     */
    fun saveAvatar(userId: Int, role: String, bitmap: Bitmap): Result<File> {
        return try {
            if (!avatarsDir.exists()) {
                avatarsDir.mkdirs()
            }
            val fileName = resolveFileName(userId, role)
            val targetFile = File(avatarsDir, fileName)

            FileOutputStream(targetFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
            }

            // Update in-memory cache
            val cacheKey = resolveCacheKey(userId, role)
            memoryCache.put(cacheKey, bitmap)

            Result.success(targetFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Retrieves the file handle for a user's avatar if it exists on disk.
     */
    fun getAvatarFile(userId: Int, role: String): File? {
        val fileName = resolveFileName(userId, role)
        val file = File(avatarsDir, fileName)
        return if (file.exists() && file.length() > 0) file else null
    }

    /**
     * Checks if a profile picture exists on disk for this account and role.
     */
    fun hasAvatar(userId: Int, role: String): Boolean {
        return getAvatarFile(userId, role) != null
    }

    /**
     * Retrieves the avatar bitmap, checking memory cache first before disk decode.
     */
    fun getAvatarBitmap(userId: Int, role: String): Bitmap? {
        val cacheKey = resolveCacheKey(userId, role)
        memoryCache.get(cacheKey)?.let { return it }

        val file = getAvatarFile(userId, role) ?: return null
        return try {
            val bitmap = BitmapFactory.decodeFile(file.absolutePath)
            if (bitmap != null) {
                memoryCache.put(cacheKey, bitmap)
            }
            bitmap
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Saves raw avatar image bytes downloaded from cloud storage.
     */
    fun saveAvatarBytes(userId: Int, role: String, bytes: ByteArray): Result<File> {
        return try {
            if (!avatarsDir.exists()) {
                avatarsDir.mkdirs()
            }
            val fileName = resolveFileName(userId, role)
            val targetFile = File(avatarsDir, fileName)

            FileOutputStream(targetFile).use { out ->
                out.write(bytes)
                out.flush()
            }

            val bitmap = BitmapFactory.decodeFile(targetFile.absolutePath)
            if (bitmap != null) {
                val cacheKey = resolveCacheKey(userId, role)
                memoryCache.put(cacheKey, bitmap)
            }

            Result.success(targetFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Retrieves persisted synchronization status for this user and role.
     */
    fun getSyncStatus(userId: Int, role: String): AvatarSyncStatus {
        val key = "status_${resolveCacheKey(userId, role)}"
        val raw = sharedPreferences?.getString(key, null)
            ?: return if (hasAvatar(userId, role)) AvatarSyncStatus.SYNCED else AvatarSyncStatus.IDLE
        return try {
            AvatarSyncStatus.valueOf(raw)
        } catch (e: Exception) {
            AvatarSyncStatus.IDLE
        }
    }

    /**
     * Persists synchronization status and optional error message.
     */
    fun setSyncStatus(userId: Int, role: String, status: AvatarSyncStatus, errorMessage: String? = null) {
        val cacheKey = resolveCacheKey(userId, role)
        sharedPreferences?.edit()?.apply {
            putString("status_$cacheKey", status.name)
            putLong("updated_$cacheKey", System.currentTimeMillis())
            if (errorMessage != null) {
                putString("error_$cacheKey", errorMessage)
            } else {
                remove("error_$cacheKey")
            }
            apply()
        }
    }

    /**
     * Retrieves last recorded synchronization error message if any.
     */
    fun getSyncErrorMessage(userId: Int, role: String): String? {
        val key = "error_${resolveCacheKey(userId, role)}"
        return sharedPreferences?.getString(key, null)
    }

    /**
     * Retrieves the server revision counter stored for this user and role.
     */
    fun getServerRevision(userId: Int, role: String): Int {
        val key = "revision_${resolveCacheKey(userId, role)}"
        return sharedPreferences?.getInt(key, 0) ?: 0
    }

    /**
     * Persists the server revision counter for this user and role.
     */
    fun setServerRevision(userId: Int, role: String, revision: Int?) {
        val key = "revision_${resolveCacheKey(userId, role)}"
        val rev = revision ?: 0
        sharedPreferences?.edit()?.putInt(key, rev)?.apply()
    }

    /**
     * Checks if this account has changes pending cloud synchronization.
     */
    fun isPendingSync(userId: Int, role: String): Boolean {
        val status = getSyncStatus(userId, role)
        return status == AvatarSyncStatus.SYNC_PENDING ||
                status == AvatarSyncStatus.SAVED_LOCALLY_OFFLINE ||
                status == AvatarSyncStatus.UPLOAD_FAILED
    }

    /**
     * Removes the profile picture from disk and purges it from memory cache.
     */
    fun removeAvatar(userId: Int, role: String): Boolean {
        val cacheKey = resolveCacheKey(userId, role)
        memoryCache.remove(cacheKey)

        val file = getAvatarFile(userId, role) ?: return true
        return file.delete()
    }

    /**
     * Purges all in-memory bitmaps. Called during user sign-out.
     */
    fun clearMemoryCache() {
        memoryCache.evictAll()
    }

    /**
     * Checks if avatar is currently held in memory cache.
     */
    fun hasMemoryCache(userId: Int, role: String): Boolean {
        val cacheKey = resolveCacheKey(userId, role)
        return memoryCache.containsKey(cacheKey)
    }
}
