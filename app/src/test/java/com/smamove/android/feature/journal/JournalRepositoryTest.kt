package com.smamove.android.feature.journal

import android.content.SharedPreferences
import com.smamove.android.core.security.InMemoryTokenStorage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class JournalRepositoryTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var fakePrefs: FakeSharedPreferences
    private lateinit var repository: JournalRepository

    private val patientAId = 101
    private val patientBId = 102

    @Before
    fun setUp() {
        tokenStorage = InMemoryTokenStorage()
        tokenStorage.saveTokens("access_token_101", "refresh_token_101")
        tokenStorage.saveUserSession(patientAId, "alice@smamove.com", "patient", "Alice Patient")
        fakePrefs = FakeSharedPreferences()
        repository = JournalRepository(
            tokenStorage = tokenStorage,
            securePreferences = fakePrefs,
            ioDispatcher = testDispatcher
        )
    }

    @Test
    fun saveJournalEntry_persistsUnderPatientNamespace() = runTest(testDispatcher) {
        val entry = JournalEntry(
            id = 1L,
            energyLevel = "Good",
            fatigueLevel = "Minimal",
            comfortLevel = "Comfortable",
            personalNotes = "Feeling strong after morning routine"
        )

        val saved = repository.saveJournalEntry(entry)
        assertEquals(patientAId, saved.patientId)

        val loaded = repository.getJournalEntries()
        assertEquals(1, loaded.size)
        assertEquals("Good", loaded[0].energyLevel)
        assertEquals("Comfortable", loaded[0].comfortLevel)
        assertEquals("Feeling strong after morning routine", loaded[0].personalNotes)

        // Verify underlying storage key strictly uses patientId namespace
        assertTrue(fakePrefs.contains("journal_entries_patient_101"))
        assertFalse(fakePrefs.contains("journal_entries_patient_102"))
    }

    @Test
    fun patientDataIsolation_patientBCannotAccessPatientAData() = runTest(testDispatcher) {
        // Patient A saves entry
        repository.saveJournalEntry(
            JournalEntry(
                id = 1L,
                energyLevel = "High",
                personalNotes = "Patient A private reflection"
            )
        )
        assertEquals(1, repository.getJournalEntries().size)

        // Switch authenticated identity to Patient B
        tokenStorage.saveUserSession(patientBId, "bob@smamove.com", "patient", "Bob Patient")

        // Patient B reads entries -> must be completely empty!
        val patientBEntries = repository.getJournalEntries()
        assertTrue("Patient B should not see Patient A's entries", patientBEntries.isEmpty())

        // Patient B saves their own reflection
        repository.saveJournalEntry(
            JournalEntry(
                id = 2L,
                energyLevel = "Low",
                personalNotes = "Patient B private reflection"
            )
        )
        val patientBUpdated = repository.getJournalEntries()
        assertEquals(1, patientBUpdated.size)
        assertEquals("Patient B private reflection", patientBUpdated[0].personalNotes)

        // Switch back to Patient A -> only Patient A's reflection is visible
        tokenStorage.saveUserSession(patientAId, "alice@smamove.com", "patient", "Alice Patient")
        val patientARestored = repository.getJournalEntries()
        assertEquals(1, patientARestored.size)
        assertEquals("Patient A private reflection", patientARestored[0].personalNotes)
    }

    @Test
    fun unauthenticatedCaller_throwsIllegalStateException() = runTest(testDispatcher) {
        tokenStorage.clearSession()

        try {
            repository.saveJournalEntry(
                JournalEntry(id = 1L, energyLevel = "Good")
            )
            fail("Expected IllegalStateException when saving without an authenticated session")
        } catch (e: IllegalStateException) {
            assertTrue(e.message?.contains("authenticated") == true)
        }
    }

    @Test
    fun corruptedStorageData_recoversGracefullyWithoutCrashing() = runTest(testDispatcher) {
        // Insert invalid corrupted JSON directly into encrypted storage
        fakePrefs.edit()
            .putString("journal_entries_patient_101", "{ corrupted: not_valid_json [[{")
            .commit()

        // Should safely return emptyList() without throwing
        val loaded = repository.getJournalEntries()
        assertTrue(loaded.isEmpty())
    }

    @Test
    fun updateJournalEntry_updatesExistingEntryInPlace() = runTest(testDispatcher) {
        val original = repository.saveJournalEntry(
            JournalEntry(
                id = 500L,
                energyLevel = "Mild",
                comfortLevel = "Some discomfort",
                personalNotes = "Initial note"
            )
        )
        assertEquals("Initial note", original.personalNotes)

        val updated = repository.updateJournalEntry(
            original.copy(
                comfortLevel = "Comfortable",
                personalNotes = "Updated note after rest"
            )
        )
        assertEquals("Updated note after rest", updated.personalNotes)

        val loaded = repository.getJournalEntries()
        assertEquals(1, loaded.size)
        assertEquals("Comfortable", loaded[0].comfortLevel)
        assertEquals("Updated note after rest", loaded[0].personalNotes)
    }

    @Test
    fun deleteJournalEntry_removesTargetEntryOnly() = runTest(testDispatcher) {
        repository.saveJournalEntry(JournalEntry(id = 10L, energyLevel = "Good", timestamp = 1000L))
        repository.saveJournalEntry(JournalEntry(id = 20L, energyLevel = "Steady", timestamp = 2000L))
        assertEquals(2, repository.getJournalEntries().size)

        val deleted = repository.deleteJournalEntry(10L)
        assertTrue(deleted)

        val remaining = repository.getJournalEntries()
        assertEquals(1, remaining.size)
        assertEquals(20L, remaining[0].id)
    }

    @Test
    fun clearPatientJournal_deletesDataOnlyForAuthenticatedPatient() = runTest(testDispatcher) {
        // Patient A saves
        repository.saveJournalEntry(JournalEntry(id = 1L, energyLevel = "High"))

        // Patient B saves
        tokenStorage.saveUserSession(patientBId, "bob@smamove.com", "patient", "Bob Patient")
        repository.saveJournalEntry(JournalEntry(id = 2L, energyLevel = "Low"))

        // Switch to Patient A and clear journal
        tokenStorage.saveUserSession(patientAId, "alice@smamove.com", "patient", "Alice Patient")
        repository.clearPatientJournal()
        assertTrue(repository.getJournalEntries().isEmpty())

        // Patient B's data must remain intact!
        tokenStorage.saveUserSession(patientBId, "bob@smamove.com", "patient", "Bob Patient")
        assertEquals(1, repository.getJournalEntries().size)
    }

    @Test
    fun entriesSortedNewestFirst() = runTest(testDispatcher) {
        repository.saveJournalEntry(JournalEntry(id = 1L, timestamp = 1000L, personalNotes = "Oldest"))
        repository.saveJournalEntry(JournalEntry(id = 2L, timestamp = 3000L, personalNotes = "Newest"))
        repository.saveJournalEntry(JournalEntry(id = 3L, timestamp = 2000L, personalNotes = "Middle"))

        val sorted = repository.getJournalEntries()
        assertEquals(3, sorted.size)
        assertEquals(2L, sorted[0].id)
        assertEquals(3L, sorted[1].id)
        assertEquals(1L, sorted[2].id)
    }

    private class FakeSharedPreferences : SharedPreferences {
        private val storage = mutableMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = storage.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? = (storage[key] as? String) ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            @Suppress("UNCHECKED_CAST") (storage[key] as? MutableSet<String>) ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = (storage[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (storage[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (storage[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (storage[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = storage.containsKey(key)
        override fun edit(): SharedPreferences.Editor = EditorImpl()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        private inner class EditorImpl : SharedPreferences.Editor {
            private val temp = mutableMapOf<String, Any?>()
            private val toRemove = mutableSetOf<String>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                key?.let { temp[it] = value }
                return this
            }
            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor {
                key?.let { temp[it] = values }
                return this
            }
            override fun putInt(key: String?, value: Int): SharedPreferences.Editor {
                key?.let { temp[it] = value }
                return this
            }
            override fun putLong(key: String?, value: Long): SharedPreferences.Editor {
                key?.let { temp[it] = value }
                return this
            }
            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor {
                key?.let { temp[it] = value }
                return this
            }
            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
                key?.let { temp[it] = value }
                return this
            }
            override fun remove(key: String?): SharedPreferences.Editor {
                key?.let { toRemove.add(it) }
                return this
            }
            override fun clear(): SharedPreferences.Editor {
                clearAll = true
                return this
            }
            override fun commit(): Boolean {
                apply()
                return true
            }
            override fun apply() {
                if (clearAll) storage.clear()
                toRemove.forEach { storage.remove(it) }
                storage.putAll(temp)
            }
        }
    }
}
