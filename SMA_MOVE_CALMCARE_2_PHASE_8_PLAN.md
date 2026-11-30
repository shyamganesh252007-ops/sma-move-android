# SMA-Move — CalmCare 2.0 Design System
## Phase 8 Plan: Final System Polish, Resilience Surfaces & Security Modals

**Document Version:** 1.0  
**Date:** 2026-11-24  
**Project:** SMA-Move Android (`com.smamove.android`)  
**Design System:** CalmCare 2.0 (Premium, Human-Centred Clinical Rehabilitation)  
**Status:** **PLANNING ONLY (Implementation Deferred Awaiting Approval)**

---

## 1. Phase 8 Objective

The objective of **Phase 8** is to complete the visual and tactile refinement of the SMA-Move application by addressing the final tier of system resilience screens, security boundaries, and modal dialogues that sit outside the primary daily dashboard flows. 

Building upon the successful completions of:
- **Phase 1 & 2:** Design tokens, shape scale, and Liquid Glass primitives
- **Phase 3:** Primary Dashboards (Patient, Caregiver, Professional)
- **Phase 4:** Translucent Navigation Dock & motion transitions
- **Phase 5:** Authentication, Onboarding, and Registration gateways
- **Phase 6:** MoveTrack privacy, camera guidance, and pose landmarks
- **Phase 7:** Role-specific deep workflows (Care Plans, Wellbeing Journal, Appointments, Medical Vault, CareCircle, Settings)

Phase 8 will eliminate all remaining legacy tokens (e.g. `WarmStoneBackground`, `SurfaceContainerHigh`), bring full Liquid Glass elevation to security overlays (App Lock, PIN dialogs), standardize system resilience and offline states, and ensure 100% WCAG AAA accessibility across every remaining corner of the Android application.

---

## 2. Exact Screens Proposed for Refinement

| Screen / Component | File Location | Rationale & Proposed Refinement |
|---|---|---|
| **System Resilience & State Showcase** | `app/src/main/java/com/smamove/android/feature/system/SystemStatesScreen.kt` | Currently relies on legacy hardcoded tokens (`WarmStoneBackground`, `SurfaceContainerHigh`). Refine into an authoritative CalmCare 2.0 resilience showcase demonstrating genuine empty, error, offline, and sync-retry states with `CalmGlassSurface` and `MaterialTheme.colorScheme`. |
| **Authoritative App Lock Screen** | `app/src/main/java/com/smamove/android/ui/components/AppLockScreen.kt` | The Keystore AES-256 / biometric privacy guard that shields patient health records. Refine the numeric PIN keypad into 48dp tactile circular targets, elevate the lock header with translucent glass, and provide high-contrast keypad visibility and TalkBack feedback. |
| **Role Selection Entry Gateway** | `app/src/main/java/com/smamove/android/feature/roleselection/RoleSelectionScreen.kt` | The foundational entry point for first-time users. Refine the three role selection cards (Patient, Family Caregiver, Healthcare Professional) using `CalmGlassSurface`, distinctive CalmCare 2.0 iconography, and generous touch targets. |
| **Caregiver Identity Verification Screen** | `app/src/main/java/com/smamove/android/feature/auth/CaregiverVerificationScreen.kt` | Harmonize identity verification instructions and PIN/SMS entry targets to match the calm, reassuring CalmCare 2.0 visual language. |
| **MoveTrack Session Summary Consolidation** | `app/src/main/java/com/smamove/android/feature/movetrack/MoveTrackSessionSummaryScreen.kt` | Unify session metrics (stability, duration, symmetry) onto opaque clinical cards with translucent glass progress rings, ensuring identical visual treatment between live sessions and historical summaries. |
| **Security & Modal Dialogues** | `app/src/main/java/com/smamove/android/ui/components/PinManagementDialog.kt` | Refine PIN creation, verification, and reset modal dialogs with `CalmShapes.CardSubtle`, 48dp keypad inputs, and clear password visibility transitions. |

---

## 3. Existing Screens to Remain Untouched (Completed in Phases 1–7)

To avoid regressions or duplicated effort, the following completed screens will remain **strictly untouched** during Phase 8:

1. **Primary Dashboards (Phase 3):**
   - `PatientDashboardScreen.kt`
   - `CaregiverDashboardScreen.kt`
   - `ProfessionalProfileScreen.kt`
2. **Navigation & Floating Dock (Phase 4):**
   - `AppNavigation.kt`
   - Bottom navigation bars and tab transitions
3. **Authentication & Registration (Phase 5):**
   - `PatientLoginScreen.kt`, `FamilyLoginScreen.kt`, `ProfessionalLoginScreen.kt`
   - `PatientRegistrationScreen.kt`, `CaregiverRegistrationScreen.kt`, `ProfessionalRegistrationScreen.kt`
4. **MoveTrack Camera & Pose Detection (Phase 6):**
   - `MoveTrackConsentScreen.kt`, `MoveTrackConsentOptionsScreen.kt`, `MoveTrackDetailedConsentScreen.kt`
   - `MoveTrackPrivacySettingsScreen.kt`, `MoveTrackSessionInfoScreen.kt`
   - `MoveTrackLiveTrackingScreen.kt`, `CameraXManager.kt`, `MediaPipePoseDetector.kt`
5. **Patient Deep Workflows (Phase 7):**
   - `CarePlanScreen.kt`, `CareTaskDetailsScreen.kt`, `DailyCarePlanDetailsScreen.kt`
   - `WellbeingJournalScreen.kt`, `WellbeingJournalSymptomScreen.kt`, `CheckInConfirmationScreen.kt`
   - `AppointmentDetailsScreen.kt`, `MedicalRecordsScreen.kt`
   - `ProfileSettingsScreen.kt`, `AccountSecuritySettingsScreen.kt`, `NotificationPreferencesScreen.kt`
   - `AccessibilitySettingsScreen.kt`, `LiveContrastPreviewScreen.kt`
6. **CareCircle Governance (Phase 7):**
   - `ManageConnectedCaregiversScreen.kt`, `InviteCaregiverScreen.kt`
   - `CaregiverInvitationAcceptScreen.kt`, `ReviewInvitationScreen.kt`, `SharedCareUpdatesScreen.kt`

---

## 4. Visual Consistency & Design Token Alignment

All Phase 8 refinements will strictly adhere to the established CalmCare 2.0 palette and component geometry:

```
Deep Ocean (#315C65)      --> Primary Clinical Actions, Headers, Active Indicators
Muted Sage (#8FAFA5)      --> Secondary Elements, Supporting Chips, Success Accents
Warm Ivory (#F7F6F1)      --> Base Canvas Background (Light Theme)
Soft Mist (#E8F0EF)       --> Subtle Grouping Containers, Card Backgrounds
Slate Ink (#293A40)       --> High-Legibility Primary Typography
Gentle Blue (#B9D4DF)     --> Restrained Focus Rings & Telemetry Highlights
```

### Visual Standards to Enforce:
1. **Liquid Glass Surfaces (`CalmGlassSurface`):**
   - Applied selectively to top action headers, key security status indicators, and modal banners.
   - Glass opacity calibrated between 0.70 and 0.85 with subtle border highlighting (`0.5.dp` stroke at 12% alpha).
2. **Opaque Cards for Clinical Data:**
   - All vital metrics, PIN digits, and authentication inputs sit on solid, high-legibility surfaces (`MaterialTheme.colorScheme.surface`).
3. **Card Geometry & Spacing:**
   - Standardized on `CalmShapes.Card` (20dp corner radius) for primary containers and `CalmShapes.CardSubtle` (14dp corner radius) for inner items.
   - Vertical spacing maintained at 12dp to 16dp increments.

---

## 5. Accessibility & Inclusivity Improvements

Phase 8 will guarantee uncompromising accessibility for individuals with spinal muscular atrophy, motor tremors, or low vision:

1. **48dp Minimum Touch Targets:**
   - Every keypad button on `AppLockScreen` and `PinManagementDialog` will measure at least $56\text{dp} \times 56\text{dp}$ with generous touch padding.
   - Radio buttons and selection rows will provide full-width clickable bounding boxes.
2. **TalkBack & Screen-Reader Semantics:**
   - Keypad numbers will announce their digit and purpose without exposing PIN contents.
   - State descriptions will explicitly announce `"Locked"`, `"Lockout active"`, `"Selected"`, and error states.
   - Announcements wired to `AccessibilityAnnouncer.announce()` for unlock success and failed attempts.
3. **Reduced Motion & High Contrast:**
   - Keypad press animations and dialog transitions will respect `rememberSmaReducedMotion()`, instantly snapping when reduced motion is preferred.
   - High-contrast mode will replace soft pastel backgrounds with solid dark surfaces (7.5:1+ contrast ratio against text).

---

## 6. Reusable Components to Leverage

No duplicate UI primitives will be created. Phase 8 will reuse:
- `CalmGlassSurface` (`ui/components/CalmGlassSurface.kt`)
- `CalmCard` (`ui/components/CalmCard.kt`)
- `SmaPrimaryButton`, `SmaSecondaryButton`, `SmaOutlinedButton` (`ui/components/SmaButtons.kt`)
- `SmaStatusChip` (`ui/components/SmaStatusChip.kt`)
- `SmaInfoCallout` (`ui/components/SmaCallouts.kt`)
- `SmaTopAppBar` (`ui/components/SmaTopAppBar.kt`)
- `SmaSyncStatusIndicator` (`ui/components/SmaSyncStatusIndicator.kt`)

---

## 7. Exact Expected Files to be Modified in Phase 8

1. `app/src/main/java/com/smamove/android/feature/system/SystemStatesScreen.kt`
2. `app/src/main/java/com/smamove/android/ui/components/AppLockScreen.kt`
3. `app/src/main/java/com/smamove/android/feature/roleselection/RoleSelectionScreen.kt`
4. `app/src/main/java/com/smamove/android/feature/auth/CaregiverVerificationScreen.kt`
5. `app/src/main/java/com/smamove/android/feature/movetrack/MoveTrackSessionSummaryScreen.kt`
6. `app/src/main/java/com/smamove/android/ui/components/PinManagementDialog.kt`

---

## 8. Risks, Boundaries & Dependencies

- **Strict UI-Only Scope:**
  - Zero modifications to PHP backend files.
  - Zero database schema changes or migrations.
  - Zero new API endpoints.
- **Preservation of Core Logic:**
  - Existing `AppLockSecurityManager`, Android Keystore cryptographic salts, PBKDF2 hash verification, and biometric prompt callbacks must remain completely unmodified.
  - All navigation routes, arguments, and back-stack behaviors must be strictly preserved.
- **Data Integrity:**
  - No simulated loading states, synthetic data, or fake synchronization indicators will be introduced.

---

## 9. Status & Next Steps

This planning document is complete. In adherence to strict execution directives:
- **No Phase 8 implementation code has been written.**
- **No builds, tests, or device commands were run.**
- **Awaiting user review and explicit approval before starting Phase 8 implementation.**
