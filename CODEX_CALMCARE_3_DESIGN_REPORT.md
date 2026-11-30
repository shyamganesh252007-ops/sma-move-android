# CalmCare 3.0 Design Review

**Review date:** 2026-11-30  
**Scope:** Static source review and targeted Compose motion polish for the CalmCare 3.0 UI mission. The shared worktree contains extensive uncommitted frontend changes; existing design and motion work was preserved. No build, tests, emulator, ADB, or device validation was performed.

## Implementation plan and conflict assessment

1. Inspect the three role login screens, current navigation graph, shared theme/components, motion system, patient and caregiver dashboards, and wellbeing journal.
2. Identify existing work before proposing duplicate UI.
3. Add small, screen-local motion improvements using existing utilities where inspected screens lacked the entrance treatment.
4. Leave shared architecture files and the recently modified professional workspace untouched.

The review found that the branch already contains the core CalmCare 3.0 design system and navigation/motion infrastructure. This pass added screen-level use of those existing utilities to the three role login screens, caregiver dashboard, and main wellbeing journal. `AppNavigation.kt`, theme, shared components, backend, and recently modified professional workspace were not changed.

## Source inspected

- `app/src/main/java/com/smamove/android/feature/auth/PatientLoginScreen.kt`
- `app/src/main/java/com/smamove/android/feature/auth/FamilyLoginScreen.kt`
- `app/src/main/java/com/smamove/android/feature/auth/ProfessionalLoginScreen.kt`
- `app/src/main/java/com/smamove/android/navigation/AppNavigation.kt`
- `app/src/main/java/com/smamove/android/navigation/Routes.kt`
- `app/src/main/java/com/smamove/android/ui/animations/SmaMotion.kt`
- `app/src/main/java/com/smamove/android/ui/components/SmaAnimatedCard.kt`
- `app/src/main/java/com/smamove/android/ui/components/SmaUiComponents.kt`
- `app/src/main/java/com/smamove/android/ui/theme/Color.kt`
- `app/src/main/java/com/smamove/android/ui/theme/Theme.kt`
- `app/src/main/java/com/smamove/android/feature/patient/PatientDashboardScreen.kt`
- `app/src/main/java/com/smamove/android/feature/patient/PatientDashboardViewModel.kt`
- `app/src/main/java/com/smamove/android/feature/caregiver/CaregiverDashboardScreen.kt`
- `app/src/main/java/com/smamove/android/feature/professional/ProfessionalProfileScreen.kt`
- `app/src/main/java/com/smamove/android/feature/journal/WellbeingJournalScreen.kt`
- `app/src/main/java/com/smamove/android/feature/journal/WellbeingJournalSymptomScreen.kt`
- `app/src/main/java/com/smamove/android/feature/journal/CheckInConfirmationScreen.kt`

## Existing CalmCare 3.0 groundwork found

The source already implements much of the requested visual and motion language:

- The core palette includes the requested Deep Ocean, Muted Sage, Warm Ivory, Soft Mist, Slate Ink, and Gentle Blue values, plus semantic colors and light/dark/high-contrast schemes.
- `CalmGlassSurface`, branded buttons, consistent control shapes, and glass tokens are already present in shared UI.
- The central motion system defines short durations, fades/slides, tab crossfades, expansion/collapse transitions, and reduced-motion handling that checks both the app preference and system animator scale.
- `AppNavigation.kt` wires root enter/exit and pop transitions and uses gentler crossfades for peer tabs.
- Patient, caregiver, and professional sign-in screens use role-specific copy, glass header surfaces, branded fields, password show/hide controls, loading/error states, and registration links where present.
- Patient dashboard already has quick actions, progress, appointment preview, and loading/error/empty states. Caregiver dashboard uses real relationship/patient state and includes pending/revoked and no-linked-patient states.
- The professional area is represented by a profile/workspace with verification status and authorized-patient information; source inventory did not show a distinct `ProfessionalDashboardScreen` composable.
- The journal already includes selectable reflection controls, local-history display, save/error/empty states, and non-diagnostic privacy copy.
- Several areas use 48 dp actions, semantic headings, role/selected/state descriptions, and reduced-motion-aware animations.

## Improvements implemented in this pass

1. All three role login screens now use `SmaAnimatedCard` for a restrained fade/slide entrance and a crossfade for password visibility. The icon transition duration comes from existing reduced-motion-aware `rememberSmaDuration`.
2. Caregiver dashboard and main wellbeing journal now use the existing `SmaAnimatedCard` entrance treatment, matching the patient dashboard's existing entrance motion.
3. Existing global route/tab transitions, CalmCare palette and glass surfaces, screen copy, form state, authentication callbacks, and journal interactions were retained.

## Remaining gaps and follow-up

1. Forgot-password is not connected in the inspected Android login/navigation routes. No inert link or new authentication behavior was added.
2. The professional destination is a profile/workspace with verification and authorized-patient information rather than a distinct dashboard. Its recently modified screen was left untouched.
3. The patient login screen stores password state with `rememberSaveable`; review separately whether it should survive process recreation.
4. Dashboard avatar identity, check-in value fallbacks, and symptom-save error feedback are already corrected in the current source from the separate patient-workflow fix; they were not changed by this motion pass.

## Scope and files changed

This pass changed five screen files: `PatientLoginScreen.kt`, `FamilyLoginScreen.kt`, `ProfessionalLoginScreen.kt`, `CaregiverDashboardScreen.kt`, and `WellbeingJournalScreen.kt`. It reused existing motion utilities and did not change navigation contracts, authentication behavior, repositories, APIs, data state, theme, or shared components. The three CalmCare reports were updated to document the implementation.

## Current motion inventory

- Root route changes: reduced-motion-aware fade/slide entrance, fade exit, and reverse-pop transitions.
- Peer tabs: short crossfade transitions.
- Cards: shared entrance composable with reduced-motion path.
- Buttons and navigation: press scaling and selection/icon color/position animation utilities exist.
- Care plan progress and task completion: animated progress, completion feedback, and undo already exist.
- Login forms: existing show/hide password, loading indicator, and error feedback remain; this pass adds screen entrance and password-icon crossfade motion.

## Integration risks

- The worktree remains heavily modified by prior work; this pass avoided shared files and the recently edited professional workspace. Review combined diffs before integration.
- No runtime validation was possible, so screen size, font scaling, contrast, TalkBack traversal, keyboard/IME layout, route transitions, and animation performance remain unverified.
- Preserve the current route contracts and role-specific authentication callbacks when the active edits are reviewed.

