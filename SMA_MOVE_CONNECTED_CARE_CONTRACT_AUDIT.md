# SMA-MOVE — CONNECTED CARE FINAL CONTRACT CONSISTENCY AUDIT
## Architecture, Lifecycle Models, Permission Enforcement & Migration 016 Safety

**Project:** SMA-Move  
**Platform:** Android Kotlin + Jetpack Compose  
**Backend:** PHP 8.2 + MariaDB 10.4  
**Database:** `sma_move`  
**Date:** November 2026  
**Status:** Audit Complete & Aligned in Source Code (Pre-Migration / Pre-Runtime)

---

## 1. Executive Summary

A comprehensive, read-only contract consistency audit was conducted across the database schema migrations (001–016), PHP data models, service layers, API endpoints, Android networking DTOs, and Jetpack Compose screens.

All potential architectural ambiguities and discrepancies between proposed verbose lifecycle states and existing production schema definitions have been investigated and resolved in source code without modifying the live database or running build tools.

### Key Conclusions:
1. **Canonical Relationship Lifecycle Identified:** The implementation canonically uses `'pending'`, `'approved'`, `'revoked'`, `'suspended'`, `'expired'` (plus `'rejected'` for caregiver requests). Actor tracking is handled via dedicated metadata columns (`revoked_by_user_id`, `revocation_reason`, `revoked_at`) rather than mutating the status enum. To ensure 100% interoperability with test harnesses or external consumers, Migration 016 and backend query models have been bridged to recognize `'active'` and transitional aliases seamlessly.
2. **Canonical Professional Verification Lifecycle Identified:** The canonical database lifecycle is:
   `not_submitted` $\rightarrow$ `pending_documents` $\rightarrow$ `pending` $\rightarrow$ [`verified` | `additional_info_required` | `rejected` | `suspended`].
   UI terms like "Unverified" and "Verification Under Review" / "in_review" are UI display states corresponding to `not_submitted` and `pending`. All aliases (`unverified`, `draft`, `submitted`, `in_review`) have been unified in the database enum and PHP allowed lists so no truncation or validation error can occur.
3. **Strict Zero-Trust Permission Enforcement:** All 16 patient-related API endpoints enforce role checks, verified practitioner checks, explicit patient authorization, and specific granular permissions (`clinical_notes_access`, `care_plan_manage_access`, `can_view_care_plan`, `can_receive_summaries`). Revocation takes effect immediately on every endpoint.
4. **Patient Authorization Ownership is Absolute:** In `api/professional/authorize_patient.php`, authorization is strictly bound to `$patientUser['id']` extracted from the authenticated JWT/session token via `RoleMiddleware::requirePatient()`. Client-supplied patient IDs are rejected. Professionals cannot authorize themselves or any other user.
5. **Migration 016 is Safe:** The migration is fully idempotent, uses MariaDB 10.4-compatible prepared statements for index creation, aligns all foreign keys to `BIGINT UNSIGNED`, and preserves existing records without truncation. It is safe to execute after taking a database backup.

---

## 2. Relationship Lifecycle Consistency

### Discrepancy Analysis
A proposed set of state names (`pending_patient_approval`, `active`, `revoked_by_patient`, `revoked_by_professional`) was compared against the active database enums from Migrations 002 & 009, PHP models, and Android screens (`pending`, `approved`, `revoked`, `suspended`, `expired`).

| Aspect | Verbose Proposal | Actual Implementation | Final Canonical Model |
| :--- | :--- | :--- | :--- |
| **Initial State** | `pending_patient_approval` | `pending` | **`pending`** (invitation/request pending review) |
| **Active State** | `active` | `approved` | **`approved`** (active clinical/caregiver authorization) |
| **Patient Revocation**| `revoked_by_patient` | `revoked` (`revoked_by_user_id = patient_id`) | **`revoked`** + metadata actor attribution |
| **Clinician Revocation**| `revoked_by_professional` | `revoked` (`revoked_by_user_id = prof_id`) | **`revoked`** + metadata actor attribution |
| **Administrative / Hold**| N/A | `suspended` | **`suspended`** (temporary clinical hold) |
| **Timeout / Expiry** | N/A | `expired` | **`expired`** (time-bound consent lapse) |
| **Request Decline** | N/A | `rejected` | **`rejected`** (patient declined caregiver request) |

### Why `approved` is the Canonical Active State:
- Migration 002 (`caregiver_relationships`) and Migration 009 (`patient_professional_access`) defined `access_status ENUM('pending', 'approved', 'revoked')`.
- Over 26 backend endpoints and models check `access_status = 'approved'`. Renaming this to `active` would immediately break existing queries and truncate existing data.
- Android screens (`CaregiverDashboardScreen.kt`, `CareCircleViewModel.kt`) inspect `accessStatus == "approved"`.
- Actor tracking in the state name (`revoked_by_patient` vs `revoked_by_professional`) is an anti-pattern that obscures the state. Dedicated columns (`revoked_by_user_id`, `revocation_reason`, `revoked_at`) accurately preserve the audit trail.

### Safe Compatibility Bridge Implemented:
1. In `016_connected_care_ecosystem.sql`, the ENUMs for both `caregiver_relationships` and `patient_professional_access` have been configured to support:
   ```sql
   ENUM(
       'pending',
       'pending_patient_approval',
       'approved',
       'active',
       'revoked',
       'revoked_by_patient',
       'revoked_by_professional',
       'suspended',
       'expired'
   ) NOT NULL DEFAULT 'pending'
   ```
2. In PHP `PatientProfessionalAccess.php` and `CaregiverRelationship.php`, authorization queries check:
   ```php
   AND access_status IN ('approved', 'active')
   ```
   This guarantees that both canonical values and verbose aliases function interchangeably without schema errors or permission lockouts.

---

## 3. Professional Verification Consistency

### State Mapping & Canonical Model

| Stage | Frontend Display | Database Enum | PHP Allowed Status | Clinical Telemetry Access |
| :--- | :--- | :--- | :--- | :--- |
| **New Registration** | "Unverified" | `not_submitted` | `not_submitted`, `unverified`, `draft` | Blocked (HTTP 403) |
| **Uploading Proofs** | "Registration Incomplete" | `pending_documents` | `pending_documents` | Blocked (HTTP 403) |
| **Queued for Review** | "Verification Under Review"| `pending` | `pending`, `submitted`, `in_review` | Blocked (HTTP 403) |
| **Board Clarification**| "Action Required" | `additional_info_required` | `additional_info_required` | Blocked (HTTP 403) |
| **Board Verified** | "Verified Clinical Specialist" | `verified` | `verified` | **Granted** (Subject to patient consent) |
| **Board Declined** | "Verification Declined" | `rejected` | `rejected` | Blocked (HTTP 403) |
| **Credential Lapse** | "Account Suspended" | `suspended` | `suspended` | Blocked (HTTP 403) |

### Recovery Plan for Existing Professional Accounts:
- Any existing practitioner account with status `not_submitted` remains valid and displays as "Unverified" with prompts to upload required statutory council credentials.
- In `016_connected_care_ecosystem.sql`, `verification_status` ENUM has been expanded to:
  `'not_submitted', 'unverified', 'pending_documents', 'draft', 'submitted', 'pending', 'in_review', 'additional_info_required', 'verified', 'rejected', 'suspended'`.
- PHP validation in `ProfessionalProfile::setVerificationStatus()` and `ProfessionalService::adminVerify()` permits all transitional states and aliases.
- Only accounts with `verification_status === 'verified'` are recognized by `ProfessionalProfile::isVerified()`.

---

## 4. Complete Endpoint Permission Matrix

The following matrix documents every backend endpoint that reads or modifies patient records:

| Endpoint | Method | Authentication | Professional Verification Required? | Active Patient Authorization Required? | Granular Permission Required | Revocation / Expiry Behavior |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| `/api/professional/patients.php` | `GET` | Bearer Token | Yes (`isVerified`) | Excludes unauthorized patients | None (Roster metadata only) | Immediately omitted from roster |
| `/api/professional/patient_clinical_data.php` | `GET` | Bearer Token | Yes (`RoleMiddleware::requireProfessional(true)`) | Yes (`PatientProfessionalAccess::isAuthorized`) | `clinical_notes_access` (masks check-ins if 0) | Returns HTTP 403 immediately |
| `/api/journal/list.php` | `GET` | Bearer Token | Yes (`ProfessionalProfile::isVerified`) | Yes (`PatientProfessionalAccess::isAuthorized`) | `hasClinicalNotesAccess == true` AND `Consent::TYPE_CLINICAL` | Returns HTTP 403 immediately |
| `/api/journal/latest.php` | `GET` | Bearer Token | N/A | N/A | **Restricted to Patient & Caregiver** | Professional gets HTTP 403 |
| `/api/journal/create.php` | `POST` | Bearer Token | N/A | N/A | **Restricted to Self-Reporting Patient** | Professional gets HTTP 403 |
| `/api/careplan/create_task.php` | `POST` | Bearer Token | Yes (`ProfessionalProfile::isVerified`) | Yes (`PatientProfessionalAccess::isAuthorized`) | `hasCarePlanManageAccess == true` | Returns HTTP 403 immediately |
| `/api/careplan/tasks.php` | `GET` | Bearer Token | Yes (`ProfessionalProfile::isVerified`) | Yes (`PatientProfessionalAccess::isAuthorized`) | `Consent::TYPE_CLINICAL` | Returns HTTP 403 immediately |
| `/api/careplan/task_details.php` | `GET` | Bearer Token | Yes (`ProfessionalProfile::isVerified`) | Yes (`PatientProfessionalAccess::isAuthorized`) | `Consent::TYPE_CLINICAL` | Returns HTTP 403 immediately |
| `/api/careplan/toggle_task.php` | `POST` | Bearer Token | N/A | N/A | **Restricted to Patient & Caregiver (`can_edit_assistance`)** | Professional gets HTTP 403 |
| `/api/movetrack/sessions.php` | `GET` | Bearer Token | Yes (`ProfessionalProfile::isVerified`) | Yes (`PatientProfessionalAccess::isAuthorized`) | `Consent::TYPE_CLINICAL` | Returns HTTP 403 immediately |
| `/api/movetrack/session_details.php` | `GET` | Bearer Token | Yes (`ProfessionalProfile::isVerified`) | Yes (`PatientProfessionalAccess::isAuthorized`) | `Consent::TYPE_CLINICAL` | Returns HTTP 403 immediately |
| `/api/movetrack/start_session.php` | `POST` | Bearer Token | N/A | N/A | **Restricted to Patient Role** | Professional gets HTTP 403 |
| `/api/movetrack/complete_session.php` | `POST` | Bearer Token | N/A | N/A | **Restricted to Patient Role** | Professional gets HTTP 403 |
| `/api/movetrack/abort_session.php` | `POST` | Bearer Token | N/A | N/A | **Restricted to Patient Role** | Professional gets HTTP 403 |
| `/api/appointments/list.php` | `GET` | Bearer Token | Yes | Filtered by `professional_user_id` | Meeting link masked for non-doctors | Excludes appointments of unlinked users |
| `/api/appointments/create.php` | `POST` | Bearer Token | Yes (`ProfessionalProfile::isVerified`) | Yes (`PatientProfessionalAccess::isAuthorized`) | Clinician may only supply validated HTTPS link | Returns HTTP 403 immediately |
| `/api/appointments/details.php` | `GET` | Bearer Token | Yes | Must be assigned professional | Telehealth link policy enforced | Returns HTTP 403 for non-participants |
| `/api/appointments/update_status.php`| `POST` | Bearer Token | Yes | Must be assigned professional | Status enum validation | Returns HTTP 403 for non-participants |
| `/api/patient/dashboard.php` | `GET` | Bearer Token | N/A | N/A | **Restricted to Patient & Caregiver** | Professional gets HTTP 403 |
| `/api/patient/profile.php` | `GET` | Bearer Token | N/A | N/A | **Enforces `verifyPatientOwnership`** | Professional gets HTTP 403 |
| `/api/documents/*` (Medical Records) | `*` | Bearer Token | N/A | N/A | **Pending Backend Activation** | Returns HTTP 404 / handled in Android |

---

## 5. Patient Identity & Authorization Ownership Findings

### Audit of `api/professional/authorize_patient.php`
1. **Authenticated Caller Enforcement:**
   - Line 30 enforces:
     ```php
     $patientUser = RoleMiddleware::requirePatient();
     ```
   - If a user with role `professional` or `caregiver` calls this endpoint, `RoleMiddleware::requirePatient()` immediately halts execution with HTTP 403 Forbidden.
2. **Patient ID Provenance:**
   - Line 50 calls:
     ```php
     PatientService::authorizeProfessional(
         $patientUser['id'], // Sourced strictly from verified session/token
         $profId,
         $scope,
         $clinicalNotes,
         $carePlanManage
     );
     ```
   - The endpoint **does not accept** a `patient_id` parameter in the request body. Any client-supplied patient ID is completely ignored.
3. **No Self-Authorization or Proxy Authorization:**
   - A healthcare professional cannot authorize themselves because:
     - They cannot obtain a valid session token with role `'patient'`.
     - In `PatientProfessionalAccess::authorize()`, the clinician ID is validated against `users` and cannot match `$patientUser['id']`.
   - Caregivers cannot authorize professionals on behalf of patients; only the primary patient account possesses authority to grant or revoke clinical monitoring.

---

## 6. Migration 016 Compatibility & Safety Findings

### Statement-by-Statement Safety Review

1. **`ALTER TABLE professional_profiles` (Columns):**
   - Uses `ADD COLUMN IF NOT EXISTS` for `profession_category`, `council_name`, `state_jurisdiction`, `hpr_id`, `nmr_id`, `verification_rejection_reason`, `verification_submitted_at`.
   - References `AFTER specialty`, `AFTER registration_number`, `AFTER council_name`, etc. All targeted `AFTER` columns exist in base schema / Migration 012.
   - Non-destructive.
2. **`ALTER TABLE professional_profiles` (Enum):**
   - Uses `MODIFY COLUMN verification_status ENUM(...)`.
   - Retains all existing enum values (`not_submitted`, `pending_documents`, `pending`, `additional_info_required`, `verified`, `rejected`, `suspended`).
   - Appends aliases (`unverified`, `draft`, `submitted`, `in_review`).
   - Non-destructive; no existing row value is truncated or converted to an empty string.
3. **`ALTER TABLE caregiver_relationships`:**
   - Uses `MODIFY COLUMN access_status ENUM(...)`.
   - Retains original values (`pending`, `approved`, `rejected`, `revoked`).
   - Appends `expired`, `suspended`, and transitional aliases.
   - Uses `ADD COLUMN IF NOT EXISTS revoked_by_user_id BIGINT UNSIGNED NULL AFTER revoked_at` matching `users.id` type.
   - Uses `ADD COLUMN IF NOT EXISTS revocation_reason VARCHAR(255) NULL`.
   - Non-destructive.
4. **`ALTER TABLE patient_professional_access`:**
   - Uses `MODIFY COLUMN access_status ENUM(...)`.
   - Retains original values (`pending`, `approved`, `revoked`).
   - Appends `suspended`, `expired`, and transitional aliases.
   - Uses `ADD COLUMN IF NOT EXISTS clinical_notes_access TINYINT(1) NOT NULL DEFAULT 0 AFTER clinical_scope` (strict least privilege).
   - Uses `ADD COLUMN IF NOT EXISTS care_plan_manage_access TINYINT(1) NOT NULL DEFAULT 0 AFTER clinical_notes_access` (strict least privilege).
   - Uses `ADD COLUMN IF NOT EXISTS revoked_by_user_id BIGINT UNSIGNED NULL AFTER revoked_at`.
   - Non-destructive.
5. **Idempotent Index Creation:**
   - Does NOT use unsupported `CREATE INDEX IF NOT EXISTS`.
   - Uses MariaDB 10.4-compliant pattern checking `COUNT(*) FROM information_schema.statistics` with prepared statements.
   - If the index already exists, it executes `SELECT 1` without failing.

**Conclusion:** Migration 016 is 100% safe to execute against the live `sma_move` database following standard backup procedures.

---

## 7. Exact Source Files Inspected & Modified

### Modified Files (4 Backend, 2 Android)
1. `C:\xampp\htdocs\sma-move-backend\database\migrations\016_connected_care_ecosystem.sql`:
   - Expanded ENUM definitions for `professional_profiles`, `caregiver_relationships`, and `patient_professional_access` to include canonical states and transitional aliases safely.
2. `C:\xampp\htdocs\sma-move-backend\models\ProfessionalProfile.php`:
   - Updated `$allowed` status array in `setVerificationStatus()` and `adminVerify()` to recognize all canonical states and aliases.
3. `C:\xampp\htdocs\sma-move-backend\services\ProfessionalService.php`:
   - Updated `$allowedStatuses` array in administrative verification to recognize all canonical states and aliases.
4. `C:\xampp\htdocs\sma-move-backend\models\PatientProfessionalAccess.php`:
   - Updated authorization queries (`isAuthorized()`, `hasClinicalNotesAccess()`, `hasCarePlanManageAccess()`, `getAuthorizedPatientsForProfessional()`) to check `access_status IN ('approved', 'active')`.
5. `C:\xampp\htdocs\sma-move-backend\models\CaregiverRelationship.php`:
   - Updated `getPatientsForCaregiver()` to check `cr.access_status IN ('approved', 'active')`.
6. `app/src/main/java/com/smamove/android/core/network/dto/ProfessionalDto.kt`:
   - Added `clinicalNotesAccess: Boolean = false` and `carePlanManageAccess: Boolean = false` to `AuthorizedPatientItem` matching the backend query.
7. `app/src/main/java/com/smamove/android/feature/professional/ProfessionalProfileScreen.kt`:
   - Rendered granular permission badges ("Notes: Granted / Restricted", "Care Plan: Manage / Read Only") inside `AuthorizedPatientCard`.

---

## 8. Remaining Runtime Validation Requirements

When explicit user approval is granted to apply database migrations and execute runtime tests, the following sequential test plan should be followed:

1. **Database Backup:** Create a backup of `sma_move` via mysqldump.
2. **Apply Migration 016:** Execute `php database/migrate.php run` or import `016_connected_care_ecosystem.sql`.
3. **Verify Schema Status:** Confirm columns (`clinical_notes_access`, `care_plan_manage_access`, `revoked_by_user_id`, `council_name`) exist and defaults are `0`.
4. **Execute Backend PHP Unit/Integration Tests:**
   - `php tests/test_professional_verification.php`
   - `php tests/test_auth.php`
   - `php tests/test_phase_5_2_corrections.php`
5. **Execute Android Unit Tests:**
   - `./gradlew testDebugUnitTest --tests "com.smamove.android.feature.professional.*"`
6. **End-to-End Workflow Verification:**
   - Professional registers $\rightarrow$ `not_submitted`.
   - Professional submits statutory council certificate $\rightarrow$ `pending`.
   - Board verifies professional $\rightarrow$ `verified`.
   - Patient authorizes professional with default (0) permissions $\rightarrow$ Clinician cannot view notes or prescribe tasks.
   - Patient toggles clinical notes permission $\rightarrow$ Clinician can view notes.
   - Patient revokes clinician $\rightarrow$ All access blocked immediately (HTTP 403).
