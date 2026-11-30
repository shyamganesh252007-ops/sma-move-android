package com.smamove.android.core.security

import android.content.SharedPreferences
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.security.SecureRandom

class AppLockSecurityManagerTest {

    private lateinit var fakePrefs: InMemorySharedPreferences
    private lateinit var lockManager: AppLockSecurityManager

    @Before
    fun setUp() {
        fakePrefs = InMemorySharedPreferences()
        lockManager = AppLockSecurityManager(fakePrefs, SecureRandom())
    }

    // =========================================================================
    // 1. PIN Setup
    // =========================================================================

    @Test
    fun setupPin_withValid4DigitPin_succeedsAndEnablesVerification() {
        assertFalse(lockManager.isPinSet())
        val result = lockManager.setupPin("1234")
        assertTrue(result is PinVerificationResult.Success)
        assertTrue(lockManager.isPinSet())

        // Verify correct PIN
        val verifyResult = lockManager.verifyPin("1234")
        assertTrue("Expected Success on matching PIN", verifyResult is PinVerificationResult.Success)
    }

    @Test
    fun setupPin_withValid6DigitPin_succeeds() {
        val result = lockManager.setupPin("987654")
        assertTrue(result is PinVerificationResult.Success)
        assertTrue(lockManager.isPinSet())

        val verifyResult = lockManager.verifyPin("987654")
        assertTrue(verifyResult is PinVerificationResult.Success)
    }

    @Test
    fun setupPin_withInvalidLengthOrNonDigits_returnsInvalidFormat() {
        val shortResult = lockManager.setupPin("123")
        assertTrue(shortResult is PinVerificationResult.InvalidFormat)

        val longResult = lockManager.setupPin("1234567")
        assertTrue(longResult is PinVerificationResult.InvalidFormat)

        val nonDigitResult = lockManager.setupPin("12a4")
        assertTrue(nonDigitResult is PinVerificationResult.InvalidFormat)

        assertFalse(lockManager.isPinSet())
    }

    // =========================================================================
    // 2. PIN Verification & Attempt Tracking
    // =========================================================================

    @Test
    fun verifyPin_withIncorrectPin_returnsIncorrectWithDecreasingAttempts() {
        lockManager.setupPin("4321")

        val result1 = lockManager.verifyPin("0000")
        assertTrue(result1 is PinVerificationResult.Incorrect)
        assertEquals(4, (result1 as PinVerificationResult.Incorrect).attemptsRemaining)
        assertFalse(result1.isNowLockedOut)

        val result2 = lockManager.verifyPin("1111")
        assertTrue(result2 is PinVerificationResult.Incorrect)
        assertEquals(3, (result2 as PinVerificationResult.Incorrect).attemptsRemaining)
        assertFalse(result2.isNowLockedOut)
    }

    @Test
    fun verifyPin_fiveConsecutiveFailures_triggersLockout() {
        lockManager.setupPin("5555")

        // 4 failures
        repeat(4) {
            val res = lockManager.verifyPin("0000")
            assertTrue(res is PinVerificationResult.Incorrect)
            assertFalse((res as PinVerificationResult.Incorrect).isNowLockedOut)
        }

        // 5th failure
        val res5 = lockManager.verifyPin("0000")
        assertTrue(res5 is PinVerificationResult.Incorrect)
        val incorrect5 = res5 as PinVerificationResult.Incorrect
        assertTrue("5th failure must trigger lockout", incorrect5.isNowLockedOut)
        assertEquals(0, incorrect5.attemptsRemaining)

        // Subsequent call while locked out
        assertTrue(lockManager.isLockedOut())
        val lockedRes = lockManager.verifyPin("5555")
        assertTrue("While locked out, verification must return LockedOut", lockedRes is PinVerificationResult.LockedOut)
        assertTrue((lockedRes as PinVerificationResult.LockedOut).secondsRemaining > 0)
    }

    @Test
    fun verifyPin_success_resetsFailedAttempts() {
        lockManager.setupPin("1234")

        // Fail 3 times
        repeat(3) {
            lockManager.verifyPin("9999")
        }

        // Enter correct PIN
        val successRes = lockManager.verifyPin("1234")
        assertTrue(successRes is PinVerificationResult.Success)

        // Next failure should start back at 4 attempts remaining
        val failRes = lockManager.verifyPin("9999")
        assertTrue(failRes is PinVerificationResult.Incorrect)
        assertEquals(4, (failRes as PinVerificationResult.Incorrect).attemptsRemaining)
    }

    // =========================================================================
    // 3. Biometric Success Reset
    // =========================================================================

    @Test
    fun onBiometricSuccess_clearsFailedAttemptsAndLockout() {
        lockManager.setupPin("1234")

        // Fail 4 times
        repeat(4) {
            lockManager.verifyPin("0000")
        }

        // Biometric succeeds
        lockManager.onBiometricSuccess()

        // Attempts must be reset
        val nextFail = lockManager.verifyPin("0000")
        assertTrue(nextFail is PinVerificationResult.Incorrect)
        assertEquals(4, (nextFail as PinVerificationResult.Incorrect).attemptsRemaining)
    }

    // =========================================================================
    // 4. Change PIN
    // =========================================================================

    @Test
    fun changePin_withCorrectCurrentPin_updatesSuccessfully() {
        lockManager.setupPin("1111")

        val changeResult = lockManager.changePin("1111", "2222")
        assertTrue(changeResult is PinVerificationResult.Success)

        // Old PIN fails
        val oldRes = lockManager.verifyPin("1111")
        assertTrue(oldRes is PinVerificationResult.Incorrect)

        // New PIN succeeds
        val newRes = lockManager.verifyPin("2222")
        assertTrue(newRes is PinVerificationResult.Success)
    }

    @Test
    fun changePin_withWrongCurrentPin_failsAndPreservesOldPin() {
        lockManager.setupPin("1111")

        val changeResult = lockManager.changePin("9999", "2222")
        assertTrue(changeResult is PinVerificationResult.Incorrect)

        // Old PIN remains valid
        val oldRes = lockManager.verifyPin("1111")
        assertTrue(oldRes is PinVerificationResult.Success)
    }

    // =========================================================================
    // 5. Remove PIN
    // =========================================================================

    @Test
    fun removePin_withCorrectCurrentPin_clearsPinAndDisablesAppLock() {
        lockManager.setupPin("1234")
        lockManager.setAppLockEnabled(true)
        assertTrue(lockManager.isAppLockEnabled())

        val removeResult = lockManager.removePin("1234")
        assertTrue(removeResult is PinVerificationResult.Success)

        assertFalse(lockManager.isPinSet())
        assertFalse(lockManager.isAppLockEnabled())
    }

    // =========================================================================
    // 6. App Lock Toggle Policies
    // =========================================================================

    @Test
    fun isAppLockEnabled_requiresPinToBeSet() {
        // Without PIN, app lock cannot be enabled
        lockManager.setAppLockEnabled(true)
        assertFalse("App lock must not be enabled when no PIN is set", lockManager.isAppLockEnabled())

        lockManager.setupPin("1234")
        lockManager.setAppLockEnabled(true)
        assertTrue(lockManager.isAppLockEnabled())

        lockManager.setAppLockEnabled(false)
        assertFalse(lockManager.isAppLockEnabled())
    }

    // =========================================================================
    // 7. Auto-Lock Timeout Configuration
    // =========================================================================

    @Test
    fun autoLockTimeout_storesAndRetrievesCorrectly() {
        assertEquals(AutoLockTimeout.IMMEDIATE, lockManager.getAutoLockTimeout())

        lockManager.setAutoLockTimeout(AutoLockTimeout.ONE_MINUTE)
        assertEquals(AutoLockTimeout.ONE_MINUTE, lockManager.getAutoLockTimeout())

        lockManager.setAutoLockTimeout(AutoLockTimeout.FIVE_MINUTES)
        assertEquals(AutoLockTimeout.FIVE_MINUTES, lockManager.getAutoLockTimeout())

        lockManager.setAutoLockTimeout(AutoLockTimeout.FIFTEEN_MINUTES)
        assertEquals(AutoLockTimeout.FIFTEEN_MINUTES, lockManager.getAutoLockTimeout())
    }

    // =========================================================================
    // In-Memory SharedPreferences Fake for Testing
    // =========================================================================

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = mutableMapOf<String, Any?>()
        private val listeners = mutableListOf<SharedPreferences.OnSharedPreferenceChangeListener>()

        override fun getAll(): MutableMap<String, *> = HashMap(data)

        override fun getString(key: String?, defValue: String?): String? =
            (data[key] as? String) ?: defValue

        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? MutableSet<String>) ?: defValues

        override fun getInt(key: String?, defValue: Int): Int =
            (data[key] as? Int) ?: defValue

        override fun getLong(key: String?, defValue: Long): Long =
            (data[key] as? Long) ?: defValue

        override fun getFloat(key: String?, defValue: Float): Float =
            (data[key] as? Float) ?: defValue

        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            (data[key] as? Boolean) ?: defValue

        override fun contains(key: String?): Boolean = data.containsKey(key)

        override fun edit(): SharedPreferences.Editor = EditorImpl()

        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
            listener?.let { listeners.add(it) }
        }

        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
            listeners.remove(listener)
        }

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
                if (clearAll) {
                    data.clear()
                }
                toRemove.forEach { data.remove(it) }
                data.putAll(temp)

                val changedKeys = temp.keys + toRemove
                for (key in changedKeys) {
                    listeners.forEach { it.onSharedPreferenceChanged(this@InMemorySharedPreferences, key) }
                }
            }
        }
    }
}
