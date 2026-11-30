# CalmCare 3.0 File Changelog

**Review date:** 2026-11-30

## Android source files changed in this pass

- `app/src/main/java/com/smamove/android/feature/auth/PatientLoginScreen.kt` — wrapped the login content in the existing reduced-motion-aware `SmaAnimatedCard`; crossfades the password visibility icon using the shared short duration utility.
- `app/src/main/java/com/smamove/android/feature/auth/FamilyLoginScreen.kt` — same restrained entrance and password-icon crossfade.
- `app/src/main/java/com/smamove/android/feature/auth/ProfessionalLoginScreen.kt` — same restrained entrance and password-icon crossfade.
- `app/src/main/java/com/smamove/android/feature/caregiver/CaregiverDashboardScreen.kt` — added the shared entrance treatment to dashboard content.
- `app/src/main/java/com/smamove/android/feature/journal/WellbeingJournalScreen.kt` — added the shared entrance treatment to journal content.

These files already contained substantial shared-worktree changes. Only the motion usage described above was added in this pass; prior UI, navigation, and data behavior was retained.

## Existing CalmCare implementation retained

- Three role login layouts, role-specific copy, fields, validation/loading/error presentation, and supported registration routes.
- CalmCare palette, glass components, and shared motion/reduced-motion utilities.
- Global navigation enter/exit/pop and peer-tab transitions in `AppNavigation.kt`.
- Patient/caregiver dashboard and journal state-driven content.
- Patient privacy and save-failure fixes in the current source; they were part of the separate patient workflow task, not this motion pass.

## Deliberately unchanged

- `AppNavigation.kt`, `Routes.kt`, theme, shared components, and shared motion utilities.
- Professional workspace, which had a more recent edit in the shared worktree.
- Authentication requests, validation rules, routes, repositories, APIs, backend, database, and MoveTrack camera/pose logic.

## Validation

Source changes were reviewed and `git diff --check` was used on the five touched source paths. No Gradle build, tests, emulator, ADB, or device validation was run. No compilation or runtime success is claimed.
