package com.smamove.android.feature.records

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns

/**
 * Representation of a validated user-selected file from the Storage Access Framework.
 */
data class SelectedDocumentFile(
    val uri: Uri? = null,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long
) {
    val formattedSize: String
        get() {
            val kb = sizeBytes / 1024.0
            val mb = kb / 1024.0
            return if (mb >= 1.0) {
                "%.1f MB".format(mb)
            } else {
                "%.0f KB".format(kb)
            }
        }
}

sealed interface DocumentValidationResult {
    data class Success(val file: SelectedDocumentFile) : DocumentValidationResult
    data class Failure(val reason: String) : DocumentValidationResult
}

/**
 * Validates document files selected through Android's Storage Access Framework.
 * Enforces file format constraints, MIME matching, and size limits without requiring
 * broad external storage permissions.
 */
object DocumentFileValidator {

    const val MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L // 10 MB

    val ALLOWED_MIME_TYPES = setOf(
        "application/pdf",
        "image/jpeg",
        "image/jpg",
        "image/png"
    )

    val ALLOWED_EXTENSIONS = setOf(
        "pdf",
        "jpg",
        "jpeg",
        "png"
    )

    /**
     * Inspects a [Uri] selected via [android.content.Intent.ACTION_OPEN_DOCUMENT],
     * querying its [OpenableColumns] to securely validate metadata before reading.
     */
    fun validateSelectedUri(context: Context, uri: Uri): DocumentValidationResult {
        return try {
            val contentResolver = context.contentResolver
            val detectedMimeType = contentResolver.getType(uri)?.lowercase()?.trim()

            var fileName = "document"
            var fileSize = -1L

            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1) {
                        fileName = cursor.getString(nameIndex) ?: "document"
                    }
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex != -1 && !cursor.isNull(sizeIndex)) {
                        fileSize = cursor.getLong(sizeIndex)
                    }
                }
            }

            // Fallback for file size if cursor did not return it
            if (fileSize < 0) {
                contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    fileSize = pfd.statSize
                }
            }

            validateMetadata(
                uri = uri,
                fileName = fileName,
                mimeType = detectedMimeType,
                sizeBytes = fileSize
            )
        } catch (_: Exception) {
            DocumentValidationResult.Failure(
                "Unable to read the selected file. Please verify device permissions and try again."
            )
        }
    }

    /**
     * Pure validation logic decoupled from Android ContentResolver for direct unit testing.
     */
    fun validateMetadata(
        uri: Uri? = null,
        fileName: String,
        mimeType: String?,
        sizeBytes: Long
    ): DocumentValidationResult {
        if (sizeBytes <= 0) {
            return DocumentValidationResult.Failure(
                "The selected file appears to be empty or unreadable."
            )
        }

        if (sizeBytes > MAX_FILE_SIZE_BYTES) {
            val sizeMb = sizeBytes / (1024.0 * 1024.0)
            return DocumentValidationResult.Failure(
                "File size (%.1f MB) exceeds the maximum allowed limit of 10 MB.".format(sizeMb)
            )
        }

        val extension = fileName.substringAfterLast('.', "").lowercase().trim()
        if (extension.isEmpty() || extension !in ALLOWED_EXTENSIONS) {
            return DocumentValidationResult.Failure(
                "Unsupported file format (.$extension). Allowed formats are PDF, JPEG, and PNG."
            )
        }

        val effectiveMime = mimeType ?: resolveMimeFromExtension(extension)
        if (effectiveMime !in ALLOWED_MIME_TYPES) {
            return DocumentValidationResult.Failure(
                "Unsupported file type ($effectiveMime). Only PDF, JPEG, and PNG medical records are accepted."
            )
        }

        return DocumentValidationResult.Success(
            SelectedDocumentFile(
                uri = uri,
                fileName = fileName,
                mimeType = effectiveMime,
                sizeBytes = sizeBytes
            )
        )
    }

    private fun resolveMimeFromExtension(extension: String): String {
        return when (extension) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            else -> "application/octet-stream"
        }
    }
}
