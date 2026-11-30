  
# SMA-Move — Migration 016 Final Closure Report

**Document Version:** 1.0  
**Date:** 2026-11-24  
**Project:** SMA-Move (Spinal Muscular Atrophy Management & Tele-Rehabilitation Ecosystem)  
**Platforms:** Android Jetpack Compose (Kotlin) • Backend (PHP 8.2 / MariaDB 10.4)  
**Database Migration Target:** `database/migrations/016_connected_care_ecosystem.sql`  
**Review Status:** Source corrections verified and completed. **Migration 016 has NOT been executed.** No live database modifications occurred.

---

## 1. Executive Summary

This report establishes the final closure of all source-level preparations for Database Migration 016 and records the resolution of application-level null handling for `profession_category` across both the PHP backend and the Android client.

### Core Resolutions:
1. **Application-Level Null Handling:** Removed misleading default fallbacks (`?? 'modern_medicine_doctor'` in PHP and `String? = "modern_medicine_doctor"` in Kotlin). When a professional's category has not been selected or submitted, the API strictly returns `null` and the client truthfully displays `"Profession not selected"`.
2. **Database Migration 016 Verification:** Confirmed that `016_connected_care_ecosystem.sql` defines `profession_category` as `NULL DEFAULT NULL`, retains the removal of redundant index `idx_prof_access_prof`, preserves `idx_ppa_prof_status` from Migration 009, retains least-privilege defaults (`clinical_notes_access = 0`, `care_plan_manage_access = 0`), and avoids any collection or storage of Aadhaar data.
3. **Strict Execution Compliance:**
   - **Migration 016 has NOT been executed.**
   - **No live database records or schemas were modified.**
   - **No SQL commands were executed against MariaDB.**
   - **No Gradle builds, tests, ADB, or emulator commands were run.**

---

## 2. Exact Files Inspected

### Backend Files
| File Path | Inspection Focus |
|---|---|
| `C:\xampp\htdocs\sma-move-backend\database\migrations\016_connected_care_ecosystem.sql` | Column definitions, ENUMs, index creation blocks, MariaDB 10.4 syntax |
| `C:\xampp\htdocs\sma-move-backend\database\migrate.php` | Runner execution loop, transaction boundaries, semicolon splitting, history insertion |
| `C:\xampp\htdocs\sma-move-backend\services\ProfessionalService.php` | Verification submission and `getVerificationStatus()` response payload mapping |
| `C:\xampp\htdocs\sma-move-backend\models\ProfessionalProfile.php` | Profile creation, credential update SQL, and database column binding |
| `C:\xampp\htdocs\sma-move-backend\services\AuthService.php` | Initial professional account registration parameters and defaults |
| `C:\xampp\htdocs\sma-move-backend\api\professional\submit_verification.php` | Endpoint validation rules for profession category |

### Android Client Files
| File Path | Inspection Focus |
|---|---|
| `app/src/main/java/com/smamove/android/core/network/dto/ProfessionalDto.kt` | Serialization DTOs and default field values |
| `app/src/main/java/com/smamove/android/feature/professional/ProfessionalViewModel.kt` | UI state defaults and submission parameters |
| `app/src/main/java/com/smamove/android/feature/professional/ProfessionalRepository.kt` | Network repository submission parameters |
| `app/src/main/java/com/smamove/android/feature/professional/ProfessionalProfileScreen.kt` | Profile header UI presentation and honest unclassified state rendering |
| `app/src/main/java/com/smamove/android/feature/professional/ProfessionalVerificationSubmissionScreen.kt` | Form submission parameter wiring |
| `app/src/main/java/com/smamove/android/feature/auth/AuthViewModel.kt` | Initial registration parameter wiring |

---

## 3. Exact Files Modified

| File Modified | Exact Nature of Modification |
|---|---|
| `C:\xampp\htdocs\sma-move-backend\services\ProfessionalService.php` | 1. In `getVerificationStatus()`, changed `'profession_category' => $profile['profession_category'] ?? 'modern_medicine_doctor'` to `'profession_category' => $profile['profession_category'] ?? null`.<br>2. In `submitVerification()`, updated invalid category handling to assign `null` rather than falling back to `'modern_medicine_doctor'`.<br>3. In `submitVerification()` audit log, changed fallback label from `'doctor'` to `'unspecified'`. |
| `C:\xampp\htdocs\sma-move-backend\models\ProfessionalProfile.php` | In `create()`, changed default binding from `':profession_category' => $data['profession_category'] ?? 'modern_medicine_doctor'` to `':profession_category' => $data['profession_category'] ?? null`. |
| `C:\xampp\htdocs\sma-move-backend\services\AuthService.php` | In initial professional registration, changed `'profession_category' => $data['profession_category'] ?? 'modern_medicine_doctor'` to `'profession_category' => $data['profession_category'] ?? null`. |
| `app/.../core/network/dto/ProfessionalDto.kt` | In `ProfessionalVerificationStatusData` and `SubmitProfessionalVerificationRequest`, changed default parameter from `String? = "modern_medicine_doctor"` to `String? = null`. |
| `app/.../feature/professional/ProfessionalViewModel.kt` | In `ProfessionalUiState` and `submitVerification()`, changed default parameter from `String? = "modern_medicine_doctor"` to `String? = null`. |
| `app/.../feature/professional/ProfessionalRepository.kt` | In `submitVerification()`, changed default parameter from `String? = "modern_medicine_doctor"` to `String? = null`. |
| `app/.../feature/professional/ProfessionalProfileScreen.kt` | Replaced generic hardcoded `"Healthcare Professional"` text with dynamic category formatting: displays `"Profession not selected"` in outline tint when `uiState.professionCategory == null`, or the human-readable title (e.g. `"Doctor (Modern Medicine)"`, `"Physiotherapist"`, `"Registered Nurse"`) when selected. |

---

## 4. PHP Null-Handling Corrections

### Response Mapping in `ProfessionalService::getVerificationStatus()`
- **Before:**
  ```php
  'profession_category' => $profile['profession_category'] ?? 'modern_medicine_doctor',
  ```
- **After:**
  ```php
  'profession_category' => $profile['profession_category'] ?? null,
  ```
- **Impact:** When a practitioner's profile has `profession_category = NULL` in MariaDB, the JSON payload returned to the client contains `"profession_category": null`. The system no longer falsely claims or assumes that an unverified or newly registered professional is a modern medicine doctor.

### Initial Account Creation in `AuthService.php` & `ProfessionalProfile.php`
- Changed default values from `'modern_medicine_doctor'` to `null`. Newly registered professional profiles remain strictly unclassified until the practitioner actively enters their profession and uploads matching regulatory council credentials.

---

## 5. Android Null-Handling Corrections

### DTOs & ViewModels
- Both `ProfessionalVerificationStatusData` and `SubmitProfessionalVerificationRequest` now declare:
  ```kotlin
  @SerialName("profession_category") val professionCategory: String? = null
  ```
- `ProfessionalUiState.professionCategory` initializes to `null`.
- Serializing and deserializing JSON `null` preserves `null` across all Android layers without triggering artificial fallback values.

### Profile Screen UI (`ProfessionalProfileScreen.kt`)
The profile header renders an honest label based on the genuine category:
```kotlin
val categoryLabel = when (uiState.professionCategory) {
    "modern_medicine_doctor" -> "Doctor (Modern Medicine)"
    "physiotherapist" -> "Physiotherapist"
    "nurse" -> "Registered Nurse"
    "allied_health_professional" -> "Allied Health Professional"
    "occupational_therapist" -> "Occupational Therapist"
    "other" -> "Healthcare Specialist (Other)"
    null -> "Profession not selected"
    else -> uiState.professionCategory
}

Text(
    text = categoryLabel,
    style = MaterialTheme.typography.labelMedium,
    fontWeight = FontWeight.SemiBold,
    color = if (uiState.professionCategory == null) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary
)
```
- An unclassified account displays **"Profession not selected"** in neutral outline color.
- A verified specialist displays their actual verified profession title in primary brand color.
- No unclassified user is presented as qualified or verified.

---

## 6. Migration 016 Final Source Findings

File: `database/migrations/016_connected_care_ecosystem.sql` (116 lines)

1. **`profession_category` Definition:**
   ```sql
   ADD COLUMN IF NOT EXISTS `profession_category` ENUM(
       'modern_medicine_doctor',
       'physiotherapist',
       'nurse',
       'allied_health_professional',
       'occupational_therapist',
       'other'
   ) NULL DEFAULT NULL AFTER `specialty`,
   ```
   Confirmed: Defines `NULL DEFAULT NULL`. Existing records will have `profession_category = NULL`.
2. **Redundant Index Removal:**
   The redundant `idx_prof_access_prof` block on `patient_professional_access (professional_user_id, access_status)` has been removed. The existing index `idx_ppa_prof_status` from Migration 009 remains active in the database schema.
3. **Index Overlap Observation:**
   - Migration 009 created: `idx_ppa_patient` on `(patient_user_id)`.
   - Migration 016 creates: `idx_prof_access_patient` on `(patient_user_id, access_status)`.
   - *Observation:* While `idx_prof_access_patient` has `patient_user_id` as its leftmost prefix, both indexes are preserved. In MariaDB InnoDB, specialized covering composite indexes optimize status-filtering queries. Neither index should be removed without query execution plan evidence (`EXPLAIN`) from live traffic.
4. **Least-Privilege Defaults:**
   `clinical_notes_access` and `care_plan_manage_access` strictly default to `0`.
5. **No Aadhaar Data:**
   The migration only captures state council names, registration numbers, optional National Medical Register (NMR) IDs, and Healthcare Professionals Registry (HPR) IDs. Zero Aadhaar collection exists in the schema.

---

## 7. Migration Runner (`database/migrate.php`) Analysis & Remaining Limitations

1. **Batch Execution Only:**
   The CLI runner (`php database/migrate.php run`) automatically scans and executes **all** pending migrations sequentially. It does not support executing a single targeted migration file in isolation.
2. **Implicit Commits from DDL:**
   Because MySQL/MariaDB automatically triggers an implicit commit upon every DDL statement (`ALTER TABLE`, `CREATE INDEX`), transactions cannot roll back schema changes.
3. **Midway Failure Impact:**
   If statement $k$ encounters an error, statements $1$ to $k-1$ remain committed, while `schema_migrations` is not updated. Because Migration 016 utilizes `ADD COLUMN IF NOT EXISTS`, `MODIFY COLUMN`, and prepared-statement index checks (`@exist = 0`), it is idempotent and safe to re-run after a partial failure.
4. **Execution Restriction:**
   **Do not claim that Migration 016 is runtime-verified until the user personally executes the migration runner and validates the MariaDB output.**

---

## 8. Final Source-Level Recommendation

**READY FOR USER-LED MIGRATION EXECUTION**

The source code and migration script have reached full contract alignment, least-privilege compliance, and honest null-handling. When the user is ready, the migration can be executed via:
```bash
# Verify pending status:
php database/migrate.php status

# Inspect migration SQL:
php database/migrate.php inspect 016_connected_care_ecosystem.sql

# Execute:
php database/migrate.php run
```
