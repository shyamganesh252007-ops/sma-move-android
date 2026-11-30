package com.smamove.android.core.accessibility

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class AccessibilityPreferencesRepositoryTest {

    private lateinit var fakePrefs: FakeSharedPreferences
    private lateinit var fakeContext: Context
    private lateinit var repository: AccessibilityPreferencesRepository

    @Before
    fun setUp() {
        fakePrefs = FakeSharedPreferences()
        fakeContext = TestContext(fakePrefs)
        repository = AccessibilityPreferencesRepository(fakeContext, fakePrefs)
    }

    @Test
    fun initialState_reflectsDefaultsWhenNoPreferencesSaved() {
        val state = repository.state.value
        assertFalse("Default text scaling should be disabled", state.textScaling)
        assertFalse("Default high contrast should be disabled", state.highContrast)
        assertFalse("Default reduced motion should be disabled", state.reducedMotion)
        assertTrue("Default generous touch targets should be enabled", state.generousTouchTargets)
        assertTrue("Default gesture navigation should be enabled", state.gestureNavigationEnabled)
        assertTrue("Default single tap confirmation should be enabled", state.singleTapConfirmation)
        assertEquals(1.0f, state.interactionSensitivity, 0.01f)
    }

    @Test
    fun setTextScaling_updatesStateAndPersistsToSharedPreferences() {
        repository.setTextScaling(true)
        assertTrue(repository.state.value.textScaling)
        assertTrue(fakePrefs.getBoolean(AccessibilityPreferencesRepository.KEY_TEXT_SCALING, false))

        repository.setTextScaling(false)
        assertFalse(repository.state.value.textScaling)
        assertFalse(fakePrefs.getBoolean(AccessibilityPreferencesRepository.KEY_TEXT_SCALING, true))
    }

    @Test
    fun setHighContrast_updatesStateAndPersistsToSharedPreferences() {
        repository.setHighContrast(true)
        assertTrue(repository.state.value.highContrast)
        assertTrue(fakePrefs.getBoolean(AccessibilityPreferencesRepository.KEY_HIGH_CONTRAST, false))

        repository.setHighContrast(false)
        assertFalse(repository.state.value.highContrast)
        assertFalse(fakePrefs.getBoolean(AccessibilityPreferencesRepository.KEY_HIGH_CONTRAST, true))
    }

    @Test
    fun setReducedMotion_updatesStateAndPersistsToSharedPreferences() {
        repository.setReducedMotion(true)
        assertTrue(repository.state.value.reducedMotion)
        assertTrue(fakePrefs.getBoolean(AccessibilityPreferencesRepository.KEY_REDUCED_MOTION, false))

        repository.setReducedMotion(false)
        assertFalse(repository.state.value.reducedMotion)
        assertFalse(fakePrefs.getBoolean(AccessibilityPreferencesRepository.KEY_REDUCED_MOTION, true))
    }

    @Test
    fun setGenerousTouchTargets_updatesStateAndPersistsToSharedPreferences() {
        repository.setGenerousTouchTargets(false)
        assertFalse(repository.state.value.generousTouchTargets)
        assertFalse(fakePrefs.getBoolean(AccessibilityPreferencesRepository.KEY_GENEROUS_TOUCH, true))

        repository.setGenerousTouchTargets(true)
        assertTrue(repository.state.value.generousTouchTargets)
        assertTrue(fakePrefs.getBoolean(AccessibilityPreferencesRepository.KEY_GENEROUS_TOUCH, false))
    }

    @Test
    fun setGestureNavigationEnabled_updatesStateAndPersistsToSharedPreferences() {
        repository.setGestureNavigationEnabled(false)
        assertFalse(repository.state.value.gestureNavigationEnabled)
        assertFalse(fakePrefs.getBoolean(AccessibilityPreferencesRepository.KEY_GESTURE_NAV, true))

        repository.setGestureNavigationEnabled(true)
        assertTrue(repository.state.value.gestureNavigationEnabled)
        assertTrue(fakePrefs.getBoolean(AccessibilityPreferencesRepository.KEY_GESTURE_NAV, false))
    }

    @Test
    fun setSingleTapConfirmation_updatesStateAndPersistsToSharedPreferences() {
        repository.setSingleTapConfirmation(false)
        assertFalse(repository.state.value.singleTapConfirmation)
        assertFalse(fakePrefs.getBoolean(AccessibilityPreferencesRepository.KEY_SINGLE_TAP, true))

        repository.setSingleTapConfirmation(true)
        assertTrue(repository.state.value.singleTapConfirmation)
        assertTrue(fakePrefs.getBoolean(AccessibilityPreferencesRepository.KEY_SINGLE_TAP, false))
    }

    @Test
    fun setInteractionSensitivity_updatesStateAndPersistsToSharedPreferences() {
        repository.setInteractionSensitivity(1.5f)
        assertEquals(1.5f, repository.state.value.interactionSensitivity, 0.01f)
        assertEquals(1.5f, fakePrefs.getFloat(AccessibilityPreferencesRepository.KEY_SENSITIVITY, 0f), 0.01f)
    }

    @Test
    fun buttonMinHeightDp_adaptsToGenerousTouchTargets() {
        repository.setGenerousTouchTargets(true)
        assertEquals(56, repository.state.value.buttonMinHeightDp)

        repository.setGenerousTouchTargets(false)
        assertEquals(52, repository.state.value.buttonMinHeightDp)
    }

    @Test
    fun cleanup_executesWithoutError() {
        repository.cleanup()
    }

    private class FakeSharedPreferences : SharedPreferences {
        private val data = mutableMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = data.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? = (data[key] as? String) ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            @Suppress("UNCHECKED_CAST") (data[key] as? MutableSet<String>) ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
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
                if (clearAll) data.clear()
                toRemove.forEach { data.remove(it) }
                data.putAll(temp)
            }
        }
    }

    private class TestContext(private val prefs: SharedPreferences) : ContextWrapper(null) {
        override fun getSystemService(name: String): Any? = null
        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = prefs
        override fun getPackageName(): String = "com.smamove.android"
        override fun getApplicationContext(): Context = this
    }
}
