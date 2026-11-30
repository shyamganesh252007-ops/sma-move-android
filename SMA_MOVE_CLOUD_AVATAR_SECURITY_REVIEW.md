# SMA-Move — Cloud Avatar Synchronization: Security and Architecture Review

**Document ID**: `SMA_MOVE_CLOUD_AVATAR_SECURITY_REVIEW.md`  
**Review Type**: Strict Read-Only Security & Architecture Audit  
**Date**: November 23, 2026  
**Status**: Complete  
**Scope**:
- Backend: `database/migrations/014_create_user_avatars_table.sql`, `models/UserAvatar.php`, `services/AvatarService.php`, `api/profile/avatar.php`, `uploads/avatars/.htaccess`, root `.htaccess`
- Android: `AvatarDto.kt`, `ApiService.kt`, `ProfilePictureStorage.kt`, `AvatarRepository.kt`, `AvatarViewModel.kt`, `ProfilePictureBottomSheet.kt`, `ProfileSettingsScreen.kt`, `CaregiverDashboardScreen.kt`, `ProfessionalProfileScreen.kt`, `AuthRepository.kt`

---

## Executive Summary

| Review Area | Status | Key Findings |
|---|---|---|
| **1. Authentication & Role Isolation** | **VERIFIED** | Identity derived strictly from Bearer token; IDOR impossible for write/delete; relationship checks enforced on clinical retrieval. |
| **2. Upload Security** | **PARTIALLY VERIFIED** | Magic-byte `finfo` and `getimagesize` dimension verification active; 5 MB limits enforced; path traversal prevented; recommendation noted for max dimension ceiling and file deletion ordering. |
| **3. Private Retrieval & Caching** | **VERIFIED** | Double `.htaccess` layer blocks direct access; raw streaming requires valid Bearer token; ETag privacy maintained; no public URLs. |
| **4. Offline & Account Switching** | **PARTIALLY VERIFIED** | Local-first persistence active; offline states accurately marked; logout purges in-memory cache; recommendation noted for multi-device last-write-wins timestamp conflict guard. |
| **5. API Contract Alignment** | **VERIFIED** | Android DTOs, multipart field names, query parameters, HTTP status handling, and envelopes match PHP backend contracts 1:1. |
| **6. Database Migration** | **VERIFIED** | Migration 014 integrates seamlessly with migration runner; proper foreign keys with `ON DELETE CASCADE`; metadata-only storage. |

---

## Review 1 — Authentication and Role Isolation

### 1.1 User Identity Derived from Authenticated Server Context
- **Status**: **VERIFIED**
- **File**: `C:\xampp\htdocs\sma-move-backend\api\profile\avatar.php` (Lines 45–46)
- **Method**: `$authUser = AuthMiddleware::authenticate();`
- **Evidence**:
  ```php
  // api/profile/avatar.php:46
  $authUser = AuthMiddleware::authenticate();
  ```
  `AuthMiddleware::authenticate()` inspects the HTTP `Authorization: Bearer <token>` header, hashes the opaque token using SHA-256 (`TokenManager::hashToken`), validates the session against `auth_tokens`, and returns the trusted user record (`id`, `role`, `account_status`). No caller can authenticate without an active, non-suspended database session.

### 1.2 Insecure Direct Object Reference (IDOR) Protection
- **Status**: **VERIFIED**
- **Files**:
  - `C:\xampp\htdocs\sma-move-backend\services\AvatarService.php` (Lines 168–171, 310–313)
  - `C:\xampp\htdocs\sma-move-backend\api\profile\avatar.php` (Lines 67–75)
- **Evidence**:
  ```php
  // services/AvatarService.php:170
  $userId = (int)$authUser['id'];
  $role = $authUser['role'];
  ```
  For both `POST` (upload/replace) and `DELETE` (removal), the user ID is derived solely from the validated `$authUser` payload. Any client-provided `user_id` form field or query parameter is completely ignored. A malicious user cannot upload or delete another account's avatar.

### 1.3 Role Derived from Trusted Server Data
- **Status**: **VERIFIED**
- **File**: `C:\xampp\htdocs\sma-move-backend\services\AvatarService.php` (Line 171)
- **Evidence**: The user's role is extracted directly from the authenticated database user record (`$authUser['role']`), never from request headers or form bodies.

### 1.4 Role & Account Data Isolation Across All Three Roles
- **Status**: **VERIFIED**
- **Files**:
  - `app/src/main/java/com/smamove/android/feature/avatar/ProfilePictureStorage.kt` (Lines 100–111)
  - `C:\xampp\htdocs\sma-move-backend\services\AvatarService.php` (Lines 401–423)
- **Evidence**:
  - On the backend, `resolveAuthorizedTargetId()` allows cross-account viewing **only** if the caller is an authorized caregiver with validated relationship permissions (`RoleMiddleware::verifyCaregiverPatientAccess`) or a verified clinician (`RoleMiddleware::requireProfessional(true)`). A patient attempting to view another patient's avatar receives `403 Forbidden`.
  - On Android, `ProfilePictureStorage.resolveFileName(userId, role)` formats filenames as `avatar_user_{userId}_{safeRole}.png` and cache keys as `"${userId}_${safeRole}"`. Patient `#621`, Caregiver `#621`, and Clinician `#621` are stored and cached under distinct paths.

### 1.5 Unique Constraint Matches One-Avatar-Per-Account Model
- **Status**: **VERIFIED**
- **File**: `C:\xampp\htdocs\sma-move-backend\database\migrations\014_create_user_avatars_table.sql` (Line 21)
- **Evidence**:
  ```sql
  UNIQUE KEY `unique_user_avatar` (`user_id`),
  ```
  `UserAvatar::saveAvatar` utilizes `INSERT ... ON DUPLICATE KEY UPDATE`. Since each account in `users` has a single `id` and dedicated role, this enforces exactly one active cloud avatar per account.

---

## Review 2 — Upload Security

### 2.1 Actual File Contents & MIME Type Validation
- **Status**: **VERIFIED**
- **File**: `C:\xampp\htdocs\sma-move-backend\services\AvatarService.php` (Lines 203–226)
- **Evidence**:
  ```php
  // 1. Magic bytes MIME inspection
  $finfo = new \finfo(FILEINFO_MIME_TYPE);
  $detectedMime = strtolower((string)$finfo->file($file['tmp_name']));
  if (!array_key_exists($detectedMime, self::ALLOWED_MIME_TYPES)) {
      throw new RuntimeException("Invalid image format ({$detectedMime}). Only JPEG, PNG, and WebP images are allowed.", 422);
  }

  // 2. Structural image inspection
  $imageInfo = @getimagesize($file['tmp_name']);
  if ($imageInfo === false) {
      throw new RuntimeException("Malformed or unreadable image file.", 422);
  }
  ```
  The server inspects binary magic bytes using `finfo` and validates image headers using `getimagesize()`. Renamed executable files (e.g. `.php` renamed to `.png`) fail image parsing and are rejected with HTTP 422.

### 2.2 Server-Side Upload Size Limits
- **Status**: **VERIFIED**
- **File**: `C:\xampp\htdocs\sma-move-backend\services\AvatarService.php` (Lines 41, 194–201)
- **Evidence**:
  ```php
  private const MAX_FILE_SIZE_BYTES = 5 * 1024 * 1024; // 5 MB
  if ($file['size'] > self::MAX_FILE_SIZE_BYTES || filesize($file['tmp_name']) > self::MAX_FILE_SIZE_BYTES) {
      throw new RuntimeException("File exceeds maximum allowed size of 5 MB.", 422);
  }
  ```
  Both reported form size and physical `tmp_name` file size on disk are verified against 5 MB (5,242,880 bytes). Empty (0-byte) files are explicitly rejected.

### 2.3 Image Dimensions & Decompression Limits
- **Status**: **PARTIALLY VERIFIED**
- **File**: `C:\xampp\htdocs\sma-move-backend\services\AvatarService.php` (Lines 220–226)
- **Evidence**:
  `$width = (int)$imageInfo[0]; $height = (int)$imageInfo[1];`
  The server verifies that `$width > 0` and `$height > 0`. On Android, `ProfilePictureStorage.kt` resizes images to `TARGET_AVATAR_DIMENSION = 512` using downsampled decoding (`inSampleSize`) to prevent OOM.
- **Risk**: The backend does not enforce a maximum pixel dimension ceiling (e.g., `width > 4096 || height > 4096`) before calling GD `imagecreatefromstring()`. A malicious client crafting a 50,000×50,000 pixel image within a 5 MB compressed file could cause high server memory consumption during decompression.
- **Recommended Correction**: Add an upper dimension guard in `AvatarService.php`:
  ```php
  if ($width > 4096 || $height > 4096) {
      throw new RuntimeException("Image dimensions exceed maximum allowed limits (4096x4096).", 422);
  }
  ```

### 2.4 Polyglot, Script, & Malformed Image Handling
- **Status**: **VERIFIED**
- **Files**:
  - `C:\xampp\htdocs\sma-move-backend\services\AvatarService.php` (Lines 228–236)
  - `C:\xampp\htdocs\sma-move-backend\uploads\avatars\.htaccess`
- **Evidence**:
  - The first 4096 bytes are scanned for `<?php`, `<script`, `<?xml`, and `<html` tags.
  - Files are written to `uploads/avatars/` where `.htaccess` denies all web execution.
  - When GD is loaded, `processAndSanitizeImage()` re-encodes pixel data via `imagepng`/`imagejpeg`, discarding any embedded polyglot data.

### 2.5 Random Filenames & Path Traversal Prevention
- **Status**: **VERIFIED**
- **File**: `C:\xampp\htdocs\sma-move-backend\services\AvatarService.php` (Lines 239–247, 125)
- **Evidence**:
  ```php
  $randomToken = bin2hex(random_bytes(10));
  $storageName = sprintf('avatar_%d_%s_%s.%s', $userId, $safeRole, $randomToken, $extension);
  $safeStorageName = basename($record['storage_name']);
  ```
  Destination filenames are generated using 10 cryptographically random bytes (`random_bytes`). Client filenames are ignored. Path traversal patterns (`../`) cannot reach disk.

### 2.6 Existing Avatar File Deletion Ordering
- **Status**: **PARTIALLY VERIFIED**
- **File**: `C:\xampp\htdocs\sma-move-backend\services\AvatarService.php` (Lines 256–279)
- **Evidence**:
  In `AvatarService.uploadAvatar()`:
  - Step 6: New image is written to `$destPath`.
  - Step 7: Old avatar file is unlinked (`@unlink($prevFile)`).
  - Step 8: Database record is saved (`UserAvatar::saveAvatar()`).
- **Risk**: If the database query in Step 8 fails (e.g. database timeout or lock), `$destPath` is unlinked in line 278, but `$prevFile` was already unlinked in Step 7. The previous avatar file is lost while the database still points to it.
- **Recommended Correction**: Move old file deletion after the database update:
  ```php
  // Save DB record first
  $saved = UserAvatar::saveAvatar(...);
  if (!$saved) {
      @unlink($destPath);
      throw new RuntimeException("Failed to persist avatar record to database.", 500);
  }
  // Delete previous file only after successful DB persistence
  if ($previousRecord !== null && !empty($previousRecord['storage_name'])) {
      $prevFile = $storageDir . DIRECTORY_SEPARATOR . basename($previousRecord['storage_name']);
      if (file_exists($prevFile) && is_file($prevFile)) {
          @unlink($prevFile);
      }
  }
  ```

### 2.7 Partial Upload Handling
- **Status**: **VERIFIED**
- **File**: `C:\xampp\htdocs\sma-move-backend\services\AvatarService.php` (Lines 188–192)
- **Evidence**: If PHP reports `UPLOAD_ERR_PARTIAL`, an exception is thrown before any filesystem or database changes occur.

---

## Review 3 — Private Retrieval and Caching

### 3.1 Raw Image Retrieval Requires Authentication
- **Status**: **VERIFIED**
- **File**: `C:\xampp\htdocs\sma-move-backend\api\profile\avatar.php` (Lines 46, 58–60)
- **Evidence**:
  `AuthMiddleware::authenticate()` is executed before any routing occurs. Requests to `GET /api/profile/avatar.php?raw=1` without a valid Bearer token terminate with `401 Unauthorized`.

### 3.2 Ownership & Relationship Verification for Retrieval
- **Status**: **VERIFIED**
- **File**: `C:\xampp\htdocs\sma-move-backend\services\AvatarService.php` (Lines 401–423)
- **Evidence**:
  A caller requesting their own avatar is permitted. When querying another user's avatar (`?user_id=X`), the caller must be an authorized caregiver (`verifyCaregiverPatientAccess`) or a verified practitioner (`requireProfessional(true)`). Unauthorized requests fail with `403 Forbidden`.

### 3.3 Cache Headers & ETag Implementation
- **Status**: **VERIFIED**
- **File**: `C:\xampp\htdocs\sma-move-backend\services\AvatarService.php` (Lines 133–155)
- **Evidence**:
  ```php
  $etag = '"' . ($record['sha256_hash'] ?: md5((string)$record['updated_at'])) . '"';
  if ($ifNoneMatch === $etag) {
      http_response_code(304);
      exit;
  }
  header('Cache-Control: private, max-age=3600, must-revalidate');
  header('ETag: ' . $etag);
  header('X-Content-Type-Options: nosniff');
  ```
  `Cache-Control: private` prevents shared proxy caching. The ETag is based on the SHA-256 hash of the image content, leaking no patient or account details. HTTP 304 Not Modified is supported.

### 3.4 Direct Web Access Blocked
- **Status**: **VERIFIED**
- **Files**:
  - `C:\xampp\htdocs\sma-move-backend\uploads\avatars\.htaccess` (Lines 7–13)
  - `C:\xampp\htdocs\sma-move-backend\.htaccess` (Line 33)
- **Evidence**:
  - `uploads/avatars/.htaccess` specifies `Require all denied` / `Deny from all`.
  - Root `.htaccess` specifies `RewriteRule ^(...|uploads/avatars)(/.*)?$ - [NC,F,L]`.
  Direct browser requests to `http://<host>/sma-move-backend/uploads/avatars/<file>` return `403 Forbidden`.

### 3.5 No Public URLs or Sensitive Tokens in URLs
- **Status**: **VERIFIED**
- **File**: `C:\xampp\htdocs\sma-move-backend\services\AvatarService.php` (Lines 91–94)
- **Evidence**:
  The metadata endpoint returns `avatar_url: "profile/avatar.php?raw=1"`. No bearer tokens or internal server disk paths are exposed.

### 3.6 Android Cache Key Isolation
- **Status**: **VERIFIED**
- **File**: `app/src/main/java/com/smamove/android/feature/avatar/ProfilePictureStorage.kt` (Lines 107–110)
- **Evidence**:
  `resolveCacheKey(userId, role)` produces `"${userId}_${safeRole}"`. In-memory `ProfilePictureMemoryCache` partitions entries by this key, preventing cross-account cache collisions.

---

## Review 4 — Offline and Account Switching

### 4.1 Local-First Upload Behavior
- **Status**: **VERIFIED**
- **File**: `app/src/main/java/com/smamove/android/feature/avatar/AvatarViewModel.kt` (Lines 113–124)
- **Evidence**:
  `storage.saveAvatar(userId, role, previewBitmap)` writes the cropped avatar to disk and updates the in-memory cache **before** attempting cloud upload. If the network call fails or is unavailable, the user's selected picture remains active locally.

### 4.2 Old Cloud Avatar Preserved on Upload Failure
- **Status**: **VERIFIED**
- **Files**:
  - `app/src/main/java/com/smamove/android/feature/avatar/AvatarViewModel.kt` (Lines 160–183)
  - `C:\xampp\htdocs\sma-move-backend\services\AvatarService.php` (Lines 265–280)
- **Evidence**:
  When upload fails due to network disconnection, the server database and server filesystem remain untouched. The old cloud avatar remains available for other devices.

### 4.3 Persistence of Pending Upload Across Restarts
- **Status**: **VERIFIED**
- **File**: `app/src/main/java/com/smamove/android/feature/avatar/ProfilePictureStorage.kt` (Lines 391–418)
- **Evidence**:
  `setSyncStatus()` records `AvatarSyncStatus.SAVED_LOCALLY_OFFLINE` or `SYNC_PENDING` in SharedPreferences `sma_avatar_sync_prefs`. `loadSyncStatus(userId, role)` restores the state on subsequent app launches.

### 4.4 Stale Data Conflict Prevention on Multi-Device Reconnect
- **Status**: **PARTIALLY VERIFIED**
- **File**: `app/src/main/java/com/smamove/android/feature/avatar/AvatarViewModel.kt` (Lines 287–290)
- **Evidence**:
  ```kotlin
  if (storage.isPendingSync(userId, role) && storage.hasAvatar(userId, role)) {
      return
  }
  ```
  On the local device, `syncFromCloud()` will not overwrite an un-synced local edit with older cloud data.
- **Risk**: If the user updates their avatar on Device A at 12:00 PM (synced to cloud), while Device B was offline with an earlier edit from 10:00 AM, when Device B reconnects and calls `retryPendingSync()`, Device B's older avatar will overwrite Device A's newer avatar because the backend `POST /api/profile/avatar.php` uses last-write-wins without checking an `updated_at` or `If-Match` timestamp.
- **Recommended Correction**: In a future enhancement, include `client_updated_at` or `expected_updated_at` in the upload multipart payload and reject the upload if the server record has a newer timestamp.

### 4.5 Logout and Account Switching Cache Eviction
- **Status**: **VERIFIED**
- **Files**:
  - `app/src/main/java/com/smamove/android/feature/auth/AuthRepository.kt` (Lines 218–221)
  - `app/src/main/java/com/smamove/android/feature/avatar/ProfilePictureStorage.kt` (Lines 125–127)
- **Evidence**:
  ```kotlin
  // AuthRepository.kt:218
  tokenStorage.clearTokens()
  tokenStorage.clearSession()
  SessionExpiryHandler.resetSession()
  ProfilePictureStorage.clearGlobalCache()
  ```
  During `logout()`, `ProfilePictureStorage.clearGlobalCache()` evicts all Bitmaps from memory. When another user logs in, no previous avatar bitmaps remain in memory.

### 4.6 Local Files Protected from Cross-Account Display
- **Status**: **VERIFIED**
- **File**: `app/src/main/java/com/smamove/android/feature/avatar/SmaAvatar.kt` (Lines 54–76)
- **Evidence**:
  `SmaAvatar` receives `userId` and `role` as parameters and queries `storage.getAvatarBitmap(userId, role)`. A newly logged-in user with ID `#622` queries `avatar_user_622_...png` and will never read `#621`'s file.

---

## Review 5 — API Contract Alignment

### 5.1 Upload Contract
- **Status**: **VERIFIED**
- **Evidence**:
  - PHP: `POST /api/profile/avatar.php` expects multipart field `avatar` (or `file`, `image`).
  - Android `AvatarRepository.kt`: `MultipartBody.Part.createFormData("avatar", imageFile.name, requestBody)`.
  - PHP Response: `{ "success": true, "message": "...", "data": { "user_id": 621, "role": "patient", "has_avatar": true, "mime_type": "image/png", "file_size": 337726, "width": 512, "height": 512, "updated_at": "...", "avatar_url": "profile/avatar.php?raw=1" } }`.
  - Android `AvatarDto.kt`: `AvatarMetadataDto` fields match keys: `user_id`, `role`, `has_avatar`, `mime_type`, `file_size`, `width`, `height`, `updated_at`, `avatar_url`.

### 5.2 Metadata Query Contract
- **Status**: **VERIFIED**
- **Evidence**:
  - PHP: `GET /api/profile/avatar.php?user_id=X`.
  - Android `ApiService.kt`: `@GET("profile/avatar.php") suspend fun getAvatarMetadata(@Query("user_id") targetUserId: Int? = null): ApiResponse<AvatarMetadataDto>`.

### 5.3 Raw Binary Streaming Contract
- **Status**: **VERIFIED**
- **Evidence**:
  - PHP: `GET /api/profile/avatar.php?raw=1` (or `?download=1`).
  - Android `ApiService.kt`: `@Streaming @GET("profile/avatar.php") suspend fun downloadAvatarImage(@Query("raw") raw: Int = 1, @Query("user_id") targetUserId: Int? = null): ResponseBody`.
  - Android `AvatarRepository.kt`: Reads bytes via `responseBody.byteStream().use { it.readBytes() }`.

### 5.4 Delete Contract
- **Status**: **VERIFIED**
- **Evidence**:
  - PHP: `DELETE /api/profile/avatar.php` returns `{ "success": true, "message": "...", "data": null }`.
  - Android `ApiService.kt`: `@DELETE("profile/avatar.php") suspend fun deleteAvatar(): ApiResponse<Unit>`.

### 5.5 HTTP Status Code & Error Handling
- **Status**: **VERIFIED**
- **Evidence**:
  - `401 Unauthorized`: Handled by `AuthInterceptor.kt` (session expiration notification).
  - `403 Forbidden`: Returned by `AuthMiddleware` (suspended/pending) and `RoleMiddleware` (unauthorized relationship access).
  - `404 Not Found`: Handled in `AvatarViewModel.kt` during delete (treats missing remote avatar as already deleted).
  - `422 Unprocessable Entity`: Handled in `AvatarViewModel.kt` (displays specific validation error message).
  - Network disconnection (`statusCode == null || statusCode == 0`): Triggers `SAVED_LOCALLY_OFFLINE` / `SYNC_PENDING` without false success reporting.

---

## Review 6 — Database Migration

### 6.1 Foreign Key Correctness
- **Status**: **VERIFIED**
- **File**: `C:\xampp\htdocs\sma-move-backend\database\migrations\014_create_user_avatars_table.sql` (Lines 23–24)
- **Evidence**:
  ```sql
  CONSTRAINT `fk_user_avatars_user` FOREIGN KEY (`user_id`)
      REFERENCES `users` (`id`) ON DELETE CASCADE
  ```
  In `001_create_auth_tokens_table.sql`, `users.id` is `BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY`. The data types match.

### 6.2 Unique Constraint
- **Status**: **VERIFIED**
- **Evidence**: `UNIQUE KEY unique_user_avatar (user_id)` ensures that each user has at most one avatar row in `user_avatars`.

### 6.3 Storage Metadata Integrity
- **Status**: **VERIFIED**
- **Evidence**: No image binary blobs are stored in MariaDB. The table stores only metadata (`role`, `storage_name`, `file_path`, `mime_type`, `file_size`, `width`, `height`, `sha256_hash`, `created_at`, `updated_at`).

### 6.4 Migration Ordering & Compatibility
- **Status**: **VERIFIED**
- **Evidence**:
  - Follows migration `013_movetrack_metric_neutrality.sql`.
  - Runner `database/migrate.php` uses `sort($migrationFiles, SORT_NATURAL)`, which orders `014_create_user_avatars_table.sql` immediately after `013`.
  - Uses standard `CREATE TABLE IF NOT EXISTS` with `ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci`. Fully compatible with MariaDB 10.4+.

### 6.5 Safe Cleanup on Account Deletion
- **Status**: **VERIFIED**
- **Evidence**: `ON DELETE CASCADE` guarantees that deleting a user record from `users` automatically removes the associated `user_avatars` row.

---

## Detailed Findings & Recommendations Table

| Finding ID | Review Area | Severity | Finding Description | Status | Recommended Correction |
|---|---|---|---|---|---|
| **SEC-01** | Upload Security | Medium | Missing maximum pixel dimension ceiling on backend. | **PARTIALLY VERIFIED** | In `AvatarService.php`, reject images where `width > 4096 || height > 4096` to prevent decompression bombs. |
| **SEC-02** | Upload Security | Low | Old avatar disk file is unlinked before database row update completes. | **PARTIALLY VERIFIED** | In `AvatarService.php`, move `unlink($prevFile)` to execute only after `UserAvatar::saveAvatar()` returns true. |
| **SYNC-01** | Offline Sync | Low | Multi-device last-write-wins race condition without timestamp verification. | **PARTIALLY VERIFIED** | In a future release, include `client_updated_at` in upload requests and enforce conditional updates. |
| **AUTH-01** | Authentication | Info | Identity derived exclusively from Bearer token; IDOR immune. | **VERIFIED** | None required. Existing implementation is secure. |
| **DIR-01** | Retrieval | Info | Direct HTTP file access blocked by dual `.htaccess` rules. | **VERIFIED** | None required. Dual-layer protection active. |
| **API-01** | Contracts | Info | Android DTOs, endpoint paths, and multipart field names align 1:1 with PHP API. | **VERIFIED** | None required. Contracts fully aligned. |
| **DB-01** | Database | Info | Migration 014 schema, foreign key, and ordering verified. | **VERIFIED** | Ready for execution by reviewer. |

---

## Review Conclusion

The cloud profile picture synchronization implementation strictly follows the CalmCare design specifications, respects three-role isolation, and establishes secure private storage and authenticated retrieval.

All 6 review categories have been evaluated. Two minor recommendations (**SEC-01** for decompression bomb defense and **SEC-02** for atomic file deletion ordering) and one future multi-device optimization (**SYNC-01**) have been documented above.

No source code was modified, no tests or Gradle builds were executed, no ADB commands were run, and no database migrations were executed during this read-only review.
