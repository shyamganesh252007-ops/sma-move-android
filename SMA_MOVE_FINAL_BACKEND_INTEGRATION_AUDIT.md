# SMA-Move — Final Android/PHP Integration Audit

**Date:** 2026-11-30  
**Scope:** Read-only Android source and local XAMPP PHP source review. No source edits, builds, tests, ADB/device operations, or database commands were performed. The live database's applied-migration state was not queried.

## Executive summary

No confirmed Android/PHP mismatch was found in login/signup envelopes, patient dashboard, care-plan endpoints, caregiver invitation payloads, professional verification endpoints, appointment list/details, or MoveTrack session request shapes. Bearer injection, encrypted local token storage, server-side role checks, and 401 session-expiry handling are present in source. A 403 is returned to the feature as an error and does not itself clear the authenticated session.

The main release risks are the journal's local-only persistence versus backend-derived dashboard check-in status, an incorrect unused DTO for the journal latest endpoint, and Medical Records' metadata-only contract being described as an encrypted file vault. No **Critical** finding was confirmed in the inspected source; the High findings below should be resolved or explicitly accepted before evaluation.

## Findings

### High — Journal save/retrieval does not use the PHP service, so dashboard check-in state can disagree

**Android:** `app/src/main/java/com/smamove/android/feature/journal/JournalRepository.kt` (`getJournalEntries`, `saveJournalEntry`; lines 17–23, 60–78), `JournalViewModel.kt` (`loadEntries`, `saveEntry`; lines 61–70, 139), `PatientDashboardScreen.kt` (wellbeing shortcut; around line 366).  
**PHP:** `C:\xampp\htdocs\sma-move-backend\api\journal\create.php` (`POST /api/journal/create.php`; lines 36–53), `api/journal/latest.php` (response fields; lines 57–63), and `services/PatientService.php` (`getDashboardData`; lines 149–180).

**Evidence:** Android's repository documents that it “Never transmits journal reflections to the PHP backend or cloud,” and saves/loads entries from encrypted `SharedPreferences`. The ViewModel calls that repository. PHP separately persists journal entries through `WellbeingJournal::create()` and computes dashboard `has_checked_in_today` from the database. The patient dashboard reads that server-derived flag. Thus a locally successful check-in can remain absent from the server-backed dashboard and backend journal history.

**Minimal correction:** Decide and document one source of truth. If journal is intended to sync, wire the existing `ApiService.createJournalEntry` and list endpoints through the repository while retaining local privacy controls and only show server success after a confirmed response. If it is intentionally local-only, stop presenting the backend-derived check-in flag as the journal's saved status.  
**Safe to apply without Antigravity conflict?** Not until the journal persistence/privacy decision is confirmed and coordinated with Antigravity's active UI work. The repository/data integration itself can be isolated from UI layout.

### Medium — Declared latest-journal Retrofit method does not match PHP response shape

**Android:** `app/src/main/java/com/smamove/android/core/network/ApiService.kt` (`getLatestJournalEntry`; lines 121–124), `core/network/dto/JournalDto.kt` (`JournalEntryData`).  
**PHP:** `C:\xampp\htdocs\sma-move-backend\api\journal\latest.php` (lines 60–63).

**Evidence:** Retrofit declares `ApiResponse<JournalEntryData>`, but PHP's `data` is an object with `has_checked_in_today` and `latest_entry`, not a journal-entry object at the top level. `JournalEntryData` requires entry fields such as `id`, `mood`, and `comfort_level`, so invoking this method against the current handler will fail deserialization. No current caller was found; the active journal repository is local-only.

**Minimal correction:** Add a response DTO matching `{ has_checked_in_today, latest_entry }` and use it as the Retrofit return type before calling this endpoint.  
**Safe to apply without Antigravity conflict?** Yes, as an isolated network DTO/contract correction after coordinating any new caller; no backend or screen change is required.

### High — Medical Records registers metadata, not the selected document bytes

**Android:** `app/src/main/java/com/smamove/android/core/network/ApiService.kt` (`uploadMedicalDocument`; lines 306–309), `feature/records/MedicalRecordsRepository.kt` (`uploadMedicalDocument`; lines 103, 125–133), `feature/records/UploadDocumentBottomSheet.kt` (metadata-only disclosure; line 352).  
**PHP:** `C:\xampp\htdocs\sma-move-backend\api\documents\upload.php` (`POST /api/documents/upload.php`; lines 9, 54–59), `models/PatientMedicalDocument.php` (`create`, `formatRow`; lines 85–100, 243).

**Evidence:** Android sends a JSON `CreateDocumentRequest` containing title, filename, MIME type, size, date and notes; it does not send a multipart file or read the selected URI's bytes. PHP stores those metadata fields in `patient_medical_documents`; its formatted response sets `download_url` to `null`. The success payload nevertheless says “saved to encrypted vault,” while the selected file itself is not stored/retrievable by these endpoints. The Android sheet copy also says metadata remains on-device while centralized sync is pending, despite the metadata POST to PHP.

**Minimal correction:** Treat the current feature as a metadata registry: align success and disclosure copy across Android/PHP and ensure the UI never implies the source file was uploaded or can be opened. If actual document storage is a release requirement, it needs a separately designed secure upload and authorized download implementation; metadata changes alone cannot provide it.  
**Safe to apply without Antigravity conflict?** Copy changes touch active Android UI and PHP response text, so coordinate with Antigravity/security owner. Actual binary storage is not a safe minimal integration fix and requires a separate security review.

### Medium — Migration runner assumes a pre-existing baseline and can leave a failed migration partly applied

**PHP:** `C:\xampp\htdocs\sma-move-backend\database\migrate.php` (`getAllMigrationFiles`, `runPending`; lines 71–89, 152–220); `database/migrations/016_connected_care_ecosystem.sql`; `database/migrations/017_patient_medical_documents.sql`.

**Evidence:** The runner sorts migration files with `SORT_NATURAL`, so `016` precedes `017`, and records a migration only after its statements finish. Its migration directory starts with `001_create_auth_tokens_table.sql`, which already references `users`; no baseline-table creation migration or schema SQL is present in the backend database directory. Backend `docs/PHASE_7_5_3_TEST_ENVIRONMENT_ARCHITECTURE.md` explicitly states that `users`, `patient_profiles`, and `professional_profiles` predate the migration system and must be provisioned first. On failure the runner calls `rollBack()` only if PDO reports an active transaction, but `runPending()` does not begin a transaction. MariaDB DDL can commit independently, so earlier statements may persist while the migration remains pending. 016's `ADD COLUMN IF NOT EXISTS`/guarded indexes and 017's `CREATE TABLE IF NOT EXISTS` help rerun recovery, but do not make the migration atomic or validate an existing table's shape.

**Migration content check:** 016 adds professional credential/rejection/submission fields, extends lifecycle permissions/statuses, and adds four guarded indexes. 017 creates `patient_medical_documents`, two indexes, and a foreign key to `users(id)`. Source ordering/dependencies are consistent with earlier migrations. Whether 016/017 have actually been applied on the evaluation database was not checked.

**Minimal correction:** Before evaluation, confirm the three baseline tables exist, then inspect `schema_migrations` and the actual 016/017 table/column/index/FK state; do not run the migration runner on a blank database or blindly rerun after a partial failure. A future bootstrap/runner change should make baseline provisioning and partial-DDL recovery explicit and verifiable.  
**Safe to apply without Antigravity conflict?** No database action is appropriate in this audit. The status inspection is a database-owner/manual operation; runner changes need separate backend approval.

## Workflow contract review

- **Authentication:** `ApiService` uses `auth/login.php`, `signup.php`, `verify_email.php`, `me.php`, and `logout.php`. Android DTOs use `email`, `password`, `full_name`, and `role`, matching PHP validation. PHP returns the shared `{success,message,data}` envelope, including 201 registration; Retrofit treats that as success. Login returns the server's role/user and opaque tokens. `EncryptedTokenStorage` stores tokens and metadata encrypted. `SessionRestorationManager` validates cached sessions through `/auth/me.php`; logout calls PHP then clears local state unconditionally. `AuthInterceptor` adds Bearer on protected calls and expires only the matching session on 401. PHP login returns 403 for suspended, pending-activation, or inactive accounts; those errors are surfaced without treating the user as logged out. No password/token logging issue was found in the inspected path: PHP issues opaque tokens and Android debug logs are header-only with Bearer redaction.
- **Patient dashboard:** Android calls `GET patient/dashboard.php` without a caller-supplied patient ID. PHP derives patient identity from the authenticated token and checks caregiver role/permissions when applicable. The response's patient, care-plan, appointment, wellbeing, and MoveTrack fields align with the Android dashboard DTO by inspected names.
- **Caregiver invitation/authorization:** Android sends `CreateCaregiverInvitationRequest` to `POST caregiver/invite.php`; its snake-case fields match `PatientInvitation::create` and the response DTO. Caregiver validation/acceptance use `validate_invitation.php` and `accept_invitation.php`; PHP enforces caregiver role and patient authorization/consent on protected reads. The endpoint's validation wrapper returns the JSON body (not only listed keys), so invitation permission fields are not dropped by its current required-field rule.
- **Professional verification/access:** Android's verification-status, submit-verification, upload-document, and patient-list paths exist in PHP. The JSON credential names and multipart `document_type`/`document` parts correspond to server validation. PHP requires the professional role; clinical access methods also check verification, patient authorization and consent. No confirmed path/field mismatch found in the inspected endpoints.
- **Care plan:** Android uses `careplan/tasks.php`, `task_details.php`, and `toggle_task.php`. Query/body names (`date`, `task_id`, `is_completed`, optional `patient_id`) match PHP handlers; server role and permission checks are present. Patient dashboard and care-plan values come from the backend; Android also has local pending-toggle retry behavior.
- **Appointments:** Android list/details paths and the `id` query agree with PHP (`appointments/list.php`, `appointments/details.php`). Their response envelope/data wrapper shapes align by inspection.
- **Medical Records:** List/delete/metadata-create paths and wrappers match; actual binary storage/retrieval is the limitation documented above. Migration 017 must be applied for the table-backed endpoints to work.
- **MoveTrack:** Start/complete/abort/list/detail endpoint names and UUID/duration/optional measurement fields align by inspection. PHP enforces patient ownership for sessions and clinical consent/authorization for clinician/caregiver history. Optional nullable measurements are omitted in the Android request DTO, matching PHP's rejection of explicit `null`.
- **Networking architecture:** The app graph creates one remembered `ApiService` from the shared `ApiClient`; repositories share it. No active duplicate Retrofit architecture was found. The API error parser consumes the PHP response envelope.
- **Deployment precondition (not runtime-verified):** `app/build.gradle.kts` configures debug to a fixed LAN URL (`http://172.23.51.176/sma-move-backend/api/`) and release to `https://api.smamove.org/api/`. For a physical-device evaluation, confirm the selected variant, host reachability, and release API hostname/certificate.

## Five highest-priority manual workflows

1. Sign in, verify, restore session after relaunch, and log out for patient, caregiver and professional roles; confirm invalid credentials/expired token return to unauthenticated state while role 403 remains a visible authorization error.
2. Create a patient caregiver invitation with each permission enabled and disabled; validate and accept as caregiver; confirm the persisted relationship permissions exactly match patient choices and a revoked/unauthorized caregiver cannot read patient data.
3. Save a journal check-in and verify whether it appears in server latest/list and the patient dashboard status; confirm the app's success state matches the chosen local-only or server-synced persistence contract.
4. Submit professional credentials, upload a verification document, confirm pending/verified role behavior, then test patient consent grant/revoke against roster and clinical endpoint access.
5. Retrieve/toggle a patient care-plan task, then verify persisted state after refresh and confirm an unauthorized caregiver/professional receives 403. Separately confirm appointment details, MoveTrack completion summary, and the Medical Records metadata-only boundary during the same release smoke pass.

**Audit boundary:** Static source review only. PHP syntax, live API behavior, actual schema state, database migration status, and runtime authorization were not executed or verified.
