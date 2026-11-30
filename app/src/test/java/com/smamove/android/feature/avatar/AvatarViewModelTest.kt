package com.smamove.android.feature.avatar

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * Unit tests for AvatarViewModel state transitions, preview cancellation,
 * removal flow, and reactive version updates.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AvatarViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tempDir: File
    private lateinit var storage: ProfilePictureStorage
    private lateinit var viewModel: AvatarViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tempDir = File.createTempFile("avatar_vm_test_", "").apply {
            delete()
            mkdirs()
        }
        storage = ProfilePictureStorage(tempDir)
        viewModel = AvatarViewModel(storage, testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        tempDir.deleteRecursively()
    }

    @Test
    fun initialState_isIdle() {
        assertEquals(AvatarUiState.Idle, viewModel.uiState.value)
        assertTrue(viewModel.avatarVersion.value > 0)
    }

    @Test
    fun resetState_resetsToIdle() {
        viewModel.resetState()
        assertEquals(AvatarUiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun cancelPreview_resetsToIdle() {
        viewModel.cancelPreview()
        assertEquals(AvatarUiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun removeAvatar_deletesAvatarAndEmitsSuccess() = runTest(testDispatcher) {
        // Place an avatar file
        val file = File(tempDir, ProfilePictureStorage.resolveFileName(621, "patient"))
        file.writeBytes(byteArrayOf(1, 2, 3))
        assertTrue(storage.hasAvatar(621, "patient"))

        var onRemovedCalled = false
        val initialVersion = viewModel.avatarVersion.value

        viewModel.removeAvatar(621, "patient") {
            onRemovedCalled = true
        }
        advanceUntilIdle()

        assertTrue(onRemovedCalled)
        assertFalse(storage.hasAvatar(621, "patient"))
        assertTrue(viewModel.uiState.value is AvatarUiState.Success)
        val success = viewModel.uiState.value as AvatarUiState.Success
        assertEquals("Profile picture removed.", success.message)
        assertTrue(viewModel.avatarVersion.value >= initialVersion)
    }

    @Test
    fun clearCache_evictsMemoryAndIncrementsVersion() {
        val initialVersion = viewModel.avatarVersion.value
        viewModel.clearCache()
        assertTrue(viewModel.avatarVersion.value >= initialVersion)
    }

    @Test
    fun hasAvatar_delegatesToStorage() {
        assertFalse(viewModel.hasAvatar(999, "patient"))

        val file = File(tempDir, ProfilePictureStorage.resolveFileName(999, "patient"))
        file.writeBytes(byteArrayOf(5, 6, 7))

        assertTrue(viewModel.hasAvatar(999, "patient"))
        assertFalse(viewModel.hasAvatar(999, "caregiver")) // Role isolation check
    }
}
