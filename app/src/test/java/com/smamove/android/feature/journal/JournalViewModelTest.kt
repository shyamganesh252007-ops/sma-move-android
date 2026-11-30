package com.smamove.android.feature.journal

import android.content.SharedPreferences
import com.smamove.android.core.security.InMemoryTokenStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class JournalViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var fakePrefs: FakeSharedPreferences
    private lateinit var repository: JournalRepository
    private lateinit var viewModel: JournalViewModel

    private val patientAId = 101
    private val patientBId = 102

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tokenStorage = InMemoryTokenStorage()
        tokenStorage.saveTokens("token_a", "refresh_a")
        tokenStorage.saveUserSession(patientAId, "alice@smamove.com", "patient", "Alice")
        fakePrefs = FakeSharedPreferences()
        repository = JournalRepository(
            tokenStorage = tokenStorage,
            securePreferences = fakePrefs,
            ioDispatcher = testDispatcher
        )
        viewModel = JournalViewModel(repository = repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadEntries_restoresPatientEntriesFromRepository() = runTest(testDispatcher) {
        // Pre-seed an entry via repository
        repository.saveJournalEntry(
            JournalEntry(
                id = 100L,
                energyLevel = "High",
                comfortLevel = "Comfortable",
                personalNotes = "Pre-seeded entry"
            )
        )

        viewModel.loadEntries()
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(1, viewModel.entries.size)
        assertEquals("High", viewModel.entries[0].displayEnergy)
        assertEquals("Pre-seeded entry", viewModel.entries[0].personalNotes)
        assertEquals(JournalUiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun saveEntry_persistsAndUpdatesObservableState() = runTest(testDispatcher) {
        var callbackInvoked = false

        viewModel.saveEntry(
            energyLevel = "Good",
            fatigueLevel = "Noticeable",
            comfortLevel = "Comfortable",
            personalNotes = "Daily note",
            onSuccess = { callbackInvoked = true }
        )

        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(callbackInvoked)
        assertEquals(JournalUiState.Saved, viewModel.uiState.value)
        assertEquals(1, viewModel.entries.size)
        assertEquals("Good", viewModel.latestEntry?.displayEnergy)
        assertEquals("Comfortable", viewModel.latestEntry?.comfortLevel)
        assertEquals("Daily note", viewModel.latestEntry?.personalNotes)

        // Verify it was actually written to repository/disk
        val onDisk = repository.getJournalEntries()
        assertEquals(1, onDisk.size)
        assertEquals("Daily note", onDisk[0].personalNotes)
    }

    @Test
    fun deleteEntry_removesFromMemoryAndDisk() = runTest(testDispatcher) {
        viewModel.saveEntry(
            id = 42L,
            energyLevel = "Steady",
            personalNotes = "To be deleted"
        )
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, viewModel.entries.size)

        var deleteSuccess = false
        viewModel.deleteEntry(42L, onSuccess = { deleteSuccess = true })
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(deleteSuccess)
        assertTrue(viewModel.entries.isEmpty())
        assertTrue(repository.getJournalEntries().isEmpty())
    }

    @Test
    fun clearInMemorySession_clearsActiveMemory_preservesDiskData() = runTest(testDispatcher) {
        viewModel.saveEntry(
            energyLevel = "Steady",
            personalNotes = "Permanent record"
        )
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, viewModel.entries.size)

        // User logs out -> clear in-memory state
        viewModel.clearInMemorySession()

        // Active ViewModel memory must be cleared
        assertTrue("In-memory entries must be empty after clearInMemorySession", viewModel.entries.isEmpty())
        assertNull(viewModel.latestEntry)
        assertEquals(JournalUiState.Idle, viewModel.uiState.value)

        // Disk data must NOT be deleted!
        val diskData = repository.getJournalEntries()
        assertEquals(1, diskData.size)
        assertEquals("Permanent record", diskData[0].personalNotes)
    }

    @Test
    fun accountSwitching_guaranteesZeroCrossPatientDataLeak() = runTest(testDispatcher) {
        // 1. Patient A logs in and saves a personal reflection
        viewModel.saveEntry(
            energyLevel = "High",
            comfortLevel = "Comfortable",
            personalNotes = "Alice private reflection"
        )
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, viewModel.entries.size)

        // 2. Patient A signs out
        viewModel.clearInMemorySession()
        tokenStorage.clearSession()
        tokenStorage.clearTokens()

        // 3. Patient B logs in
        tokenStorage.saveTokens("token_b", "refresh_b")
        tokenStorage.saveUserSession(patientBId, "bob@smamove.com", "patient", "Bob")
        viewModel.loadEntries()
        testDispatcher.scheduler.advanceUntilIdle()

        // Patient B must NOT see Patient A's reflection!
        assertTrue("Patient B must see an empty journal", viewModel.entries.isEmpty())
        assertNull(viewModel.latestEntry)

        // 4. Patient B saves their own reflection
        viewModel.saveEntry(
            energyLevel = "Low",
            comfortLevel = "Some discomfort",
            personalNotes = "Bob private reflection"
        )
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, viewModel.entries.size)
        assertEquals("Bob private reflection", viewModel.latestEntry?.personalNotes)

        // 5. Patient B signs out
        viewModel.clearInMemorySession()
        tokenStorage.clearSession()
        tokenStorage.clearTokens()

        // 6. Patient A logs back in
        tokenStorage.saveTokens("token_a", "refresh_a")
        tokenStorage.saveUserSession(patientAId, "alice@smamove.com", "patient", "Alice")
        viewModel.loadEntries()
        testDispatcher.scheduler.advanceUntilIdle()

        // Patient A must see ONLY Alice's reflection restored, never Bob's!
        assertEquals(1, viewModel.entries.size)
        assertEquals("Alice private reflection", viewModel.latestEntry?.personalNotes)
    }

    @Test
    fun clearPatientJournal_explicitlyWipesMemoryAndDisk() = runTest(testDispatcher) {
        viewModel.saveEntry(
            energyLevel = "Good",
            personalNotes = "To be completely wiped"
        )
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, viewModel.entries.size)

        var wiped = false
        viewModel.clearPatientJournal(onSuccess = { wiped = true })
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(wiped)
        assertTrue(viewModel.entries.isEmpty())
        assertTrue(repository.getJournalEntries().isEmpty())
    }

    @Test
    fun inMemoryConstructor_supportsOfflineUnitTestingWithoutRepository() {
        val testVm = JournalViewModel()
        testVm.saveEntry(mood = "Good", comfortLevel = "Comfortable", notes = "Test note")
        assertEquals(1, testVm.entries.size)
        assertEquals("Good", testVm.entries[0].mood)
        assertEquals("Test note", testVm.entries[0].notes)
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
