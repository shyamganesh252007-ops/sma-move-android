# SMA-Move — Authoritative Database Migration Execution Guide
**Audit & Execution Guide Date:** November 30, 2026  
**Target Database:** `sma_move` (MariaDB 10.4 under XAMPP)  
**Migration Engine:** `database/migrate.php`

---

## 1. Migration History Table Architecture

The official database migration runner `C:\xampp\htdocs\sma-move-backend\database\migrate.php` creates and manages the tracking table:

### Authoritative Table Name: `schema_migrations`
*(Note: A previous checklist erroneously referenced `migrations`; the actual table defined in `migrate.php` line 41 is `schema_migrations`).*

### DDL Schema:
```sql
CREATE TABLE IF NOT EXISTS `schema_migrations` (
    `id` INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    `migration` VARCHAR(255) NOT NULL UNIQUE,
    `batch` INT UNSIGNED NOT NULL,
    `executed_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

### Pre-Execution State Verification Query:
```sql
USE `sma_move`;
SELECT `id`, `migration`, `batch`, `executed_at` 
FROM `schema_migrations` 
ORDER BY `id` ASC;
```
*Expected State:* Records 1 through 15 present (`001_create_auth_tokens_table.sql` through `015_add_revision_to_user_avatars.sql`). Migrations `016` and `017` must show as absent or pending.

---

## 2. Migration Runner Processing Mechanics

`Migrator::runPending()` in `database/migrate.php` functions as follows:
1. **Discovery:** Scans `database/migrations/` for all `*.sql` files and sorts them naturally (`sort($migrationFiles, SORT_NATURAL)`).
2. **Pending Determination:** Queries `schema_migrations` and filters out already recorded files.
3. **Batch Numbering:** Queries `SELECT MAX(batch) AS max_batch FROM schema_migrations` and sets `$nextBatch = max_batch + 1`.
4. **Query Execution:** Reads file contents, strips SQL comments (both `/* ... */` and `-- ...`), and splits by semicolon (`;`). Each non-empty statement is executed sequentially via `$this->pdo->exec($query)`.
5. **Recording:** Upon error-free execution of all statements in a file, executes:
   ```sql
   INSERT INTO schema_migrations (migration, batch) VALUES (:migration, :batch);
   ```
6. **Halt on Failure:** If any query throws a `PDOException`, rollback is attempted, an error message is surfaced, and execution stops immediately before recording or proceeding to subsequent files.

---

## 3. Inter-Dependency Analysis: Migration 016 & 017

### A. DDL & Foreign Key Level
- **Migration 016 (`016_connected_care_ecosystem.sql`):** Modifies existing tables `professional_profiles`, `caregiver_relationships`, and `patient_professional_access`.
- **Migration 017 (`017_patient_medical_documents.sql`):** Creates new table `patient_medical_documents`. Its sole foreign key is:
  ```sql
  CONSTRAINT `fk_pmd_patient_user` FOREIGN KEY (`patient_user_id`)
      REFERENCES `users` (`id`) ON DELETE CASCADE
  ```
- **Conclusion:** Migration 017 has **no direct foreign key dependency** on any table or column created by Migration 016. It depends strictly on `users` table from migration 001.

### B. Application Authorization Level (Crucial)
- `api/documents/list.php` provides multi-role medical document access:
  - When a healthcare professional requests patient documents, line 58 executes:
    `PatientProfessionalAccess::hasClinicalNotesAccess($user['id'], $requestedPatientId)`
  - This method checks the column `patient_professional_access.clinical_notes_access`.
  - Column `clinical_notes_access` is added by **Migration 016 (line 76)**.
- **Conclusion:** If Migration 017 were executed without Migration 016, patient and caregiver document views would work, but healthcare professional access would throw a SQL exception (`Unknown column 'clinical_notes_access'`).
- **Required Sequence:** Migration 016 **MUST** be executed before or concurrently with Migration 017. Natural sorting order in `migrate.php` guarantees 016 runs before 017.

---

## 4. Migration DDL Audit & Re-Execution Risk Analysis

### Migration 016: `016_connected_care_ecosystem.sql`
- **Columns Added:**
  - `professional_profiles.profession_category` (`ENUM(...) NULL DEFAULT NULL`) — *Corrected to prevent false default.*
  - `professional_profiles.council_name`, `state_jurisdiction`, `hpr_id`, `nmr_id`, `verification_rejection_reason`, `verification_submitted_at`.
  - `caregiver_relationships.revoked_by_user_id`, `revocation_reason`.
  - `patient_professional_access.clinical_notes_access`, `care_plan_manage_access`, `revoked_by_user_id`, `revocation_reason`.
  - All additions use `ADD COLUMN IF NOT EXISTS`.
- **Columns Modified:**
  - `professional_profiles.verification_status` -> Canonical ENUM with default `not_submitted`.
  - `caregiver_relationships.access_status` -> Canonical ENUM (`pending`, `approved`, `rejected`, `revoked`, `suspended`, `expired`).
  - `patient_professional_access.access_status` -> Canonical ENUM (`pending`, `approved`, `revoked`, `suspended`, `expired`).
- **Indexes:**
  - Dynamic SQL checks `information_schema.statistics` prior to adding `idx_caregiver_rel_status`, `idx_patient_rel_status`, `idx_prof_access_patient`, and `idx_prof_profile_category`.
  - Duplicate index `idx_prof_access_prof` was removed.
- **Re-Execution Risk:** **SAFE / IDEMPOTENT.** All column additions use `IF NOT EXISTS`, modifications preserve existing data types/values, and index statements are guarded by dynamic checks.

### Migration 017: `017_patient_medical_documents.sql`
- **Table Definition:** `CREATE TABLE IF NOT EXISTS patient_medical_documents (...)`.
- **Primary Key:** `id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY`.
- **Foreign Keys:** `patient_user_id` referencing `users(id)` with `ON DELETE CASCADE`.
- **Indexes:** `idx_pmd_patient (patient_user_id)` and `idx_pmd_category (patient_user_id, category)`.
- **Re-Execution Risk:** **SAFE / IDEMPOTENT.** Uses `CREATE TABLE IF NOT EXISTS`.

---

## 5. Execution Instructions for the User

You may execute migrations using either the official CLI runner (Option A) or direct MySQL CLI (Option B).

### Option A: Official PHP Migration Runner (RECOMMENDED)
Open PowerShell and run:

```powershell
# 1. Inspect status
C:\xampp\php\php.exe C:\xampp\htdocs\sma-move-backend\database\migrate.php status

# 2. Inspect migration 016
C:\xampp\php\php.exe C:\xampp\htdocs\sma-move-backend\database\migrate.php inspect 016_connected_care_ecosystem.sql

# 3. Inspect migration 017
C:\xampp\php\php.exe C:\xampp\htdocs\sma-move-backend\database\migrate.php inspect 017_patient_medical_documents.sql

# 4. Run pending migrations
C:\xampp\php\php.exe C:\xampp\htdocs\sma-move-backend\database\migrate.php run
```

### Option B: Direct MariaDB CLI
```powershell
# Execute Migration 016
Get-Content "C:\xampp\htdocs\sma-move-backend\database\migrations\016_connected_care_ecosystem.sql" | C:\xampp\mysql\bin\mysql.exe -u root -p sma_move

# Execute Migration 017
Get-Content "C:\xampp\htdocs\sma-move-backend\database\migrations\017_patient_medical_documents.sql" | C:\xampp\mysql\bin\mysql.exe -u root -p sma_move

# Record completion in schema_migrations (if using Option B)
C:\xampp\mysql\bin\mysql.exe -u root -p sma_move -e "INSERT INTO schema_migrations (migration, batch) VALUES ('016_connected_care_ecosystem.sql', 16), ('017_patient_medical_documents.sql', 16);"
```

---

## 6. Post-Execution Verification Checklist

Execute these queries in MySQL CLI to confirm successful migration:

```sql
USE `sma_move`;

-- 1. Verify schema_migrations has 17 applied entries
SELECT * FROM `schema_migrations` ORDER BY `id` ASC;

-- 2. Verify professional_profiles columns
SHOW COLUMNS FROM `professional_profiles` LIKE 'profession_category';
SHOW COLUMNS FROM `professional_profiles` LIKE 'verification_status';

-- 3. Verify patient_professional_access least privilege defaults
SHOW COLUMNS FROM `patient_professional_access` LIKE 'clinical_notes_access';
SHOW COLUMNS FROM `patient_professional_access` LIKE 'care_plan_manage_access';

-- 4. Verify patient_medical_documents table exists
DESCRIBE `patient_medical_documents`;

-- 5. Verify indexes
SHOW INDEX FROM `patient_medical_documents`;
```
