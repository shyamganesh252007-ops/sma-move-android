package com.smamove.android.feature.health

import android.content.SharedPreferences
import com.smamove.android.core.security.TokenStorage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Patient-isolated encrypted local repository for Health & Progress 2.0 modules:
 * - Energy & Pacing Planner
 * - Help Me Today (Patient Voice)
 * - Care Reminders
 * - Doctor Visit Preparation notes
 *
 * Stored exclusively in Keystore-backed EncryptedSharedPreferences on-device.
 * Never transmits private patient entries without explicit authorization and backend support.
 */
class WellbeingHubRepository(
    private val tokenStorage: TokenStorage,
    private val securePreferences: SharedPreferences,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private val mutex = Mutex()

    private fun patientId(): Int? = tokenStorage.getUserId()?.takeIf { it > 0 }

    private fun energyLevelKey(pid: Int) = "wellbeing_energy_level_$pid"
    private fun pacingKey(pid: Int) = "wellbeing_pacing_items_$pid"
    private fun helpKey(pid: Int) = "wellbeing_help_items_$pid"
    private fun remindersKey(pid: Int) = "wellbeing_reminders_$pid"
    private fun visitPrepKey(pid: Int) = "wellbeing_visit_prep_$pid"

    suspend fun getSelfReportedEnergyLevel(): String = withContext(ioDispatcher) {
        val pid = patientId() ?: return@withContext ""
        mutex.withLock {
            securePreferences.getString(energyLevelKey(pid), "") ?: ""
        }
    }

    suspend fun setSelfReportedEnergyLevel(level: String) = withContext(ioDispatcher) {
        val pid = patientId() ?: throw IllegalStateException("No authenticated patient session.")
        mutex.withLock {
            securePreferences.edit().putString(energyLevelKey(pid), level).apply()
        }
    }

    suspend fun getPacingItems(): List<EnergyPacingItem> = withContext(ioDispatcher) {
        val pid = patientId() ?: return@withContext emptyList()
        mutex.withLock {
            val raw = securePreferences.getString(pacingKey(pid), null) ?: return@withContext emptyList()
            runCatching {
                json.decodeFromString<List<EnergyPacingItem>>(raw)
                    .filter { it.patientId == null || it.patientId == pid }
            }.getOrDefault(emptyList())
        }
    }

    suspend fun savePacingItem(item: EnergyPacingItem): List<EnergyPacingItem> = withContext(ioDispatcher) {
        val pid = patientId() ?: throw IllegalStateException("No authenticated patient session.")
        mutex.withLock {
            val current = decodeList<EnergyPacingItem>(pacingKey(pid))
                .filter { it.patientId == null || it.patientId == pid }
                .toMutableList()
            val stamped = item.copy(patientId = pid)
            val idx = current.indexOfFirst { it.id == stamped.id }
            if (idx >= 0) current[idx] = stamped else current.add(stamped)
            val sorted = current.sortedBy { it.timeLabel }
            securePreferences.edit().putString(pacingKey(pid), json.encodeToString(sorted)).apply()
            sorted
        }
    }

    suspend fun deletePacingItem(id: Long): List<EnergyPacingItem> = withContext(ioDispatcher) {
        val pid = patientId() ?: return@withContext emptyList()
        mutex.withLock {
            val updated = decodeList<EnergyPacingItem>(pacingKey(pid))
                .filterNot { it.id == id }
            securePreferences.edit().putString(pacingKey(pid), json.encodeToString(updated)).apply()
            updated
        }
    }

    suspend fun getHelpItems(): List<HelpMeTodayItem> = withContext(ioDispatcher) {
        val pid = patientId() ?: return@withContext emptyList()
        mutex.withLock {
            decodeList<HelpMeTodayItem>(helpKey(pid))
                .filter { it.patientId == null || it.patientId == pid }
                .sortedByDescending { it.timestamp }
        }
    }

    suspend fun saveHelpItem(item: HelpMeTodayItem): List<HelpMeTodayItem> = withContext(ioDispatcher) {
        val pid = patientId() ?: throw IllegalStateException("No authenticated patient session.")
        mutex.withLock {
            val current = decodeList<HelpMeTodayItem>(helpKey(pid))
                .filter { it.patientId == null || it.patientId == pid }
                .toMutableList()
            val stamped = item.copy(patientId = pid)
            val idx = current.indexOfFirst { it.id == stamped.id }
            if (idx >= 0) current[idx] = stamped else current.add(0, stamped)
            val sorted = current.sortedByDescending { it.timestamp }
            securePreferences.edit().putString(helpKey(pid), json.encodeToString(sorted)).apply()
            sorted
        }
    }

    suspend fun deleteHelpItem(id: Long): List<HelpMeTodayItem> = withContext(ioDispatcher) {
        val pid = patientId() ?: return@withContext emptyList()
        mutex.withLock {
            val updated = decodeList<HelpMeTodayItem>(helpKey(pid))
                .filterNot { it.id == id }
            securePreferences.edit().putString(helpKey(pid), json.encodeToString(updated)).apply()
            updated
        }
    }

    suspend fun getReminders(): List<CareReminderItem> = withContext(ioDispatcher) {
        val pid = patientId() ?: return@withContext emptyList()
        mutex.withLock {
            decodeList<CareReminderItem>(remindersKey(pid))
                .filter { it.patientId == null || it.patientId == pid }
                .sortedWith(compareBy<CareReminderItem> { it.isCompleted }.thenBy { it.hourOfDay }.thenBy { it.minute })
        }
    }

    suspend fun saveReminder(item: CareReminderItem): List<CareReminderItem> = withContext(ioDispatcher) {
        val pid = patientId() ?: throw IllegalStateException("No authenticated patient session.")
        mutex.withLock {
            val current = decodeList<CareReminderItem>(remindersKey(pid))
                .filter { it.patientId == null || it.patientId == pid }
                .toMutableList()
            val stamped = item.copy(patientId = pid)
            val idx = current.indexOfFirst { it.id == stamped.id }
            if (idx >= 0) current[idx] = stamped else current.add(stamped)
            val sorted = current.sortedWith(
                compareBy<CareReminderItem> { it.isCompleted }.thenBy { it.hourOfDay }.thenBy { it.minute }
            )
            securePreferences.edit().putString(remindersKey(pid), json.encodeToString(sorted)).apply()
            sorted
        }
    }

    suspend fun deleteReminder(id: Long): List<CareReminderItem> = withContext(ioDispatcher) {
        val pid = patientId() ?: return@withContext emptyList()
        mutex.withLock {
            val updated = decodeList<CareReminderItem>(remindersKey(pid))
                .filterNot { it.id == id }
            securePreferences.edit().putString(remindersKey(pid), json.encodeToString(updated)).apply()
            updated
        }
    }

    suspend fun getVisitPrepData(): VisitPrepData = withContext(ioDispatcher) {
        val pid = patientId() ?: return@withContext VisitPrepData()
        mutex.withLock {
            val raw = securePreferences.getString(visitPrepKey(pid), null) ?: return@withContext VisitPrepData()
            runCatching { json.decodeFromString<VisitPrepData>(raw) }.getOrDefault(VisitPrepData())
        }
    }

    suspend fun saveVisitPrepData(data: VisitPrepData) = withContext(ioDispatcher) {
        val pid = patientId() ?: throw IllegalStateException("No authenticated patient session.")
        mutex.withLock {
            securePreferences.edit().putString(visitPrepKey(pid), json.encodeToString(data)).apply()
        }
    }

    private inline fun <reified T> decodeList(key: String): List<T> {
        val raw = securePreferences.getString(key, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<T>>(raw) }.getOrDefault(emptyList())
    }
}
