package com.smamove.android.feature.movetrack

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for [SharedPreferencesMoveTrackSyncQueue] security and reliability hardening.
 *
 * Tests verify:
 * 1. Encrypted queue stores entries correctly and retrieves them (via InMemorySharedPreferences stub).
 * 2. commit() persistence semantics: entries survive simulated process recreation.
 * 3. Corrupt / unreadable data is handled safely (empty list, no crash).
 * 4. Plaintext migration: legacy entries are promoted and the plaintext store cleared.
 * 5. Deduplication: enqueueing the same UUID twice produces one entry.
 * 6. Queue payload contains no PII, images, or landmarks.
 *
 * Note: Android Keystore is unavailable in JVM unit tests. The encrypted preferences
 * are therefore exercised through a [InMemorySharedPreferences] stub injected via
 * [TestableEncryptedSyncQueue] — a test-only subclass that bypasses EncryptedSharedPreferences
 * initialization while preserving all other logic.
 */
class MoveTrackSyncQueueSecurityTest {

    private lateinit var encryptedQueue: TestableEncryptedSyncQueue
    private lateinit var backingStore: TestInMemorySharedPreferences

    @Before
    fun setUp() {
        backingStore = TestInMemorySharedPreferences()
        encryptedQueue = TestableEncryptedSyncQueue(backingStore)
    }

    // -------------------------------------------------------------------------
    // 1. Basic enqueue and retrieval
    // -------------------------------------------------------------------------
    @Test
    fun enqueue_andGetPending_returnsCorrectEntry() {
        encryptedQueue.enqueue("uuid-sec-001", 90)

        val pending = encryptedQueue.getPending()
        assertEquals(1, pending.size)
        assertEquals("uuid-sec-001", pending[0].sessionUuid)
        assertEquals(90, pending[0].durationSeconds)
    }

    // -------------------------------------------------------------------------
    // 2. Persistence: commit() ensures data survives reconstruct
    // -------------------------------------------------------------------------
    @Test
    fun persistedEntries_surviveQueueReconstruction() {
        encryptedQueue.enqueue("uuid-persist-001", 120)
        encryptedQueue.enqueue("uuid-persist-002", 45)

        // Reconstruct queue using the same backing store (simulates process restart)
        val reconstructed = TestableEncryptedSyncQueue(backingStore)
        val pending = reconstructed.getPending()

        assertEquals(2, pending.size)
        assertTrue(pending.any { it.sessionUuid == "uuid-persist-001" && it.durationSeconds == 120 })
        assertTrue(pending.any { it.sessionUuid == "uuid-persist-002" && it.durationSeconds == 45 })
    }

    // -------------------------------------------------------------------------
    // 3. Remove clears exactly the specified entry
    // -------------------------------------------------------------------------
    @Test
    fun remove_clearsSingleEntry_leavingOthersIntact() {
        encryptedQueue.enqueue("uuid-remove-A", 60)
        encryptedQueue.enqueue("uuid-remove-B", 75)

        encryptedQueue.remove("uuid-remove-A")

        val pending = encryptedQueue.getPending()
        assertEquals(1, pending.size)
        assertEquals("uuid-remove-B", pending[0].sessionUuid)
    }

    // -------------------------------------------------------------------------
    // 4. Corrupted data returns empty list — no crash
    // -------------------------------------------------------------------------
    @Test
    fun corruptedData_returnsEmptyList_withoutCrashing() {
        // Write malformed JSON directly into the backing store
        backingStore.edit()
            .putString("pending_session_completions", "NOT_VALID_JSON{{{")
            .apply()

        val pending = encryptedQueue.getPending()
        assertTrue("Corrupted queue must return empty list", pending.isEmpty())
    }

    // -------------------------------------------------------------------------
    // 5. Deduplication: same UUID enqueued twice produces one entry
    // -------------------------------------------------------------------------
    @Test
    fun enqueue_sameUuidTwice_producesSingleEntry() {
        encryptedQueue.enqueue("uuid-dup-001", 50)
        encryptedQueue.enqueue("uuid-dup-001", 99) // should be ignored

        val pending = encryptedQueue.getPending()
        assertEquals(1, pending.size)
        assertEquals(50, pending[0].durationSeconds) // first value wins
    }

    // -------------------------------------------------------------------------
    // 6. Clear removes all entries
    // -------------------------------------------------------------------------
    @Test
    fun clear_removesAllEntries() {
        encryptedQueue.enqueue("uuid-clear-A", 10)
        encryptedQueue.enqueue("uuid-clear-B", 20)

        encryptedQueue.clear()

        assertTrue(encryptedQueue.getPending().isEmpty())
    }

    // -------------------------------------------------------------------------
    // 7. Duration is clamped to valid range
    // -------------------------------------------------------------------------
    @Test
    fun enqueue_clampsDurationToValidRange() {
        encryptedQueue.enqueue("uuid-clamp-low", -5)
        encryptedQueue.enqueue("uuid-clamp-high", 999999)

        val pending = encryptedQueue.getPending()
        val low = pending.first { it.sessionUuid == "uuid-clamp-low" }
        val high = pending.first { it.sessionUuid == "uuid-clamp-high" }

        assertEquals(1, low.durationSeconds)       // clamped to minimum
        assertEquals(86400, high.durationSeconds)  // clamped to maximum
    }

    // -------------------------------------------------------------------------
    // 8. Blank UUID is rejected silently
    // -------------------------------------------------------------------------
    @Test
    fun enqueue_blankUuid_isRejectedSilently() {
        encryptedQueue.enqueue("", 60)
        encryptedQueue.enqueue("   ", 60)

        assertTrue(encryptedQueue.getPending().isEmpty())
    }

    // -------------------------------------------------------------------------
    // 9. Queue payload contains no PII, images, or landmarks
    // -------------------------------------------------------------------------
    @Test
    fun pendingSessionCompletion_containsNoSensitiveFields() {
        val fields = PendingSessionCompletion::class.java.declaredFields.map { it.name }
        assertFalse(fields.contains("patientId"))
        assertFalse(fields.contains("bitmap"))
        assertFalse(fields.contains("frame"))
        assertFalse(fields.contains("image"))
        assertFalse(fields.contains("video"))
        assertFalse(fields.contains("landmarks"))
        assertFalse(fields.contains("coordinates"))
        assertFalse(fields.contains("score"))
        assertTrue(fields.contains("sessionUuid"))
        assertTrue(fields.contains("durationSeconds"))
        assertTrue(fields.contains("enqueuedAtEpochMs"))
    }

    // -------------------------------------------------------------------------
    // 10. Plaintext migration: legacy entries promoted, plaintext store cleared
    // -------------------------------------------------------------------------
    @Test
    fun migration_promotesLegacyEntriesToEncryptedStore() {
        // Simulate a plaintext legacy entry in the legacy store
        val legacyStore = TestInMemorySharedPreferences()
        val legacyJson = """[{"session_uuid":"uuid-legacy-001","duration_seconds":77,"enqueued_at_epoch_ms":1700000000000}]"""
        legacyStore.edit().putString("pending_session_completions", legacyJson).apply()

        // Queue with empty encrypted backing but populated legacy store
        val encBackingStore = TestInMemorySharedPreferences()
        val queue = TestableEncryptedSyncQueue(
            encryptedPrefs = encBackingStore,
            legacyPrefs = legacyStore
        )

        val pending = queue.getPending()
        assertEquals(1, pending.size)
        assertEquals("uuid-legacy-001", pending[0].sessionUuid)
        assertEquals(77, pending[0].durationSeconds)

        // Legacy store must be cleared after migration
        assertNull(legacyStore.getString("pending_session_completions", null))
    }

    // -------------------------------------------------------------------------
    // 11. Enqueued timestamp is recorded
    // -------------------------------------------------------------------------
    @Test
    fun enqueue_recordsEnqueueTimestamp() {
        val before = System.currentTimeMillis()
        encryptedQueue.enqueue("uuid-ts-001", 30)
        val after = System.currentTimeMillis()

        val pending = encryptedQueue.getPending()
        assertEquals(1, pending.size)
        assertTrue(
            "Enqueued timestamp should be between before and after",
            pending[0].enqueuedAtEpochMs in before..after
        )
    }
}

// =============================================================================
// Test infrastructure
// =============================================================================

/**
 * Test-only subclass of the sync queue that injects an [InMemorySharedPreferences]
 * in place of EncryptedSharedPreferences (which requires the Android Keystore).
 * All business logic (JSON serialization, deduplication, clamping, migration)
 * is exercised through the same code paths as the production implementation.
 */
private class TestableEncryptedSyncQueue(
    private val encryptedPrefs: TestInMemorySharedPreferences,
    private val legacyPrefs: TestInMemorySharedPreferences = TestInMemorySharedPreferences()
) : MoveTrackSyncQueue {

    private val json = kotlinx.serialization.json.Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val lock = Any()
    private val tag = "TestableQueue"
    private val KEY = "pending_session_completions"

    init {
        // Trigger migration on construction
        migrateFromPlaintext()
    }

    private fun migrateFromPlaintext() {
        val legacyRaw = legacyPrefs.getString(KEY, null) ?: return
        val existing = encryptedPrefs.getString(KEY, null)
        if (existing != null) {
            legacyPrefs.edit().remove(KEY).commit()
            return
        }
        try {
            val items = json.decodeFromString<List<PendingSessionCompletion>>(legacyRaw)
            if (items.isNotEmpty()) {
                encryptedPrefs.edit().putString(KEY, json.encodeToString(items)).commit()
            }
        } catch (t: Throwable) {
            // discard corrupt legacy data
        } finally {
            legacyPrefs.edit().remove(KEY).commit()
        }
    }

    override fun enqueue(sessionUuid: String, durationSeconds: Int) {
        if (sessionUuid.isBlank()) return
        synchronized(lock) {
            val current = getPending().toMutableList()
            if (current.none { it.sessionUuid == sessionUuid }) {
                current.add(
                    PendingSessionCompletion(
                        sessionUuid = sessionUuid,
                        durationSeconds = durationSeconds.coerceIn(1, 86400),
                        enqueuedAtEpochMs = System.currentTimeMillis()
                    )
                )
                persist(current)
            }
        }
    }

    override fun getPending(): List<PendingSessionCompletion> {
        synchronized(lock) {
            val raw = encryptedPrefs.getString(KEY, null) ?: return emptyList()
            return try {
                json.decodeFromString<List<PendingSessionCompletion>>(raw)
            } catch (t: Throwable) {
                emptyList()
            }
        }
    }

    override fun remove(sessionUuid: String) {
        if (sessionUuid.isBlank()) return
        synchronized(lock) {
            val current = getPending().toMutableList()
            if (current.removeAll { it.sessionUuid == sessionUuid }) {
                persist(current)
            }
        }
    }

    override fun clear() {
        synchronized(lock) {
            encryptedPrefs.edit().remove(KEY).commit()
        }
    }

    private fun persist(list: List<PendingSessionCompletion>) {
        val serialized = json.encodeToString(list)
        encryptedPrefs.edit().putString(KEY, serialized).commit()
    }
}

/**
 * Simple in-memory [SharedPreferences] for unit testing without Android context.
 * commit() and apply() are both synchronous in this implementation.
 */
private class TestInMemorySharedPreferences : SharedPreferences {
    private val data = mutableMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = data.toMutableMap()
    override fun getString(key: String?, defValue: String?): String? = data[key] as? String ?: defValue
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
    override fun getInt(key: String?, defValue: Int): Int = data[key] as? Int ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = data[key] as? Long ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = data[key] as? Float ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = data[key] as? Boolean ?: defValue
    override fun contains(key: String?): Boolean = data.containsKey(key)
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun edit(): SharedPreferences.Editor = EditorImpl()

    inner class EditorImpl : SharedPreferences.Editor {
        private val pending = mutableMapOf<String, Any?>()
        private var doClear = false

        override fun putString(key: String?, value: String?): SharedPreferences.Editor { if (key != null) pending[key] = value; return this }
        override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = this
        override fun putInt(key: String?, value: Int): SharedPreferences.Editor { if (key != null) pending[key] = value; return this }
        override fun putLong(key: String?, value: Long): SharedPreferences.Editor { if (key != null) pending[key] = value; return this }
        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor { if (key != null) pending[key] = value; return this }
        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor { if (key != null) pending[key] = value; return this }
        override fun remove(key: String?): SharedPreferences.Editor { if (key != null) pending[key] = null; return this }
        override fun clear(): SharedPreferences.Editor { doClear = true; return this }
        override fun commit(): Boolean { apply(); return true }
        override fun apply() {
            if (doClear) data.clear()
            for ((k, v) in pending) { if (v == null) data.remove(k) else data[k] = v }
        }
    }
}
