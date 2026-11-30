# SMA-Move Submission Risks

**As of:** 2026-11-30  
**Target submission deadline:** 2026-12-02

## P0 blockers

### Medical Records upload is metadata-only

The app sends a JSON record with title/category/file name/MIME/size. The PHP endpoint inserts those fields, not the selected bytes. The server returns a message claiming the document was saved to an encrypted vault, but this source path has no file storage, encryption, or download implementation. Do not present file upload, encrypted file storage, or document retrieval as functional. Disable the upload action or correct the whole secure storage contract before demonstration/submission.

### Caregiver consent can be overly broad by omission

The approval endpoint defaults care-plan view and summaries to allowed when the client omits the fields. This fails least-privilege defaults. Require explicit per-permission patient choices and deny when a value is missing. Validate revocation and alternate endpoints on staging.

## P1 important issues

- **Preview SDK target:** `compileSdk`/`targetSdk` are API 37 (Android 17 preview per current Android setup documentation). The app is for Android 16/API 36. Use the stable target for the deadline unless Android 17 has become stable and the full behavior/device matrix has been validated. Google Play's current new-app/update minimum is API 36.
- **Sensitive backup:** app backup is enabled with no active exclusions. Confirm auth preferences and health/session data cannot be restored/transferred unexpectedly; disable backup or exclude sensitive domains.
- **Retrofit singleton rule:** inspected source constructs Retrofit from more than one caller and has no `ApiClient.retrofit` singleton property. Consolidate to one shared instance after parallel edits settle.
- **Versioning:** `versionCode=1`, `versionName=1.0`. Confirm Play listing identity and current published version before generating a release.
- **Cancellation/error behavior:** broad `Throwable` catches in coroutine paths may turn cancellation into user-facing errors or continue stale state updates. Review and verify cancellation handling.
- **Medical Records backend readiness:** endpoints exist, but source has explicit migration-pending 501 handling. No database inspection/migration was allowed; actual table availability is unknown.

## P2 improvements

- Add robust cancellation/retry and background/foreground lifecycle verification for MoveTrack's local processing and metadata sync queue.
- Confirm accessibility semantics, font scaling, contrast, camera permission denial/retry, and Compose state restoration on the target OnePlus device.
- Confirm first-launch behavior, login/session restoration, expired-session route clearing, logout while offline, and account switching with separate roles.
- Review API DTO nullable/default fields against captured staging responses, especially when nullable database fields are absent versus explicitly `null`.

## Features that must not be presented as functional

- Saving or retrieving actual medical record files through the current `documents/upload.php` contract.
- Encrypted medical-document vault storage based on the current metadata-only implementation.
- Any MoveTrack diagnostic, clinical scoring, or treatment recommendation; no such behavior was asserted by this audit.
- A server-synchronized MoveTrack session when the UI reports local/offline completion.
- Release readiness based only on static source inspection; this audit did not run or install the app.

## Manual validation required from the user

1. After concurrent edits settle, build debug and release variants locally. Confirm Android SDK/AGP support for configured API levels and fix compilation/manifest-merger failures.
2. Run the project unit and instrumentation suites; inspect failures and do not treat their presence as runtime/device validation.
3. Verify application ID, signing, version code, production URL, release cleartext policy, backup exclusions, and Play Console requirements.
4. On the OnePlus Nord 5 / Android 16, exercise cold launch, registration/login per role, process death/session restore, 401 expiry, logout/offline logout, and role switching.
5. Against staging, verify caregiver invitation accept/decline/cancel/revoke and each individual permission default; verify a revoked caregiver/professional is denied through every related API route.
6. Verify professional identity verification separately from patient authorization. Confirm unclassified `profession_category` remains null end to end.
7. Check Medical Records list behavior when the server/table is unavailable. Do not choose “Upload Record” as a successful flow until file bytes are securely persisted and can be retrieved. Any migration still requires its separate approval; do not run it as part of this checklist.
8. Verify MoveTrack consent opt-in/out, camera permission denial, pause/background/resume/exit, offline completion messaging, and that network inspection shows no camera frames or pose landmarks.
9. Check TalkBack, large font/display scaling, contrast, and privacy/consent text on the target device.

## Sources for time-sensitive Android policy

- [Google Play target API level requirement](https://developer.android.com/google/play/requirements/target-sdk) — current page states API 36 minimum for new apps and updates beginning August 31, 2026.
- [Android 17 SDK setup](https://developer.android.com/about/versions/17/setup-sdk) — current setup page describes API 37 preview SDK configuration.

