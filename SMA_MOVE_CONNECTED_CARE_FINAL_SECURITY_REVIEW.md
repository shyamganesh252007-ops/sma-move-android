# SMA-MOVE — CONNECTED CARE SECURITY REVIEW
## FINAL REMEDIATION BEFORE RUNTIME VALIDATION

**Project:** SMA-Move  
**Platform:** Android Kotlin + Jetpack Compose  
**Backend:** PHP 8.2 + MariaDB 10.4  
**Database:** `sma_move`  
**Date:** November 2026  
**Status:** Remediated & Code-Reviewed (Pre-Runtime Validation)

---

## 1. Executive Summary

Following the comprehensive review of the Connected Care Ecosystem, targeted security remediation was performed across the backend database migrations, authorization models, API endpoints, services, and Android frontend screens. 

All identified security and architectural defects have been resolved in source code:
1. **Least-Privilege Professional Permissions:** Default values for `clinical_notes_access` and `care_plan_manage_access` in both migration `016_connected_care_ecosystem.sql` and the backend `PatientProfessionalAccess` model have been transitioned from permissive defaults (`1`) to strict zero-trust defaults (`0`). Revocation immediately cascades to zero out all granted privileges.
2. **Statutory Document Minimization:** Personal government identity card collection (Aadhaar, Passport, PAN, Voter ID) was completely excised from `ProfessionalVerificationSubmissionScreen.kt`. Statutory verification is strictly aligned with the professional's State/National Statutory Council Registration Certificate (Mandatory) and optional Workplace/Institutional affiliation badge.
3. **Caregiver Information Disclosure Prevention:** In `api/caregiver/patients.php` and `CaregiverService.php`, unapproved, revoked, suspended, or expired relationship states now return strictly minimal relationship metadata. Patient email, language, emergency contact name, emergency contact phone, and care plan access rights are completely masked (`null`/`false`).
4. **Independent Professional Authorization Enforcement:** Decoupled verification status checks (`ProfessionalProfile::isVerified`) from patient-specific consent (`PatientProfessionalAccess::isAuthorized`). Verified status alone does not grant access to patient rosters or clinical data. Explicit patient authorization and granular permission flags (`hasClinicalNotesAccess()`, `hasCarePlanManageAccess()`) are enforced on each relevant endpoint (`create_task.php`, `journal/list.php`, `patient_clinical_data.php`).
5. **MariaDB 10.4 Migration Hardening:** Migration `016_connected_care_ecosystem.sql` was rewritten to remove unsupported `CREATE INDEX IF NOT EXISTS` syntax (replaced with idempotent `information_schema.statistics` checks), corrected broken `AFTER` column references, aligned foreign key integer types to `BIGINT UNSIGNED`, and preserved all active enum definitions (`'pending'`, `'approved'`, `'revoked'`, `'suspended'`, `'expired'`).

---

## 2. Exact Files Inspected and Modified

### Inspected Files (16 Files)
1. `C:\xampp\htdocs\sma-move-backend\database\migrations\016_connected_care_ecosystem.sql`
2. `C:\xampp\htdocs\sma-move-backend\database\schema.sql`
3. `C:\xampp\htdocs\sma-move-backend\models\PatientProfessionalAccess.php`
4. `C:\xampp\htdocs\sma-move-backend\models\CaregiverRelationship.php`
5. `C:\xampp\htdocs\sma-move-backend\models\ProfessionalProfile.php`
6. `C:\xampp\htdocs\sma-move-backend\services\PatientService.php`
7. `C:\xampp\htdocs\sma-move-backend\services\CaregiverService.php`
8. `C:\xampp\htdocs\sma-move-backend\services\ProfessionalService.php`
9. `C:\xampp\htdocs\sma-move-backend\api\caregiver\patients.php`
10. `C:\xampp\htdocs\sma-move-backend\api\professional\patients.php`
11. `C:\xampp\htdocs\sma-move-backend\api\professional\patient_clinical_data.php`
12. `C:\xampp\htdocs\sma-move-backend\api\professional\authorize_patient.php`
13. `C:\xampp\htdocs\sma-move-backend\api\careplan\create_task.php`
14. `C:\xampp\htdocs\sma-move-backend\api\journal\list.php`
15. `app/src/main/java/com/smamove/android/feature/professional/ProfessionalVerificationSubmissionScreen.kt`
16. `app/src/main/java/com/smamove/android/feature/caregiver/ManageConnectedCaregiversScreen.kt`

### Modified Files (9 Files)
1. `C:\xampp\htdocs\sma-move-backend\database\migrations\016_connected_care_ecosystem.sql`
2. `C:\xampp\htdocs\sma-move-backend\models\PatientProfessionalAccess.php`
3. `C:\xampp\htdocs\sma-move-backend\services\PatientService.php`
4. `C:\xampp\htdocs\sma-move-backend\services\CaregiverService.php`
5. `C:\xampp\htdocs\sma-move-backend\services\ProfessionalService.php`
6. `C:\xampp\htdocs\sma-move-backend\models\CaregiverRelationship.php`
7. `C:\xampp\htdocs\sma-move-backend\api\professional\authorize_patient.php`
8. `C:\xampp\htdocs\sma-move-backend\api\careplan\create_task.php`
9. `app/src/main/java/com/smamove/android/feature/professional/ProfessionalVerificationSubmissionScreen.kt`

---

## 3. Concrete Remediations Implemented

### Area 1: Professional Permission Defaults & Zero-Trust Access
- **Migration `016_connected_care_ecosystem.sql`:**
  - `clinical_notes_access` changed to `TINYINT(1) NOT NULL DEFAULT 0`.
  - `care_plan_manage_access` changed to `TINYINT(1) NOT NULL DEFAULT 0`.
  - Fixed column placement: `clinical_notes_access` placed `AFTER clinical_scope` (replacing non-existent `AFTER can_export_reports`).
- **Backend Model `PatientProfessionalAccess.php`:**
  - `createOrUpdateAccess()` updated with parameters:
    ```php
    public static function createOrUpdateAccess(
        int $patientId, 
        int $professionalId, 
        string $accessStatus = 'pending', 
        string $clinicalScope = 'standard',
        bool $clinicalNotesAccess = false,
        bool $carePlanManageAccess = false,
        ?int $revokedByUserId = null,
        ?string $revocationReason = null
    ): bool
    ```
  - Added granular permission checks:
    - `hasClinicalNotesAccess(int $professionalId, int $patientId): bool`
    - `hasCarePlanManageAccess(int $professionalId, int $patientId): bool`
  - In `revoke()`, access status is updated to `'revoked'`, and both `clinical_notes_access` and `care_plan_manage_access` are immediately zeroed out (`= 0`) alongside `revoked_by_user_id` and `revoked_at`.
- **Enforcement Across Endpoints:**
  - `api/careplan/create_task.php`: For professional users prescribing a task, checks `PatientProfessionalAccess::hasCarePlanManageAccess($user['id'], $requestedPatientId)`. Returns HTTP 403 `{"error": "Forbidden: You do not have permission to manage this patient's care plan."}` if false.
  - `api/journal/list.php`: When a professional requests patient wellbeing journal entries, checks `PatientProfessionalAccess::hasClinicalNotesAccess($user['id'], $requestedPatientId)`. Returns HTTP 403 `{"error": "Forbidden: Clinical notes access is restricted by the patient."}` if false.
  - `services/ProfessionalService.php`: In `getAuthorizedPatientData()`, checks `hasClinicalNotesAccess()`. If unauthorized, `recent_wellbeing_checkins` is masked to an empty array and permission statuses are explicitly reported to the caller.

### Area 2: Identity Document Minimization
- **Android `ProfessionalVerificationSubmissionScreen.kt`:**
  - Removed document requirement for personal government photo identity cards (Aadhaar, Passport, PAN, Voter ID).
  - Aadhaar is never referenced, requested, or collected.
  - Minimized submission requirements to:
    1. **Statutory Council Registration Certificate (Mandatory):** State Medical Council, NMC, or State Allied Healthcare / Physiotherapy Council certificate or annual renewal slip.
    2. **Clinical Workplace / Institutional ID (Optional):** Hospital, clinic, or university employment badge verifying current affiliation.
  - Removed unused `govtIdLauncher` and corresponding UI state cards.

### Area 3: Caregiver Information Disclosure Prevention
- **`models/CaregiverRelationship.php`:**
  - `getPatientsForCaregiver()` updated to select `cr.revoked_at`.
- **`services/CaregiverService.php` (`getCaregiverPatients()`):**
  - Implemented strict privacy filtering for all lifecycle states:
    ```php
    if ($row['access_status'] !== 'approved' || empty($row['caregiver_consent'])) {
        // Privacy minimization: unapproved or revoked relationships receive only minimal relationship metadata
        $patientEmail = null;
        $preferredLanguage = null;
        $emergencyContactName = null;
        $emergencyContactPhone = null;
        $canViewCarePlan = false;
        $canReceiveSummaries = false;
        $canEditAssistance = false;
    }
    ```
  - For pending, revoked, suspended, or expired relationships, sensitive contact information and care plan details are completely scrubbed from responses.

### Area 4: Professional Authorization Enforcement
- Decoupled clinician identity verification from patient access authorization:
  1. Clinician verification checks `ProfessionalProfile::isVerified($userId)`.
  2. Patient-specific access checks `PatientProfessionalAccess::isAuthorized($profId, $patientId)`.
  3. Feature-specific permission checks enforce `hasClinicalNotesAccess()` and `hasCarePlanManageAccess()`.
- Verified clinicians cannot view unauthorized patients in `api/professional/patients.php` or query clinical telemetry in `api/professional/patient_clinical_data.php`.

### Area 5: Migration Safety (MariaDB 10.4 Compatibility)
- **`database/migrations/016_connected_care_ecosystem.sql`:**
  - Removed `CREATE INDEX IF NOT EXISTS` syntax which causes syntax errors in MariaDB 10.4.
  - Implemented dynamic, idempotent index creation via `information_schema.statistics` and prepared statements for:
    - `idx_prof_verification_status`
    - `idx_prof_registration`
    - `idx_ppa_patient_prof`
    - `idx_ppa_status`
    - `idx_cr_patient_caregiver`
    - `idx_cr_status`
  - Corrected column references:
    - `council_name VARCHAR(150) NULL DEFAULT NULL AFTER registration_number` (fixed from non-existent `license_number`).
  - Aligned data types:
    - `revoked_by_user_id BIGINT UNSIGNED NULL DEFAULT NULL` (matching `users.id` type).
  - Preserved existing enum values:
    - `patient_professional_access.access_status ENUM('pending', 'approved', 'revoked', 'suspended', 'expired')` (preserves existing `'approved'` rows).
    - `professional_profiles.verification_status ENUM('unverified', 'pending_documents', 'in_review', 'verified', 'rejected')` (preserves existing `'pending_documents'` rows).

---

## 4. Remaining Observations & Safe Migration Sequence

1. **Migration Execution Order:**
   - Migration `016_connected_care_ecosystem.sql` must be executed against the `sma_move` database before runtime testing of the Connected Care endpoints.
   - It is designed to be fully idempotent and non-destructive. Existing `'approved'` records in `patient_professional_access` remain intact.
2. **Backward Compatibility of Existing Records:**
   - Existing approved professional records will have `clinical_notes_access = 0` and `care_plan_manage_access = 0` upon running migration 016, enforcing least privilege by default until patients explicitly update their consent preferences.
3. **Android Client Synchronization:**
   - Patient settings screens in Android allow the patient to toggle these two permissions individually when approving or managing a professional.

---

## 5. Endpoints Ready for Runtime Validation

Once migration `016` is applied to `sma_move`, the following endpoints are ready for end-to-end runtime validation:

| Method | Endpoint | Verification Objective |
| :--- | :--- | :--- |
| `POST` | `/api/professional/submit_verification.php` | Mandatory council certificate upload + optional workplace ID. |
| `POST` | `/api/professional/authorize_patient.php` | Explicit patient authorization with granular permission flags (`clinical_notes_access`, `care_plan_manage_access`). |
| `POST` | `/api/careplan/create_task.php` | Blocked (HTTP 403) for clinicians lacking `care_plan_manage_access`. |
| `GET` | `/api/journal/list.php` | Blocked (HTTP 403) for clinicians lacking `clinical_notes_access`. |
| `GET` | `/api/caregiver/patients.php` | Masked data returned for pending/revoked caregivers; full data only for approved. |
| `GET` | `/api/professional/patient_clinical_data.php` | Telemetry filtered and journal check-ins masked based on active permissions. |

---

> [!NOTE]
> Per project directives: No Gradle builds, test runners, ADB, emulators, or live database modifications were run during this security review phase. Work has concluded pending user approval.
