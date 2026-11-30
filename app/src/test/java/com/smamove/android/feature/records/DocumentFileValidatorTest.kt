package com.smamove.android.feature.records

import org.junit.Assert.*
import org.junit.Test

class DocumentFileValidatorTest {

    @Test
    fun validateMetadata_validPdf_returnsSuccess() {
        val result = DocumentFileValidator.validateMetadata(
            uri = null,
            fileName = "spine_physiotherapy_plan.pdf",
            mimeType = "application/pdf",
            sizeBytes = 1024 * 500 // 500 KB
        )
        assertTrue(result is DocumentValidationResult.Success)
        val success = result as DocumentValidationResult.Success
        assertEquals("spine_physiotherapy_plan.pdf", success.file.fileName)
        assertEquals("application/pdf", success.file.mimeType)
        assertEquals(500 * 1024L, success.file.sizeBytes)
    }

    @Test
    fun validateMetadata_validJpegAndPng_returnsSuccess() {
        val jpegResult = DocumentFileValidator.validateMetadata(
            uri = null,
            fileName = "chest_xray.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 1024 * 1024 * 2 // 2 MB
        )
        assertTrue(jpegResult is DocumentValidationResult.Success)

        val pngResult = DocumentFileValidator.validateMetadata(
            uri = null,
            fileName = "lab_biomarkers.png",
            mimeType = "image/png",
            sizeBytes = 1024 * 800 // 800 KB
        )
        assertTrue(pngResult is DocumentValidationResult.Success)
    }

    @Test
    fun validateMetadata_emptyFile_returnsFailure() {
        val zeroBytesResult = DocumentFileValidator.validateMetadata(
            uri = null,
            fileName = "empty_record.pdf",
            mimeType = "application/pdf",
            sizeBytes = 0L
        )
        assertTrue(zeroBytesResult is DocumentValidationResult.Failure)
        assertTrue((zeroBytesResult as DocumentValidationResult.Failure).reason.contains("empty", ignoreCase = true))

        val negativeBytesResult = DocumentFileValidator.validateMetadata(
            uri = null,
            fileName = "corrupt.pdf",
            mimeType = "application/pdf",
            sizeBytes = -1L
        )
        assertTrue(negativeBytesResult is DocumentValidationResult.Failure)
    }

    @Test
    fun validateMetadata_oversizedFile_returnsFailure() {
        val elevenMb = 11L * 1024L * 1024L
        val result = DocumentFileValidator.validateMetadata(
            uri = null,
            fileName = "large_ct_scan.pdf",
            mimeType = "application/pdf",
            sizeBytes = elevenMb
        )
        assertTrue(result is DocumentValidationResult.Failure)
        val reason = (result as DocumentValidationResult.Failure).reason
        assertTrue("Reason should mention 10 MB limit", reason.contains("10 MB"))
    }

    @Test
    fun validateMetadata_unsupportedExtension_returnsFailure() {
        val wordDoc = DocumentFileValidator.validateMetadata(
            uri = null,
            fileName = "clinical_notes.docx",
            mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            sizeBytes = 1024 * 50
        )
        assertTrue(wordDoc is DocumentValidationResult.Failure)
        assertTrue((wordDoc as DocumentValidationResult.Failure).reason.contains("Unsupported file format"))

        val exeDoc = DocumentFileValidator.validateMetadata(
            uri = null,
            fileName = "setup.exe",
            mimeType = "application/octet-stream",
            sizeBytes = 1024 * 50
        )
        assertTrue(exeDoc is DocumentValidationResult.Failure)
    }

    @Test
    fun validateMetadata_unsupportedMimeType_returnsFailure() {
        val mismatchResult = DocumentFileValidator.validateMetadata(
            uri = null,
            fileName = "prescriptions.pdf",
            mimeType = "application/zip", // Fake extension mismatch
            sizeBytes = 1024 * 50
        )
        assertTrue(mismatchResult is DocumentValidationResult.Failure)
        assertTrue((mismatchResult as DocumentValidationResult.Failure).reason.contains("Unsupported file type"))
    }
}
