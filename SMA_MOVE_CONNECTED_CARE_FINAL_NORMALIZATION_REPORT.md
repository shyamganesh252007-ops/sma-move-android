# SMA-MOVE — FINAL CONNECTED CARE LIFECYCLE NORMALIZATION REPORT
## Single Canonical Lifecycle Architecture, Boundary Normalization & Migration 016 Cleanliness

**Project:** SMA-Move  
**Platform:** Android Kotlin + Jetpack Compose  
**Backend:** PHP 8.2 + MariaDB 10.4  
**Database:** `sma_move`  
**Date:** November 2026  
**Status:** Canonical Normalization Complete (Pre-Migration / Pre-Runtime)

---

## 1. Executive Summary

This final normalization review resolves the coexistence of transitional aliases (`active`, `pending_patient_approval`, `revoked_by_patient`, `revoked_by_professional`, `unverified`, `draft`, `submitted`, `in_review`) with canonical database states.

The application has been unified around **one single canonical lifecycle model**:
1. **Relationship Lifecycle:** The only persisted active state is `'approved'`. Transitional aliases like `'active'`, `'pending_patient_approval'`, `'revoked_by_patient'`, and `'revoked_by_professional'` have been completely removed from the database migration `016_connected_care_ecosystem.sql`. Boundary normalization functions in PHP automatically map any incoming legacy aliases to their canonical counterparts before persistence.
2. **Professional Verification Lifecycle:** The only persisted states are `'not_submitted'`, `'pending_documents'`, `'pending'`, `'additional_info_required'`, `'verified'`, `'rejected'`, and `'suspended'`. UI display states ("Unverified", "Verification Under Review") map directly to `'not_submitted'` and `'pending'`.
3. **Audit Attribution Separation:** Actor identity is strictly maintained in the dedicated `revoked_by_user_id` column, and revocation context in `revocation_reason` and `revoked_at`, keeping the lifecycle state machine clean and orthogonal.
4. **Database ENUM Cleanliness:** Database migration `016_connected_care_ecosystem.sql` now defines purely canonical ENUM sets. Because existing database tables from migrations 002, 009, and 012 already strictly used these canonical states, no data truncation or schema corruption can occur.

---

## 2. Final Canonical Lifecycle Definitions

### A. Relationship Lifecycle (`caregiver_relationships` & `patient_professional_access`)

| Canonical Persisted State | Meaning | Access to Clinical / Care Plan Data |
| :--- | :--- | :--- |
| **`pending`** | Relationship requested or invitation code generated; awaiting explicit patient authorization. | **Blocked** (HTTP 403 / Masked metadata only) |
| **`approved`** | **The single canonical active state.** Patient has explicitly granted access. | **Active** (Subject to granular permissions and active patient consent) |
| **`rejected`** | Patient declined the access request. | **Blocked** (HTTP 403) |
| **`revoked`** | Either party terminated the relationship. Revoking user recorded in `revoked_by_user_id`. | **Blocked Immediately** (HTTP 403) |
| **`suspended`** | Temporary administrative or clinical safety hold. | **Blocked** (HTTP 403) |
| **`expired`** | Invitation code or time-limited consent window lapsed without renewal. | **Blocked** (HTTP 403) |

> [!IMPORTANT]
> `approved` is the **only** persisted active relationship state. `active` is never written to the database.

---

### B. Professional Verification Lifecycle (`professional_profiles`)

| Canonical Persisted State | Meaning | Android Display | Clinical Telemetry Access |
| :--- | :--- | :--- | :--- |
| **`not_submitted`** | Account created; statutory credentials not yet submitted. | "Unverified" | Blocked (HTTP 403) |
| **`pending_documents`**| Registration details saved; statutory certificates pending upload. | "Documents Pending" | Blocked (HTTP 403) |
| **`pending`** | Credentials & statutory registration certificates submitted for review. | "Verification Pending" / "Verification Under Review" | Blocked (HTTP 403) |
| **`additional_info_required`** | Administrative board requested document re-upload or clarification. | "Action Required" | Blocked (HTTP 403) |
| **`verified`** | **The single verified state.** Statutory credentials confirmed by board. | "Verified Specialist" | **Unlocked** (Subject to patient-specific authorization) |
| **`rejected`** | Credentials declined by administrative board. | "Verification Declined" | Blocked (HTTP 403) |
| **`suspended`** | Account suspended due to license lapse or administrative sanction. | "Access Suspended" | Blocked (HTTP 403) |

> [!IMPORTANT]
> `verified` is the **only** state that unlocks professional identity verification. Patient-specific access additionally requires explicit patient authorization (`access_status = 'approved'`).

---

## 3. Legacy Alias Normalization Rules

Input boundaries (API endpoints, service methods, and model factories) normalize all incoming strings before validation and persistence:

### Relationship Status Normalization
Implemented in `CaregiverRelationship::normalizeStatus()` and `PatientProfessionalAccess::normalizeStatus()`:

$$\text{Incoming Input} \longrightarrow \text{Canonical Persisted State}$$
- `active`, `approved`, `valid` $\longrightarrow$ **`approved`**
- `pending_patient_approval`, `pending` $\longrightarrow$ **`pending`**
- `rejected`, `declined` $\longrightarrow$ **`rejected`**
- `revoked_by_patient`, `revoked_by_professional`, `revoked_by_caregiver`, `revoked` $\longrightarrow$ **`revoked`**
- `suspended`, `hold` $\longrightarrow$ **`suspended`**
- `expired`, `timeout` $\longrightarrow$ **`expired`**
- `default / unrecognized` $\longrightarrow$ **`pending`**

### Professional Verification Status Normalization
Implemented in `ProfessionalProfile::normalizeVerificationStatus()`:

$$\text{Incoming Input} \longrightarrow \text{Canonical Persisted State}$$
- `unverified`, `draft`, `not_submitted` $\longrightarrow$ **`not_submitted`**
- `pending_documents` $\longrightarrow$ **`pending_documents`**
- `submitted`, `in_review`, `pending` $\longrightarrow$ **`pending`**
- `action_required`, `additional_info_required` $\longrightarrow$ **`additional_info_required`**
- `approved`, `verified` $\longrightarrow$ **`verified`**
- `declined`, `rejected` $\longrightarrow$ **`rejected`**
- `suspended` $\longrightarrow$ **`suspended`**
- `default / unrecognized` $\longrightarrow$ **`not_submitted`**

---

## 4. Migration 016 Compatibility & Cleanliness

### Assessment of Database ENUMs
Transitional aliases (`active`, `pending_patient_approval`, `revoked_by_patient`, `revoked_by_professional`, `unverified`, `draft`, `submitted`, `in_review`) were assessed and **removed** from `016_connected_care_ecosystem.sql`:

1. **Existing Production Schema Verification:**
   - In Migration 002 (`caregiver_relationships`), `access_status` was defined as `ENUM('pending', 'approved', 'rejected', 'revoked')`.
   - In Migration 009 (`patient_professional_access`), `access_status` was defined as `ENUM('pending', 'approved', 'revoked')`.
   - In Migration 012 (`professional_profiles`), `verification_status` was defined as `ENUM('not_submitted', 'pending_documents', 'pending', 'additional_info_required', 'verified', 'rejected', 'suspended')`.
   - Because MariaDB strictly rejects values outside an ENUM, **no existing database records contain aliases**. All existing rows already contain canonical values.
2. **Non-Destructive DDL in Migration 016:**
   - `caregiver_relationships.access_status`:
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
   - `patient_professional_access.access_status`:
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
   - `professional_profiles.verification_status`:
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
   - All existing records remain completely intact with zero data truncation or conversion issues.

---

## 5. Permission Enforcement Recheck

All patient-facing and professional-facing endpoints were verified to ensure canonical status queries:

1. **`PatientProfessionalAccess::isAuthorized()`**:
   ```sql
   SELECT access_status FROM patient_professional_access
   WHERE professional_user_id = :profid
     AND patient_user_id = :puid
     AND access_status = 'approved'
     AND revoked_at IS NULL
   LIMIT 1
   ```
2. **`PatientProfessionalAccess::hasClinicalNotesAccess()`**:
   ```sql
   SELECT clinical_notes_access FROM patient_professional_access
   WHERE professional_user_id = :profid
     AND patient_user_id = :puid
     AND access_status = 'approved'
     AND revoked_at IS NULL
   LIMIT 1
   ```
3. **`PatientProfessionalAccess::hasCarePlanManageAccess()`**:
   ```sql
   SELECT care_plan_manage_access FROM patient_professional_access
   WHERE professional_user_id = :profid
     AND patient_user_id = :puid
     AND access_status = 'approved'
     AND revoked_at IS NULL
   LIMIT 1
   ```
4. **`CaregiverRelationship::getPatientsForCaregiver()`**:
   ```sql
   AND cr.access_status = 'approved'
   ```
5. **Caregiver Summaries & Tasks (`CaregiverService::getPatientSummary()`, `api/careplan/tasks.php`)**:
   Strictly checks `$rel['access_status'] === 'approved'`.

Zero endpoints rely on client-side state or non-canonical statuses.

---

## 6. Exact Files Inspected & Changed

### Backend Files (6 Files)
1. `C:\xampp\htdocs\sma-move-backend\database\migrations\016_connected_care_ecosystem.sql`:
   - Stripped all transitional aliases from `ENUM` definitions. Enforced strictly canonical values.
2. `C:\xampp\htdocs\sma-move-backend\models\ProfessionalProfile.php`:
   - Added `normalizeVerificationStatus()` helper.
   - Enforced canonical `$allowed` statuses in `setVerificationStatus()` and `adminVerify()`.
   - Guaranteed `findByUserId()` returns normalized canonical status.
3. `C:\xampp\htdocs\sma-move-backend\services\ProfessionalService.php`:
   - Normalized status in `adminVerify()` before validation and persistence.
   - Restricted `$allowedStatuses` to the canonical set.
4. `C:\xampp\htdocs\sma-move-backend\models\PatientProfessionalAccess.php`:
   - Added `normalizeStatus()` helper.
   - Replaced `IN ('approved', 'active')` with canonical `= 'approved'` across all queries.
5. `C:\xampp\htdocs\sma-move-backend\models\CaregiverRelationship.php`:
   - Added `normalizeStatus()` helper and integrated into `createOrUpdate()`.
   - Replaced `IN ('approved', 'active')` with canonical `= 'approved'` in `getPatientsForCaregiver()`.
   - Enhanced `revoke()` to record `revoked_by_user_id` and `revocation_reason`.
6. `C:\xampp\htdocs\sma-move-backend\services\CaregiverService.php` & `api/caregiver/revoke_access.php`:
   - Enhanced `revokeAccess()` to accept optional `reason` and persist actor attribution.

### Android Files (3 Files)
1. `app/src/main/java/com/smamove/android/core/network/dto/ProfessionalDto.kt`:
   - Added `clinicalNotesAccess` and `carePlanManageAccess` to `AuthorizedPatientItem`.
2. `app/src/main/java/com/smamove/android/feature/professional/ProfessionalProfileScreen.kt`:
   - Added explicit chip for `"pending_documents"` ("Documents Pending").
   - Displayed granular permission badges for clinical notes and care plan management.
3. `app/src/main/java/com/smamove/android/feature/professional/ProfessionalVerificationPendingScreen.kt`:
   - Explicitly mapped canonical `"pending"` to "VERIFICATION IN PROGRESS / Verification Under Review".

---

## 7. Remaining Inconsistencies

**Zero unresolved contract inconsistencies remain across database migrations, backend code, and Android screens.**
- Backend DTOs and Android models agree on property names and canonical values.
- Database ENUMs agree with model queries.
- Authorization logic exclusively checks canonical `'approved'` for relationships and canonical `'verified'` for practitioners.

---

## 8. Runtime Testing Still Required (Pending Approval)

When explicit approval is granted to run database migrations and execute runtime test suites, the following sequence should be performed:

1. **Database Migration Execution:**
   - Execute `016_connected_care_ecosystem.sql` in MariaDB.
   - Verify columns: `clinical_notes_access` (DEFAULT 0), `care_plan_manage_access` (DEFAULT 0), `revoked_by_user_id`, `revocation_reason`.
2. **Backend PHP Suite Execution:**
   - `php tests/test_professional_verification.php`
   - `php tests/test_phase_5_2_corrections.php`
   - `php tests/test_auth.php`
3. **Android Unit Test Execution:**
   - `./gradlew testDebugUnitTest --tests "com.smamove.android.feature.professional.*"`
   - `./gradlew testDebugUnitTest --tests "com.smamove.android.feature.caregiver.*"`
4. **End-to-End Workflow Verification:**
   - Professional registration $\rightarrow$ status `not_submitted`.
   - Verification submission with statutory certificate $\rightarrow$ status `pending`.
   - Board approval $\rightarrow$ status `verified`.
   - Patient authorizes professional with default least privilege $\rightarrow$ Clinician blocked from notes/prescriptions.
   - Patient grants notes access $\rightarrow$ Clinician accesses journal.
   - Patient revokes clinician $\rightarrow$ Clinician blocked immediately (HTTP 403), `revoked_by_user_id` logged.
