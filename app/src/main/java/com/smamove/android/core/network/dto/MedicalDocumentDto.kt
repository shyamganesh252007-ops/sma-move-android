package com.smamove.android.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Standard categories for categorizing patient medical records and clinical files.
 */
enum class DocumentCategory(val id: String, val displayName: String) {
    PRESCRIPTIONS("prescriptions", "Prescriptions"),
    LAB_REPORTS("lab_reports", "Laboratory Reports"),
    CLINICAL_REPORTS("clinical_reports", "Clinical Reports"),
    DISCHARGE_SUMMARIES("discharge_summaries", "Discharge Summaries"),
    IMAGING_REPORTS("imaging_reports", "Imaging Reports"),
    OTHER("other", "Other Documents");

    companion object {
        fun fromId(id: String?): DocumentCategory {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: OTHER
        }
    }
}

/**
 * Authoritative medical document data transfer object.
 */
@Serializable
data class MedicalDocumentDto(
    @SerialName("id") val id: String,
    @SerialName("patient_id") val patientId: Int,
    @SerialName("title") val title: String,
    @SerialName("category") val category: String,
    @SerialName("file_name") val fileName: String,
    @SerialName("mime_type") val mimeType: String,
    @SerialName("file_size_bytes") val fileSizeBytes: Long,
    @SerialName("uploaded_at") val uploadedAt: String,
    @SerialName("document_date") val documentDate: String? = null,
    @SerialName("notes") val notes: String? = null,
    @SerialName("download_url") val downloadUrl: String? = null,
    @SerialName("ocr_status") val ocrStatus: String? = "none"
) {
    val resolvedCategory: DocumentCategory
        get() = DocumentCategory.fromId(category)

    val formattedSize: String
        get() {
            if (fileSizeBytes <= 0) return "Unknown size"
            val kb = fileSizeBytes / 1024.0
            val mb = kb / 1024.0
            return if (mb >= 1.0) {
                "%.1f MB".format(mb)
            } else {
                "%.0f KB".format(kb)
            }
        }
}

/**
 * Envelope for document list responses.
 */
@Serializable
data class MedicalDocumentListData(
    @SerialName("documents") val documents: List<MedicalDocumentDto> = emptyList(),
    @SerialName("total") val total: Int = 0
)

/**
 * Envelope for document upload responses.
 */
@Serializable
data class DocumentUploadResponseData(
    @SerialName("document") val document: MedicalDocumentDto,
    @SerialName("message") val message: String
)

@Serializable
data class CreateDocumentRequest(
    @SerialName("title") val title: String,
    @SerialName("category") val category: String,
    @SerialName("file_name") val fileName: String,
    @SerialName("mime_type") val mimeType: String,
    @SerialName("file_size_bytes") val fileSizeBytes: Long,
    @SerialName("document_date") val documentDate: String? = null,
    @SerialName("notes") val notes: String? = null
)

@Serializable
data class DeleteDocumentRequest(
    @SerialName("id") val id: String
)
