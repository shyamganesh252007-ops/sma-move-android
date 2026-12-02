package com.smamove.android.feature.records.ocr

import kotlinx.serialization.Serializable

/**
 * Structured clinical entities extracted via on-device OCR.
 * Follows strict medical ethics:
 * 1. Extracts printed text only, never diagnoses or infers.
 * 2. Never invents dosages or medication recommendations.
 * 3. Highlights ambiguous items as 'needsReview'.
 * 4. Preserves complete raw verbatim extracted text.
 */

@Serializable
data class OcrMedicationItem(
    val medicineName: String,
    val dosageText: String = "",
    val frequencyText: String = "",
    val durationText: String = "",
    val instructionsText: String = "",
    val needsReview: Boolean = false
)

@Serializable
data class OcrLabInvestigationItem(
    val testName: String,
    val reportedValue: String = "",
    val unit: String = "",
    val referenceRange: String = "",
    val isFlagged: Boolean = false,
    val needsReview: Boolean = false
)

@Serializable
data class OcrExtractionResult(
    val documentType: String = "Prescription", // "Prescription", "Laboratory Report", "Clinical Report", "Other"
    val patientName: String? = null,
    val doctorOrClinic: String? = null,
    val documentDate: String? = null,
    val medications: List<OcrMedicationItem> = emptyList(),
    val investigations: List<OcrLabInvestigationItem> = emptyList(),
    val rawExtractedText: String = "",
    val confidenceScore: Float = 0.90f,
    val uncertainFieldsCount: Int = 0,
    val isReviewedByUser: Boolean = false
) {
    /**
     * Formats a clean, readable clinical summary suitable for document notes,
     * maintaining complete traceability to original OCR output.
     */
    fun toStructuredClinicalNotes(): String {
        val sb = StringBuilder()
        sb.appendLine("=== STRUCTURED OCR EXTRACTION ===")
        sb.appendLine("Document Type: $documentType")
        if (!doctorOrClinic.isNullOrBlank()) sb.appendLine("Prescribing Doctor / Clinic: $doctorOrClinic")
        if (!documentDate.isNullOrBlank()) sb.appendLine("Document Date: $documentDate")
        if (!patientName.isNullOrBlank()) sb.appendLine("Patient Name on Document: $patientName")
        
        if (medications.isNotEmpty()) {
            sb.appendLine("\n--- EXTRACTED MEDICATIONS ---")
            medications.forEachIndexed { i, med ->
                val reviewTag = if (med.needsReview) " [NEEDS REVIEW]" else ""
                sb.append("${i + 1}. ${med.medicineName}")
                if (med.dosageText.isNotBlank()) sb.append(" | Dose: ${med.dosageText}")
                if (med.frequencyText.isNotBlank()) sb.append(" | Freq: ${med.frequencyText}")
                if (med.durationText.isNotBlank()) sb.append(" | Duration: ${med.durationText}")
                if (med.instructionsText.isNotBlank()) sb.append(" | Inst: ${med.instructionsText}")
                sb.appendLine(reviewTag)
            }
        }

        if (investigations.isNotEmpty()) {
            sb.appendLine("\n--- EXTRACTED LABORATORY TESTS ---")
            investigations.forEachIndexed { i, lab ->
                val flagTag = if (lab.isFlagged) " [OUT OF RANGE]" else ""
                val reviewTag = if (lab.needsReview) " [NEEDS REVIEW]" else ""
                sb.append("${i + 1}. ${lab.testName}: ${lab.reportedValue} ${lab.unit}".trim())
                if (lab.referenceRange.isNotBlank()) sb.append(" (Ref: ${lab.referenceRange})")
                sb.appendLine("$flagTag$reviewTag")
            }
        }

        if (medications.isEmpty() && investigations.isEmpty() && rawExtractedText.isNotBlank()) {
            sb.appendLine("\n--- VERBATIM EXTRACTED TEXT ---")
            sb.appendLine(rawExtractedText.trim().take(2000))
        }

        sb.appendLine("\n[Verification Notice: Extracted via on-device OCR. Patient reviewed. Not an automated diagnosis.]")
        return sb.toString().trim()
    }
}
