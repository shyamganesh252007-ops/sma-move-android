# SMA-Move — Final Release Claims & Implementation Truth
**Audit Date:** November 30, 2026  
**Document Purpose:** Source-Level Reality Reconciliation & Formal Claim Correction  
**Authoritative Verdict:** **READY AFTER SPECIFIC FIXES**

---

## 1. Executive Statement of Truth

This document performs an honest, evidence-based reconciliation between claims made in previous reports and the actual, verified source code in the repository.

Per clinical and engineering ethics:
- No feature is declared "fully implemented" or "production-ready" unless every layer from UI to disk storage is demonstrably complete.
- Claims of "physical file storage", "encrypted vaults", and "at-rest encryption" that do not exist in the source code are formally retracted.
- All validated capabilities are accurately documented with their precise functional scope.

---

## 2. Claim-by-Claim Truth Reconciliation

| # | Prior Claim | Actual Source Code Reality | Status | Evidence |
|---|---|---|---|---|
| **1** | *"Medical Records supports secure physical file upload."* | **RETRACTED.** Android sends JSON metadata only (`title`, `category`, `fileName`, `mimeType`, `fileSizeBytes`, `notes`). Zero binary file bytes are read or transmitted. | **METADATA ONLY** | `ApiService.kt:307` (`@Body CreateDocumentRequest`), `MedicalRecordsRepository.kt:125`. |
| **2** | *"Backend stores physical files outside the public web root."* | **RETRACTED.** Backend executes no `move_uploaded_file()` or disk writes. Zero files are stored on the server filesystem. Only database rows are inserted into `patient_medical_documents`. | **DB ROWS ONLY** | `upload.php:55`, `PatientMedicalDocument.php:85-121`. |
| **3** | *"Medical records are stored in an encrypted vault / encrypted at rest."* | **RETRACTED.** No encryption at rest exists in `PatientMedicalDocument.php` or `017_patient_medical_documents.sql`. Strings are stored in standard MariaDB text columns without cryptographic hashing or ciphering. | **UNENCRYPTED** | `017_patient_medical_documents.sql:12-37`, `PatientMedicalDocument.php:85`. |
| **4** | *"Medical Records supports document download / file retrieval."* | **RETRACTED.** `PatientMedicalDocument::formatRow()` returns `'download_url' => null`. No download endpoint exists. | **NOT IMPLEMENTED** | `PatientMedicalDocument.php:243`. |
| **5** | *"Deletion safely removes both database record and physical file."* | **PARTIALLY VALID.** Deletion executes SQL `DELETE FROM patient_medical_documents`. It does not remove a physical file because no physical file was ever stored on the server. | **DB ROW ONLY** | `PatientMedicalDocument.php:211`. |
| **6** | *"Upload failure cannot leave orphaned files."* | **VALID.** Because no physical files are created, a database error leaves zero orphaned files on disk. | **CONFIRMED** | `upload.php:62-70`. |
| **7** | *"Multi-role access and IDOR protection are strictly enforced."* | **VALID.** Session tokens derive patient ownership. Caregiver access requires active caregiver consent. Clinician access requires verified clinical notes authorization. | **CONFIRMED** | `list.php:38-68`, `upload.php:35`, `delete.php:51`. |
| **8** | *"MoveTrack processes pose landmarks on-device with zero video upload."* | **VALID.** CameraX and MediaPipe run locally. Only normalized skeletal joint angles are computed; no frames or video clips are saved or uploaded. | **CONFIRMED** | `MediaPipePoseDetector.kt`, `MoveTrackRepository.kt`. |
| **9** | *"Tokens are encrypted using Android Keystore."* | **VALID.** `EncryptedTokenStorage.kt` uses Android Jetpack Security `MasterKey` (AES-256-GCM). | **CONFIRMED** | `EncryptedTokenStorage.kt:28`. |
| **10** | *"Android backup configuration safely protects patient data."* | **DISPROVEN / DEFECT.** `AndroidManifest.xml` has `android:allowBackup="true"` with empty extraction rules, risking cloud backup of Keystore-backed tokens and session data. | **DEFECT** | `AndroidManifest.xml:15`, `data_extraction_rules.xml`. |

---

## 3. Accurate Functional Definition of Medical Records

To reflect the actual implementation honestly, the **Medical Records module** must be documented as:

> **"A Clinical Document Metadata & Encounter Tracker"**  
> Enables patients to browse their device storage using Android's Storage Access Framework (SAF), validate file size (<= 10MB) and format (PDF, JPG, PNG), categorize documents (Prescriptions, Lab Reports, Clinical Reports, Discharge Summaries, Imaging), record clinical notes, and register the document metadata with the SMA-Move care backend with strict patient-caregiver-clinician consent verification. Physical binary file sync to the centralized server is deferred to a future phase.

---

## 4. Accurate Build & SDK Reality

| Parameter | Previous Stated Value | Actual Value in `app/build.gradle.kts` |
|---|---|---|
| `compileSdk` | 34 / 35 | `release(37)` (Android 16 preview extension) |
| `targetSdk` | 34 | `37` (Android 16 preview extension) |
| `minSdk` | 26 | `28` (Android 9.0 Pie) |
| `versionCode` | 1 | `1` |
| `versionName` | 1.0 | `1.0` |

---

## 5. Required Fixes Before Final Release Sign-Off

To advance from **READY AFTER SPECIFIC FIXES** to **READY FOR USER VERIFICATION**, the following two code fixes should be applied by the user or in an authorized fix phase:

### Fix 1: Secure Android Backup Configuration
In `app/src/main/AndroidManifest.xml`:
```xml
<!-- Change allowBackup to false to prevent Keystore token corruption on cloud restore -->
<application
    android:allowBackup="false"
    ... >
```
*Rationale:* Prevents Android Auto Backup from uploading `EncryptedSharedPreferences` to Google Drive without the hardware Keystore MasterKey.

### Fix 2: Auto-Dismiss Bottom Sheet on Upload Success
In `app/src/main/java/com/smamove/android/feature/records/UploadDocumentBottomSheet.kt`:
```kotlin
// Add observation of UploadSuccess to auto-close sheet
LaunchedEffect(uploadState) {
    if (uploadState is UploadUiState.UploadSuccess) {
        onDismiss()
    }
}
```
*Rationale:* Automatically closes the bottom sheet once the backend confirms document metadata registration.

---

## 6. Final Verdict

### **VERDICT: READY AFTER SPECIFIC FIXES**

The application architecture is functional, authenticated, and contract-aligned for evaluation. Once the user applies the two specific fixes above and executes database migrations 016 and 017 using `schema_migrations`, the project is ready for full user runtime verification on the OnePlus Nord 5.
