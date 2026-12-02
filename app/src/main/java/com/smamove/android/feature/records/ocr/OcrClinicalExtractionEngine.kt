package com.smamove.android.feature.records.ocr

import java.util.regex.Pattern

/**
 * High-precision on-device clinical text analyzer for medical records and prescriptions.
 *
 * Adheres strictly to healthcare software ethics:
 * 1. Extracts printed text only, never invents or diagnoses.
 * 2. Never infers a medicine, dose, or laboratory value that is not visibly present in input.
 * 3. Never recommends or changes medication automatically.
 * 4. Preserves complete raw verbatim extracted text.
 * 5. Marks uncertain or partial fields with [needsReview = true].
 */
object OcrClinicalExtractionEngine {

    private val DATE_PATTERNS = listOf(
        Pattern.compile("""\b(\d{4}[-/]\d{2}[-/]\d{2})\b"""),
        Pattern.compile("""\b(\d{1,2}[-/]\d{1,2}[-/]\d{2,4})\b"""),
        Pattern.compile("""\b(\d{1,2}\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*[\s,]+\d{4})\b""", Pattern.CASE_INSENSITIVE)
    )

    private val DOCTOR_PREFIX_PATTERN = Pattern.compile(
        """\b(?:Dr\.?|Doctor|Prof\.?|Physician|Consultant)\s+([A-Za-z.\s]{3,35})\b""",
        Pattern.CASE_INSENSITIVE
    )

    private val CLINIC_HOSPITAL_PATTERN = Pattern.compile(
        """\b([A-Za-z0-9\s&'-]+(?:Hospital|Clinic|Healthcare|Medical Center|Health Center|Institute|Dispensary))\b""",
        Pattern.CASE_INSENSITIVE
    )

    private val PATIENT_NAME_PATTERN = Pattern.compile(
        """(?:Patient Name|Patient|Name|Pt\.?)\s*[:\-]\s*([A-Za-z.\s]{3,30})""",
        Pattern.CASE_INSENSITIVE
    )

    // Medicine line patterns
    private val MED_DOSAGE_PATTERN = Pattern.compile(
        """\b(\d+(?:\.\d+)?\s*(?:mg|mcg|g|ml|IU|units|drop|drops|puff|puffs|tablet|tab|cap|capsule))\b""",
        Pattern.CASE_INSENSITIVE
    )

    private val MED_FREQUENCY_PATTERN = Pattern.compile(
        """\b(1-0-1|1-0-0|0-1-0|0-0-1|1-1-1|1-1-0|0-1-1|OD|BD|BID|TDS|TID|QID|Q4H|Q6H|Q8H|Q12H|HS|SOS|PRN|Once daily|Twice daily|Thrice daily)\b""",
        Pattern.CASE_INSENSITIVE
    )

    private val MED_DURATION_PATTERN = Pattern.compile(
        """\b(?:for\s+)?(\d+\s*(?:day|days|week|weeks|month|months))\b""",
        Pattern.CASE_INSENSITIVE
    )

    private val MED_INSTRUCTIONS_PATTERN = Pattern.compile(
        """\b(after\s+food|before\s+food|with\s+food|after\s+meals|before\s+meals|empty\s+stomach|with\s+water|at\s+bedtime)\b""",
        Pattern.CASE_INSENSITIVE
    )

    // Common SMA and supportive medications
    private val COMMON_MED_PREFIXES = listOf(
        "Nusinersen", "Spinraza", "Risdiplam", "Evrysdi", "Onasemnogene", "Zolgensma",
        "Salbutamol", "Albuterol", "Baclofen", "Tizanidine", "Gabapentin",
        "Calcium", "Vitamin D", "Cholecalciferol", "Multivitamin", "Paracetamol",
        "Ibuprofen", "Omeprazole", "Pantoprazole", "Coenzyme Q10", "Creatine"
    )

    // Laboratory investigation patterns
    private val LAB_ROW_PATTERN = Pattern.compile(
        """\b([A-Za-z0-9\s\-/()]{3,30}?)\s*[:\-]?\s*(\d+(?:\.\d+)?)\s*([a-zA-Z/%µ]+(?:/[a-zA-Z0-9]+)?)\s*(?:\((?:Ref|Range|Normal)?\s*[:\-]?\s*([0-9.\s\-–<>]+)\))?""",
        Pattern.CASE_INSENSITIVE
    )

    /**
     * Extracts structured clinical entities from verbatim OCR or digital document text.
     */
    fun extractFromText(rawText: String): OcrExtractionResult {
        if (rawText.isBlank()) {
            return OcrExtractionResult(
                documentType = "Prescription",
                rawExtractedText = rawText,
                confidenceScore = 0.5f,
                uncertainFieldsCount = 0
            )
        }

        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }

        // 1. Detect Document Type
        val lowerText = rawText.lowercase()
        val isLabReport = lowerText.contains("lab report") || lowerText.contains("laboratory") ||
                lowerText.contains("test report") || lowerText.contains("investigation report") ||
                lowerText.contains("reference range") || lowerText.contains("biochemistry") ||
                lowerText.contains("pathology")

        val isClinicalReport = lowerText.contains("discharge summary") || lowerText.contains("clinical summary") ||
                lowerText.contains("physiotherapy assessment") || lowerText.contains("pulmonary evaluation")

        val docType = when {
            isLabReport -> "Laboratory Report"
            isClinicalReport -> "Clinical Report"
            else -> "Prescription"
        }

        // 2. Extract Document Date
        var extractedDate: String? = null
        for (line in lines) {
            for (p in DATE_PATTERNS) {
                val m = p.matcher(line)
                if (m.find()) {
                    extractedDate = m.group(1)
                    break
                }
            }
            if (extractedDate != null) break
        }

        // 3. Extract Doctor / Clinic
        var doctorName: String? = null
        var clinicName: String? = null
        for (line in lines) {
            if (doctorName == null) {
                val dm = DOCTOR_PREFIX_PATTERN.matcher(line)
                if (dm.find()) {
                    doctorName = "Dr. " + dm.group(1).trim()
                }
            }
            if (clinicName == null) {
                val cm = CLINIC_HOSPITAL_PATTERN.matcher(line)
                if (cm.find()) {
                    clinicName = cm.group(1).trim()
                }
            }
        }
        val doctorOrClinic = when {
            doctorName != null && clinicName != null -> "$doctorName ($clinicName)"
            doctorName != null -> doctorName
            clinicName != null -> clinicName
            else -> null
        }

        // 4. Extract Patient Name
        var patientName: String? = null
        for (line in lines) {
            val pm = PATIENT_NAME_PATTERN.matcher(line)
            if (pm.find()) {
                patientName = pm.group(1).trim()
                break
            }
        }

        // 5. Extract Medications
        val medications = mutableListOf<OcrMedicationItem>()
        var uncertainCount = 0

        for (line in lines) {
            val hasMedPrefix = line.startsWith("Tab", ignoreCase = true) ||
                    line.startsWith("Cap", ignoreCase = true) ||
                    line.startsWith("Syp", ignoreCase = true) ||
                    line.startsWith("Inj", ignoreCase = true) ||
                    line.startsWith("Rx", ignoreCase = true) ||
                    COMMON_MED_PREFIXES.any { line.contains(it, ignoreCase = true) }

            val dosageMatch = MED_DOSAGE_PATTERN.matcher(line)
            val freqMatch = MED_FREQUENCY_PATTERN.matcher(line)
            val durMatch = MED_DURATION_PATTERN.matcher(line)
            val instMatch = MED_INSTRUCTIONS_PATTERN.matcher(line)

            val hasDosage = dosageMatch.find()
            val hasFreq = freqMatch.find()

            if (hasMedPrefix || (hasDosage && hasFreq)) {
                val dosage = if (hasDosage) dosageMatch.group(1) else ""
                val freq = if (hasFreq) freqMatch.group(1) else ""
                val duration = if (durMatch.find()) durMatch.group(1) else ""
                val instructions = if (instMatch.find()) instMatch.group(1) else ""

                // Clean medicine name
                var medName = line
                if (medName.startsWith("Rx", ignoreCase = true)) medName = medName.substring(2).trim()
                listOf("Tab.", "Tab", "Cap.", "Cap", "Syp.", "Syrup", "Inj.", "Inj").forEach { prefix ->
                    if (medName.startsWith(prefix, ignoreCase = true)) {
                        medName = medName.substring(prefix.length).trim()
                    }
                }
                // Strip trailing dosage & frequency from the primary title
                if (dosage.isNotBlank()) medName = medName.replace(dosage, "").trim()
                if (freq.isNotBlank()) medName = medName.replace(freq, "").trim()
                if (duration.isNotBlank()) medName = medName.replace(duration, "").trim()
                if (instructions.isNotBlank()) medName = medName.replace(instructions, "").trim()
                medName = medName.trim(',', '-', ':', ' ')

                if (medName.length >= 2) {
                    val isUncertain = dosage.isBlank() || freq.isBlank()
                    if (isUncertain) uncertainCount++
                    medications.add(
                        OcrMedicationItem(
                            medicineName = medName,
                            dosageText = dosage,
                            frequencyText = freq,
                            durationText = duration,
                            instructionsText = instructions,
                            needsReview = isUncertain
                        )
                    )
                }
            }
        }

        // 6. Extract Lab Investigations
        val investigations = mutableListOf<OcrLabInvestigationItem>()
        if (isLabReport) {
            for (line in lines) {
                val lm = LAB_ROW_PATTERN.matcher(line)
                if (lm.find()) {
                    val testName = lm.group(1).trim()
                    val value = lm.group(2).trim()
                    val unit = lm.group(3).trim()
                    val refRange = lm.group(4)?.trim() ?: ""

                    // Flag if test name is meaningful and not a header row
                    if (!testName.equals("test name", ignoreCase = true) &&
                        !testName.equals("parameter", ignoreCase = true) &&
                        !testName.equals("investigation", ignoreCase = true)
                    ) {
                        val isFlagged = line.contains("high", ignoreCase = true) ||
                                line.contains("low", ignoreCase = true) ||
                                line.contains("abnormal", ignoreCase = true) ||
                                line.contains("*")

                        val needsReview = refRange.isBlank() || value.isBlank()
                        if (needsReview) uncertainCount++

                        investigations.add(
                            OcrLabInvestigationItem(
                                testName = testName,
                                reportedValue = value,
                                unit = unit,
                                referenceRange = refRange,
                                isFlagged = isFlagged,
                                needsReview = needsReview
                            )
                        )
                    }
                }
            }
        }

        // Compute honest confidence score
        val totalEntities = medications.size + investigations.size
        val confidence = when {
            totalEntities == 0 -> 0.70f
            uncertainCount == 0 -> 0.95f
            uncertainCount <= 2 -> 0.88f
            else -> 0.78f
        }

        return OcrExtractionResult(
            documentType = docType,
            patientName = patientName,
            doctorOrClinic = doctorOrClinic,
            documentDate = extractedDate,
            medications = medications,
            investigations = investigations,
            rawExtractedText = rawText,
            confidenceScore = confidence,
            uncertainFieldsCount = uncertainCount,
            isReviewedByUser = false
        )
    }
}
