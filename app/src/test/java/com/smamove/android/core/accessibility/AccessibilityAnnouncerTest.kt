package com.smamove.android.core.accessibility

import android.content.Context
import android.content.ContextWrapper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccessibilityAnnouncerTest {

    private lateinit var fakeContext: Context

    @Before
    fun setUp() {
        AccessibilityAnnouncer.resetForTests()
        fakeContext = object : ContextWrapper(null) {
            override fun getSystemService(name: String): Any? = null
            override fun getPackageName(): String = "com.smamove.android"
            override fun getApplicationContext(): Context = this
        }
    }

    @Test
    fun announce_emitsMessageToAnnouncementsFlow() = runTest {
        val collected = mutableListOf<String>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            AccessibilityAnnouncer.announcements.collect { collected.add(it) }
        }

        AccessibilityAnnouncer.announce(fakeContext, "Welcome to SMA-Move")
        runCurrent()

        assertTrue("Announcement should be emitted", collected.contains("Welcome to SMA-Move"))
    }

    @Test
    fun announce_debouncesImmediateDuplicateMessages() = runTest {
        val collected = mutableListOf<String>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            AccessibilityAnnouncer.announcements.collect { collected.add(it) }
        }

        AccessibilityAnnouncer.announce(fakeContext, "Same notice")
        AccessibilityAnnouncer.announce(fakeContext, "Same notice")
        runCurrent()

        assertEquals("Immediate duplicate announcement should be debounced", 1, collected.count { it == "Same notice" })
    }

    @Test
    fun announce_withForceTrue_bypassesDebounce() = runTest {
        val collected = mutableListOf<String>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            AccessibilityAnnouncer.announcements.collect { collected.add(it) }
        }

        AccessibilityAnnouncer.announce(fakeContext, "Urgent alert", force = false)
        AccessibilityAnnouncer.announce(fakeContext, "Urgent alert", force = true)
        runCurrent()

        assertEquals("Forced duplicate announcement should not be debounced", 2, collected.count { it == "Urgent alert" })
    }

    @Test
    fun announce_ignoresBlankOrEmptyStrings() = runTest {
        val collected = mutableListOf<String>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            AccessibilityAnnouncer.announcements.collect { collected.add(it) }
        }

        AccessibilityAnnouncer.announce(fakeContext, "")
        AccessibilityAnnouncer.announce(fakeContext, "   ")
        runCurrent()

        assertTrue("Blank announcements should be ignored", collected.isEmpty())
    }

    @Test
    fun highLevelAnnouncers_dispatchAppropriateMessages() = runTest {
        val collected = mutableListOf<String>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            AccessibilityAnnouncer.announcements.collect { collected.add(it) }
        }

        AccessibilityAnnouncer.announceLoginSuccess(fakeContext, "Jane Doe")
        runCurrent()
        assertTrue(collected.any { it.contains("Sign in successful") && it.contains("Jane Doe") })

        AccessibilityAnnouncer.announceLoginFailure(fakeContext, "Invalid credentials")
        runCurrent()
        assertTrue(collected.any { it.contains("Sign in failed") && it.contains("Invalid credentials") })

        AccessibilityAnnouncer.announceSessionExpired(fakeContext)
        runCurrent()
        assertTrue(collected.any { it.contains("session has expired") })

        AccessibilityAnnouncer.announceTaskToggled(fakeContext, "Cough Assist", true)
        runCurrent()
        assertTrue(collected.any { it.contains("Cough Assist") && it.contains("marked as completed") })

        AccessibilityAnnouncer.announceTaskToggled(fakeContext, "Cough Assist", false)
        runCurrent()
        assertTrue(collected.any { it.contains("Cough Assist") && it.contains("marked as not completed") })

        AccessibilityAnnouncer.announceWellbeingSaved(fakeContext)
        runCurrent()
        assertTrue(collected.any { it.contains("Wellbeing check-in saved") })

        AccessibilityAnnouncer.announcePermissionChanged(fakeContext, "Caregiver", true)
        runCurrent()
        assertTrue(collected.any { it.contains("Caregiver") && it.contains("granted") })

        AccessibilityAnnouncer.announcePermissionChanged(fakeContext, "Caregiver", false)
        runCurrent()
        assertTrue(collected.any { it.contains("Caregiver") && it.contains("revoked") })

        AccessibilityAnnouncer.announceInvitationAccepted(fakeContext, "John Doe")
        runCurrent()
        assertTrue(collected.any { it.contains("Invitation accepted") && it.contains("John Doe") })

        AccessibilityAnnouncer.announcePinLockout(fakeContext, 30L)
        runCurrent()
        assertTrue(collected.any { it.contains("Keypad locked") && it.contains("30") })

        AccessibilityAnnouncer.announcePinUnlockSuccess(fakeContext)
        runCurrent()
        assertTrue(collected.any { it.contains("PIN verified successfully") })

        AccessibilityAnnouncer.announceCameraConsentChanged(fakeContext, true)
        runCurrent()
        assertTrue(collected.any { it.contains("camera motion tracking") && it.contains("enabled") })

        AccessibilityAnnouncer.announceTabNavigated(fakeContext, "Daily Care Plan")
        runCurrent()
        assertTrue(collected.any { it.contains("Navigated to Daily Care Plan") })
    }
}
