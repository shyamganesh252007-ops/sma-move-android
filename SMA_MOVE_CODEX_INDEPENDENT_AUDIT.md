# SMA-Move Independent Engineering Audit

**Audit date:** 2026-11-30  
**Scope:** Read-only source audit of the Android workspace and `C:\xampp\htdocs\sma-move-backend`. No build, test, ADB, database connection, SQL execution, migration, or runtime verification was performed.

## Executive findings

1. **P0 — Medical Records does not store the selected file.** Android sends JSON metadata only. PHP inserts a metadata row and returns success text claiming the document was saved to an encrypted vault. No file bytes or encryption implementation are present in this path. The upload feature must not be demonstrated or described as saving files.
2. **P1 — Caregiver approval defaults optional permissions to granted.** `approve_request.php` supplies `1` for `can_view_care_plan` and `can_receive_summaries` when omitted. That is not least privilege and does not require an explicit patient choice for each permission.
3. **P1 — Release SDK configuration targets Android 17/API 37.** Android's current setup documentation labels API 37 as the Android 17 preview SDK. The project targets Android 16/API 36 hardware and the current Play submission minimum is API 36; API 37 adds avoidable SDK and behavior-change risk before submission.
4. **P1 — Backup is enabled without exclusions.** `allowBackup=true` and the backup rule files contain no active exclusions. Review whether private preferences and cached health/session data can be copied to cloud/device transfer; exclude them or disable backup before release.
5. **P1 — Retrofit is constructed through multiple paths.** `ApiClient` exposes factory methods, not the required `ApiClient.retrofit` singleton. `AppNavigation` builds a Retrofit service while `AuthRepository` also builds or caches another default service. This risks different clients/session behavior and violates the stated architecture constraint.
6. **P2 — Release identity/versioning needs release-owner confirmation.** Application ID is `com.smamove.android`, version is `1`/`1.0`; confirm it matches the registered listing and exceeds the currently published version code before upload.

## Android files inspected

- `app/build.gradle.kts`
- `app/src/main/AndroidManifest.xml`
- `app/src/debug/AndroidManifest.xml`
- `app/src/main/res/xml/network_security_config.xml`
- `app/src/debug/res/xml/network_security_config.xml`
- `app/src/main/res/xml/backup_rules.xml`
- `app/src/main/res/xml/data_extraction_rules.xml`
- `app/src/main/java/com/smamove/android/core/network/ApiClient.kt`
- `app/src/main/java/com/smamove/android/core/network/ApiConfig.kt`
- `app/src/main/java/com/smamove/android/core/network/ApiService.kt`
- `app/src/main/java/com/smamove/android/core/network/dto/ProfessionalDto.kt`
- `app/src/main/java/com/smamove/android/core/network/dto/MedicalDocumentDto.kt`
- `app/src/main/java/com/smamove/android/core/security/EncryptedTokenStorage.kt`
- `app/src/main/java/com/smamove/android/feature/auth/AuthRepository.kt`
- `app/src/main/java/com/smamove/android/feature/auth/AuthViewModel.kt`
- `app/src/main/java/com/smamove/android/navigation/AppNavigation.kt`
- `app/src/main/java/com/smamove/android/navigation/SessionRestorationManager.kt`
- `app/src/main/java/com/smamove/android/feature/professional/ProfessionalRepository.kt`
- `app/src/main/java/com/smamove/android/feature/professional/ProfessionalViewModel.kt`
- `app/src/main/java/com/smamove/android/feature/professional/ProfessionalProfileScreen.kt`
- `app/src/main/java/com/smamove/android/feature/records/MedicalRecordsRepository.kt`
- `app/src/main/java/com/smamove/android/feature/records/MedicalRecordsViewModel.kt`
- `app/src/main/java/com/smamove/android/feature/records/UploadDocumentBottomSheet.kt`
- `app/src/main/java/com/smamove/android/feature/movetrack/CameraXManager.kt`
- `app/src/main/java/com/smamove/android/feature/movetrack/MediaPipePoseDetector.kt`
- `app/src/main/java/com/smamove/android/feature/movetrack/MoveTrackSessionManager.kt`
- `app/src/main/java/com/smamove/android/feature/movetrack/MoveTrackViewModel.kt`
- `app/src/main/java/com/smamove/android/feature/movetrack/MoveTrackRepository.kt`

## Backend files inspected

- `api/documents/list.php`, `api/documents/upload.php`, `api/documents/delete.php`
- `models/PatientMedicalDocument.php`
- `api/caregiver/approve_request.php`
- `middleware/role_middleware.php`
- `api/professional/patients.php`, `api/professional/authorize_patient.php`
- `models/ProfessionalProfile.php`
- `api/careplan/tasks.php`, `api/careplan/task_details.php`
- `api/journal/list.php`, `api/journal/latest.php`
- `api/appointments/list.php`, `api/appointments/details.php`
- `api/movetrack/start_session.php`, `api/movetrack/sessions.php`, `api/movetrack/session_details.php`
- `api/consent/get_consent.php`
- `utils/response.php`

## Architecture and reliability

- The code uses Kotlin serialization DTOs with explicit `@SerialName`; `profession_category` is nullable in `ProfessionalDto.kt`, and the PHP model preserves missing values as `null`. No implicit doctor category fallback was found in the inspected DTO, ViewModel, profile screen, or model.
- `ApiClient.jsonConfiguration` ignores unknown fields and coerces input values. This improves forward compatibility but can silently turn malformed enum/primitive values into defaults; required fields without defaults still fail decode. Maintain explicit backend contract tests during manual validation.
- The app has one authentication interceptor implementation and Keystore encrypted token storage. The HTTP logger is headers-only and redacts selected patterns. The inspected paths did not establish the exact behavior of every 401/navigation race, so session expiry and account-switch behavior still need device verification.
- The single-Retrofit architecture requirement is not met at source level: `ApiClient` offers `createRetrofit`, and callers create service instances from navigation and auth repository paths. Consolidate only after the current concurrent edits settle.
- Broad `catch (Throwable)` handlers appear in repositories/ViewModels. These can catch coroutine cancellation; review cancellation rethrowing in the active branch before release. This was not modified because the files are concurrently dirty.

## Connected Care authorization

- The inspected patient document list endpoint derives patient identity from the authenticated token for patients. Caregiver access requires a requested patient ID plus relationship permission and active caregiver consent. Professional access checks patient authorization, clinical-notes permission, and active clinical-data-sharing consent.
- Role middleware exposes server-side caregiver relationship checks and professional verified-status checks. The inspected clinical patient endpoints require verification/authorization rather than trusting the Android UI.
- **Permission default defect:** `api/caregiver/approve_request.php` defaults care-plan viewing and summaries to `1`. Change defaults to deny and require explicit permission values before approval. This backend file is outside the writable workspace and was not edited.
- This is a source review, not endpoint execution. Confirm invitation expiry/replay, revocation propagation, and alternate endpoint enforcement against a staging environment after code changes.

## Medical Records contract and availability

- `documents/list.php` and `documents/upload.php` both exist; the earlier “missing endpoint” concern is stale for this checkout.
- `ApiService.uploadMedicalDocument` sends `CreateDocumentRequest` as JSON. It contains title, category, file name, MIME type, byte count, date and notes, but no file body or multipart part.
- `api/documents/upload.php` validates those metadata fields and calls `PatientMedicalDocument::create`. The model inserts the metadata into `patient_medical_documents`; it has no upload stream, file storage path, or encryption operation. The response says “saved to encrypted vault successfully,” which is not supported by this code.
- The list model sets `download_url` to `null`, so the backend also cannot return the stored file for download. Existing database migration state was not checked because SQL/database access is prohibited.
- **Conclusion:** Metadata cataloging is implemented in source, actual document file upload/storage/retrieval is not. Do not claim document contents are saved or encrypted. The smallest honest interim behavior is to disable the upload CTA and label the records area metadata-only until secure file persistence and download are implemented end to end.

## MoveTrack privacy and behavior

- The manifest marks camera hardware optional. Camera permission is requested through a runtime flow, and the session manager checks explicit consent plus Android camera permission before starting camera processing.
- CameraX and MediaPipe process live frames in memory in the inspected implementation; the repository describes syncing session UUID/duration and excludes frames/landmarks. Session manager exposes pause/resume/stop behavior.
- Backend session start checks camera-tracking consent. The inspected session history endpoints enforce role/relationship/consent checks.
- The ViewModel contains offline-local completion messaging and preserves server authorization failures. UI copy must keep local-only results clearly distinct from server-saved sessions. Runtime lifecycle, OnePlus camera behavior, and queue recovery remain unverified.

## Release, network, privacy, and accessibility

- `applicationId` is preserved as `com.smamove.android`; `minSdk=28`; `versionCode=1`; `versionName="1.0"`.
- Release API URL is HTTPS (`https://api.smamove.org/api/`). The LAN URL `http://172.23.51.176/...` is set in the debug build type and debug-only network security configuration; main/release network config disallows cleartext.
- Camera is optional; CAMERA and INTERNET permissions are declared. No storage permission is declared, consistent with Android document picker usage.
- `allowBackup=true`; both XML backup rule files have no active include/exclude rules. Review actual sensitive data domains and disable or explicitly exclude auth/session/health data.
- The CalmCare UI was not runtime-reviewed. No severe visual defect is asserted from static source alone.

## Concurrent work and fix decision

At audit start, `git status` showed widespread modifications/additions in the target Android areas, including every high-risk Android file inspected, build configuration, manifest, navigation, auth, records, MoveTrack, DTOs, and UI. To avoid overwriting another agent's work, **no Android or backend source file was edited**. The backend resides outside the writable workspace as well. The three new reports are the only files created by this audit.

## Current Android policy references

- [Google Play target API requirement](https://developer.android.com/google/play/requirements/target-sdk): as of August 31, 2026, new apps/updates must target API 36 or higher.
- [Android 17 SDK setup](https://developer.android.com/about/versions/17/setup-sdk): documents API 37 as Android 17 preview SDK setup and calls out SDK/behavior changes.

