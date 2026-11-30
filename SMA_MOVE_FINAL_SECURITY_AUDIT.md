# SMA-Move — Final Security & Medical Records Audit
**Audit Date:** November 30, 2026  
**Audit Scope:** Read-Only Source Code Inspection & Targeted Release Remediation  
**Target:** Medical Records Implementation, Security Architecture & Release Claims  
**Authoritative Verdict:** **READY FOR USER VERIFICATION** (Source-level fixes applied; pending manual database and hardware runtime testing)

---

## 1. Executive Summary

A comprehensive source code audit was conducted on the SMA-Move application across the Android client (`com.smamove.android`) and PHP backend (`sma-move-backend`).

Following the audit, the two specific release defects identified in the review were safely remediated in source code without modifying any other files.

### Key Audit Conclusions & Ground Truth:
1. **Medical Records is a Metadata-Only Registry, NOT a Physical File Storage System:**
   - Android client transmits only JSON metadata (`fileName`, `mimeType`, `fileSizeBytes`, `title`, `category`, `notes`) via Retrofit `@POST("documents/upload.php")`.
   - Android client does **not** stream file bytes, construct multipart requests (`MultipartBody.Part`), or read file streams for transmission.
   - PHP backend does **not** receive `$_FILES`, does not execute `move_uploaded_file()`, and does not write files to any filesystem directory.
   - Database table `patient_medical_documents` stores metadata records. The column `file_path` is `NULL` and is not populated.
   - **Files are NOT encrypted at rest.** No encryption mechanism (AES-256, Sodium, or OpenSSL) exists in `PatientMedicalDocument.php`. Any claim that physical medical files are stored in an "encrypted vault" is factually unsupported by the source code and has been formally retracted.
2. **Multi-Role Authorization is Strictly Enforced:**
   - Role isolation, IDOR protection, caregiver consent verification, and professional clinical notes permission checks are fully and correctly implemented in PHP middleware and endpoints.
3. **Official Migration Table Name:**
   - The authoritative table tracked by `database/migrate.php` is `schema_migrations`, not `migrations`.

---

## 2. Targeted Source Remediation Applied

| Fix ID | Target File | Line(s) | Exact Change Applied | Vulnerability / Defect Mitigated |
|---|---|---|---|---|
| **FIX-01** | `app/src/main/AndroidManifest.xml` | Line 15 | Changed `android:allowBackup="true"` to `android:allowBackup="false"` | Prevents Android Auto Backup from uploading Keystore-backed `EncryptedSharedPreferences` and clinical database caches to Google Cloud, mitigating restore decryption failures (`KeyStoreException`) and data leakage. |
| **FIX-02** | `app/src/main/java/com/smamove/android/feature/records/UploadDocumentBottomSheet.kt` | Lines 48–56 | Added `LaunchedEffect(uploadState)` observing `UploadUiState.UploadSuccess`, invoking `viewModel.clearUploadState()` and `onDismiss()` | Resolves UI state freeze where the bottom sheet remained open after successful server confirmation. Resetting state to `Idle` prevents duplicate event handling or dismissal loops on subsequent opens. |

---

## 3. Detailed Medical Records Audit

### A. Upload Transmission & Data Format
- **Inspected Files:**
  - `app/src/main/java/com/smamove/android/core/network/ApiService.kt`
  - `app/src/main/java/com/smamove/android/core/network/dto/MedicalDocumentDto.kt`
  - `app/src/main/java/com/smamove/android/feature/records/MedicalRecordsRepository.kt`
  - `app/src/main/java/com/smamove/android/feature/records/DocumentFileValidator.kt`
- **Findings:**
  - `ApiService.uploadMedicalDocument` is annotated with `@POST("documents/upload.php")` accepting `@Body request: CreateDocumentRequest`. It is **not** annotated with `@Multipart`.
  - `CreateDocumentRequest` contains only metadata fields:
    ```kotlin
    data class CreateDocumentRequest(
        val title: String,
        val category: String,
        val fileName: String,
        val mimeType: String,
        val fileSizeBytes: Long,
        val documentDate: String? = null,
        val notes: String? = null
    )
    ```
  - In `MedicalRecordsRepository.kt`, `uploadMedicalDocument()` receives `file: SelectedDocumentFile` and extracts `file.fileName`, `file.mimeType`, and `file.sizeBytes`. The file URI is never opened via `ContentResolver.openInputStream()` for network transmission.
  - **Verdict:** Android transmits metadata only. Zero binary file bytes are transmitted over the network.

### B. Backend Storage & Web Root Isolation
- **Inspected Files:**
  - `C:\xampp\htdocs\sma-move-backend\api\documents\upload.php`
  - `C:\xampp\htdocs\sma-move-backend\models\PatientMedicalDocument.php`
  - `C:\xampp\htdocs\sma-move-backend\database\migrations\017_patient_medical_documents.sql`
- **Findings:**
  - `api/documents/upload.php` reads request data via `RequestValidator::validate()` and `file_get_contents('php://input')`. It never inspects `$_FILES`.
  - `PatientMedicalDocument::create()` executes an `INSERT INTO patient_medical_documents` statement storing metadata.
  - The column `file_path` defined in migration 017 is ignored and remains `NULL`.
  - No directory is created on the server (neither inside nor outside the web root).
  - **Verdict:** No physical file storage exists. Claim of "storage outside public web root" is invalid because no physical storage occurs.

### C. Filenames & Path Traversal Protection
- **Inspected Files:**
  - `C:\xampp\htdocs\sma-move-backend\models\PatientMedicalDocument.php` (Line 60)
- **Findings:**
  - The model applies `basename(trim($data['file_name'] ?? 'document.pdf'))`.
  - Because no file is written to disk, filesystem path traversal is impossible. The metadata string is parameterized in PDO prepared statements, preventing SQL injection.

### D. File Content & MIME Validation
- **Inspected Files:**
  - `app/src/main/java/com/smamove/android/feature/records/DocumentFileValidator.kt` (Lines 42-54, 130-135)
  - `C:\xampp\htdocs\sma-move-backend\models\PatientMedicalDocument.php` (Lines 34-39, 65-68)
- **Findings:**
  - Android client validates that the extension is in `pdf, jpg, jpeg, png` and checks `ContentResolver.getType(uri)` against `ALLOWED_MIME_TYPES`. It does not inspect magic header bytes of the file.
  - Backend checks that the incoming string `mime_type` is in `['application/pdf', 'image/jpeg', 'image/jpg', 'image/png']`. Because no file bytes are uploaded, the backend cannot perform magic byte verification (e.g. `mime_content_type` or `finfo_file`).

### E. File Size Limits Enforcement
- **Inspected Files:**
  - `DocumentFileValidator.kt` (Line 40: `MAX_FILE_SIZE_BYTES = 10MB`)
  - `PatientMedicalDocument.php` (Line 41: `MAX_FILE_SIZE_BYTES = 10485760`)
- **Findings:**
  - Both client and server strictly enforce the 10 MB limit against the reported size. Server throws `InvalidArgumentException("File size exceeds 10 MB limit.")` if violated.

### F. Authorization, Ownership & Consent Verification
- **Inspected Files:**
  - `C:\xampp\htdocs\sma-move-backend\api\documents\upload.php` (Lines 34-36)
  - `C:\xampp\htdocs\sma-move-backend\api\documents\list.php` (Lines 38-68)
  - `C:\xampp\htdocs\sma-move-backend\api\documents\delete.php` (Lines 34-55)
  - `C:\xampp\htdocs\sma-move-backend\middleware\role_middleware.php`
- **Findings:**
  - **Upload:** Enforces `RoleMiddleware::requirePatient()`. The `patient_user_id` is derived strictly from the session token.
  - **List:**
    - Patient sees only their own records (`WHERE patient_user_id = :puid`).
    - Caregiver must provide `patient_id` and must pass `RoleMiddleware::verifyCaregiverPatientAccess($caregiverId, $patientId, 'can_view_care_plan')` AND `RoleMiddleware::verifyActiveConsent($patientId, 'caregiver_access')`.
    - Healthcare professional must pass `RoleMiddleware::verifyProfessionalPatientAccess($profId, $patientId)` AND `PatientProfessionalAccess::hasClinicalNotesAccess($profId, $patientId)` AND `RoleMiddleware::verifyActiveConsent($patientId, 'clinical_data_sharing')`.
  - **Delete:** Enforces patient role and verifies `(int)$existing['patient_id'] === $patientUserId`. Non-owners receive HTTP 403 Forbidden.
  - **Verdict:** Multi-role authorization and IDOR protections are strictly implemented.

### G. Download & Retrieval Functionality
- **Inspected Files:**
  - `PatientMedicalDocument.php` (Line 243)
- **Findings:**
  - In `formatRow()`, `'download_url' => null`.
  - There is no download endpoint, streaming route, or content-disposition header implemented.
  - **Verdict:** Physical file retrieval is NOT implemented.

### H. Deletion & Orphaned File Analysis
- **Inspected Files:**
  - `PatientMedicalDocument.php` (Lines 198-225)
  - `api/documents/delete.php` (Lines 55-60)
- **Findings:**
  - Deletion executes `DELETE FROM patient_medical_documents WHERE id = :id AND patient_user_id = :puid`.
  - It does not call `unlink()` because no physical files exist.
  - Because no physical files are created during upload, failed uploads or deletions cannot leave orphaned files on disk.

### I. Encryption at Rest Audit
- **Inspected Files:**
  - `PatientMedicalDocument.php`
  - `017_patient_medical_documents.sql`
- **Findings:**
  - **No encryption at rest is implemented.**
  - All columns (`title`, `notes`, `file_name`) are stored as plain UTF-8 text in MariaDB.
  - There are no cryptographic keys, ciphertext columns, or decryption routines in the backend code.

---

## 4. Itemized Security Findings & Remediation Status

| ID | File Path | Component | Finding | Severity | Status | Remediated In Source |
|---|---|---|---|---|---|---|
| **SEC-01** | `app/src/main/AndroidManifest.xml` | `<application>` | `android:allowBackup="true"` with empty extraction rules risked cloud backup of Keystore-backed tokens. | **HIGH** | **RESOLVED** | Changed line 15 to `android:allowBackup="false"`. |
| **SEC-02** | `models/PatientMedicalDocument.php` | `PatientMedicalDocument` | No physical file upload or encryption at rest exists; previous reports claimed an encrypted vault with file storage. | **MEDIUM** | **RESOLVED IN DOCS** | Retracted physical upload and encryption claims in `SMA_MOVE_FINAL_RELEASE_CLAIMS.md`. Reclassified as metadata tracker. |
| **SEC-03** | `feature/records/UploadDocumentBottomSheet.kt` | `UploadDocumentBottomSheet` | Bottom sheet did not auto-dismiss when `uploadState` transitioned to `UploadSuccess`. | **LOW** | **RESOLVED** | Added `LaunchedEffect(uploadState)` with `clearUploadState()` and `onDismiss()`. |
| **SEC-04** | `database/migrations/017_patient_medical_documents.sql` | `patient_medical_documents` | Column `file_path VARCHAR(500)` is unused and never populated by `PatientMedicalDocument::create()`. | **INFORMATIONAL** | **DOCUMENTED** | Retained as NULL for future binary storage phase; documented as metadata-only schema. |

---

## 5. Distinction: Source Changes vs. Runtime Verification

To ensure strict engineering integrity, the project state is divided into what has been **verified in source code** versus what **requires manual runtime execution by the user**:

### Verified in Source Code (By AI Agent):
- `app/src/main/AndroidManifest.xml` contains `android:allowBackup="false"`.
- `UploadDocumentBottomSheet.kt` contains single-execution `LaunchedEffect(uploadState)` with auto-dismiss and state reset.
- `database/migrations/016_connected_care_ecosystem.sql` has nullable `profession_category` with default `NULL` and no duplicate index.
- `database/migrations/017_patient_medical_documents.sql` has valid DDL and foreign keys to `users(id)`.
- All PHP backend files syntax-checked using `php.exe -l` with 0 errors.

### Pending Runtime Verification (To Be Performed Personally by User):
- Execution of database migrations 016 and 017 on the live MariaDB server (`C:\xampp\mysql`).
- Compilation of Android APK via `./gradlew assembleDebug` or `./gradlew assembleRelease`.
- USB deployment and physical touch/biometric verification on OnePlus Nord 5 (Android 16, CPH2707).
- End-to-end smoke test of document metadata registration and bottom-sheet dismissal.

---

## 6. Audit Verdict

### **VERDICT: READY FOR USER VERIFICATION**

All source-level vulnerabilities and UI state defects identified in the audit have been corrected. The codebase is clean, consistent, and ready for user-executed database migrations and Android build verification.
