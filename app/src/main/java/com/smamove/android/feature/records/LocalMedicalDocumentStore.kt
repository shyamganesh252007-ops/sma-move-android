package com.smamove.android.feature.records

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.smamove.android.core.network.dto.MedicalDocumentDto
import com.smamove.android.core.security.TokenStorage
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream

@Serializable
data class LocalMedicalDocumentEntry(
    val documentId: String,
    val patientId: Int,
    val localFilePath: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val savedAtEpochMs: Long
)

sealed interface LocalDocumentSaveResult {
    data class Success(val entry: LocalMedicalDocumentEntry) : LocalDocumentSaveResult
    data class Error(val message: String) : LocalDocumentSaveResult
}

/**
 * Patient-isolated persistent local storage for scanned/selected medical documents.
 *
 * Files are copied into app-private `filesDir/medical_documents/patient_<id>/` ONLY after
 * explicit patient confirmation and backend metadata creation, and are never claimed to be
 * cloud-backed.
 */
class LocalMedicalDocumentStore(
    context: Context,
    private val tokenStorage: TokenStorage,
    private val securePreferences: SharedPreferences
) {
    private val appContext = context.applicationContext
    private val json = Json { ignoreUnknownKeys = true }

    private fun currentPatientId(): Int? = tokenStorage.getUserId()?.takeIf { it > 0 }

    private fun prefsKeyForPatient(patientId: Int): String = "local_medical_docs_patient_$patientId"

    private fun patientDirectory(patientId: Int): File =
        File(appContext.filesDir, "medical_documents/patient_$patientId")

    @Synchronized
    fun saveDocumentCopy(
        document: MedicalDocumentDto,
        sourceUri: Uri
    ): LocalDocumentSaveResult {
        val patientId = currentPatientId()
            ?: return LocalDocumentSaveResult.Error("No authenticated patient session.")

        if (document.patientId > 0 && document.patientId != patientId) {
            return LocalDocumentSaveResult.Error("Patient session mismatch while saving local document.")
        }

        val targetDir = patientDirectory(patientId)
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            return LocalDocumentSaveResult.Error("Unable to create app-private storage directory.")
        }

        val safeDocId = document.id.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "doc" }
        val ext = resolveExtension(document.mimeType, document.fileName)
        val tempFile = File(targetDir, "doc_${safeDocId}_${System.currentTimeMillis()}.$ext.tmp")
        val finalFile = File(targetDir, "doc_${safeDocId}.$ext")

        return try {
            val input = appContext.contentResolver.openInputStream(sourceUri)
                ?: return LocalDocumentSaveResult.Error("Original document could not be read for local saving.")

            var totalBytes = 0L
            input.use { inStream ->
                FileOutputStream(tempFile).use { outStream ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = inStream.read(buffer)
                        if (read <= 0) break
                        outStream.write(buffer, 0, read)
                        totalBytes += read
                    }
                    outStream.fd.sync()
                }
            }

            if (totalBytes <= 0L || !tempFile.exists() || tempFile.length() <= 0L) {
                tempFile.delete()
                return LocalDocumentSaveResult.Error("Copied document was empty.")
            }

            if (finalFile.exists()) {
                finalFile.delete()
            }
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            val entry = LocalMedicalDocumentEntry(
                documentId = document.id,
                patientId = patientId,
                localFilePath = finalFile.absolutePath,
                fileName = document.fileName,
                mimeType = document.mimeType,
                sizeBytes = totalBytes,
                savedAtEpochMs = System.currentTimeMillis()
            )

            val entries = loadEntriesMap(patientId).toMutableMap()
            entries[document.id] = entry
            saveEntriesMap(patientId, entries)

            LocalDocumentSaveResult.Success(entry)
        } catch (t: Throwable) {
            tempFile.delete()
            LocalDocumentSaveResult.Error(
                t.localizedMessage ?: "Failed to save scanned document locally."
            )
        }
    }

    @Synchronized
    fun getLocalDocument(documentId: String): LocalMedicalDocumentEntry? {
        val patientId = currentPatientId() ?: return null
        val entries = loadEntriesMap(patientId)
        val entry = entries[documentId] ?: return null
        val file = File(entry.localFilePath)
        val expectedParent = patientDirectory(patientId).canonicalPath
        val actualPath = runCatching { file.canonicalPath }.getOrNull() ?: return null

        if (!actualPath.startsWith(expectedParent) || !file.exists() || file.length() <= 0L) {
            val updated = entries.toMutableMap().apply { remove(documentId) }
            saveEntriesMap(patientId, updated)
            return null
        }
        return entry
    }

    @Synchronized
    fun getLocalDocumentIds(): Set<String> {
        val patientId = currentPatientId() ?: return emptySet()
        val entries = loadEntriesMap(patientId)
        val validIds = mutableSetOf<String>()
        var modified = false
        val cleaned = entries.toMutableMap()

        for ((docId, entry) in entries) {
            val file = File(entry.localFilePath)
            if (file.exists() && file.length() > 0L) {
                validIds.add(docId)
            } else {
                cleaned.remove(docId)
                modified = true
            }
        }
        if (modified) {
            saveEntriesMap(patientId, cleaned)
        }
        return validIds
    }

    @Synchronized
    fun deleteLocalDocument(documentId: String) {
        val patientId = currentPatientId() ?: return
        val entries = loadEntriesMap(patientId).toMutableMap()
        val entry = entries.remove(documentId) ?: return
        saveEntriesMap(patientId, entries)

        val file = File(entry.localFilePath)
        val expectedParent = patientDirectory(patientId).canonicalPath
        val actualPath = runCatching { file.canonicalPath }.getOrNull()
        if (actualPath != null && actualPath.startsWith(expectedParent) && file.exists()) {
            file.delete()
        }
    }

    private fun loadEntriesMap(patientId: Int): Map<String, LocalMedicalDocumentEntry> {
        val raw = securePreferences.getString(prefsKeyForPatient(patientId), null) ?: return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, LocalMedicalDocumentEntry>>(raw)
        }.getOrDefault(emptyMap())
    }

    private fun saveEntriesMap(patientId: Int, entries: Map<String, LocalMedicalDocumentEntry>) {
        val encoded = json.encodeToString(entries)
        securePreferences.edit().putString(prefsKeyForPatient(patientId), encoded).apply()
    }

    private fun resolveExtension(mimeType: String, fileName: String): String {
        val fromName = fileName.substringAfterLast('.', "").lowercase().trim()
        if (fromName in setOf("jpg", "jpeg", "png", "pdf")) return fromName
        return when (mimeType.lowercase().trim()) {
            "application/pdf" -> "pdf"
            "image/png" -> "png"
            else -> "jpg"
        }
    }
}
