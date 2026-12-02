package com.smamove.android.feature.health

import android.content.SharedPreferences
import com.smamove.android.core.security.TokenStorage
import com.smamove.android.feature.journal.JournalEntry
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
 * Local-first encrypted repository for Health & Progress observations.
 *
 * Privacy & Safety Guarantees:
 * 1. Stored exclusively in Keystore-backed EncryptedSharedPreferences on-device by default.
 * 2. Strictly isolated per authenticated patient ID from TokenStorage.
 * 3. Non-destructively migrates any legacy JournalEntry records on first load without deleting them.
 * 4. Never automatically transmits observations to the backend.
 */
class HealthRepository(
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

    private fun getAuthenticatedPatientId(): Int? = tokenStorage.getUserId()

    private fun healthKey(patientId: Int): String = "health_observations_patient_$patientId"
    private fun legacyJournalKey(patientId: Int): String = "journal_entries_patient_$patientId"
    private fun migrationFlagKey(patientId: Int): String = "health_migrated_journal_$patientId"

    suspend fun getObservations(): List<HealthObservation> = withContext(ioDispatcher) {
        val patientId = getAuthenticatedPatientId() ?: return@withContext emptyList()
        storageMutex.withLock {
            val currentRaw = securePreferences.getString(healthKey(patientId), null)
            val currentList = if (currentRaw != null) {
                try {
                    json.decodeFromString<List<HealthObservation>>(currentRaw)
                        .filter { it.patientId == null || it.patientId == patientId }
                } catch (_: Exception) {
                    emptyList()
                }
            } else {
                emptyList()
            }

            // Safely migrate legacy local journal entries once without deleting original data
            val alreadyMigrated = securePreferences.getBoolean(migrationFlagKey(patientId), false)
            if (!alreadyMigrated && currentList.isEmpty()) {
                val legacyRaw = securePreferences.getString(legacyJournalKey(patientId), null)
                if (!legacyRaw.isNullOrBlank()) {
                    val migrated = migrateLegacyEntries(patientId, legacyRaw)
                    if (migrated.isNotEmpty()) {
                        securePreferences.edit()
                            .putString(healthKey(patientId), json.encodeToString(migrated))
                            .putBoolean(migrationFlagKey(patientId), true)
                            .apply()
                        return@withContext migrated.sortedByDescending { it.timestamp }
                    }
                }
                securePreferences.edit().putBoolean(migrationFlagKey(patientId), true).apply()
            }

            currentList.sortedByDescending { it.timestamp }
        }
    }

    private fun migrateLegacyEntries(patientId: Int, legacyRaw: String): List<HealthObservation> {
        return try {
            val legacyList = json.decodeFromString<List<JournalEntry>>(legacyRaw)
                .filter { it.patientId == null || it.patientId == patientId }
            legacyList.map { entry ->
                val dateStr = entry.calendarDate.ifBlank {
                    SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date(entry.timestamp))
                }
                val combinedEnergy = listOfNotNull(
                    entry.energyLevel.takeIf { it.isNotBlank() },
                    entry.fatigueLevel.takeIf { it.isNotBlank() }?.let { "Fatigue: $it" }
                ).joinToString(" • ")

                HealthObservation(
                    id = entry.id,
                    patientId = patientId,
                    timestamp = entry.timestamp,
                    calendarDate = dateStr,
                    comfortAndPain = entry.comfortLevel,
                    energyAndFatigue = combinedEnergy,
                    movementAndMobility = entry.mobilityObservation,
                    breathingComfort = entry.respiratoryComfortObservation,
                    generalNotes = entry.displayNotes,
                    isOptedInToShare = false,
                    migratedFromJournal = true
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun saveObservation(observation: HealthObservation): HealthObservation = withContext(ioDispatcher) {
        val patientId = getAuthenticatedPatientId()
            ?: throw IllegalStateException("No authenticated patient session.")

        storageMutex.withLock {
            val raw = securePreferences.getString(healthKey(patientId), null)
            val existing = if (raw != null) {
                try {
                    json.decodeFromString<List<HealthObservation>>(raw).toMutableList()
                } catch (_: Exception) {
                    mutableListOf()
                }
            } else {
                mutableListOf()
            }

            val ts = if (observation.timestamp <= 0L) System.currentTimeMillis() else observation.timestamp
            val dateStr = observation.calendarDate.ifBlank {
                SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date(ts))
            }

            val sanitized = observation.copy(
                patientId = patientId,
                timestamp = ts,
                calendarDate = dateStr
            )

            val idx = existing.indexOfFirst { it.id == sanitized.id }
            if (idx >= 0) {
                existing[idx] = sanitized
            } else {
                existing.add(0, sanitized)
            }

            val sorted = existing.sortedByDescending { it.timestamp }
            securePreferences.edit()
                .putString(healthKey(patientId), json.encodeToString(sorted))
                .apply()

            sanitized
        }
    }

    suspend fun deleteObservation(id: Long) = withContext(ioDispatcher) {
        val patientId = getAuthenticatedPatientId() ?: return@withContext
        storageMutex.withLock {
            val raw = securePreferences.getString(healthKey(patientId), null) ?: return@withContext
            val existing = try {
                json.decodeFromString<List<HealthObservation>>(raw).toMutableList()
            } catch (_: Exception) {
                return@withContext
            }
            existing.removeAll { it.id == id }
            securePreferences.edit()
                .putString(healthKey(patientId), json.encodeToString(existing))
                .apply()
        }
    }
}
