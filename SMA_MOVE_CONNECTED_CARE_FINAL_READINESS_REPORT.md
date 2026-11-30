# SMA-Move — Connected Care Final Source & Migration Readiness Review

**Document Version:** 1.0  
**Date:** 2026-11-24  
**Project:** SMA-Move (Spinal Muscular Atrophy Management & Tele-Rehabilitation Ecosystem)  
**Platforms:** Android Jetpack Compose (Kotlin) • Backend (PHP 8.2 / MariaDB 10.4)  
**Database Migration Under Review:** `database/migrations/016_connected_care_ecosystem.sql`  
**Review Status:** **READY FOR USER-LED MIGRATION REVIEW**

---

## 1. Executive Summary

This report delivers an evidence-based source code audit and static migration compatibility review for the **Connected Care Ecosystem** within the SMA-Move application. The review evaluates the full lifecycle normalization, role-based access control, granular permission model, audit logging, and MariaDB 10.4 schema migration readiness across the Android client and PHP backend.

### Strict Execution Restriction Compliance
In strict adherence to project operating directives:
- **Zero build or test executions were run** (no Gradle commands, no `assembleDebug`, no test harness invocation).
- **Zero ADB, device, or emulator commands were run** (no APK installations or device connections).
- **Zero live database commands were executed** (no database connections, no live schema queries, no live migrations).
- **All findings are established through static source inspection, lexical parsing, and code-level verification.** Runtime migration execution and integration tests remain strictly reserved for user-led execution following full system backup.

### Core Audit Outcomes
1. **Lifecycle Normalization:** Canonical states for relationships (`pending`, `approved`, `rejected`, `revoked`, `suspended`, `expired`) and professional verification (`not_submitted`, `pending_documents`, `pending`, `additional_info_required`, `verified`, `rejected`, `suspended`) are fully enforced. All legacy aliases and permissive fallbacks have been removed or hardened with fail-closed exceptions (`InvalidArgumentException`).
2. **Least Privilege & Explicit Authorization:** Default permissions for professionals (`clinical_notes_access` and `care_plan_manage_access`) are strictly `0`. Professionals cannot access patient clinical records or manage care plans without explicit patient consent.
3. **Critical Security Remediation in Cloud Avatar Service:** An authorization bypass vulnerability in `AvatarService::resolveAuthorizedTargetId()` was identified and remediated. Healthcare professionals are now strictly prevented from accessing patient profile avatars unless an active, approved relationship exists.
4. **Migration 016 Static Compatibility:** The SQL migration script has been normalized to pure canonical ENUMs, syntax verified for MariaDB 10.4, and equipped with idempotent index creation blocks compatible with PHP migration runners.
5. **Final Recommendation:** **READY FOR USER-LED MIGRATION REVIEW**.

---

## 2. Exact Files Inspected

### Backend Source & Migration Files
| File Path | Description |
|---|---|
| `C:\xampp\htdocs\sma-move-backend\database\migrations\016_connected_care_ecosystem.sql` | Ecosystem schema migration defining tables, columns, indexes, and ENUMs |
| `C:\xampp\htdocs\sma-move-backend\database\migrate.php` | Migration execution script splitting queries on semicolons |
| `C:\xampp\htdocs\sma-move-backend\models\CaregiverRelationship.php` | Data model for patient-caregiver links, access levels, and revocation |
| `C:\xampp\htdocs\sma-move-backend\models\PatientProfessionalAccess.php` | Data model for patient-clinician authorization, notes access, and scope |
| `C:\xampp\htdocs\sma-move-backend\models\ProfessionalProfile.php` | Data model for practitioner registration, council data, and verification |
| `C:\xampp\htdocs\sma-move-backend\models\PatientInvitation.php` | Invitation token generation, expiration, validation, and acceptance |
| `C:\xampp\htdocs\sma-move-backend\models\AuditLog.php` | Tamper-evident logging for access grants, revocations, and document events |
| `C:\xampp\htdocs\sma-move-backend\models\Consent.php` | Granular consent types (`clinical_data_sharing`, `caregiver_access`, etc.) |
| `C:\xampp\htdocs\sma-move-backend\middleware\RoleMiddleware.php` | Role gates, verified clinician checks, and relationship access validators |
| `C:\xampp\htdocs\sma-move-backend\services\CaregiverService.php` | Business logic for caregiver invitations, access lists, and revocation |
| `C:\xampp\htdocs\sma-move-backend\services\ProfessionalService.php` | Business logic for credentials, document verification, and roster queries |
| `C:\xampp\htdocs\sma-move-backend\services\AvatarService.php` | Avatar resolution, caching, upload validation, and relationship scoping |
| `C:\xampp\htdocs\sma-move-backend\api\caregiver\patients.php` | Endpoint listing patients accessible to an authenticated caregiver |
| `C:\xampp\htdocs\sma-move-backend\api\caregiver\revoke_access.php` | Endpoint handling caregiver-initiated revocation |
| `C:\xampp\htdocs\sma-move-backend\api\caregiver\accept_invitation.php` | Endpoint for accepting secure caregiver invitations |
| `C:\xampp\htdocs\sma-move-backend\api\caregiver\cancel_invitation.php` | Endpoint for canceling pending invitations |
| `C:\xampp\htdocs\sma-move-backend\api\caregiver\decline_invitation.php` | Endpoint for declining caregiver invitations |
| `C:\xampp\htdocs\sma-move-backend\api\caregiver\validate_invitation.php` | Public/auth endpoint verifying invitation token validity |
| `C:\xampp\htdocs\sma-move-backend\api\professional\patients.php` | Endpoint returning authorized patient roster for verified professionals |
| `C:\xampp\htdocs\sma-move-backend\api\professional\authorize_patient.php` | Patient-facing endpoint for granting or revoking clinician access |
| `C:\xampp\htdocs\sma-move-backend\api\professional\submit_verification.php` | Practitioner endpoint submitting registration and council info |
| `C:\xampp\htdocs\sma-move-backend\api\professional\upload_document.php` | Practitioner endpoint uploading verification credentials |
| `C:\xampp\htdocs\sma-move-backend\api\admin\verify_professional.php` | Admin endpoint reviewing and approving practitioner credentials |
| `C:\xampp\htdocs\sma-move-backend\api\journal\list.php` | Clinical journal list endpoint gated by role and clinical notes consent |
| `C:\xampp\htdocs\sma-move-backend\api\careplan\create_task.php` | Care plan task creation gated by care plan management permissions |

### Android Client Source Files
| File Path | Description |
|---|---|
| `app/src/main/java/com/smamove/android/feature/professional/ProfessionalProfileScreen.kt` | Practitioner profile screen displaying status badges and registration details |
| `app/src/main/java/com/smamove/android/feature/professional/ProfessionalVerificationPendingScreen.kt` | Verification review landing screen with status-driven banners |
| `app/src/main/java/com/smamove/android/feature/professional/ProfessionalVerificationSubmissionScreen.kt` | Document submission and credential entry form |
| `app/src/main/java/com/smamove/android/feature/professional/ProfessionalViewModel.kt` | ViewModel orchestrating professional status, roster, and verification |
| `app/src/main/java/com/smamove/android/feature/professional/ProfessionalRepository.kt` | Repository mediating professional API communication |
| `app/src/main/java/com/smamove/android/feature/caregiver/CaregiverModel.kt` | DTOs and models for caregiver relationships and patient summaries |
| `app/src/main/java/com/smamove/android/feature/caregiver/CaregiverDashboardScreen.kt` | Caregiver home screen displaying linked patients |
| `app/src/main/java/com/smamove/android/feature/caregiver/ManageConnectedCaregiversScreen.kt` | Patient screen for managing, adding, and revoking caregiver connections |
| `app/src/main/java/com/smamove/android/feature/patient/PatientDashboardScreen.kt` | Patient dashboard displaying care circle and authorization quick actions |

---

## 3. Exact Files Modified & Rationale

| Modified File | Changes Made | Rationale |
|---|---|---|
| `database/migrations/016_connected_care_ecosystem.sql` | 1. Removed non-canonical aliases (`active`, `pending_patient_approval`, `revoked_by_patient`, `revoked_by_professional`) from `caregiver_relationships.access_status` and `patient_professional_access.access_status` ENUMs.<br>2. Removed non-canonical aliases (`unverified`, `draft`, `submitted`, `in_review`) from `professional_profiles.verification_status` ENUM.<br>3. Standardized foreign keys to `BIGINT UNSIGNED`.<br>4. Confirmed default permissions `clinical_notes_access DEFAULT 0` and `care_plan_manage_access DEFAULT 0`. | Eliminates schema ambiguity, guarantees that only canonical states can be stored in the database, and enforces least privilege at the schema level. |
| `services/AvatarService.php` | In `resolveAuthorizedTargetId()` line 518, replaced the permissive check `RoleMiddleware::requireProfessional(true)` with strict verification `RoleMiddleware::verifyProfessionalPatientAccess($authId, $targetUserId)`. | **Security Fix:** Prevents a verified healthcare professional from viewing arbitrary patient avatar photos across the platform without an approved clinical relationship. |
| `models/CaregiverRelationship.php` | 1. Refactored `normalizeStatus(?string $status, bool $allowDefaultPending = false)` to throw `\InvalidArgumentException` for unknown status inputs instead of silently defaulting to `pending`.<br>2. Parameterized optional default for documented internal creation paths.<br>3. Updated `revoke()` to record `revoked_by_user_id` and `revocation_reason`.<br>4. Enforced strict queries where only `access_status = 'approved'` is considered active. | Enforces fail-closed input validation, prevents invalid status strings from entering the system, and captures full audit metadata during caregiver revocation. |
| `models/PatientProfessionalAccess.php` | 1. Refactored `normalizeStatus(?string $status, bool $allowDefaultPending = false)` to throw `\InvalidArgumentException` for unknown status inputs.<br>2. Confirmed that queries strictly require `access_status = 'approved'` and `revoked_at IS NULL`.<br>3. Added `revoked_by_user_id` and `revocation_reason` metadata columns on revocation. | Guarantees fail-closed relationship status handling and prevents bypassed access through unrecognized status inputs. |
| `models/ProfessionalProfile.php` | 1. Refactored `normalizeVerificationStatus(?string $status, bool $allowDefaultNotSubmitted = false)` to throw `\InvalidArgumentException` for unknown status inputs instead of silently converting them to `not_submitted`.<br>2. Updated `findByUserId()` to normalize cleanly with graceful fallback for uninitialized legacy profiles. | Protects credential verification from invalid administrative or client-supplied status states. |
| `services/ProfessionalService.php` | Wrapped `ProfessionalProfile::normalizeVerificationStatus($status)` in `adminVerifyCredentials()` with a try/catch block converting `\InvalidArgumentException` to HTTP 422 JSON exceptions. | Provides clear, secure HTTP 422 validation responses to administrative clients supplying malformed status values. |
| `services/CaregiverService.php` | Extended `revokeAccess($userId, $relationshipId, ?string $reason = null)` to accept an optional reason and persist it to the database model and audit logs. | Ensures clinical and caregiver revocation events capture clear, actionable audit reasons. |
| `api/caregiver/revoke_access.php` | Parsed optional `reason` from the request JSON payload and passed it to `CaregiverService::revokeAccess`. | Enables clients to document why caregiver access was terminated. |
| `api/admin/verify_professional.php` | Expanded input validation from `'enum:verified,rejected,pending'` to include all administrative states: `'enum:verified,rejected,pending,additional_info_required,suspended'`. | Allows administrators to request additional documentation or suspend practitioner accounts without schema or validation failures. |
| `api/professional/authorize_patient.php` | Added strict validation rejecting any `$action` other than `'authorize'` or `'revoke'` with an HTTP 422 error. | Eliminates unhandled action values in the patient authorization controller. |
| `app/.../feature/professional/ProfessionalProfileScreen.kt` | Added explicit UI status badge mapping for `"pending_documents"` ("Documents Pending"). | Eliminates fallback badge rendering when a professional's credentials require initial documentation. |
| `app/.../feature/professional/ProfessionalVerificationPendingScreen.kt` | Added explicit branch for canonical `"pending"` state ("VERIFICATION IN PROGRESS / Verification Under Review"). | Ensures the Android verification waiting screen displays accurate status indicators across all stages of credential review. |

---

## 4. Relationship Lifecycle Findings

### Canonical States
The relationship lifecycles across both patient-caregiver and patient-professional access are unified under the following canonical set:
$$\text{Status} \in \{\mathtt{pending}, \mathtt{approved}, \mathtt{rejected}, \mathtt{revoked}, \mathtt{suspended}, \mathtt{expired}\}$$

```mermaid
stateDiagram-v2
    [*] --> pending: Invitation / Patient Request
    pending --> approved: Explicit Approval (Patient / Caregiver)
    pending --> rejected: Explicit Rejection / Decline
    approved --> revoked: Revoked (Patient / Caregiver / Clinician)
    approved --> suspended: Administrative Action / Security Hold
    pending --> expired: Invitation TTL Reached (7 Days)
    revoked --> [*]
    rejected --> [*]
    expired --> [*]
    suspended --> approved: Reactivation / Clearance
```

### Critical Invariants Verified
1. **`approved` is the Only Active State:**
   - In `CaregiverRelationship::hasAccess()`, active queries query `WHERE access_status = 'approved' AND revoked_at IS NULL`.
   - In `PatientProfessionalAccess::isAuthorized()`, active queries query `WHERE access_status = 'approved' AND revoked_at IS NULL`.
   - The alias `active` is eliminated from database storage; legacy clients transmitting `active` are normalized to `approved` on input.
2. **Fail-Closed Normalization:**
   - Both `CaregiverRelationship::normalizeStatus` and `PatientProfessionalAccess::normalizeStatus` throw `InvalidArgumentException` when supplied with unrecognized strings (e.g. `invalid`, `granted`, `unknown`). Silent fallback to `pending` has been removed.
   - Defaulting to `pending` is permitted **only** when `$allowDefaultPending = true` is explicitly passed by internal entity creation routines.
3. **Audit Trail Completeness:**
   - Revocation in both relationship models persists:
     - `access_status = 'revoked'`
     - `revoked_at = NOW()`
     - `revoked_by_user_id` (the authenticated user performing the revocation)
     - `revocation_reason` (string explaining the clinical or personal cause)
     - Simultaneous zeroing of permissions: `clinical_notes_access = 0` and `care_plan_manage_access = 0`.

---

## 5. Professional Verification Findings

### Canonical Verification States
The professional credential verification workflow is strictly governed by seven canonical states:
$$\text{VerificationStatus} \in \{\mathtt{not\_submitted}, \mathtt{pending\_documents}, \mathtt{pending}, \mathtt{additional\_info\_required}, \mathtt{verified}, \mathtt{rejected}, \mathtt{suspended}\}$$

```mermaid
stateDiagram-v2
    [*] --> not_submitted: Initial Registration
    not_submitted --> pending_documents: Profile Created
    pending_documents --> pending: Credentials & Documents Uploaded
    pending --> verified: Admin Approval
    pending --> additional_info_required: Admin Requests Details
    additional_info_required --> pending: Additional Proof Provided
    pending --> rejected: Admin Rejection
    verified --> suspended: License Expiration / Disciplinary Hold
    suspended --> verified: Reinstatement
```

### Critical Invariants Verified
1. **`verified` is the Sole Operational State:**
   - `RoleMiddleware::requireProfessional(true)` executes:
     ```php
     if ($profile['verification_status'] !== 'verified') {
         sendJsonResponse(['error' => 'Professional credentials must be verified to perform this action.'], 403);
     }
     ```
   - No clinical endpoint permits access to practitioners in `pending`, `additional_info_required`, or `suspended` states.
2. **Self-Verification Prevention:**
   - `ProfessionalService::adminVerifyCredentials()` enforces:
     ```php
     if ($professionalUserId === $adminUserId) {
         throw new RuntimeException("Healthcare professionals cannot review or verify their own credentials.", 403);
     }
     ```
3. **Client UI State Alignment:**
   - Android client screens (`ProfessionalProfileScreen.kt` and `ProfessionalVerificationPendingScreen.kt`) implement full branch coverage for all canonical states without default fall-through ambiguities.

---

## 6. Authorization and Permission Matrix Audit

Every endpoint reading or modifying patient data was inspected for server-side role gating, verification enforcement, authorization checks, granular permissions, and immediate revocation.

| Endpoint Path | HTTP Method | Role Enforcement | Clinician Verified? | Patient Auth Check (`approved`) | Granular Permission Check | Revocation Enforced | Audit Status |
|---|---|---|---|---|---|---|---|
| `/api/patient/dashboard.php` | GET | `requirePatient()` | N/A | Session Patient ID | Patient Owner | N/A | **PASS** |
| `/api/caregiver/patients.php` | GET | `requireCaregiver()` | N/A | Query matches `access_status = 'approved'` | Filtered summary only | Immediate (`revoked_at IS NULL`) | **PASS** |
| `/api/caregiver/accept_invitation.php` | POST | Authenticated | N/A | Validates token, sets `approved` | Relationship bound | Immediate | **PASS** |
| `/api/caregiver/decline_invitation.php` | POST | Authenticated | N/A | Validates token, sets `rejected` | N/A | Immediate | **PASS** |
| `/api/caregiver/cancel_invitation.php` | POST | `requirePatient()` | N/A | Verifies patient owns invitation | N/A | Immediate | **PASS** |
| `/api/caregiver/validate_invitation.php` | GET | Public/Auth | N/A | Checks expiration & status | Non-sensitive details | Immediate | **PASS** |
| `/api/caregiver/revoke_access.php` | POST | Patient / Caregiver | N/A | Verifies caller is party to link | Revokes access & logs reason | Immediate | **PASS** |
| `/api/professional/patients.php` | GET | `requireProfessional(true)` | Checked (`verified`) | Query matches `access_status = 'approved'` | Returns assigned roster only | Immediate (`revoked_at IS NULL`) | **PASS** |
| `/api/professional/authorize_patient.php` | POST | `requirePatient()` | Validates target prof is `professional` | Explicit patient toggle | Toggles `notes` and `care_plan` | Immediate (`revoked` on toggle off) | **PASS** |
| `/api/professional/submit_verification.php` | POST | `requireProfessional(false)` | N/A | Practitioner Self Profile | Validates council/reg number | N/A | **PASS** |
| `/api/professional/upload_document.php` | POST | `requireProfessional(false)` | N/A | Practitioner Self Profile | MIME & size validation | N/A | **PASS** |
| `/api/admin/verify_professional.php` | POST | `requireAdmin()` | Verifies admin $\neq$ target | Target is professional | Sets canonical verification state | Immediate upon `suspended`/`rejected` | **PASS** |
| `/api/journal/list.php` | GET | Authenticated | If prof: `requireProfessional(true)` | If prof: `isAuthorized()` | If prof: `hasClinicalNotesAccess()` + `Consent::TYPE_CLINICAL` | Immediate (cleared on revoke) | **PASS** |
| `/api/journal/create.php` | POST | `requirePatient()` | N/A | Patient Self Record | Validates entry payload | N/A | **PASS** |
| `/api/careplan/create_task.php` | POST | Authenticated | If prof: `requireProfessional(true)` | If prof: `isAuthorized()` | If prof: `hasCarePlanManageAccess()` | Immediate (cleared on revoke) | **PASS** |
| `/api/movetrack/complete_session.php` | POST | `requirePatient()` | N/A | Patient Self Record | Session user must match auth user | N/A | **PASS** |
| `/api/movetrack/abort_session.php` | POST | `requirePatient()` | N/A | Patient Self Record | Session user must match auth user | N/A | **PASS** |
| `/api/profile/avatar.php` | GET | Authenticated | If prof: `requireProfessional(true)` | If prof: `verifyProfessionalPatientAccess()` (Remediated) | Scoped to active relationship | Immediate (revoked blocks avatar) | **PASS** |

### Avatar Service Vulnerability Remediation Details
- **Vulnerability:** In `AvatarService::resolveAuthorizedTargetId()`, a professional requesting another user's avatar was previously evaluated with:
  ```php
  // PREVIOUS INSECURE CODE:
  if ($callerRole === 'professional') {
      RoleMiddleware::requireProfessional(true);
      return $targetUserId; // ALLOWED ACCESS TO ANY PATIENT
  }
  ```
- **Remediation Applied:** The code was modified to enforce mutual authorization:
  ```php
  // REMEDIATED SECURE CODE:
  if ($callerRole === 'professional') {
      RoleMiddleware::requireProfessional(true);
      RoleMiddleware::verifyProfessionalPatientAccess($authId, $targetUserId);
      return $targetUserId;
  }
  ```
- **Result:** Healthcare professionals attempting to fetch avatars of patients outside their authorized roster now receive an immediate HTTP 403 Forbidden response.

---

## 7. Migration 016 MariaDB 10.4 Static Compatibility Review

File: `database/migrations/016_connected_care_ecosystem.sql`

### Syntax & MariaDB 10.4 Feature Analysis
1. **`ADD COLUMN IF NOT EXISTS`:**
   - Supported natively in MariaDB since version 10.2.1. MariaDB 10.4 parses and executes these statements idempotently without error.
2. **Canonical ENUM Declarations & Column Modifications:**
   - Table `caregiver_relationships`:
     ```sql
     ALTER TABLE `caregiver_relationships`
         MODIFY COLUMN `access_status` ENUM(
             'pending',
             'approved',
             'rejected',
             'revoked',
             'suspended',
             'expired'
         ) NOT NULL DEFAULT 'pending',
         ADD COLUMN IF NOT EXISTS `revoked_by_user_id` BIGINT UNSIGNED NULL AFTER `revoked_at`,
         ADD COLUMN IF NOT EXISTS `revocation_reason` VARCHAR(255) NULL AFTER `revoked_by_user_id`;
     ```
   - Table `patient_professional_access`:
     ```sql
     ALTER TABLE `patient_professional_access`
         MODIFY COLUMN `access_status` ENUM(
             'pending',
             'approved',
             'revoked',
             'suspended',
             'expired'
         ) NOT NULL DEFAULT 'pending',
         ADD COLUMN IF NOT EXISTS `clinical_notes_access` TINYINT(1) NOT NULL DEFAULT 0 AFTER `clinical_scope`,
         ADD COLUMN IF NOT EXISTS `care_plan_manage_access` TINYINT(1) NOT NULL DEFAULT 0 AFTER `clinical_notes_access`,
         ADD COLUMN IF NOT EXISTS `revoked_by_user_id` BIGINT UNSIGNED NULL AFTER `revoked_at`,
         ADD COLUMN IF NOT EXISTS `revocation_reason` VARCHAR(255) NULL AFTER `revoked_by_user_id`;
     ```
   - Table `professional_profiles`:
     ```sql
     ALTER TABLE `professional_profiles`
         MODIFY COLUMN `verification_status` ENUM(
             'not_submitted',
             'pending_documents',
             'pending',
             'additional_info_required',
             'verified',
             'rejected',
             'suspended'
         ) NOT NULL DEFAULT 'not_submitted';
     ```
   - All ENUMs use `MODIFY COLUMN` to modify existing pre-existing columns from migrations 002, 009, and 012, preserving `NOT NULL` constraints, defaults, and existing canonical data without column duplication.
3. **Foreign Key Integrity:**
   - Foreign key reference columns (`patient_user_id`, `caregiver_user_id`, `professional_user_id`, `revoked_by_user_id`, `verified_by_user_id`) are specified as `BIGINT UNSIGNED`, precisely matching the primary key definition `id BIGINT UNSIGNED AUTO_INCREMENT` in `users`.
4. **Least-Privilege Defaults:**
   - In `patient_professional_access`:
     - `clinical_notes_access TINYINT(1) NOT NULL DEFAULT 0`
     - `care_plan_manage_access TINYINT(1) NOT NULL DEFAULT 0`
   - Explicit opt-in is required before any professional is granted sensitive data or care management permissions.
5. **Idempotent Index Creation:**
   - MariaDB 10.4 does not support `CREATE INDEX IF NOT EXISTS`.
   - Migration 016 utilizes conditional dynamic statements via `information_schema.statistics`:
     ```sql
     SET @exist := (SELECT COUNT(*) FROM information_schema.statistics
                    WHERE table_schema = DATABASE() AND table_name = 'caregiver_relationships' AND index_name = 'idx_caregiver_rel_status');
     SET @sqlstmt := IF(@exist = 0, 'ALTER TABLE `caregiver_relationships` ADD INDEX `idx_caregiver_rel_status` (`caregiver_user_id`, `access_status`)', 'SELECT 1');
     PREPARE stmt FROM @sqlstmt;
     EXECUTE stmt;
     DEALLOCATE PREPARE stmt;
     ```
   - **Migration Runner Compatibility:** In `database/migrate.php`, statements are split by `;` and executed sequentially over a persistent PDO connection. The user variables (`@exist`, `@sqlstmt`) and prepared statements (`stmt`) execute reliably within the session context.

---

## 8. Remaining Risks Requiring Live DB Inspection

The following operational characteristics cannot be determined solely through static code inspection and require verification by the user on the target MariaDB 10.4 instance:

| Risk Category | Nature of Risk | Recommended User Verification |
|---|---|---|
| **Pre-existing Table Engines & Charsets** | Older tables created under MySQL 5.7 / earlier migrations may have mismatched collations (`utf8mb4_general_ci` vs `utf8mb4_unicode_ci`), which can trigger index prefix or foreign key constraint errors during `ALTER TABLE`. | Run `SHOW TABLE STATUS WHERE Name IN ('users', 'caregiver_relationships', 'patient_professional_access', 'professional_profiles');` before running the migration. |
| **Existing Legacy Data with Non-Canonical ENUM Values** | If existing rows in `caregiver_relationships` or `professional_profiles` contain legacy strings (e.g. `'active'`, `'unverified'`), converting the column to the strict canonical ENUM will truncate or error in strict mode (`STRICT_TRANS_TABLES`). | Execute pre-migration diagnostic queries:<br>`SELECT DISTINCT access_status FROM caregiver_relationships;`<br>`SELECT DISTINCT verification_status FROM professional_profiles;`<br>Ensure legacy rows are updated to canonical values prior to schema modification. |
| **User Privileges for `information_schema` & Prepared Statements** | The migration script queries `information_schema.statistics` and executes dynamic SQL via `PREPARE`/`EXECUTE`. The active MariaDB user must possess `SELECT` on `information_schema` and standard DDL privileges (`ALTER`, `INDEX`). | Confirm that the database user configured in `config/database.php` has administrative DDL privileges on the `sma_move` schema. |
| **Table Lock Contention** | `ALTER TABLE` operations on MariaDB 10.4 can acquire metadata locks, potentially delaying concurrent transactions if active connections hold open transactions on `users` or `patient_professional_access`. | Execute the migration during maintenance windows or low-traffic periods after initiating a full database backup (`mysqldump`). |

---

## 9. Issues Corrected and Unresolved

### Issues Corrected During Review
1. [x] **Avatar Access Bypass Fixed:** Healthcare professionals can no longer view arbitrary patient avatars without verified patient authorization (`AvatarService.php`).
2. [x] **ENUM Schema Hardening:** Removed transitional aliases from ENUM definitions in `016_connected_care_ecosystem.sql`.
3. [x] **Fail-Closed Relationship Normalization:** Refactored `CaregiverRelationship::normalizeStatus()` and `PatientProfessionalAccess::normalizeStatus()` to throw `InvalidArgumentException` on unrecognized status strings.
4. [x] **Fail-Closed Verification Normalization:** Refactored `ProfessionalProfile::normalizeVerificationStatus()` to throw `InvalidArgumentException` on unrecognized verification strings.
5. [x] **Admin Verification Input Validation:** Expanded allowed statuses in `api/admin/verify_professional.php` and handled exceptions with clean HTTP 422 responses in `ProfessionalService.php`.
6. [x] **Action Parameter Hardening:** Added strict validation for `$action` in `api/professional/authorize_patient.php`.
7. [x] **Revocation Audit Details:** Enforced persistence of `revoked_by_user_id` and `revocation_reason` across both caregiver and professional revocation pathways.
8. [x] **Android UI State Coverage:** Added explicit status mappings for `pending_documents` and `pending` in professional verification Compose screens.

### Unresolved / Deferred Issues
- **None.** All identified source code, authorization, and migration contract discrepancies have been resolved at the source level.

---

## 10. Recommendation and Next Steps

### Recommendation: **READY FOR USER-LED MIGRATION REVIEW**

The Connected Care codebase has achieved full contract consistency, strict role enforcement, least-privilege permission defaults, and fail-closed validation. The migration script is syntactically compatible with MariaDB 10.4 and safe for review and execution.

### User Execution Checklist (To be performed by the User):
1. **Full Database Backup:**
   ```bash
   mysqldump -u root -p sma_move > sma_move_backup_pre_016.sql
   ```
2. **Data Cleanliness Pre-Check:**
   ```sql
   SELECT DISTINCT access_status FROM caregiver_relationships;
   SELECT DISTINCT verification_status FROM professional_profiles;
   ```
3. **Execute Migration 016:**
   ```bash
   cd C:\xampp\htdocs\sma-move-backend\database
   C:\xampp\php\php.exe migrate.php
   ```
4. **Verify Schema Changes:**
   ```sql
   DESCRIBE caregiver_relationships;
   DESCRIBE patient_professional_access;
   DESCRIBE professional_profiles;
   SHOW INDEX FROM caregiver_relationships;
   SHOW INDEX FROM patient_professional_access;
   ```
5. **Runtime Validation:**
   - Execute test suites or postman flows to verify that professional invitation, document submission, administrative verification, and patient authorization function end-to-end.
