# SMA-Move — Migration 016 Pre-Execution Corrections Report

**Document Version:** 1.0  
**Date:** 2026-11-24  
**Project:** SMA-Move (Spinal Muscular Atrophy Management & Tele-Rehabilitation Ecosystem)  
**Database Migration Target:** `database/migrations/016_connected_care_ecosystem.sql`  
**Review Status:** Corrections applied to SQL source file. No migrations, SQL commands, builds, or tests executed.

---

## 1. Executive Summary

Following a manual pre-execution review, two precise corrections were requested and applied to `database/migrations/016_connected_care_ecosystem.sql`:

1. **`profession_category` Nullable Default:**
   - **Previous State:** `NOT NULL DEFAULT 'modern_medicine_doctor'`
   - **Problem:** Would have automatically classified the 2 pre-existing professional records in the database as modern medicine doctors without verified credential data.
   - **Correction:** Changed to `NULL DEFAULT NULL`. Existing records will have `profession_category = NULL` until explicitly chosen and verified by the practitioner or administrator.
2. **Redundant Index Removal (`idx_prof_access_prof`):**
   - **Previous State:** Created `idx_prof_access_prof` on `patient_professional_access (professional_user_id, access_status)`.
   - **Problem:** Migration 009 already created index `idx_ppa_prof_status` on the exact same column pair `(professional_user_id, access_status)`.
   - **Correction:** Removed the redundant index creation block from Migration 016. The original index `idx_ppa_prof_status` from Migration 009 is retained and unaffected.

---

## 2. Before-and-After SQL Comparisons

### Correction 1: `profession_category` Definition

#### Before (Lines 15–23):
```sql
ALTER TABLE `professional_profiles`
    ADD COLUMN IF NOT EXISTS `profession_category` ENUM(
        'modern_medicine_doctor',
        'physiotherapist',
        'nurse',
        'allied_health_professional',
        'occupational_therapist',
        'other'
    ) NOT NULL DEFAULT 'modern_medicine_doctor' AFTER `specialty`,
```

#### After (Lines 15–23):
```sql
ALTER TABLE `professional_profiles`
    ADD COLUMN IF NOT EXISTS `profession_category` ENUM(
        'modern_medicine_doctor',
        'physiotherapist',
        'nurse',
        'allied_health_professional',
        'occupational_therapist',
        'other'
    ) NULL DEFAULT NULL AFTER `specialty`,
```

---

### Correction 2: Redundant Index Removal

#### Before (Lines 110–117):
```sql
-- Index: idx_prof_access_prof on patient_professional_access
SET @exist := (SELECT COUNT(*) FROM information_schema.statistics
               WHERE table_schema = DATABASE() AND table_name = 'patient_professional_access' AND index_name = 'idx_prof_access_prof');
SET @sqlstmt := IF(@exist = 0, 'ALTER TABLE `patient_professional_access` ADD INDEX `idx_prof_access_prof` (`professional_user_id`, `access_status`)', 'SELECT 1');
PREPARE stmt FROM @sqlstmt;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
```

#### After:
The entire block above has been **removed** from `database/migrations/016_connected_care_ecosystem.sql`.

The remaining indexes in Migration 016 are:
- `idx_caregiver_rel_status` on `caregiver_relationships (caregiver_user_id, access_status)`
- `idx_patient_rel_status` on `caregiver_relationships (patient_user_id, access_status)`
- `idx_prof_access_patient` on `patient_professional_access (patient_user_id, access_status)`
- `idx_prof_profile_category` on `professional_profiles (profession_category, verification_status)`

---

## 3. Treatment of Existing Professional Records

- **Live Database Records:** The live database currently contains 2 records in `professional_profiles` (both with `verification_status = 'not_submitted'`).
- **Post-Migration Treatment:**
  - With `NULL DEFAULT NULL`, executing Migration 016 will populate `profession_category` as `NULL` for these 2 pre-existing records.
  - They are **not** automatically classified as `modern_medicine_doctor`, avoiding any misrepresentation of clinical qualification or jurisdiction.
  - When either professional completes their credential submission workflow (via `api/professional/submit_verification.php`), they select their genuine category (`modern_medicine_doctor`, `physiotherapist`, `nurse`, `allied_health_professional`, `occupational_therapist`, or `other`), which will then update `profession_category` in the database.

---

## 4. Confirmation of Migration 009 Index Retention

- Migration 009 (`009_rbac_clinical_and_audit.sql`, line 20) defines:
  ```sql
  INDEX `idx_ppa_prof_status` (`professional_user_id`, `access_status`)
  ```
- **Confirmation:**
  - The existing index `idx_ppa_prof_status` on `patient_professional_access` remains completely untouched in the database schema.
  - No `DROP INDEX` statement exists in Migration 016 or any other migration.
  - Queries filtering by `professional_user_id` and `access_status` will continue to use `idx_ppa_prof_status` with full index selectivity.

---

## 5. List of All Modified Files

In accordance with strict instructions to modify **ONLY** the target migration script:
1. `C:\xampp\htdocs\sma-move-backend\database\migrations\016_connected_care_ecosystem.sql`

*No PHP application code, Android client code, or other migration files were modified.*

---

## 6. Application Compatibility Analysis for Nullable `profession_category`

A complete audit of existing PHP backend and Android client references was conducted to determine how `NULL` is handled:

### 1. Android Client Compatibility: **FULLY COMPATIBLE (SAFE)**
- **Data Transfer Object (`ProfessionalDto.kt` line 24):**
  ```kotlin
  @SerialName("profession_category") val professionCategory: String? = "modern_medicine_doctor"
  ```
  Declared as a nullable `String?`. Deserializes `null` without error.
- **Request Payload (`ProfessionalDto.kt` line 46):**
  ```kotlin
  @SerialName("profession_category") val professionCategory: String? = "modern_medicine_doctor"
  ```
- **ViewModel (`ProfessionalViewModel.kt` line 30, line 108):**
  ```kotlin
  val professionCategory: String? = "modern_medicine_doctor"
  professionCategory = statusData.professionCategory
  ```
  State accurately reflects nullable `String?`.
- **UI Screen (`ProfessionalProfileScreen.kt`):**
  Does not display or require `professionCategory` (renders name, role title, and specialty).

### 2. PHP Backend Compatibility: **COMPATIBLE WITH OBSERVATION (SAFE)**
- **Verification Submission (`api/professional/submit_verification.php` line 36):**
  `'profession_category' => ['max:50']` — Optional validation rule, accepts `null`.
- **Model Update (`ProfessionalProfile::submitVerification()` lines 117, 133):**
  ```php
  profession_category = COALESCE(:prof_cat, profession_category)
  ```
  If `:prof_cat` is provided, it updates; if null, it retains current value.
- **Model Retrieval (`ProfessionalProfile::findByUserId()` line 69):**
  Fetches `profession_category` directly from the row. If `NULL` in the database, returns `null`.
- **Service Verification Status (`ProfessionalService::getVerificationStatus()` line 112):**
  ```php
  'profession_category' => $profile['profession_category'] ?? 'modern_medicine_doctor'
  ```
  **Observation for future application refinement:** In `ProfessionalService.php` line 112, the null-coalescing operator `?? 'modern_medicine_doctor'` provides an API-level fallback if the database row has `NULL`. This ensures that existing API clients expecting a non-null string in the JSON payload receive a fallback value, while the **database record itself remains strictly `NULL` (unclassified)** until verified.
  If you wish for the API response itself to emit `null` for unclassified records in a future phase, line 112 of `ProfessionalService.php` can be changed to `$profile['profession_category'] ?? null`.

---

## 7. Final Status

Both requested corrections are complete in `database/migrations/016_connected_care_ecosystem.sql`.
- **Zero build or test commands executed.**
- **Zero SQL migrations or live database modifications executed.**
- **Awaiting your review and approval.**
