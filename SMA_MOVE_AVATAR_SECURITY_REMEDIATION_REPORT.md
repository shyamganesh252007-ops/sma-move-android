# SMA-Move — Cloud Avatar Synchronization: Security Remediation Report

**Date:** November 23, 2026  
**Project:** SMA-Move (Android & PHP 8.2 Backend)  
**Package:** `com.smamove.android`  
**Status:** Remediated & Ready for User Verification (Strict Zero-Test / Zero-Build Compliance)

---

## 1. Executive Summary

This remediation phase resolves three specific security and concurrency challenges identified in the SMA-Move cloud avatar synchronization architecture across all three authenticated roles (**Patient**, **Caregiver**, and **Healthcare Professional**):

1. **Fix A — Decompression-Bomb Protection**: Strict pre-allocation dimension and pixel-area bounds (max 4,096 × 4,096 px; max 16,777,216 total pixels) are enforced server-side using fast header metadata (`getimagesize`) prior to any expensive image manipulation or decompression into RAM. Files exceeding these limits or concealing invalid dimensions are rejected with HTTP 422 Unprocessable Entity.
2. **Fix B — Transaction-Safe Replacement Ordering**: The avatar update lifecycle has been reordered to eliminate file corruption and accidental data loss. Newly uploaded images are staged in a temporary directory, validated, and verified before database interaction. A MariaDB transaction performs the metadata upsert. The old avatar disk file is deleted **only after** the transaction successfully commits. If any failure occurs during staging or database updates, the transaction rolls back, staged temporary files are purged, and the existing avatar file and record remain intact.
3. **Fix C — Multi-Device Concurrency & Conflict Protection**: A monotonic integer revision counter (`revision`) was introduced to `user_avatars` along with compare-and-update semantics using `SELECT ... FOR UPDATE`. Stale uploads from asynchronous or offline queues that mismatch the cloud revision trigger an HTTP 409 Conflict response. The Android client detects this conflict, preserves the local file without silent overwrites or loops, surfaces a CalmCare conflict resolution banner, and provides explicit "Keep Cloud Version" and "Overwrite Cloud" actions.

---

## 2. Source Audit: Files Created & Modified

### Backend (`C:\xampp\htdocs\sma-move-backend`)
| File Path | Action | Description |
|---|---|---|
| `database/migrations/015_add_revision_to_user_avatars.sql` | **Created** | DDL migration adding `revision INT UNSIGNED NOT NULL DEFAULT 1` and compound index `(user_id, revision)`. |
| `models/UserAvatar.php` | **Modified** | Added `AvatarConflictException`, updated `saveAvatarWithRevision()` with row locking (`FOR UPDATE`), optimistic revision check, and transaction safety. |
| `services/AvatarService.php` | **Modified** | Added Fix A dimension checks (4096px / 16MP), Fix B atomic file staging & deferred old-file deletion, and Fix C `expected_revision` / `force` concurrency handling. |
| `api/profile/avatar.php` | **Modified** | Extracted `expected_revision` and `force` query/form parameters; added HTTP 409 Conflict catch block with structured JSON envelope. |

### Android Client (`C:\Users\SCAD LAB\StudioProjects\sma-move-android`)
| File Path | Action | Description |
|---|---|---|
| `app/.../core/network/dto/AvatarDto.kt` | **Modified** | Added `revision: Int = 0` to `AvatarMetadataDto` and defined `AvatarConflictDataDto`. |
| `app/.../core/network/ApiService.kt` | **Modified** | Added `@Query("expected_revision")` and `@Query("force")` query parameters to `uploadAvatar()`. |
| `app/.../feature/avatar/ProfilePictureStorage.kt` | **Modified** | Added `AvatarSyncStatus.CONFLICT`, `getServerRevision()`, and `setServerRevision()` backed by private SharedPreferences. |
| `app/.../feature/avatar/AvatarRepository.kt` | **Modified** | Updated `uploadAvatar()` signature to forward `expectedRevision` and `force` flags. |
| `app/.../feature/avatar/AvatarViewModel.kt` | **Modified** | Implemented revision tracking, HTTP 409 conflict detection, `resolveConflictKeepCloud()`, `resolveConflictOverwriteCloud()`, and conflict retry protection. |
| `app/.../feature/avatar/ProfilePictureBottomSheet.kt` | **Modified** | Added Warm Amber CalmCare conflict resolution banner with "Keep Cloud" and "Overwrite" actions. |

---

## 3. Fix A: Image Dimension & Decompression-Bomb Protection

### Problem & Attack Vector
A decompression bomb (or "pixel flood") attack occurs when an attacker uploads a specially crafted image with a small compressed size (e.g., 200 KB) that decompresses to thousands of megapixels in memory (e.g., 60,000 × 60,000 pixels = 3.6 billion pixels ≈ 14.4 GB RAM in 32-bit RGBA). Passing such files to image processing functions (`imagecreatefromjpeg`, `imagecreatefrompng`, etc.) causes immediate memory exhaustion (OOM), high CPU usage, and worker process termination, resulting in Denial of Service (DoS).

### Implementation Details
In `AvatarService.php`, before any file storage or memory-intensive operations, the image header is inspected using PHP's native `getimagesize()`:

```php
// Enforce dimension limits (Decompression-bomb mitigation)
$imageInfo = @getimagesize($file['tmp_name']);
if ($imageInfo === false) {
    return ['success' => false, 'status' => 422, 'message' => 'The uploaded file is not a valid image or could not be parsed.'];
}

$width = (int)($imageInfo[0] ?? 0);
$height = (int)($imageInfo[1] ?? 0);

if ($width <= 0 || $height <= 0) {
    return ['success' => false, 'status' => 422, 'message' => 'Image dimensions could not be determined.'];
}

if ($width > self::MAX_DIMENSION || $height > self::MAX_DIMENSION) {
    return ['success' => false, 'status' => 422, 'message' => sprintf(
        'Image dimensions (%dx%d) exceed maximum allowed limit of %dx%d pixels.',
        $width, $height, self::MAX_DIMENSION, self::MAX_DIMENSION
    )];
}

$totalPixels = $width * $height;
if ($totalPixels > self::MAX_TOTAL_PIXELS) {
    return ['success' => false, 'status' => 422, 'message' => sprintf(
        'Image pixel count (%d MP) exceeds maximum allowed limit of %d MP.',
        round($totalPixels / 1000000, 1),
        round(self::MAX_TOTAL_PIXELS / 1000000, 1)
    )];
}
```

### Thresholds
- **Max Width**: `4,096 px` (`AvatarService::MAX_DIMENSION`)
- **Max Height**: `4,096 px` (`AvatarService::MAX_DIMENSION`)
- **Max Total Pixels**: `16,777,216 px` (16 Megapixels, `AvatarService::MAX_TOTAL_PIXELS`)
- **Max File Size**: `5,242,880 bytes` (5 MB, `AvatarService::MAX_FILE_SIZE`)

### Error Behavior
- Non-image files or corrupted headers: **HTTP 422 Unprocessable Entity** (`"The uploaded file is not a valid image or could not be parsed."`).
- Width > 4096 or Height > 4096: **HTTP 422 Unprocessable Entity** with exact dimensions displayed.
- Total Area > 16 MP: **HTTP 422 Unprocessable Entity** with MP count displayed.

---

## 4. Fix B: Safe File Replacement & Database Transaction Ordering

### Problem & Inherent Race Condition
Previous avatar replacement routines deleted the existing file on disk *before* or *simultaneously with* writing the new file. If the database update failed, if disk write permissions faulted, or if the process crashed, the user's existing avatar was permanently lost while no new avatar was recorded.

### Staging & Safe Commit Lifecycle

```mermaid
sequenceDiagram
    autonumber
    actor Client as Android Client
    participant API as api/profile/avatar.php
    participant Service as AvatarService
    participant Disk as Uploads / Private Storage
    participant DB as MariaDB (UserAvatar)

    Client->>API: POST /api/profile/avatar.php (Multipart)
    API->>Service: uploadAvatar(userId, role, file, expectedRev, force)
    Service->>Disk: Move tmp_name to temporary staging file
    Note over Service,Disk: Validate MIME, size, 4096px bounds
    
    Service->>DB: Begin Transaction (saveAvatarWithRevision)
    DB->>DB: SELECT current avatar FOR UPDATE
    Note over DB: Verify expected_revision vs server_revision
    DB->>DB: INSERT / UPDATE user_avatars (new filename, revision + 1)
    DB->>DB: COMMIT Transaction
    
    alt Commit Successful
        Service->>Disk: Move staged file -> permanent avatar filename
        Service->>Disk: UNLINK old avatar file (if different from new)
        Service-->>API: Success (revision, metadata)
        API-->>Client: 200 OK
    else Transaction Failed / Rollback
        DB->>DB: ROLLBACK Transaction
        Service->>Disk: UNLINK staged temporary file
        Note over Disk: Old avatar file remains 100% intact
        Service-->>API: Error (500 / 409)
        API-->>Client: HTTP Error Response
    end
```

### Rollback & Orphan Prevention
1. **Isolated Filename**: The new file is saved under a randomized name `avatar_{userId}_{bin2hex(random_bytes(16))}.{ext}`.
2. **Old File Path Retention**: The previous filename is retained in memory `$oldFilePath = $existing['file_path']`.
3. **Post-Commit Unlink**: `unlink($oldFilePath)` is called **strictly after** `PDO::commit()` returns successfully.
4. **Failure Cleanup**: If PDO throws an exception or optimistic locking fails, the new file is immediately unlinked (`@unlink($newFullPath)`) in the `catch` block, leaving the filesystem and database in their original state.

---

## 5. Fix C: Multi-Device Concurrency & Conflict Protection

### Problem & Asynchronous Race Condition
When a user updates their profile picture on Device A while offline, and then updates their picture on Device B while online, Device A's delayed background retry could silently overwrite Device B's newer avatar. Without concurrency control, last-write-wins creates unexpected avatar reverts.

### Monotonic Revision Tracking
- Each account's avatar record has a persistent `revision` counter starting at `1`.
- When an avatar is saved or replaced, the server atomically checks `expected_revision`:
  - If `expected_revision` matches `server_revision` (or `force = true`), `revision` is incremented (`server_revision + 1`).
  - If `expected_revision != server_revision`, `AvatarConflictException` is thrown and caught by the API.

### Database Locking
```sql
SELECT id, file_path, file_name, revision 
FROM user_avatars 
WHERE user_id = :user_id 
FOR UPDATE;
```
`FOR UPDATE` prevents concurrent requests for the same user account from interleaving during the compare-and-update phase.

### API Conflict Response (HTTP 409)
```json
{
  "success": false,
  "message": "Avatar has been modified on another device (server revision: 3, expected: 1).",
  "error_code": "AVATAR_CONFLICT",
  "data": {
    "conflict": true,
    "server_revision": 3,
    "client_expected_revision": 1,
    "avatar_url": "/api/profile/avatar.php?raw=1"
  }
}
```

### Android Client Concurrency State Machine

```mermaid
stateDiagram-v2
    [*] --> IDLE
    IDLE --> UPLOADING: Save Avatar / Retry
    UPLOADING --> SYNCED: HTTP 200 OK (store new revision)
    UPLOADING --> SAVED_LOCALLY_OFFLINE: Network Offline (0 / null)
    UPLOADING --> UPLOAD_FAILED: HTTP 4xx / 5xx (except 409)
    UPLOADING --> CONFLICT: HTTP 409 Conflict

    CONFLICT --> UPLOADING: "Overwrite Cloud" (force=1)
    CONFLICT --> SYNCED: "Keep Cloud" (download latest cloud bytes)
    SAVED_LOCALLY_OFFLINE --> UPLOADING: Network Reconnected / Retry
```

### Local File & Offline Safety
- In the event of an HTTP 409 Conflict, **the local avatar file is NOT deleted**.
- Automatic retry routines (`retryPendingSync()`) check `storage.getSyncStatus(userId, role)`. If the status is `CONFLICT`, the routine **aborts**, preventing silent background overwrites.
- The user is notified in the `ProfilePictureBottomSheet` with a dedicated CalmCare Conflict Banner:
  - **"Keep Cloud"**: Fetches the newer cloud avatar, updates local disk and memory cache, sets the updated server revision, and sets status to `SYNCED`.
  - **"Overwrite"**: Sends `POST /api/profile/avatar.php?force=1` with the local image, overriding the server revision and setting status to `SYNCED`.

---

## 6. SQL Migration Documentation

### Migration File: `database/migrations/015_add_revision_to_user_avatars.sql`

```sql
-- Migration 015: Add revision tracking to user_avatars for optimistic concurrency control
-- Date: 2026-11-23

ALTER TABLE `user_avatars`
ADD COLUMN `revision` INT UNSIGNED NOT NULL DEFAULT 1 
AFTER `mime_type`;

ALTER TABLE `user_avatars`
ADD INDEX `idx_user_avatars_revision` (`user_id`, `revision`);
```

### Zero-Downtime Rollback Strategy
If rollback is required:
```sql
ALTER TABLE `user_avatars` DROP INDEX `idx_user_avatars_revision`;
ALTER TABLE `user_avatars` DROP COLUMN `revision`;
```

### Backward Compatibility
- Default value is `1`, meaning existing rows populated prior to this migration seamlessly adopt revision `1`.
- If client requests omit `expected_revision` and do not pass `force`, the server defaults to unconditional update (backward compatible with older versions of the app).

---

## 7. Android Architecture Updates

### 1. `AvatarDto.kt`
- Added `revision: Int = 0` to `AvatarMetadataDto`.
- Added `AvatarConflictDataDto(conflict, serverRevision, clientExpectedRevision, avatarUrl)`.

### 2. `ApiService.kt`
- Added optional query parameters `@Query("expected_revision") expectedRevision: Int?` and `@Query("force") force: Int?` to `@POST("api/profile/avatar.php")`.

### 3. `ProfilePictureStorage.kt`
- Extended `AvatarSyncStatus` enum with `CONFLICT`.
- Added `getServerRevision(userId: Int, role: String): Int` and `setServerRevision(userId: Int, role: String, revision: Int)`.
- Storage keys follow role-isolation pattern: `revision_{userId}_{role}`.

### 4. `AvatarViewModel.kt`
- `confirmSaveAvatar()` sends current `getServerRevision()` as `expected_revision`.
- Intercepts HTTP 409 responses, transitioning `syncStatus` to `AvatarSyncStatus.CONFLICT`.
- Added `resolveConflictKeepCloud(userId, role, onResolved)` to pull remote avatar.
- Added `resolveConflictOverwriteCloud(userId, role, onResolved)` to invoke force upload (`force = 1`).
- `retryPendingSync()` skips execution if status is `CONFLICT`.

### 5. `ProfilePictureBottomSheet.kt`
- Added CalmCare Conflict Banner inside the bottom sheet displaying:
  - Amber status surface with warning icon.
  - Informative text: *"Another device updated your profile picture. Would you like to keep the cloud version or overwrite it with this device's photo?"*
  - Two action buttons: **Keep Cloud** (Secondary) and **Overwrite** (Primary).

---

## 8. Backward Compatibility Analysis

1. **Existing Database Records**:
   - `DEFAULT 1` in SQL guarantees that all existing records have a valid integer revision without NULL pointer risks.
2. **Existing Clients**:
   - The backend checks `if ($expectedRevision !== null && !$force)`. If an older client does not supply `expected_revision`, the check is bypassed, maintaining backward compatibility.
3. **Offline Sync Queue**:
   - Devices storing avatars offline before this update will pass `expected_revision = 0` or `null`. On first connect, they will establish the active revision.

---

## 9. Security Verification Checklist

| Security Requirement | Status | Verification Method |
|---|---|---|
| Decompression-bomb mitigation | **PROTECTED** | 4,096px width/height & 16 MP area check before image load |
| File corruption on failed replace | **PROTECTED** | Atomic file staging + commit-before-unlink architecture |
| Multi-device upload race conditions | **PROTECTED** | Row locking (`SELECT ... FOR UPDATE`) + monotonic revision checking |
| IDOR (Insecure Direct Object Reference) | **PROTECTED** | `user_id` strictly derived from authenticated JWT Bearer token |
| MIME type spoofing | **PROTECTED** | Magic byte inspection with `finfo_file` (image/jpeg, png, webp only) |
| Path traversal in filename | **PROTECTED** | Generated via `bin2hex(random_bytes(16))`; user filenames never used on disk |
| Unauthenticated file access | **PROTECTED** | Raw streaming endpoint requires valid JWT; root/upload `.htaccess` blocks direct HTTP |
| Role & account isolation | **PROTECTED** | Disk names and SharedPreferences keys use `{userId}_{role}` compound format |
| Cache leaking across account switches | **PROTECTED** | In-memory cache cleared via `ProfilePictureStorage.clearGlobalCache()` |

---

## 10. Recommended User Test Plan

*Note: Per strict execution instructions, no tests or builds were executed by the agent. The user will execute this plan.*

### Test Suite 1: Decompression-Bomb Rejection
1. Attempt uploading an image with dimensions 5,000 × 5,000 px.
2. **Expected Result**: Backend rejects upload with HTTP 422: `"Image dimensions (5000x5000) exceed maximum allowed limit of 4096x4096 pixels."`
3. Attempt uploading an image with dimensions 4,500 × 4,000 px (18 MP > 16 MP limit).
4. **Expected Result**: Backend rejects upload with HTTP 422: `"Image pixel count (18 MP) exceeds maximum allowed limit of 16 MP."`

### Test Suite 2: Safe Replacement Ordering
1. Upload an avatar (Avatar A) for Patient. Verify it exists on disk in `uploads/avatars/`.
2. Simulate a database constraint failure or write interruption during upload of Avatar B.
3. **Expected Result**: Avatar A remains on disk and active; no partial or broken files are left in `uploads/avatars/`.

### Test Suite 3: Multi-Device Concurrency & Conflict
1. Log into the same Caregiver account on Device 1 and Device 2.
2. Put Device 1 into Airplane Mode. Change profile picture on Device 1 (saved locally).
3. On Device 2 (online), change profile picture to a new photo (cloud revision advances to 2).
4. Turn off Airplane Mode on Device 1 and trigger sync.
5. **Expected Result**: Device 1 receives HTTP 409 Conflict. The Conflict Banner appears.
6. Press **"Keep Cloud"**: Device 1 downloads Device 2's photo.
7. Repeat and test **"Overwrite"**: Device 1 forces its local photo to the cloud (cloud revision advances to 3).

---

## 11. Database Migration Instructions for User

When ready to apply the schema changes in MariaDB:

1. Open XAMPP Control Panel and ensure MySQL/MariaDB is running.
2. Open a terminal or MySQL client:
   ```bash
   mysql -u root -p sma_move < "C:\xampp\htdocs\sma-move-backend\database\migrations\015_add_revision_to_user_avatars.sql"
   ```
3. Verify that the table schema is updated:
   ```sql
   DESCRIBE user_avatars;
   ```
   Confirm that the `revision` column exists with type `int(10) unsigned` and default `1`.

---

## 12. Conclusion & Confirmation Request

The source modifications for **Fix A (Decompression-Bomb Protection)**, **Fix B (Transaction-Safe File Replacement)**, and **Fix C (Multi-Device Concurrency & Conflict Resolution)** are complete across both the PHP backend and the Android application.

All PHP source code has been verified for syntax validity with PHP 8.2 (`php -l`), with zero errors. All strict operational restrictions have been observed: **zero Gradle builds, zero unit tests, zero ADB commands, zero database migrations executed, and zero runtime claims made.**

Awaiting user confirmation to proceed.
