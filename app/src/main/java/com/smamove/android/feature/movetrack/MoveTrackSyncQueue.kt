package com.smamove.android.feature.movetrack

import android.content.Context
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.smamove.android.core.security.EncryptedTokenStorage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Collections

/**
 * Minimal metadata representation of a MoveTrack session completion awaiting synchronization.
 *
 * Privacy Guarantees:
 * 1. Minimal metadata only: session UUID and net active duration in integer seconds.
 * 2. ZERO video footage, bitmaps, camera frames, or pose landmarks are ever persisted or enqueued.
 * 3. NO patient IDs or clinical classifications are recorded in queue items.
 */
@Serializable
data class PendingSessionCompletion(
    @SerialName("session_uuid")
    val sessionUuid: String,

    @SerialName("duration_seconds")
    val durationSeconds: Int,

    @SerialName("enqueued_at_epoch_ms")
    val enqueuedAtEpochMs: Long = System.currentTimeMillis()
)

/**
 * Interface defining the offline session completion retry queue.
 */
interface MoveTrackSyncQueue {
    fun enqueue(sessionUuid: String, durationSeconds: Int)
    fun getPending(): List<PendingSessionCompletion>
    fun remove(sessionUuid: String)
    fun clear()
}

/**
 * Persistent, Android Keystore-backed synchronization queue.
 *
 * Security guarantees:
 * 1. Session UUIDs and duration metadata are encrypted at rest using AES-256-GCM
 *    via Android Keystore-backed EncryptedSharedPreferences.
 * 2. Keys are encrypted with AES256-SIV; values with AES256-GCM — consistent with
 *    the EncryptedTokenStorage used for auth tokens.
 * 3. Writes use commit() (synchronous) so entries survive process termination.
 * 4. Plaintext migration: any pre-existing unencrypted queue entries are migrated
 *    into the encrypted store on first access and the plaintext store is then cleared.
 * 5. If the encrypted store cannot be initialised (e.g. Keystore unavailable), the
 *    implementation logs the error and continues with an empty queue rather than
 *    crashing the application.
 * 6. ZERO video footage, bitmaps, camera frames, or pose landmarks are ever persisted.
 */
class SharedPreferencesMoveTrackSyncQueue(context: Context) : MoveTrackSyncQueue {

    private val tag = "MoveTrackSyncQueue"
    private val appContext = context.applicationContext

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val lock = Any()

    /**
     * Returns the encrypted SharedPreferences, or null if the Keystore is unavailable.
     * Uses a separate file name from EncryptedTokenStorage so the two encrypted stores
     * remain independent.
     */
    private val encryptedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            EncryptedSharedPreferences.create(
                appContext,
                ENCRYPTED_PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            ).also {
                migrateFromPlaintext(it)
            }
        } catch (e: Exception) {
            Log.e(tag, "Failed to initialize encrypted sync queue — Keystore unavailable: ${e.message}", e)
            null
        }
    }

    /**
     * Migrates any entries found in the legacy plaintext store into the provided encrypted
     * preferences. The plaintext store is cleared after a successful migration.
     * If there is nothing to migrate, this is a no-op.
     */
    private fun migrateFromPlaintext(encrypted: android.content.SharedPreferences) {
        val legacy = appContext.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        val legacyRaw = legacy.getString(KEY_PENDING_SESSIONS, null) ?: return
        val existing = encrypted.getString(KEY_PENDING_SESSIONS, null)
        if (existing != null) {
            // Encrypted store already populated — do not overwrite.
            legacy.edit().remove(KEY_PENDING_SESSIONS).commit()
            return
        }
        try {
            // Validate the legacy JSON before migrating
            val legacyItems = json.decodeFromString<List<PendingSessionCompletion>>(legacyRaw)
            if (legacyItems.isNotEmpty()) {
                val migrated = json.encodeToString(legacyItems)
                encrypted.edit().putString(KEY_PENDING_SESSIONS, migrated).commit()
                Log.i(tag, "Migrated ${legacyItems.size} pending session(s) from plaintext to encrypted queue.")
            }
        } catch (t: Throwable) {
            Log.w(tag, "Could not parse legacy plaintext queue — discarding: ${t.message}")
        } finally {
            legacy.edit().remove(KEY_PENDING_SESSIONS).commit()
        }
    }

    override fun enqueue(sessionUuid: String, durationSeconds: Int) {
        if (sessionUuid.isBlank()) return
        synchronized(lock) {
            val current = getPending().toMutableList()
            // Deduplicate: avoid queuing duplicate entries for the same session UUID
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
            val prefs = encryptedPreferences ?: return emptyList()
            val raw = prefs.getString(KEY_PENDING_SESSIONS, null) ?: return emptyList()
            return try {
                json.decodeFromString<List<PendingSessionCompletion>>(raw)
            } catch (t: Throwable) {
                Log.w(tag, "Corrupted or unreadable encrypted queue data — returning empty list: ${t.message}")
                emptyList()
            }
        }
    }

    override fun remove(sessionUuid: String) {
        if (sessionUuid.isBlank()) return
        synchronized(lock) {
            val current = getPending().toMutableList()
            val removed = current.removeAll { it.sessionUuid == sessionUuid }
            if (removed) {
                persist(current)
            }
        }
    }

    override fun clear() {
        synchronized(lock) {
            // commit() is synchronous — ensures the clear survives an immediate process termination.
            encryptedPreferences?.edit()?.remove(KEY_PENDING_SESSIONS)?.commit()
        }
    }

    /**
     * Writes the queue atomically using commit() (synchronous) so that in-flight
     * entries survive process kill between the write and the OS flush that apply()
     * would have deferred.
     */
    private fun persist(list: List<PendingSessionCompletion>) {
        val prefs = encryptedPreferences ?: run {
            Log.e(tag, "Cannot persist sync queue — encrypted preferences unavailable.")
            return
        }
        val serialized = json.encodeToString(list)
        // commit() — synchronous, blocks until written, safe across process kills.
        prefs.edit().putString(KEY_PENDING_SESSIONS, serialized).commit()
    }

    companion object {
        /** New encrypted store (AES-256-GCM, Keystore-backed). */
        private const val ENCRYPTED_PREFS_NAME = "smamove_movetrack_sync_queue_encrypted"

        /** Legacy plaintext store name — used only for migration detection. */
        internal const val LEGACY_PREFS_NAME = "smamove_movetrack_sync_queue"

        private const val KEY_PENDING_SESSIONS = "pending_session_completions"
    }
}

/**
 * In-memory synchronization queue for unit testing and non-Android test environments.
 */
class InMemoryMoveTrackSyncQueue : MoveTrackSyncQueue {

    private val queue = Collections.synchronizedList(mutableListOf<PendingSessionCompletion>())

    override fun enqueue(sessionUuid: String, durationSeconds: Int) {
        if (sessionUuid.isBlank()) return
        synchronized(queue) {
            if (queue.none { it.sessionUuid == sessionUuid }) {
                queue.add(
                    PendingSessionCompletion(
                        sessionUuid = sessionUuid,
                        durationSeconds = durationSeconds.coerceIn(1, 86400)
                    )
                )
            }
        }
    }

    override fun getPending(): List<PendingSessionCompletion> {
        synchronized(queue) {
            return queue.toList()
        }
    }

    override fun remove(sessionUuid: String) {
        synchronized(queue) {
            queue.removeAll { it.sessionUuid == sessionUuid }
        }
    }

    override fun clear() {
        synchronized(queue) {
            queue.clear()
        }
    }
}
