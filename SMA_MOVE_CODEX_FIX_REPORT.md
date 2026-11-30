# SMA-Move Independent Fix Report

**Audit date:** 2026-11-30

## Source changes

No Android or PHP source files were changed. The requested audit authorized targeted fixes only when the affected file was not concurrently modified. At inspection, the Android working tree contained active modifications across the core target files, including Gradle configuration, manifest, auth, navigation, repositories, DTOs, Connected Care, MoveTrack, and Medical Records. Editing them risked clobbering the parallel agent's work. The backend path is also outside this task's writable workspace.

Created audit artifacts:

- `SMA_MOVE_CODEX_INDEPENDENT_AUDIT.md`
- `SMA_MOVE_CODEX_FIX_REPORT.md`
- `SMA_MOVE_CODEX_SUBMISSION_RISKS.md`

## Required fixes queued for the active coding branch

| Priority | File(s) | Current behavior | Required correction | Compatibility |
|---|---|---|---|---|
| P0 | `api/documents/upload.php`, `models/PatientMedicalDocument.php`, Android Records UI/repository | Sends/stores metadata only, returns encrypted-vault success, and has no file body/path/download operation. | Before claiming upload is functional, implement authenticated multipart upload with server-side size/MIME/content validation, private non-webroot storage, encryption at rest and authorized download/delete; otherwise disable the upload CTA and use metadata-only wording. | Requires a deliberately designed upload API contract and storage configuration. Do not present current endpoint as file upload. |
| P1 | `api/caregiver/approve_request.php`, relationship defaults/schema | Missing `can_view_care_plan` and `can_receive_summaries` values become `1`. | Default each permission to false and require patient-selected values for approval. Audit every approval/request entry point and any existing DB defaults before release. | JSON request schema remains compatible if client sends explicit booleans. Existing rows/schema require separate review; no migration was run. |
| P1 | `app/build.gradle.kts` | `compileSdk` and `targetSdk` are set to 37, the Android 17 preview SDK in current Android setup docs. | For this Android 16/API 36 submission target, prefer stable API 36; move to 37 only after stable SDK availability and complete behavior testing. | No PHP/API contract impact. Build validation is intentionally left to the user. |
| P1 | `AndroidManifest.xml`, backup rule XML | Backup is enabled with no active exclusions. | Disable backup or explicitly exclude encrypted auth preferences and all sensitive health/session caches from cloud and device transfer. | No API impact. Restore behavior may change. |
| P1 | `ApiClient.kt`, `AppNavigation.kt`, `AuthRepository.kt`, repositories | Separate factory calls create Retrofit/OkHttp clients; no singleton `ApiClient.retrofit` property exists in inspected source. | Provide one application-scoped `ApiClient.retrofit` wired to the shared token storage and 401 handler, then inject its API service. | Preserve current interceptor and session-expiry behavior; confirm no test-only construction contract breaks. |

## Other observations

- The inspected professional DTO and PHP model preserve `profession_category` as nullable; no source correction needed there.
- The document list endpoint exists and enforces identity/relationship/consent checks in source. Its database dependency has not been checked at runtime.
- Debug LAN cleartext settings are variant-scoped; release points to HTTPS and uses a no-cleartext network security config.
- Broad Throwable catches can swallow coroutine cancellation. Review active repository/ViewModel changes and rethrow `CancellationException` where caught.
- Confirm `versionCode=1` is appropriate for the Play listing and increase it if this is an update.

## Verification

No Gradle/Android build, unit or instrumentation test, PHP execution, SQL, migration, ADB, emulator, APK installation, or device check was run, per instruction. All findings are static source findings only. The user must run the deferred validation steps listed in `SMA_MOVE_CODEX_SUBMISSION_RISKS.md` after concurrent changes and targeted fixes are settled.

