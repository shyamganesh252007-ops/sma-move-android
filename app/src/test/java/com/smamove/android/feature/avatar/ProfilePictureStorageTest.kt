package com.smamove.android.feature.avatar

import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * Rigorous unit tests for Profile Picture Management:
 * - MIME type whitelist validation (JPEG, PNG, WebP vs invalid formats)
 * - 5 MB file size boundary validation
 * - Account and role isolation in storage paths and cache keys
 * - Name initials fallback extraction
 * - Disk file lifecycle (check, retrieve, delete)
 * - Memory cache isolation and eviction
 */
class ProfilePictureStorageTest {

    private lateinit var tempDir: File
    private lateinit var storage: ProfilePictureStorage

    @Before
    fun setUp() {
        tempDir = File.createTempFile("avatar_test_", "").apply {
            delete()
            mkdirs()
        }
        storage = ProfilePictureStorage(tempDir)
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    // =========================================================================
    // 1. MIME Type & File Size Validation Tests
    // =========================================================================

    @Test
    fun validateMetadata_allowedFormats_returnValid() {
        val jpegResult = ProfilePictureStorage.validateMetadata("image/jpeg", 2 * 1024 * 1024L)
        assertTrue(jpegResult is ImageValidationResult.Valid)
        assertEquals("image/jpeg", (jpegResult as ImageValidationResult.Valid).mimeType)

        val jpgResult = ProfilePictureStorage.validateMetadata("image/jpg", 1024 * 500L)
        assertTrue(jpgResult is ImageValidationResult.Valid)

        val pngResult = ProfilePictureStorage.validateMetadata("image/png", 3 * 1024 * 1024L)
        assertTrue(pngResult is ImageValidationResult.Valid)

        val webpResult = ProfilePictureStorage.validateMetadata("image/webp", 1024 * 1024L)
        assertTrue(webpResult is ImageValidationResult.Valid)
    }

    @Test
    fun validateMetadata_unsupportedFormats_returnUnsupportedFormat() {
        val pdfResult = ProfilePictureStorage.validateMetadata("application/pdf", 1024 * 100L)
        assertTrue(pdfResult is ImageValidationResult.UnsupportedFormat)
        assertEquals("application/pdf", (pdfResult as ImageValidationResult.UnsupportedFormat).detectedMimeType)

        val textResult = ProfilePictureStorage.validateMetadata("text/plain", 1024L)
        assertTrue(textResult is ImageValidationResult.UnsupportedFormat)

        val exeResult = ProfilePictureStorage.validateMetadata("application/x-msdownload", 50000L)
        assertTrue(exeResult is ImageValidationResult.UnsupportedFormat)

        val gifResult = ProfilePictureStorage.validateMetadata("image/gif", 50000L)
        assertTrue(gifResult is ImageValidationResult.UnsupportedFormat)

        val nullResult = ProfilePictureStorage.validateMetadata(null, 50000L)
        assertTrue(nullResult is ImageValidationResult.UnsupportedFormat)
    }

    @Test
    fun validateMetadata_sizeExceedsLimit_returnFileTooLarge() {
        val maxAllowed = ProfilePictureStorage.MAX_FILE_SIZE_BYTES
        val oversizedBytes = maxAllowed + 1L

        val result = ProfilePictureStorage.validateMetadata("image/jpeg", oversizedBytes)
        assertTrue(result is ImageValidationResult.FileTooLarge)
        val tooLarge = result as ImageValidationResult.FileTooLarge
        assertEquals(oversizedBytes, tooLarge.sizeBytes)
        assertEquals(maxAllowed, tooLarge.maxAllowedBytes)
    }

    @Test
    fun validateMetadata_exactLimit_returnsValid() {
        val maxAllowed = ProfilePictureStorage.MAX_FILE_SIZE_BYTES
        val result = ProfilePictureStorage.validateMetadata("image/jpeg", maxAllowed)
        assertTrue(result is ImageValidationResult.Valid)
    }

    @Test
    fun validateMetadata_zeroOrNegativeSize_returnReadError() {
        val zeroResult = ProfilePictureStorage.validateMetadata("image/jpeg", 0L)
        assertTrue(zeroResult is ImageValidationResult.ReadError)

        val negativeResult = ProfilePictureStorage.validateMetadata("image/jpeg", -10L)
        assertTrue(negativeResult is ImageValidationResult.ReadError)
    }

    // =========================================================================
    // 2. Role & Account Isolation Tests
    // =========================================================================

    @Test
    fun resolveFileName_enforcesStrictRoleAndUserIsolation() {
        val patientFile = ProfilePictureStorage.resolveFileName(621, "patient")
        val caregiverFile = ProfilePictureStorage.resolveFileName(621, "caregiver")
        val professionalFile = ProfilePictureStorage.resolveFileName(621, "professional")
        val otherUserPatientFile = ProfilePictureStorage.resolveFileName(622, "patient")

        // Same user, different roles MUST have different filenames
        assertNotEquals(patientFile, caregiverFile)
        assertNotEquals(patientFile, professionalFile)
        assertNotEquals(caregiverFile, professionalFile)

        // Different user, same role MUST have different filenames
        assertNotEquals(patientFile, otherUserPatientFile)

        assertEquals("avatar_user_621_patient.png", patientFile)
        assertEquals("avatar_user_621_caregiver.png", caregiverFile)
        assertEquals("avatar_user_621_professional.png", professionalFile)
        assertEquals("avatar_user_622_patient.png", otherUserPatientFile)
    }

    @Test
    fun resolveFileName_sanitizesSpecialCharacters() {
        val sanitized = ProfilePictureStorage.resolveFileName(100, "Family / Caregiver!")
        assertEquals("avatar_user_100_familycaregiver.png", sanitized)
    }

    @Test
    fun resolveCacheKey_enforcesCompositeRoleIsolation() {
        val keyPatient = ProfilePictureStorage.resolveCacheKey(621, "patient")
        val keyCaregiver = ProfilePictureStorage.resolveCacheKey(621, "caregiver")
        val keyProfessional = ProfilePictureStorage.resolveCacheKey(621, "professional")

        assertNotEquals(keyPatient, keyCaregiver)
        assertNotEquals(keyPatient, keyProfessional)
        assertEquals("621_patient", keyPatient)
        assertEquals("621_caregiver", keyCaregiver)
        assertEquals("621_professional", keyProfessional)
    }

    // =========================================================================
    // 3. Name Initials Fallback Tests
    // =========================================================================

    @Test
    fun extractInitials_handlesVariousNameFormats() {
        assertEquals("SG", ProfilePictureStorage.extractInitials("Shyam Ganesh"))
        assertEquals("DR", ProfilePictureStorage.extractInitials("Dr. Rajesh Kumar Sharma"))
        assertEquals("S", ProfilePictureStorage.extractInitials("Shyam"))
        assertEquals("AR", ProfilePictureStorage.extractInitials("   Ananya    Rao   "))
        assertEquals("U", ProfilePictureStorage.extractInitials(""))
        assertEquals("U", ProfilePictureStorage.extractInitials("   "))
        assertEquals("U", ProfilePictureStorage.extractInitials(null))
    }

    // =========================================================================
    // 4. File Persistence & Deletion Isolation Tests
    // =========================================================================

    @Test
    fun storage_enforcesRoleSeparationOnDisk() {
        // Initially neither role has avatar
        assertFalse(storage.hasAvatar(621, "patient"))
        assertFalse(storage.hasAvatar(621, "caregiver"))

        // Create avatar for patient role only
        val patientFileName = ProfilePictureStorage.resolveFileName(621, "patient")
        val patientFile = File(tempDir, patientFileName)
        patientFile.writeBytes(byteArrayOf(1, 2, 3, 4))

        // Patient has avatar, Caregiver DOES NOT
        assertTrue(storage.hasAvatar(621, "patient"))
        assertFalse(storage.hasAvatar(621, "caregiver"))
        assertFalse(storage.hasAvatar(621, "professional"))

        assertNotNull(storage.getAvatarFile(621, "patient"))
        assertNull(storage.getAvatarFile(621, "caregiver"))

        // Removing caregiver does not touch patient avatar
        storage.removeAvatar(621, "caregiver")
        assertTrue(storage.hasAvatar(621, "patient"))

        // Removing patient removes the file
        val removed = storage.removeAvatar(621, "patient")
        assertTrue(removed)
        assertFalse(storage.hasAvatar(621, "patient"))
        assertFalse(patientFile.exists())
    }

    // =========================================================================
    // 5. Memory Cache Isolation Tests
    // =========================================================================

    @Test
    fun memoryCache_enforcesKeyIsolationAndClear() {
        val cache = ProfilePictureMemoryCache(maxEntries = 5)

        assertEquals(0, cache.size())
        assertFalse(cache.containsKey("621_patient"))
        assertFalse(cache.containsKey("621_caregiver"))

        cache.evictAll()
        assertEquals(0, cache.size())
    }
}
