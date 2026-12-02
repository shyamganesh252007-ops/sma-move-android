package com.smamove.android.feature.records

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Formats raw/hash-like document filenames into readable patient-facing display names
 * (e.g., "Prescription – 01 Dec 2026") while preserving the original internal filename.
 */
object DocumentNameFormatter {

    private val HASH_OR_NUMERIC_STEM_REGEX = Regex(
        pattern = "^(?:[0-9a-fA-F]{10,}|[0-9]{6,}|(?:IMG|PXL|DOC|SCAN|document)[_:-]?[0-9_-]{6,})$",
        option = RegexOption.IGNORE_CASE
    )

    fun formatDisplayName(
        rawFileName: String,
        categoryLabel: String? = null,
        dateHint: String? = null
    ): String {
        val trimmed = rawFileName.trim()
        if (trimmed.isBlank()) {
            return buildFriendlyFallback(categoryLabel, dateHint)
        }

        val stem = trimmed.substringBeforeLast('.', trimmed)
        val isUnreadable = HASH_OR_NUMERIC_STEM_REGEX.matches(stem) ||
            stem.count { it.isDigit() } > stem.length * 0.65

        return if (isUnreadable) {
            buildFriendlyFallback(categoryLabel, dateHint)
        } else {
            trimmed
        }
    }

    fun isHashLike(rawFileName: String): Boolean {
        val stem = rawFileName.trim().substringBeforeLast('.', rawFileName.trim())
        return stem.isBlank() ||
            HASH_OR_NUMERIC_STEM_REGEX.matches(stem) ||
            stem.count { it.isDigit() } > stem.length * 0.65
    }

    private fun buildFriendlyFallback(
        categoryLabel: String?,
        dateHint: String?
    ): String {
        val label = categoryLabel?.takeIf { it.isNotBlank() } ?: "Medical Document"
        val formattedDate = formatDateLabel(dateHint)
        return "$label – $formattedDate"
    }

    private fun formatDateLabel(dateHint: String?): String {
        val input = dateHint?.trim().orEmpty()
        if (input.isNotBlank()) {
            val parsePatterns = listOf(
                "yyyy-MM-dd HH:mm:ss",
                "yyyy-MM-dd'T'HH:mm:ss",
                "yyyy-MM-dd",
                "dd/MM/yyyy",
                "dd-MM-yyyy"
            )
            for (pattern in parsePatterns) {
                try {
                    val parser = SimpleDateFormat(pattern, Locale.US)
                    val parsed = parser.parse(input.take(19))
                    if (parsed != null) {
                        return SimpleDateFormat("dd MMM yyyy", Locale.US).format(parsed)
                    }
                } catch (_: Exception) {
                }
            }
        }
        return SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
    }
}
