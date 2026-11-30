package com.smamove.android.feature.avatar

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.smamove.android.core.network.NetworkResult
import com.smamove.android.feature.auth.AuthRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * UI State for Profile Picture management bottom sheet & picker dialog.
 */
sealed interface AvatarUiState {
    data object Idle : AvatarUiState
    data class Preview(val bitmap: Bitmap, val uri: Uri, val sizeKb: Long) : AvatarUiState
    data object Saving : AvatarUiState
    data class Success(val message: String) : AvatarUiState
    data class Error(val message: String) : AvatarUiState
}

/**
 * Production ViewModel managing role-isolated profile picture operations:
 * - Image selection & preview cropping
 * - Format & 5MB file validation
 * - Saving cropped avatar to isolated local storage
 * - Secure authenticated cloud synchronization across devices
 * - Clear synchronization state (Synced, Uploading, Offline - saved locally, Sync pending, Upload failed)
 * - Safe offline behavior without false cloud synchronization claims
 * - Remote and local avatar removal
 * - In-memory cache invalidation on account switch/logout
 */
class AvatarViewModel(
    private val storage: ProfilePictureStorage,
    private val repository: AvatarRepository? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    /**
     * Secondary constructor for tests or callers without repository.
     */
    constructor(
        storage: ProfilePictureStorage,
        ioDispatcher: CoroutineDispatcher
    ) : this(storage, null, ioDispatcher)

    private val _uiState = MutableStateFlow<AvatarUiState>(AvatarUiState.Idle)
    val uiState: StateFlow<AvatarUiState> = _uiState.asStateFlow()

    // Synchronization state tracking cloud sync progress and network reachability
    private val _syncStatus = MutableStateFlow<AvatarSyncStatus>(AvatarSyncStatus.IDLE)
    val syncStatus: StateFlow<AvatarSyncStatus> = _syncStatus.asStateFlow()

    // Reactive counter incremented whenever an avatar is saved, synced, or removed
    private val _avatarVersion = MutableStateFlow(System.currentTimeMillis())
    val avatarVersion: StateFlow<Long> = _avatarVersion.asStateFlow()

    /**
     * Initializes current sync status for the given user and role from persistent storage.
     */
    fun loadSyncStatus(userId: Int, role: String) {
        if (userId <= 0) return
        val current = storage.getSyncStatus(userId, role)
        _syncStatus.value = current
    }

    /**
     * Called when user picks an image from SAF or Photo Picker.
     */
    fun onImageSelected(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.value = AvatarUiState.Saving
            val result = withContext(ioDispatcher) {
                storage.decodeAndCropSquare(context, uri)
            }

            result.fold(
                onSuccess = { croppedBitmap ->
                    val sizeKb = (context.contentResolver.openInputStream(uri)?.available() ?: 0) / 1024L
                    _uiState.value = AvatarUiState.Preview(croppedBitmap, uri, sizeKb)
                },
                onFailure = { error ->
                    _uiState.value = AvatarUiState.Error(error.message ?: "Failed to process selected image.")
                }
            )
        }
    }

    /**
     * Confirms saving the cropped preview bitmap as the user's active profile picture:
     * 1. Preserves existing local avatar until save succeeds.
     * 2. Saves to isolated local storage so image is immediately active.
     * 3. Uploads to authenticated cloud endpoint if repository is configured with revision check.
     * 4. Updates synchronization state accurately based on network outcome (Synced, Offline, Conflict, Failed).
     */
    fun confirmSaveAvatar(
        userId: Int,
        role: String,
        force: Boolean = false,
        onSaved: () -> Unit = {}
    ) {
        val currentState = _uiState.value
        if (currentState !is AvatarUiState.Preview) return
        val previewBitmap = currentState.bitmap

        viewModelScope.launch {
            _uiState.value = AvatarUiState.Saving

            // Step 1: Save locally first for instant offline availability
            val localResult = withContext(ioDispatcher) {
                storage.saveAvatar(userId, role, previewBitmap)
            }

            if (localResult.isFailure) {
                val err = localResult.exceptionOrNull()?.message ?: "Failed to save profile picture locally."
                _uiState.value = AvatarUiState.Error(err)
                return@launch
            }

            _avatarVersion.value = System.currentTimeMillis()

            // Step 2: If repository is absent, record local-only state
            val repo = repository
            if (repo == null) {
                storage.setSyncStatus(userId, role, AvatarSyncStatus.SAVED_LOCALLY_OFFLINE)
                _syncStatus.value = AvatarSyncStatus.SAVED_LOCALLY_OFFLINE
                _uiState.value = AvatarUiState.Success("Profile picture saved locally.")
                onSaved()
                return@launch
            }

            // Step 3: Upload to cloud storage
            _syncStatus.value = AvatarSyncStatus.UPLOADING
            storage.setSyncStatus(userId, role, AvatarSyncStatus.UPLOADING)

            val localFile = storage.getAvatarFile(userId, role)
            if (localFile == null || !localFile.exists()) {
                storage.setSyncStatus(userId, role, AvatarSyncStatus.UPLOAD_FAILED, "Saved avatar file missing on disk.")
                _syncStatus.value = AvatarSyncStatus.UPLOAD_FAILED
                _uiState.value = AvatarUiState.Error("Saved avatar file missing on disk.")
                return@launch
            }

            val expectedRev = if (force) null else storage.getServerRevision(userId, role).takeIf { it > 0 }
            val uploadResult = withContext(ioDispatcher) {
                repo.uploadAvatar(localFile, "image/png", expectedRevision = expectedRev, force = force)
            }

            when (uploadResult) {
                is NetworkResult.Success -> {
                    uploadResult.data.revision.takeIf { it > 0 }?.let { newRev ->
                        storage.setServerRevision(userId, role, newRev)
                    }
                    storage.setSyncStatus(userId, role, AvatarSyncStatus.SYNCED)
                    _syncStatus.value = AvatarSyncStatus.SYNCED
                    _avatarVersion.value = System.currentTimeMillis()
                    _uiState.value = AvatarUiState.Success("Profile picture updated and synced with cloud.")
                    onSaved()
                }
                is NetworkResult.Error -> {
                    if (uploadResult.statusCode == 409) {
                        // Conflict detected: Remote avatar was modified by another device
                        storage.setSyncStatus(userId, role, AvatarSyncStatus.CONFLICT, uploadResult.message)
                        _syncStatus.value = AvatarSyncStatus.CONFLICT
                        _uiState.value = AvatarUiState.Error(
                            uploadResult.message.ifBlank { "Conflict: Another device has updated the profile picture." }
                        )
                    } else {
                        val isOffline = uploadResult.statusCode == null || uploadResult.statusCode == 0
                        if (isOffline) {
                            // Offline: Saved locally, pending cloud synchronization
                            storage.setSyncStatus(
                                userId, role,
                                AvatarSyncStatus.SAVED_LOCALLY_OFFLINE,
                                uploadResult.message
                            )
                            _syncStatus.value = AvatarSyncStatus.SAVED_LOCALLY_OFFLINE
                            _uiState.value = AvatarUiState.Success("Saved locally. Cloud synchronization pending (offline).")
                            onSaved()
                        } else {
                            // Server rejected upload (e.g. 422 format or 403 authorization)
                            storage.setSyncStatus(
                                userId, role,
                                AvatarSyncStatus.UPLOAD_FAILED,
                                uploadResult.message
                            )
                            _syncStatus.value = AvatarSyncStatus.UPLOAD_FAILED
                            _uiState.value = AvatarUiState.Error(
                                uploadResult.message.ifBlank { "Cloud upload rejected by server." }
                            )
                        }
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Cancels image preview and returns to idle.
     */
    fun cancelPreview() {
        val current = _uiState.value
        if (current is AvatarUiState.Preview) {
            current.bitmap.recycle()
        }
        _uiState.value = AvatarUiState.Idle
    }

    /**
     * Removes profile picture locally and remotely:
     * - Deletes remote avatar through authenticated endpoint.
     * - Clears local cached avatar.
     * - Reverts to role-specific initials fallback.
     * - Handles offline deletion gracefully without false server sync claims.
     */
    fun removeAvatar(userId: Int, role: String, onRemoved: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.value = AvatarUiState.Saving

            val repo = repository
            if (repo == null) {
                withContext(ioDispatcher) {
                    storage.removeAvatar(userId, role)
                    storage.setServerRevision(userId, role, 0)
                    storage.setSyncStatus(userId, role, AvatarSyncStatus.IDLE)
                }
                _syncStatus.value = AvatarSyncStatus.IDLE
                _avatarVersion.value = System.currentTimeMillis()
                _uiState.value = AvatarUiState.Success("Profile picture removed.")
                onRemoved()
                return@launch
            }

            val deleteResult = withContext(ioDispatcher) {
                repo.deleteAvatar()
            }

            when (deleteResult) {
                is NetworkResult.Success -> {
                    withContext(ioDispatcher) {
                        storage.removeAvatar(userId, role)
                        storage.setServerRevision(userId, role, 0)
                        storage.setSyncStatus(userId, role, AvatarSyncStatus.IDLE)
                    }
                    _syncStatus.value = AvatarSyncStatus.IDLE
                    _avatarVersion.value = System.currentTimeMillis()
                    _uiState.value = AvatarUiState.Success("Profile picture removed and synced with cloud.")
                    onRemoved()
                }
                is NetworkResult.Error -> {
                    val isOffline = deleteResult.statusCode == null || deleteResult.statusCode == 0
                    if (isOffline) {
                        // Offline deletion: remove local immediately, mark pending remote deletion
                        withContext(ioDispatcher) {
                            storage.removeAvatar(userId, role)
                            storage.setServerRevision(userId, role, 0)
                            storage.setSyncStatus(
                                userId, role,
                                AvatarSyncStatus.SYNC_PENDING,
                                "Remote deletion pending."
                            )
                        }
                        _syncStatus.value = AvatarSyncStatus.SYNC_PENDING
                        _avatarVersion.value = System.currentTimeMillis()
                        _uiState.value = AvatarUiState.Success("Removed locally. Cloud deletion pending (offline).")
                        onRemoved()
                    } else if (deleteResult.statusCode == 404) {
                        // Already deleted on server
                        withContext(ioDispatcher) {
                            storage.removeAvatar(userId, role)
                            storage.setServerRevision(userId, role, 0)
                            storage.setSyncStatus(userId, role, AvatarSyncStatus.IDLE)
                        }
                        _syncStatus.value = AvatarSyncStatus.IDLE
                        _avatarVersion.value = System.currentTimeMillis()
                        _uiState.value = AvatarUiState.Success("Profile picture removed.")
                        onRemoved()
                    } else {
                        _uiState.value = AvatarUiState.Error(
                            deleteResult.message.ifBlank { "Failed to remove avatar from server." }
                        )
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Synchronizes authenticated account's avatar from cloud storage onto this device
     * (e.g. after login on a new device or fresh install).
     */
    fun syncFromCloud(userId: Int, role: String) {
        if (userId <= 0) return
        val repo = repository ?: return

        // Avoid interrupting in-progress uploads
        if (_syncStatus.value == AvatarSyncStatus.UPLOADING) return

        // If local changes are pending sync, do not overwrite with stale cloud data
        if (storage.isPendingSync(userId, role) && storage.hasAvatar(userId, role)) {
            return
        }

        viewModelScope.launch {
            val metaResult = withContext(ioDispatcher) {
                repo.getAvatarMetadata(userId)
            }

            when (metaResult) {
                is NetworkResult.Success -> {
                    val meta = metaResult.data
                    if (meta.hasAvatar) {
                        // Cloud has an active avatar: download binary image
                        val downloadResult = withContext(ioDispatcher) {
                            repo.downloadAvatarImage(userId)
                        }
                        if (downloadResult is NetworkResult.Success) {
                            withContext(ioDispatcher) {
                                storage.saveAvatarBytes(userId, role, downloadResult.data)
                                storage.setServerRevision(userId, role, meta.revision)
                                storage.setSyncStatus(userId, role, AvatarSyncStatus.SYNCED)
                            }
                            _syncStatus.value = AvatarSyncStatus.SYNCED
                            _avatarVersion.value = System.currentTimeMillis()
                        }
                    } else {
                        // Cloud has no avatar
                        if (storage.hasAvatar(userId, role) && !storage.isPendingSync(userId, role)) {
                            withContext(ioDispatcher) {
                                storage.removeAvatar(userId, role)
                                storage.setServerRevision(userId, role, 0)
                                storage.setSyncStatus(userId, role, AvatarSyncStatus.IDLE)
                            }
                            _syncStatus.value = AvatarSyncStatus.IDLE
                            _avatarVersion.value = System.currentTimeMillis()
                        } else if (!storage.hasAvatar(userId, role)) {
                            storage.setServerRevision(userId, role, 0)
                            storage.setSyncStatus(userId, role, AvatarSyncStatus.IDLE)
                            _syncStatus.value = AvatarSyncStatus.IDLE
                        }
                    }
                }
                is NetworkResult.Error -> {
                    // Network unavailable: keep whatever is cached locally without claiming cloud sync
                    if (storage.hasAvatar(userId, role)) {
                        _syncStatus.value = AvatarSyncStatus.SAVED_LOCALLY_OFFLINE
                    }
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Retries pending cloud synchronization for local avatar.
     * Guards against overriding remote updates when a conflict is detected.
     */
    fun retryPendingSync(userId: Int, role: String, onFinished: () -> Unit = {}) {
        // If conflict is present, require explicit conflict resolution choice
        if (storage.getSyncStatus(userId, role) == AvatarSyncStatus.CONFLICT) {
            _syncStatus.value = AvatarSyncStatus.CONFLICT
            onFinished()
            return
        }

        val repo = repository ?: return
        val localFile = storage.getAvatarFile(userId, role)

        if (localFile == null || !localFile.exists()) {
            // Local file doesn't exist; check if pending delete
            if (storage.getSyncStatus(userId, role) == AvatarSyncStatus.SYNC_PENDING) {
                viewModelScope.launch {
                    val result = withContext(ioDispatcher) { repo.deleteAvatar() }
                    if (result is NetworkResult.Success || (result is NetworkResult.Error && result.statusCode == 404)) {
                        storage.setSyncStatus(userId, role, AvatarSyncStatus.IDLE)
                        _syncStatus.value = AvatarSyncStatus.IDLE
                        _uiState.value = AvatarUiState.Success("Cloud deletion completed.")
                    }
                    onFinished()
                }
            }
            return
        }

        viewModelScope.launch {
            _syncStatus.value = AvatarSyncStatus.UPLOADING
            val expectedRev = storage.getServerRevision(userId, role).takeIf { it > 0 }
            val uploadResult = withContext(ioDispatcher) {
                repo.uploadAvatar(localFile, "image/png", expectedRevision = expectedRev, force = false)
            }

            when (uploadResult) {
                is NetworkResult.Success -> {
                    uploadResult.data.revision.takeIf { it > 0 }?.let { newRev ->
                        storage.setServerRevision(userId, role, newRev)
                    }
                    storage.setSyncStatus(userId, role, AvatarSyncStatus.SYNCED)
                    _syncStatus.value = AvatarSyncStatus.SYNCED
                    _avatarVersion.value = System.currentTimeMillis()
                    _uiState.value = AvatarUiState.Success("Cloud synchronization complete.")
                }
                is NetworkResult.Error -> {
                    if (uploadResult.statusCode == 409) {
                        storage.setSyncStatus(userId, role, AvatarSyncStatus.CONFLICT, uploadResult.message)
                        _syncStatus.value = AvatarSyncStatus.CONFLICT
                        _uiState.value = AvatarUiState.Error(
                            uploadResult.message.ifBlank { "Conflict: Another device has updated the profile picture." }
                        )
                    } else {
                        val isOffline = uploadResult.statusCode == null || uploadResult.statusCode == 0
                        val status = if (isOffline) AvatarSyncStatus.SAVED_LOCALLY_OFFLINE else AvatarSyncStatus.UPLOAD_FAILED
                        storage.setSyncStatus(userId, role, status, uploadResult.message)
                        _syncStatus.value = status
                        _uiState.value = AvatarUiState.Error(uploadResult.message.ifBlank { "Synchronization retry failed." })
                    }
                }
                is NetworkResult.Loading -> Unit
            }
            onFinished()
        }
    }

    /**
     * Resolves a synchronization conflict by discarding local changes and pulling the latest cloud avatar.
     */
    fun resolveConflictKeepCloud(userId: Int, role: String, onResolved: () -> Unit = {}) {
        val repo = repository ?: return
        viewModelScope.launch {
            _uiState.value = AvatarUiState.Saving
            val metaResult = withContext(ioDispatcher) { repo.getAvatarMetadata(userId) }
            if (metaResult is NetworkResult.Success && metaResult.data.hasAvatar) {
                val downloadResult = withContext(ioDispatcher) { repo.downloadAvatarImage(userId) }
                if (downloadResult is NetworkResult.Success) {
                    withContext(ioDispatcher) {
                        storage.saveAvatarBytes(userId, role, downloadResult.data)
                        storage.setServerRevision(userId, role, metaResult.data.revision)
                        storage.setSyncStatus(userId, role, AvatarSyncStatus.SYNCED)
                    }
                    _syncStatus.value = AvatarSyncStatus.SYNCED
                    _avatarVersion.value = System.currentTimeMillis()
                    _uiState.value = AvatarUiState.Success("Cloud profile picture preserved.")
                    onResolved()
                    return@launch
                }
            } else if (metaResult is NetworkResult.Success && !metaResult.data.hasAvatar) {
                withContext(ioDispatcher) {
                    storage.removeAvatar(userId, role)
                    storage.setServerRevision(userId, role, 0)
                    storage.setSyncStatus(userId, role, AvatarSyncStatus.IDLE)
                }
                _syncStatus.value = AvatarSyncStatus.IDLE
                _avatarVersion.value = System.currentTimeMillis()
                _uiState.value = AvatarUiState.Success("Cloud state matched (no avatar).")
                onResolved()
                return@launch
            }
            _uiState.value = AvatarUiState.Error("Failed to fetch cloud avatar to resolve conflict.")
        }
    }

    /**
     * Resolves a synchronization conflict by forcing the local profile picture onto the cloud.
     */
    fun resolveConflictOverwriteCloud(userId: Int, role: String, onResolved: () -> Unit = {}) {
        val repo = repository ?: return
        val localFile = storage.getAvatarFile(userId, role)
        if (localFile == null || !localFile.exists()) {
            _uiState.value = AvatarUiState.Error("Local avatar file not found.")
            return
        }

        viewModelScope.launch {
            _uiState.value = AvatarUiState.Saving
            _syncStatus.value = AvatarSyncStatus.UPLOADING
            val uploadResult = withContext(ioDispatcher) {
                repo.uploadAvatar(localFile, "image/png", expectedRevision = null, force = true)
            }

            when (uploadResult) {
                is NetworkResult.Success -> {
                    uploadResult.data.revision.takeIf { it > 0 }?.let { newRev ->
                        storage.setServerRevision(userId, role, newRev)
                    }
                    storage.setSyncStatus(userId, role, AvatarSyncStatus.SYNCED)
                    _syncStatus.value = AvatarSyncStatus.SYNCED
                    _avatarVersion.value = System.currentTimeMillis()
                    _uiState.value = AvatarUiState.Success("Profile picture updated and cloud overwritten.")
                    onResolved()
                }
                is NetworkResult.Error -> {
                    storage.setSyncStatus(userId, role, AvatarSyncStatus.UPLOAD_FAILED, uploadResult.message)
                    _syncStatus.value = AvatarSyncStatus.UPLOAD_FAILED
                    _uiState.value = AvatarUiState.Error(
                        uploadResult.message.ifBlank { "Failed to overwrite cloud avatar." }
                    )
                }
                is NetworkResult.Loading -> Unit
            }
        }
    }

    /**
     * Dismisses error or success messages back to Idle.
     */
    fun resetState() {
        _uiState.value = AvatarUiState.Idle
    }

    /**
     * Checks if an avatar exists for the user.
     */
    fun hasAvatar(userId: Int, role: String): Boolean {
        return storage.hasAvatar(userId, role)
    }

    /**
     * Retrieves avatar bitmap directly.
     */
    fun getAvatarBitmap(userId: Int, role: String): Bitmap? {
        return storage.getAvatarBitmap(userId, role)
    }

    /**
     * Clears in-memory cache upon user logout or account switch.
     */
    fun clearCache() {
        storage.clearMemoryCache()
        _syncStatus.value = AvatarSyncStatus.IDLE
        _avatarVersion.value = System.currentTimeMillis()
    }
}

/**
 * Factory for creating [AvatarViewModel] instances with automatic repository wiring.
 */
class AvatarViewModelFactory(
    private val storage: ProfilePictureStorage,
    private val repository: AvatarRepository? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AvatarViewModel::class.java)) {
            val resolvedRepo = repository ?: try {
                AuthRepository.getDefaultApiService()?.let { AvatarRepository(it) }
            } catch (e: Exception) {
                null
            }
            return AvatarViewModel(storage, resolvedRepo, ioDispatcher) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
