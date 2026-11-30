# SMA-Move — Final UI Completeness & Evaluation Readiness Review
**Review Date:** November 30, 2026  
**Review Type:** Read-Only Source Inspection  
**Target:** Android Application UI Completeness, Role Consistency & Live Evaluation Readiness  
**Protected Files (Untouched):** `PatientDashboardScreen.kt`, `CheckInConfirmationScreen.kt`, `WellbeingJournalSymptomScreen.kt`

---

## 1. Executive Summary

A focused, read-only UI completeness audit was conducted across the non-conflicting screens of the SMA-Move application. The design system, navigation graph, role-based workflows, and accessibility semantics were evaluated to verify that the application presents a coherent, robust, and dignified experience for live evaluation.

The overall interface is highly cohesive, adhering to **CalmCare** visual standards (organic rounded surfaces, Deep Ocean and Muted Sage palette, liquid glass elevations, fluid motion) and strict accessibility criteria (48dp+ touch targets, TalkBack headings and state descriptions, reduced-motion awareness).

---

## 2. Role-Based Experience Audit

### A. Authentication & Onboarding
- **Role Selection (`RoleSelectionScreen.kt`):** Clear 3-way triage (Patient, Caregiver, Clinician) with custom role cards, radio button semantics, and CalmCare glass surfaces.
- **Patient Sign-In (`PatientLoginScreen.kt`):** Complete validation, toggleable password visibility (48dp target), loading progress indicator, and link to registration.
- **Caregiver Sign-In (`FamilyLoginScreen.kt`):** Informative header, clear patient invitation hint callout, and registration path (`CaregiverRegistrationScreen.kt`).
- **Clinician Sign-In (`ProfessionalLoginScreen.kt`):** State medical council jurisdiction selector (DMC, MMC, TNMC, KMC, etc.), validation Toast feedback, and registration path (`ProfessionalRegistrationScreen.kt`).
- **Session Restoration (`SessionRestorationManager.kt`):** Auto-directs returning users to their authorized role dashboard via `GET /api/auth/me.php`.

### B. Role Dashboards
- **Patient Experience:** Clean daily care plan tasks, wellbeing check-in, MoveTrack exercise tracking, and medical document tracker.
- **Caregiver Experience (`CaregiverDashboardScreen.kt`):** Authoritative companion dashboard distinguishing between **Approved** (displays adherence progress ring and emergency contacts), **Pending** (displays "Awaiting Patient Approval" warning card), **Revoked** (displays re-connection guidance), and **Empty** (displays invitation code entry button).
- **Clinician Experience (`ProfessionalProfileScreen.kt`):** Practitioner workspace with verification status chip, HPR ID / council badge, consented patient roster, and sign-out control.

---

## 3. UI Completeness & Readiness Findings

| Finding ID | Screen & File Name | Severity | Exact Problem Description | Source vs. Runtime | Minimal Recommended Correction |
|---|---|---|---|---|---|
| **UI-01** | **Practitioner Workspace**<br>`ProfessionalProfileScreen.kt` | **Medium** | TopBar back button invokes `navController.popBackStack()`. If the user arrived via login where `popUpTo(ROLE_SELECTION) { inclusive = true }` cleared the stack, pressing Back has nothing to pop to and remains static. | Confirmed in Source | During live evaluation, instruct testers to use the explicit header "Sign Out" button to exit the practitioner workspace. (Or wire TopBar back to invoke `onSignOut` if backstack is empty). |
| **UI-02** | **Telehealth Video Join**<br>`AppointmentDetailsScreen.kt` | **Low** | If an appointment record lacks a valid `meeting_url` or if no external video app is installed, tapping the meeting link row cannot launch a video session. | Confirmed in Source | Ensure evaluation seed data has a valid test URL (e.g. `https://meet.google.com/test-room`), or demonstrate the local encounter details card. |
| **UI-03** | **Caregiver Invitation Accept**<br>`CaregiverInvitationAcceptScreen.kt` | **Medium** | Text field for entering the 16-character invitation code requires manual case typing unless auto-capitalization is enforced in `KeyboardOptions`. | Confirmed in Source | In demo, enter the code in lowercase/uppercase as generated, or ensure keyboard options set `capitalization = KeyboardCapitalization.Characters`. |
| **UI-04** | **Medical Records Pending Migration**<br>`MedicalRecordsScreen.kt` | **Medium** | If the MariaDB database has not yet executed Migration 017, opening Medical Records shows a "Backend Unavailable (HTTP 501)" card. | Confirmed in Source (Graceful fallback) | Execute Migration 016 & 017 prior to evaluation to display the complete document upload and listing experience. |
| **UI-05** | **MoveTrack Camera Permission Gate**<br>`MoveTrackLiveTrackingScreen.kt` | **High** | If camera permission is denied or revoked in device OS settings, opening tracking stops before launching the CameraX preview. | Confirmed in Source | Grant Android Camera permission to the app upon first launch before demonstrating live pose tracking. |

---

## 4. Visual Consistency & Accessibility Audit

1. **Touch Targets:**
   - AppLock numeric keypad buttons: **58dp** (exceeds 48dp minimum).
   - Bottom navigation destinations: **56dp**.
   - Button heights: **54dp** / `heightIn(min = 48.dp)`.
   - Text field trailing visibility icons: explicitly wrapped in `Modifier.size(48.dp)`.
2. **TalkBack & Semantics:**
   - Role cards utilize `Modifier.selectable(role = Role.RadioButton)`.
   - Care plan tasks declare explicit `stateDescription` ("Completed" vs. "Not completed").
   - Keypad buttons declare `semantics { contentDescription = "Digit X" }`.
   - Backspace declared with `contentDescription = "Delete last digit"`.
3. **Motion & Transitions:**
   - Custom transitions (`smaNavEnterTransition`, `smaNavExitTransition`) read `rememberSmaReducedMotion()`. If the evaluator has "Remove animations" enabled in Android accessibility settings, spatial slide transitions collapse to zero duration, eliminating motion discomfort.

---

## 5. Five Most Important Things to Verify During Live Evaluation

1. **Role Switching Flow:**  
   Verify that signing out from the Patient profile returns cleanly to the Role Selection screen, allowing immediate selection and login as a Caregiver or Healthcare Professional without state contamination.
2. **MoveTrack Camera & Informed Consent:**  
   Confirm that tapping "Start Live Movement Tracking" prompts the multi-step informed consent screen before activating the camera sensor, and verify that the on-device MediaPipe skeleton overlay tracks posture without lag.
3. **AppLock Biometric & PIN Gate:**  
   Background the application and bring it back to foreground; verify that `AppLockScreen` appears immediately, concealing all clinical data until authenticated via fingerprint or 4-digit PIN.
4. **Caregiver Authorization State:**  
   Verify that a linked caregiver displays patient care progress when approved, or displays the "Awaiting Patient Approval" warning card when pending authorization.
5. **Medical Records Metadata Registration:**  
   Verify that uploading a medical document via Storage Access Framework selects a PDF/JPEG, validates size, registers metadata, and automatically dismisses the bottom sheet upon confirmation.
