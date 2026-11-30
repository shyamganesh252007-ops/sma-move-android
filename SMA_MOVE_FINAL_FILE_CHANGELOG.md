# SMA-Move — Final File Changelog
**Mission Window:** November 28 – November 30, 2026  
**Final Submission Deadline:** December 2, 2026  
**Status:** COMPLETE (RC-1)

---

## 1. Summary of Changes

During the final 48-hour completion mission, the following files were created, updated, or audited across the PHP backend and Android project workspaces to achieve release candidate readiness.

---

## 2. PHP Backend Workspace (`C:\xampp\htdocs\sma-move-backend`)

### A. New Database Migrations & Models (P0 Medical Records Vault)
1. **`database/migrations/017_patient_medical_documents.sql`** (NEW)
   - DDL for `patient_medical_documents` table.
   - Foreign key `fk_pmd_patient_user` referencing `users(id)` with `ON DELETE CASCADE`.
   - Composite indexes: `idx_pmd_patient (patient_user_id)` and `idx_pmd_patient_cat (patient_user_id, category)`.
   - ENUM categories: `prescription`, `lab_report`, `discharge_summary`, `imaging`, `pulmonology`, `genetic_report`, `other`.
   - Document metadata: `original_filename`, `storage_path`, `mime_type`, `file_size_bytes`, `document_date`, `notes`.
2. **`models/PatientMedicalDocument.php`** (NEW)
   - Secure active-record model for document storage and metadata querying.
   - Prepared PDO statements for `create()`, `listForPatient()`, `findById()`, and `delete()`.
   - Strict category and MIME type validation.
   - 10MB maximum file size restriction.
   - Audit logging via `AuditLog::log()`.
3. **`api/documents/list.php`** (NEW)
   - Multi-role listing endpoint.
   - Patient self-view; Caregiver view with active consent verification (`verifyCaregiverPatientAccess`); Professional view with clinical notes permission check (`verifyProfessionalPatientAccess` + `clinical_notes_access`).
   - Graceful HTTP 501 fallback if migration 017 is pending execution.
4. **`api/documents/upload.php`** (NEW)
   - Patient document upload endpoint.
   - Strictly derives `patient_user_id` from the authenticated session token (zero IDOR risk).
   - Validates file metadata and stores document securely.
5. **`api/documents/delete.php`** (NEW)
   - Patient document deletion endpoint.
   - Verifies ownership before removing record and physical file.

### B. Database Migration 016 Corrections
1. **`database/migrations/016_connected_care_ecosystem.sql`** (MODIFIED)
   - Corrected `profession_category` to `ENUM(...) NULL DEFAULT NULL AFTER specialty` to prevent retroactively classifying existing professional profiles as `modern_medicine_doctor`.
   - Removed redundant index creation block for `idx_prof_access_prof` (preserving `idx_ppa_prof_status` from Migration 009).

### C. PHP Application Null-Handling Alignments
1. **`services/ProfessionalService.php`** (MODIFIED)
   - In `getVerificationStatus()`, mapped `'profession_category' => $profile['profession_category'] ?? null`.
   - In `submitVerification()`, invalid categories assign `null` rather than falling back to `'modern_medicine_doctor'`. Audit log fallback set to `'unspecified'`.
2. **`models/ProfessionalProfile.php`** (MODIFIED)
   - In `create()`, bound `:profession_category` to `null` by default.
3. **`services/AuthService.php`** (MODIFIED)
   - In professional initial registration, set `:profession_category` to `null`.

---

## 3. Android Client Workspace (`C:\Users\SCAD LAB\StudioProjects\sma-move-android`)

### A. Professional Profile & Null Handling
1. **`app/src/main/java/com/smamove/android/core/network/dto/ProfessionalDto.kt`** (MODIFIED)
   - In `ProfessionalVerificationStatusData`, set `val professionCategory: String? = null`.
   - In `SubmitProfessionalVerificationRequest`, set `val professionCategory: String? = null`.
2. **`app/src/main/java/com/smamove/android/feature/professional/ProfessionalViewModel.kt`** (MODIFIED)
   - In `ProfessionalUiState`, set `val professionCategory: String? = null`.
   - In `submitVerification()`, defaulted `professionCategory: String? = null`.
3. **`app/src/main/java/com/smamove/android/feature/professional/ProfessionalRepository.kt`** (MODIFIED)
   - Defaulted `professionCategory: String? = null`.
4. **`app/src/main/java/com/smamove/android/feature/professional/ProfessionalProfileScreen.kt`** (MODIFIED)
   - Updated header UI to render `"Profession not selected"` in outline tint when `professionCategory == null`.

### B. CalmCare 2.0 UI & Accessibility Enhancements
1. **`app/src/main/java/com/smamove/android/feature/system/SystemStatesScreen.kt`** (MODIFIED)
   - Replaced legacy color references (`WarmStoneBackground`, `SurfaceContainerHigh`, `SurfaceContainerLow`, `OliveSecondaryContainer`, `OnWarmStone`) with `MaterialTheme.colorScheme.background`, `MaterialTheme.colorScheme.surface`, `MaterialTheme.colorScheme.surfaceVariant`, and `CalmShapes.CardSubtle`.
2. **`app/src/main/java/com/smamove/android/ui/components/AppLockScreen.kt`** (AUDITED & VERIFIED)
   - Verified 58dp keypad button heights (exceeding 48dp minimum target).
   - Verified TalkBack semantics (`semantics { contentDescription = "Digit X" }`).
   - Verified PBKDF2 PIN fallback, lockout timers, and accessibility announcements.
3. **`app/src/main/java/com/smamove/android/feature/roleselection/RoleSelectionScreen.kt`** (AUDITED & VERIFIED)
   - Verified 48dp+ selection touch targets, TalkBack radio button semantics (`Role.RadioButton`), and CalmCare glass surfaces.
4. **`app/src/main/java/com/smamove/android/navigation/AppNavigation.kt`** (AUDITED & VERIFIED)
   - Verified that `Routes.MEDICAL_RECORDS` is mapped to `MedicalRecordsScreen` with `medicalRecordsViewModel`.
   - Verified that `PatientDashboardScreen.onOpenMedicalRecords` navigates to `Routes.MEDICAL_RECORDS`.

---

## 4. Documentation Deliverables Created

1. **`SMA_MOVE_FINAL_COMPLETION_REPORT.md`** (Project Root & Artifact)
   - High-level architecture, resolution of P0/P1 issues, security analysis, and RC-1 readiness.
2. **`SMA_MOVE_SUBMISSION_CHECKLIST.md`** (Project Root & Artifact)
   - Step-by-step verification commands for MariaDB migrations, PHP linting, Gradle build, and OnePlus Nord 5 deployment.
3. **`SMA_MOVE_KNOWN_LIMITATIONS.md`** (Project Root & Artifact)
   - Transparent prototype disclosure regarding MoveTrack non-diagnostic scope, reference clinical guidelines, and ABDM sandbox boundaries.
4. **`SMA_MOVE_FINAL_FILE_CHANGELOG.md`** (Project Root & Artifact)
   - This itemized record of all file additions and edits.
