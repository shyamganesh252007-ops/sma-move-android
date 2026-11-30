package com.smamove.android.feature.journal

import android.content.SharedPreferences
import com.smamove.android.core.security.TokenStorage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Repository responsible for persistent, local-first journal storage.
 *
 * Adheres strictly to security and privacy guidelines:
 * 1. Reuses Keystore-backed EncryptedSharedPreferences (AES-256-GCM / AES-256-SIV).
 * 2. Strictly isolates data per authenticated patient ID derived exclusively from TokenStorage.
 * 3. Never accepts an arbitrary patient ID from caller or UI fields.
 * 4. Never transmits journal reflections to the PHP backend or cloud.
 * 5. Safely recovers from corrupted storage data without crashing.
 * 6. Preserves on-device journal history across app restarts and device reboots.
 * 7. Avoids logging patient notes or symptom reflections.
 */
class JournalRepository(
    private val tokenStorage: TokenStorage,
    private val securePreferences: SharedPreferences,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private val storageMutex = Mutex()

    fun getTodayDate(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date())

    fun formatDate(timestamp: Long): String {
        return SimpleDateFormat(
            "dd MMM yyyy, hh:mm a",
            Locale.ENGLISH
        ).format(Date(timestamp))
    }

    private fun getAuthenticatedPatientId(): Int? =
        tokenStorage.getUserId()

    private fun journalKey(patientId: Int): String =
        "journal_entries_patient_${patientId}"

    /**
     * Restore journal entries for the authenticated patient, sorted newest first.
     */
    suspend fun getJournalEntries(): List<JournalEntry> = withContext(ioDispatcher) {
        val patientId = getAuthenticatedPatientId() ?: return@withContext emptyList()
        val rawJson = securePreferences.getString(journalKey(patientId), null)
            ?: return@withContext emptyList()
        try {
            val list = json.decodeFromString<List<JournalEntry>>(rawJson)
            // Ensure no rogue cross-patient data is returned
            list.filter { it.patientId == null || it.patientId == patientId }
                .sortedByDescending { it.timestamp }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Save or insert a new journal entry for the authenticated patient.
     */
    suspend fun saveJournalEntry(entry: JournalEntry): JournalEntry = withContext(ioDispatcher) {
        val patientId = getAuthenticatedPatientId()
            ?: throw IllegalStateException("Cannot persist journal entry: No authenticated patient session.")

        storageMutex.withLock {
            val existing = getJournalEntries().toMutableList()
            val effectiveTimestamp = if (entry.timestamp <= 0L) System.currentTimeMillis() else entry.timestamp
            val effectiveDate = if (entry.calendarDate.isBlank()) {
                SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date(effectiveTimestamp))
            } else {
                entry.calendarDate
            }

            val sanitized = entry.copy(
                patientId = patientId,
                timestamp = effectiveTimestamp,
                calendarDate = effectiveDate,
                mood = if (entry.energyLevel.isNotBlank()) entry.energyLevel else entry.mood,
                notes = if (entry.personalNotes.isNotBlank()) entry.personalNotes else entry.notes
            )

            val index = existing.indexOfFirst { it.id == sanitized.id }
            if (index >= 0) {
                existing[index] = sanitized
            } else {
                existing.add(0, sanitized)
            }

            val sorted = existing.sortedByDescending { it.timestamp }
            val raw = json.encodeToString(sorted)
            securePreferences.edit()
                .putString(journalKey(patientId), raw)
                .commit()

            sanitized
        }
    }

    /**
     * Update an existing journal entry for the authenticated patient.
     */
    suspend fun updateJournalEntry(entry: JournalEntry): JournalEntry = saveJournalEntry(entry)

    /**
     * Delete an entry by ID for the authenticated patient.
     */
    suspend fun deleteJournalEntry(entryId: Long): Boolean = withContext(ioDispatcher) {
        val patientId = getAuthenticatedPatientId() ?: return@withContext false
        storageMutex.withLock {
            val existing = getJournalEntries().toMutableList()
            val removed = existing.removeAll { it.id == entryId }
            if (removed) {
                val raw = json.encodeToString(existing)
                securePreferences.edit()
                    .putString(journalKey(patientId), raw)
                    .commit()
            }
            removed
        }
    }

    /**
     * Clear all persistent journal records for the currently authenticated patient upon explicit deletion request.
     */
    suspend fun clearPatientJournal(): Unit = withContext(ioDispatcher) {
        val patientId = getAuthenticatedPatientId() ?: return@withContext
        storageMutex.withLock {
            securePreferences.edit()
                .remove(journalKey(patientId))
                .commit()
        }
    }

    /**
     * Check if the authenticated patient has any saved journal entries.
     */
    suspend fun hasEntries(): Boolean = getJournalEntries().isNotEmpty()
}
