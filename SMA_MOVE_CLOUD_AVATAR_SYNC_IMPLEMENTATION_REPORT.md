# SMA-Move — Cloud Profile Picture Synchronization Implementation Report

**Document ID**: `SMA_MOVE_CLOUD_AVATAR_SYNC_IMPLEMENTATION_REPORT.md`  
**Date**: November 23, 2026  
**Status**: Source Implementation Complete — Awaiting Manual Testing & Verification  
**Package**: `com.smamove.android`  
**Backend**: `C:\xampp\htdocs\sma-move-backend`  
**Android**: `C:\Users\SCAD LAB\StudioProjects\sma-move-android`  

---

## 1. Existing Architecture Audit

### 1.1 Android Architecture
- **Language & UI Toolkit**: Kotlin 1.9, Jetpack Compose, Material 3 with CalmCare Design System tokens (`SagePrimary`, `OnSagePrimary`, `WarmStoneBackground`, `SurfaceContainerLow`, `DeepTeal`, `SoftTeal`).
- **State & MVVM**: `AvatarViewModel` utilizing `MutableStateFlow` and `StateFlow` for reactive UI state and version invalidation (`avatarVersion`).
- **Local Storage**: `ProfilePictureStorage` manages on-device persistent files in internal directory `filesDir/avatars/`. Enforces role-isolated file naming (`avatar_user_{userId}_{role}.png`) and in-memory LRU cache (`ProfilePictureMemoryCache`).
- **Network Stack**: Retrofit singleton configured through `ApiClient.kt` with `AuthInterceptor` injecting Bearer tokens, kotlinx.serialization converter with lenient configuration, and 15-second connect/read/write timeouts. Base URL managed dynamically by `ApiConfig.kt` (`http://<lan-ip>/sma-move-backend/api/`).
- **Role Scopes Audited**:
  1. *Patient*: Handled via `ProfileSettingsScreen.kt` and `PatientDashboardScreen.kt`.
  2. *Family / Caregiver*: Handled via `CaregiverDashboardScreen.kt`.
  3. *Healthcare Professional*: Handled via `ProfessionalProfileScreen.kt`.

### 1.2 Backend Architecture (PHP 8.2 & MariaDB)
- **Routing & Execution**: Native PHP scripts in modular subdirectories under `/api/` (`/api/auth/`, `/api/patient/`, `/api/caregiver/`, `/api/professional/`).
- **Authentication**: `AuthMiddleware::authenticate()` validates opaque Bearer tokens against `auth_tokens` table using SHA-256 token hashing (`TokenManager::hashToken`). Enforces token expiry, revocation status, and user account status (`active`). Returns authenticated user record with `id`, `full_name`, `email`, and `role`.
- **Role-Based Access Control**: `RoleMiddleware` enforces role boundaries (`requirePatient()`, `requireCaregiver()`, `requireProfessional(requireVerified = true)`).
- **Responses**: Standardized JSON envelope via `Response::json()` (`success`, `message`, `data`, optional `errors`).
- **Security & Filesystem**: `.htaccess` protects internal backend directories (`config`, `database`, `docs`, `logs`, `middleware`, `models`, `services`, `tests`, `utils`).
- **PHP Environment Findings**: Standard `fileinfo`, `getimagesize`, and `exif` extensions are active in PHP CLI/Apache; `gd` extension is present but commented out by default. Implementations are written to function safely regardless of GD availability without fatal errors.

---

## 2. Backend Endpoint Contracts

All avatar operations reside under the routing convention `api/profile/avatar.php`.

### 2.1 Retrieve Avatar Metadata
- **HTTP Method**: `GET /api/profile/avatar.php`
- **Headers**:
  - `Authorization: Bearer <access_token>` (Required)
- **Query Parameters**:
  - `user_id` (Optional, integer): Authorized target patient user ID when queried by an approved caregiver or verified clinical practitioner. Defaults to authenticated caller's own ID.
- **Success Response (200 OK)**:
  ```json
  {
    "success": true,
    "message": "Profile avatar metadata retrieved.",
    "data": {
      "user_id": 621,
      "role": "patient",
      "has_avatar": true,
      "mime_type": "image/png",
      "file_size": 337726,
      "width": 512,
      "height": 512,
      "updated_at": "2026-11-23 12:15:30",
      "avatar_url": "profile/avatar.php?raw=1"
    }
  }
  ```
- **No Avatar Response (200 OK)**:
  ```json
  {
    "success": true,
    "message": "Profile avatar metadata retrieved.",
    "data": {
      "user_id": 621,
      "role": "patient",
      "has_avatar": false,
      "mime_type": null,
      "file_size": 0,
      "width": 0,
      "height": 0,
      "updated_at": null,
      "avatar_url": null
    }
  }
  ```

### 2.2 Authenticated Binary Image Stream
- **HTTP Method**: `GET /api/profile/avatar.php?raw=1` (or `?download=1`)
- **Headers**:
  - `Authorization: Bearer <access_token>` (Required)
  - `If-None-Match: "<etag>"` (Optional, for 304 Not Modified validation)
- **Response Headers**:
  - `Content-Type: image/png` (or `image/jpeg`, `image/webp`)
  - `Content-Length: <bytes>`
  - `Cache-Control: private, max-age=3600, must-revalidate`
  - `ETag: "<sha256_hash>"`
  - `X-Content-Type-Options: nosniff`
  - `Content-Disposition: inline; filename="avatar_...png"`
- **Response Body**: Raw binary image stream.

### 2.3 Upload or Replace Avatar
- **HTTP Method**: `POST /api/profile/avatar.php`
- **Headers**:
  - `Authorization: Bearer <access_token>` (Required)
  - `Content-Type: multipart/form-data`
- **Form-Data Payload**:
  - `avatar`: Binary image file (JPEG, PNG, WebP up to 5 MB).
- **Ownership Rule**: User ID is derived strictly from Bearer token. Any client-submitted user ID is discarded.
- **Success Response (200 OK)**:
  ```json
  {
    "success": true,
    "message": "Profile picture uploaded and synced successfully.",
    "data": {
      "user_id": 621,
      "role": "patient",
      "has_avatar": true,
      "mime_type": "image/png",
      "file_size": 337726,
      "width": 512,
      "height": 512,
      "updated_at": "2026-11-23 12:15:30",
      "avatar_url": "profile/avatar.php?raw=1"
    }
  }
  ```
- **Error Response (422 Unprocessable Entity)**:
  ```json
  {
    "success": false,
    "message": "File exceeds maximum allowed size of 5 MB.",
    "data": null
  }
  ```

### 2.4 Delete Avatar
- **HTTP Method**: `DELETE /api/profile/avatar.php` (also supports `POST` with `_method=DELETE` or `action=delete`)
- **Headers**:
  - `Authorization: Bearer <access_token>` (Required)
- **Success Response (200 OK)**:
  ```json
  {
    "success": true,
    "message": "Profile picture removed successfully.",
    "data": null
  }
  ```

---

## 3. Database Migration SQL Created

**File**: `C:\xampp\htdocs\sma-move-backend\database\migrations\014_create_user_avatars_table.sql`  
*(Not executed on live database per instructions)*

```sql
-- ==============================================================================
-- Migration: 014_create_user_avatars_table.sql
-- Description: Adds user_avatars table for secure, authenticated cloud avatar synchronization.
-- Integrity: Non-destructive addition. Foreign key constraint to users(id) with ON DELETE CASCADE.
--            Strict unique constraint on user_id ensures 1:1 account-avatar mapping and role isolation.
-- ==============================================================================

CREATE TABLE IF NOT EXISTS `user_avatars` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    `user_id` BIGINT UNSIGNED NOT NULL,
    `role` ENUM('patient', 'caregiver', 'professional') NOT NULL,
    `storage_name` VARCHAR(255) NOT NULL,
    `file_path` VARCHAR(500) NOT NULL,
    `mime_type` VARCHAR(50) NOT NULL DEFAULT 'image/png',
    `file_size` BIGINT UNSIGNED NOT NULL,
    `width` INT UNSIGNED DEFAULT NULL,
    `height` INT UNSIGNED DEFAULT NULL,
    `sha256_hash` VARCHAR(64) DEFAULT NULL,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY `unique_user_avatar` (`user_id`),
    INDEX `idx_user_avatar_role` (`user_id`, `role`),
    CONSTRAINT `fk_user_avatars_user` FOREIGN KEY (`user_id`)
        REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

---

## 4. Files Created

### Backend (PHP 8.2)
1. `C:\xampp\htdocs\sma-move-backend\database\migrations\014_create_user_avatars_table.sql`
   - Versioned migration defining `user_avatars` schema with foreign key, unique constraint, and indices.
2. `C:\xampp\htdocs\sma-move-backend\models\UserAvatar.php`
   - Data model handling `findByUserId`, `saveAvatar` (upsert via `ON DUPLICATE KEY UPDATE`), and `deleteByUserId`.
3. `C:\xampp\htdocs\sma-move-backend\services\AvatarService.php`
   - Core service implementing 5MB limit, `finfo` MIME validation, `getimagesize` image validation, EXIF stripping / sanitization, directory traversal protection, SHA-256 integrity hashing, previous file cleanup, and `AuditLog` integration.
4. `C:\xampp\htdocs\sma-move-backend\api\profile\avatar.php`
   - Authenticated REST controller handling `GET` (metadata or binary stream), `POST` (multipart upload), and `DELETE`.
5. `C:\xampp\htdocs\sma-move-backend\uploads\avatars\.htaccess`
   - Access control configuration denying direct unauthenticated HTTP requests to stored avatars.

### Android (`com.smamove.android`)
1. `app\src\main\java\com\smamove\android\core\network\dto\AvatarDto.kt`
   - Kotlinx serialization DTO `AvatarMetadataDto` capturing server metadata.
2. `app\src\main\java\com\smamove\android\feature\avatar\AvatarRepository.kt`
   - Production repository bridging Retrofit `ApiService` with coroutine-based `NetworkResult` returns for metadata queries, multipart file upload, deletion, and binary streaming.

---

## 5. Files Modified

### Backend (PHP 8.2)
1. `C:\xampp\htdocs\sma-move-backend\.htaccess`
   - Updated directory protection rule line 33 to block direct HTTP access to `uploads/avatars`.

### Android (`com.smamove.android`)
1. `app\src\main\java\com\smamove\android\core\network\ApiService.kt`
   - Added imports (`DELETE`, `Streaming`, `ResponseBody`) and endpoints: `getAvatarMetadata`, `uploadAvatar`, `deleteAvatar`, `downloadAvatarImage`.
2. `app\src\main\java\com\smamove\android\feature\avatar\ProfilePictureStorage.kt`
   - Added `AvatarSyncStatus` enum (`IDLE`, `SYNCED`, `UPLOADING`, `SAVED_LOCALLY_OFFLINE`, `SYNC_PENDING`, `UPLOAD_FAILED`).
   - Added `saveAvatarBytes(...)` for writing cloud-downloaded images to disk and memory cache.
   - Added persistent sync status methods (`getSyncStatus`, `setSyncStatus`, `isPendingSync`, `getSyncErrorMessage`).
   - Configured shared in-memory cache and `clearGlobalCache()` for logout eviction.
   - Replaced `catch (_: Exception)` with `catch (e: Exception)`.
3. `app\src\main\java\com\smamove\android\feature\avatar\AvatarViewModel.kt`
   - Added `syncStatus: StateFlow<AvatarSyncStatus>`.
   - Enhanced `confirmSaveAvatar(...)`: saves locally first, marks `UPLOADING`, uploads via `AvatarRepository`, updates status to `SYNCED` or `SAVED_LOCALLY_OFFLINE` / `UPLOAD_FAILED`.
   - Enhanced `removeAvatar(...)`: performs remote deletion, clears local file and cache, sets `SYNCED` or `SYNC_PENDING`.
   - Added `syncFromCloud(userId, role)` for cross-device retrieval.
   - Added `retryPendingSync(userId, role)`.
   - Added secondary constructor `AvatarViewModel(storage, ioDispatcher)` ensuring test backward compatibility.
   - Enhanced `AvatarViewModelFactory` with automatic `AvatarRepository` resolution.
4. `app\src\main\java\com\smamove\android\feature\avatar\ProfilePictureBottomSheet.kt`
   - Integrated `syncStatus` indicator chips: "Synced with Cloud" (teal), "Uploading to cloud..." (animated indicator), "Saved locally (Offline)" (warm amber), "Sync Pending" (interactive retry), and "Upload Failed" (error chip + Retry button).
   - Added `LaunchedEffect(userId, role) { viewModel.loadSyncStatus(userId, role) }`.
5. `app\src\main\java\com\smamove\android\feature\settings\ProfileSettingsScreen.kt`
   - Triggered `avatarViewModel.syncFromCloud(user.id, user.role)` upon profile load.
6. `app\src\main\java\com\smamove\android\feature\caregiver\CaregiverDashboardScreen.kt`
   - Triggered `avatarViewModel.syncFromCloud(caregiverId, "caregiver")` upon dashboard load.
7. `app\src\main\java\com\smamove\android\feature\professional\ProfessionalProfileScreen.kt`
   - Triggered `avatarViewModel.syncFromCloud(profId, "professional")` upon workspace profile load.
8. `app\src\main\java\com\smamove\android\feature\auth\AuthRepository.kt`
   - Added `ProfilePictureStorage.clearGlobalCache()` inside `logout()` `finally` block to prevent in-memory cache retention after sign-out.

---

## 6. Upload and Retrieval Flow

### 6.1 Upload Flow (When User Selects New Picture)
```
User selects image in Photo Picker
       │
       ▼
AvatarViewModel.onImageSelected()
       │ (5 MB validation, EXIF auto-rotation, 1:1 center square crop to 512x512)
       ▼
AvatarUiState.Preview (displays large circular preview in bottom sheet)
       │
User taps "Save as Profile Picture"
       │
       ▼
AvatarViewModel.confirmSaveAvatar()
       │
       ├─► 1. Save to local storage (filesDir/avatars/avatar_user_{id}_{role}.png)
       │      Local avatar immediately renders on dashboard and profile screens
       │
       ├─► 2. Set syncStatus = UPLOADING
       │
       ├─► 3. Send multipart POST /api/profile/avatar.php with Bearer token
       │
       ├───► [IF SERVER CONFIRMS 200 OK]
       │        - Server cleans up old avatar file and records audit log
       │        - setSyncStatus(SYNCED)
       │        - Emits success toast & refreshes avatarVersion
       │
       └───► [IF NETWORK UNAVAILABLE / OFFLINE]
                - Local avatar is PRESERVED on device
                - setSyncStatus(SAVED_LOCALLY_OFFLINE)
                - Informs user: "Saved locally. Cloud synchronization pending (offline)."
```

### 6.2 Retrieval Flow (When User Logs In on Another Device)
```
User completes authentication / opens profile screen
       │
       ▼
LaunchedEffect triggers AvatarViewModel.syncFromCloud(userId, role)
       │
       ▼
GET /api/profile/avatar.php (Bearer token verified by server)
       │
       ├───► [IF SERVER has_avatar == true]
       │        - Checks if local avatar missing or outdated
       │        - Streams binary image via GET /api/profile/avatar.php?raw=1
       │        - Saves bytes to filesDir/avatars/avatar_user_{id}_{role}.png
       │        - Updates memory cache & increments avatarVersion
       │        - Sets syncStatus = SYNCED
       │        - SmaAvatar smoothly crossfades from initials to cloud avatar
       │
       └───► [IF SERVER has_avatar == false]
                - If no local pending edits exist, clears local copy to match server
                - Sets syncStatus = IDLE
```

---

## 7. Offline Behavior

1. **Local-First Resilience**: When an image is confirmed, it is written to Android's internal `filesDir/avatars/` before any network call. If the user is on airplane mode or experiencing connectivity drops, the picture is visible immediately in all dashboards.
2. **Accurate State Reporting**: The application never falsely reports successful cloud synchronization. When offline, `AvatarSyncStatus.SAVED_LOCALLY_OFFLINE` is assigned, and an amber status chip indicates "Saved locally (Offline)".
3. **Safe Retries**: The bottom sheet exposes an interactive "Retry" control. When connectivity returns, tapping retry triggers `retryPendingSync()` without re-picking or re-cropping the image.
4. **Offline Deletion**: If a user removes their avatar while offline, the local file is removed immediately and the initials fallback is shown. The status transitions to `SYNC_PENDING` with a note of pending remote deletion, preventing stale re-download.

---

## 8. Account and Role Isolation

1. **Storage Partitioning**:
   - Files are stored deterministically as `avatar_user_{userId}_{safeRole}.png`.
   - Memory cache keys are composed as `"${userId}_${safeRole}"`.
2. **Three-Role Independence**:
   - **Patient** account `#621` avatar cannot overwrite or interact with **Caregiver** `#621` or **Professional** `#621`.
   - In shared/companion mode where a caregiver manages a patient, the caregiver's avatar appears on their companion header card, while the patient's avatar remains attached to patient records.
3. **Server-Side Enforcement**:
   - Upload and deletion derive identity directly from `$authUser['id']` and `$authUser['role']`.
   - The unique index on MariaDB `user_avatars(user_id)` enforces a strict 1:1 mapping.
4. **Session Termination**:
   - `AuthRepository.logout()` invokes `ProfilePictureStorage.clearGlobalCache()`, evicting all in-memory Bitmaps upon sign-out to prevent sensitive image leakage across user sessions.

---

## 9. Security Decisions

1. **Authentication Required for Retrieval**: Avatars are not accessible via public URLs. Raw image requests require a valid Bearer token (`AuthMiddleware::authenticate()`).
2. **Direct Directory Access Blocked**: Both root `.htaccess` and `uploads/avatars/.htaccess` block direct HTTP access with `Require all denied` / `Deny from all`. Images can only be accessed through authenticated PHP stream output.
3. **No IDOR (Insecure Direct Object Reference)**: The client cannot pass a foreign `user_id` to upload or delete endpoints. The server discards client user parameters and derives ownership exclusively from the authenticated session token.
4. **Deep Image Verification**: Beyond client-reported MIME types and file extensions, the backend utilizes `finfo` magic-byte inspection and `getimagesize()` dimension parsing. Script execution signatures (`<?php`, `<script`, `<xml`) are strictly rejected.
5. **Randomized File Storage**: Server filenames are generated with cryptographically secure random bytes (`bin2hex(random_bytes(10))`), completely preventing directory traversal attacks.
6. **EXIF Sanitization**: Client-side cropping produces clean PNG bitmaps devoid of EXIF geolocation metadata. Server-side processing further handles orientation and strips EXIF tags when writing to server storage.
7. **No Sensitive Data in Logs**: Image binary data and auth tokens are not recorded in access or application logs.

---

## 10. Manual Verification Checklist

*(To be performed personally by the reviewer)*

### Database Preparation
- [ ] Run migration: `php database/migrate.php run` (or manually execute `014_create_user_avatars_table.sql`).
- [ ] Verify `user_avatars` table exists with correct schema and foreign key to `users`.

### Backend Verification (curl / Postman)
- [ ] `GET /api/profile/avatar.php` without token returns `401 Unauthorized`.
- [ ] `GET /api/profile/avatar.php` with valid Bearer token returns `200 OK` with `has_avatar: false`.
- [ ] `POST /api/profile/avatar.php` with multipart `avatar` file (> 5 MB) returns `422 Unprocessable Entity`.
- [ ] `POST /api/profile/avatar.php` with valid PNG/JPEG returns `200 OK` with `has_avatar: true` and avatar metadata.
- [ ] Verify file is created in `uploads/avatars/` with permissions intact.
- [ ] Direct browser URL to `http://.../sma-move-backend/uploads/avatars/<filename>` returns `403 Forbidden`.
- [ ] `GET /api/profile/avatar.php?raw=1` with Bearer token streams the binary image with `Content-Type: image/png` and `ETag`.
- [ ] `DELETE /api/profile/avatar.php` removes the database record and unlinks the server file.

### Android Device Verification
- [ ] **Patient Role**:
  - [ ] Open Profile & Settings screen.
  - [ ] Tap avatar or "Edit Profile Picture".
  - [ ] Pick an image using Photo Picker. Verify 1:1 square preview.
  - [ ] Confirm save. Verify "Uploading to cloud..." transitions to "Synced with Cloud".
  - [ ] Verify dashboard greeting row reflects the new avatar.
- [ ] **Caregiver Role**:
  - [ ] Log in as Caregiver.
  - [ ] Open Caregiver Companion Dashboard.
  - [ ] Upload caregiver avatar via Companion Account Card. Verify sync status is "Synced with Cloud".
  - [ ] Verify patient avatar on managed patient card remains isolated.
- [ ] **Healthcare Professional Role**:
  - [ ] Log in as Professional.
  - [ ] Open Practitioner Workspace Profile.
  - [ ] Verify clinical verification chip and 100dp avatar with edit badge.
  - [ ] Upload avatar and verify cloud synchronization.
- [ ] **Cross-Device Sync**:
  - [ ] Log in to the same account on a second device or clear local app data.
  - [ ] Verify cloud avatar downloads automatically and displays without manual selection.
- [ ] **Offline Handling**:
  - [ ] Turn on Airplane Mode.
  - [ ] Change avatar. Verify image is saved locally and status displays "Saved locally (Offline)".
  - [ ] Turn off Airplane Mode. Tap "Retry" and verify transition to "Synced with Cloud".
- [ ] **Account Switch & Logout**:
  - [ ] Log out. Verify in-memory cache is purged. Log in as a different user and verify no avatar bleed occurs.

---

## 11. Unresolved Limitations

1. **Network Connectivity Broadcast Receiver**: Synchronization retry currently occurs upon user interaction ("Retry" button) or when navigating into profile screens. An automatic Android `WorkManager` background sync task can be layered on top if autonomous background retries without opening the app are desired in the future.
2. **Backend PHP GD Configuration**: As noted in Section 1.2, XAMPP's default `php.ini` has `extension=gd` commented out. The backend implementation is fully resilient and utilizes safe file streaming and binary validation; uncommenting `extension=gd` in `php.ini` will enable native server-side image re-compression for non-PNG formats.
