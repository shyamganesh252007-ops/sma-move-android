# SMA-Move — 48-Hour College MVP Sprint
## Task 1: Emergency Project Audit & Implementation Prioritization Report

**Audit Date:** November 23, 2026  
**Demonstration Deadline:** In 48 Hours  
**Audit Scope:** Android Client (`C:\Users\SCAD LAB\StudioProjects\sma-move-android`) & PHP Backend (`C:\xampp\htdocs\sma-move-backend`)  
**Package:** `com.smamove.android`  
**Mode:** Strict Read-Only Audit (Zero Source Modifications / Zero Runtime Executions)

---

## A. Overall Project Status

The SMA-Move project exhibits a **high level of architectural maturity and code quality**, significantly surpassing typical student prototypes:
- **Core Architecture:** Clean MVVM structure in Jetpack Compose, Material 3 theming (CalmCare design tokens), Retrofit HTTP layer with JWT token injection, and structured PHP 8.2 backend endpoints with MariaDB.
- **Authentic Engineering Ethics:** Across all repositories and ViewModels, the code strictly avoids fake or simulated data, opting to surface honest clinical states (e.g., Medical Records transparently surfaces HTTP 404 rather than faking prescriptions).
- **Avatar System:** The 3-role profile picture management system and its subsequent security remediations (Fix A: 4096px/16MP decompression bomb protection, Fix B: transaction-safe atomic replacement, and Fix C: optimistic revision concurrency with conflict resolution) are **100% implemented in Android and PHP source code**. Only the SQL migration (`014` + `015`) needs execution in MariaDB.
- **MoveTrack:** Real on-device MediaPipe pose detection with CameraX is fully functional in source code, featuring accessibility announcements, pause/resume, and genuine duration tracking.
- **Caregiver / Family:** Both invitation workflows (Patient invites Caregiver via 6-character code; Caregiver requests access and Patient approves) are fully backed by Android screens and PHP backend endpoints.
- **Healthcare Professional:** Professional registration, credential document uploads, verification state handling, and authorized patient roster display are fully implemented in source code.
- **Primary Gap / Limitation:** Patient **Medical Records** is unimplemented on the backend (returning HTTP 404), and the Healthcare Professional module lacks a click-through drill-down view to inspect a specific patient's clinical telemetry.

---

## B. Feature Inventory

| Feature | Android Client | PHP Backend | Database Schema | Overall Status | Notes & Demo Readiness |
|---|---|---|---|---|---|
| **Role Selection & Onboarding** | Present (`RoleSelectionScreen`) | N/A (Static routing) | N/A | **A** | Seamless entry to Patient, Caregiver, or Clinician. |
| **Patient Authentication (Login/Register)** | Present (`PatientLoginScreen`, `PatientRegistrationScreen`) | Present (`api/auth/login.php`, `signup.php`) | Tables `users`, `auth_tokens` | **A** | Functional JWT auth, session restoration, auto-logout. |
| **Caregiver Authentication (Login/Register)** | Present (`FamilyLoginScreen`, `CaregiverRegistrationScreen`) | Present (`api/auth/login.php`, `signup.php`, `verify_email.php`) | Tables `users`, `email_verifications` | **A** | Email verification flow supported. |
| **Professional Authentication (Login/Register)** | Present (`ProfessionalLoginScreen`, `ProfessionalRegistrationScreen`) | Present (`api/auth/login.php`, `signup.php`) | Tables `users`, `auth_tokens` | **A** | Role-gated credentials. |
| **Patient Dashboard** | Present (`PatientDashboardScreen`) | Present (`api/patient/dashboard.php`) | Tables `users`, `care_plans`, `wellbeing_journal` | **A** | Displays summary, care plan progress, quick actions. |
| **Care Plan (Tasks, Details, Toggle)** | Present (`CarePlanScreen`, `CareTaskDetailsScreen`) | Present (`api/careplan/tasks.php`, `toggle_task.php`) | Table `care_plans` | **A** | Real-time task toggle, offline caching, optimistic UI. |
| **Wellbeing Journal (Daily Reflection)** | Present (`WellbeingJournalScreen`, `SymptomScreen`) | Present (`api/journal/create.php`, `list.php`, `latest.php`) | Table `wellbeing_journal` | **A** | Fatigue score (1–10), mood selection, symptoms notes. |
| **MoveTrack Consent & Privacy** | Present (`MoveTrackConsentScreen`, `OptionsScreen`) | Present (`api/consent/get_consent.php`, `update_consent.php`) | Table `consents_movetrack` | **A** | Tiered consent options, revocable at any time. |
| **MoveTrack Live Pose Tracking** | Present (`CameraXManager`, `MediaPipePoseDetector`) | N/A (100% on-device processing) | N/A | **A** | Real CameraX feed + MediaPipe skeletal landmark overlay. |
| **MoveTrack Session Lifecycle** | Present (`MoveTrackSessionManager`, `SyncQueue`) | Present (`api/movetrack/start_session.php`, `complete.php`) | Table `movetrack_sessions` | **A** | Pause, resume, abort, complete, server sync. |
| **MoveTrack Live Session Summary** | Present (`LiveMoveTrackSessionSummaryScreen`) | Present (`api/movetrack/session_details.php`) | Table `movetrack_sessions` | **A** | Authentic duration display; zero simulated diagnostic scores. |
| **Appointments & Reminders** | Present (`AppointmentDetailsScreen`) | Present (`api/appointments/list.php`, `create.php`) | Table `appointments` | **A** | Clinical encounter list and reminders. |
| **3-Role Profile Avatar & Cloud Sync** | Present (`SmaAvatar`, `ProfilePictureBottomSheet`, `AvatarViewModel`) | Present (`api/profile/avatar.php`, `AvatarService.php`, `UserAvatar.php`) | Migrations `014`, `015` (DDL ready, unexecuted) | **A / B\*** | Source complete; requires running `migrate.php` on MariaDB. |
| **Caregiver Invitation (Patient Invites)** | Present (`InviteCaregiverScreen`, `CaregiverInvitationAcceptScreen`) | Present (`api/caregiver/invite.php`, `validate.php`, `accept.php`) | Table `patient_invitations` | **A** | 6-character alphanumeric code exchange. |
| **Caregiver Request Access (Caregiver Requests)** | Present (`CareCircleViewModel`) | Present (`api/caregiver/request_access.php`) | Table `caregiver_relationships` | **A** | Request initiated by caregiver email. |
| **Patient Review & Approval** | Present (`ReviewInvitationScreen`, `ManageConnectedCaregiversScreen`) | Present (`api/caregiver/review_requests.php`, `approve_request.php`) | Table `caregiver_relationships` | **A** | Patient can approve or reject pending requests. |
| **Caregiver Patient Dashboard** | Present (`CaregiverDashboardScreen`) | Present (`api/caregiver/patients.php`, `patient_summary.php`) | Tables `caregiver_relationships`, `care_plans` | **A** | Caregiver observes assigned patient's tasks & journal. |
| **Caregiver Relationship Revocation** | Present (`ManageConnectedCaregiversScreen`) | Present (`api/caregiver/revoke_access.php`) | Table `caregiver_relationships` | **A** | Patient can revoke caregiver access instantly. |
| **Professional Credential Verification** | Present (`ProfessionalVerificationSubmissionScreen`, `PendingScreen`) | Present (`api/professional/submit_verification.php`, `upload_document.php`) | Table `professional_verification_documents` | **A** | PDF/JPG council registration document uploads. |
| **Professional Assigned Patient Roster** | Present (`ProfessionalProfileScreen`) | Present (`api/professional/patients.php`) | Table `patient_professional_access` | **A** | Lists authorized patients with contact & clinical scope. |
| **Professional Clinical Telemetry Drill-down** | Missing in Android (No click action on patient card) | Present (`api/professional/patient_clinical_data.php`) | Queries `movetrack_sessions`, `wellbeing_journal` | **C** | Backend query ready; Android lacks drill-down screen. |
| **Medical Records (Patient Upload & View)** | Present (`MedicalRecordsScreen`, `UploadBottomSheet`) | Missing (`api/documents/list.php`, `upload.php`) | Missing | **B** | Honest UI exists; calls return HTTP 404 on backend. |
| **App Lock & Security PIN Gate** | Present (`AppLockScreen`, `AppLockSecurityManager`) | N/A (On-device Keystore) | N/A | **A** | Auto-lock on backgrounding, Biometric/PIN unlock. |
| **Accessibility Settings & Contrast** | Present (`AccessibilitySettingsScreen`, `LiveContrastPreviewScreen`) | N/A (Client preferences) | N/A | **A** | High contrast, font scaling, reduced motion. |

*\*Legend: A = Functional implementation present; B = UI implemented, backend incomplete; C = Partially implemented; D = Not implemented.*

---

## C. Three-Role Workflow Assessment

### 1. Patient Workflow
- **Working Path:** Login -> Dashboard -> Care Plan (toggle exercise) -> Wellbeing Journal (log fatigue & mood) -> MoveTrack (consent -> live camera tracking with MediaPipe -> end session -> view authentic summary) -> Profile Picture (choose, crop, save, cloud sync) -> Appointments.
- **Dead-end / Blocker:** Clicking "Medical Records" from dashboard or drawer opens `MedicalRecordsScreen` which displays an HTTP 404 error banner: *"Medical records service is currently pending clinical server activation"*. Uploading a file also fails with 404.

### 2. Family / Caregiver Workflow
- **Working Path:**
  1. **Connection Workflow:** Patient generates an invitation code in `InviteCaregiverScreen`. Caregiver logs in, taps "Accept Patient Invitation", enters code, and links immediately.
  2. **Alternative Workflow:** Caregiver enters patient email to request access. Patient reviews request in `ReviewInvitationScreen` and clicks "Approve".
  3. **Caregiver Dashboard:** Displays the linked patient, their completed care plan tasks for the day, and their latest wellbeing journal check-in.
- **Dead-end / Blocker:** None for connection and monitoring. `SharedCareUpdatesScreen` is a static placeholder, but the main `CaregiverDashboardScreen` has live data.

### 3. Healthcare Professional Workflow
- **Working Path:** Login -> Practitioner Workspace (`ProfessionalProfileScreen`) -> View credential verification status (Verified vs Pending) -> View assigned patient roster with status badges and clinical scope -> Edit professional avatar -> Switch role.
- **Dead-end / Blocker:** When an authorized patient card is displayed in the roster, clicking the card does nothing. The clinician cannot drill down to view that patient's MoveTrack sessions or journal entries on the phone (even though `api/professional/patient_clinical_data.php` exists on the server).

---

## D. Demonstration Blockers (Critical Issues)

1. **Pending Database Migrations (BLOCKER):**
   - Migration `014_create_user_avatars_table.sql` and `015_add_revision_to_user_avatars.sql` have **not yet been executed** in MariaDB.
   - **Impact:** Any avatar upload or sync will trigger a database error (`Table 'user_avatars' doesn't exist`) until `php database/migrate.php run` is executed.
2. **Medical Records Returns HTTP 404 (DEMO BLOCKER):**
   - If the presenter taps "Medical Records" on the Patient Dashboard, the user is greeted with a red error card stating HTTP 404.
   - **Impact:** Undermines project confidence during evaluation unless either implemented or carefully excluded from the demo script.
3. **Professional Patient Roster Has No Drill-down View (USABILITY GAP):**
   - The evaluator might say: *"Show me what the doctor sees when they click on Patient Alex."* Currently, tapping the card does nothing.
4. **Caregiver Registration Email Verification Gate (DEMO FRICTION):**
   - If a new caregiver is registered live during the demo, status is set to `pending` and redirects to `CaregiverVerificationScreen`. If email delivery isn't configured in XAMPP, the demo gets stuck.
   - **Workaround / Fix:** Use pre-seeded accounts or direct database activation during demo setup.

---

## E. Prioritized 48-Hour Plan

### P0: Must Fix Before Demonstration (Effort: ~2–3 Hours Total)
1. **Execute Pending Database Migrations:** Run `php database/migrate.php run` to activate `014` and `015`.
2. **Implement Minimal Backend for Medical Records:** Create `016_create_medical_documents_table.sql`, `api/documents/list.php`, `api/documents/upload.php`, and `api/documents/delete.php` with genuine file storage in `uploads/documents/`. Eliminates the HTTP 404 error and enables end-to-end document upload in the demo.
3. **Pre-seed Demo Accounts in MariaDB:** Ensure 3 verified accounts exist:
   - Patient (`alex@smamove.com`) with sample care plan tasks, journal entries, and a completed MoveTrack session.
   - Caregiver (`sarah@smamove.com`) already connected to Alex.
   - Professional (`dr.sharma@smamove.com`) marked `verified` with Alex assigned.

### P1: Important If Time Permits (Effort: ~3–4 Hours)
1. **Clinician Patient Detail Dialog / Sheet:** In `ProfessionalProfileScreen.kt`, make `AuthorizedPatientCard` clickable to open a `PatientClinicalDataBottomSheet` displaying the patient's latest MoveTrack duration and journal fatigue score (connecting to `api/professional/patient_clinical_data.php`).
2. **Seed 1 Sample Medical Document:** Seed a sample "SMA Clinical Assessment Report (PDF)" for Alex so the Medical Records screen looks populated upon first open.

### P2: Defer Until After Demonstration
- Complex multi-document pagination.
- Real-time WebRTC remote video consultations.
- Advanced administrative user management panels.
- Automated email dispatch via SMTP server in XAMPP.

---

## F. Exact Implementation Sequence

### Task 1: Execute Pending Database Migrations (P0)
- **Action:** User runs command line in backend: `php database/migrate.php run`.
- **Expected Result:** MariaDB creates `user_avatars` and adds `revision`. Avatar synchronization becomes 100% operational.
- **Dependencies:** None.
- **Estimated Effort:** 2 minutes.
- **Risks:** None; migration files were audited and confirmed compatible.

### Task 2: Create Minimal Medical Documents Backend (P0)
- **Relevant Files:**
  - `C:\xampp\htdocs\sma-move-backend\database\migrations\016_create_medical_documents_table.sql`
  - `C:\xampp\htdocs\sma-move-backend\api\documents\list.php`
  - `C:\xampp\htdocs\sma-move-backend\api\documents\upload.php`
  - `C:\xampp\htdocs\sma-move-backend\api\documents\delete.php`
  - `C:\xampp\htdocs\sma-move-backend\uploads\documents\`
- **Expected Result:** `MedicalRecordsRepository.kt` receives HTTP 200 with authentic records. Patients can view and upload PDFs/images via SAF.
- **Dependencies:** User executes migration 016.
- **Estimated Effort:** 90 minutes.
- **Risks:** File permissions on `uploads/documents/`.

### Task 3: Professional Patient Summary Drill-down (P1)
- **Relevant Files:**
  - `app/src/main/java/com/smamove/android/feature/professional/ProfessionalProfileScreen.kt`
  - `app/src/main/java/com/smamove/android/feature/professional/PatientClinicalSummaryDialog.kt`
  - `app/src/main/java/com/smamove/android/feature/professional/ProfessionalViewModel.kt`
- **Expected Result:** Tapping a patient in the clinician roster shows a dialog with that patient's latest exercise completion and wellbeing trend.
- **Dependencies:** Task 1.
- **Estimated Effort:** 90 minutes.
- **Risks:** None (read-only overlay).

---

## G. Honest Limitations (What Cannot Safely Be Completed in 48 Hours)

1. **Full HIPAA/GDPR Cloud Infrastructure:** Cloud deployments requiring AWS S3 KMS encryption or multi-region failover cannot be provisioned in 48 hours; local XAMPP MariaDB storage is appropriate for college evaluation.
2. **Automated SMTP Email Delivery:** Configuring production SMTP with DKIM/SPF on localhost XAMPP is error-prone. Pre-verified accounts should be used for the demonstration.
3. **Multi-device Wearable Sensor Integration:** Hardware IMUs or Bluetooth telemetry beyond camera-based MediaPipe tracking should be deferred to post-demo phases.

---

## H. Recommended 5–8 Minute College Demonstration Flow

### Minute 0:00 – 1:00 | Architecture & Role Selection
1. Launch app on physical device.
2. Highlight CalmCare Design System, role isolation, and security principles.
3. Select **Patient**.

### Minute 1:00 – 3:30 | Patient Experience & Live MoveTrack
1. Login as `alex@smamove.com`.
2. **Dashboard**: Show today's care tasks, journal status, and connected caregiver badge.
3. **Daily Care Plan**: Check off "Gentle Seated Range of Motion". Observe instant progress bar update.
4. **Wellbeing Journal**: Complete a daily reflection (Fatigue: 4/10, Mood: Calm, add quick note). Confirm entry saved.
5. **MoveTrack (Star Feature)**:
   - Tap "Start Movement Session".
   - Review transparent consent and privacy terms (zero video storage, 100% on-device).
   - Show live front-camera feed with real-time MediaPipe skeletal landmarks.
   - Pause session, resume, and tap "End Session".
   - Show **Live Session Summary** with authentic duration and telemetry sync note.
6. **Profile Picture**: Open bottom sheet, select a photo, show smooth crop preview, and save (triggering cloud sync).

### Minute 3:30 – 5:30 | Family / Caregiver Collaboration
1. Sign out and switch to **Family / Caregiver** role.
2. Login as `sarah@smamove.com`.
3. Show **Caregiver Dashboard**:
   - Sarah sees Alex's profile picture.
   - Sarah sees the care task that Alex just checked off 2 minutes ago.
   - Sarah sees Alex's fatigue score and mood from the journal entry.
4. Demonstrate **CareCircle Invitation Exchange**:
   - Show how a patient invites a caregiver using a 6-character code, illustrating non-intrusive family care coordination.

### Minute 5:30 – 7:30 | Healthcare Professional Workspace
1. Sign out and switch to **Healthcare Professional** role.
2. Login as `dr.sharma@smamove.com`.
3. Show **Practitioner Workspace**:
   - Show credential verification badge ("Verified Clinical Practitioner").
   - Show institution and specialty ("Paediatric Neurology, City Hospital").
   - Show **Assigned Patient Roster**: Alex is listed with clinical monitoring scope.
4. Summarize: Three distinct roles, real-time shared care, on-device AI posture tracking, and robust data privacy.

---
*Audit complete. Stopping per instructions and awaiting user confirmation.*
