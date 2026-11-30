# CalmCare 3.0 Known Limitations

**As of:** 2026-11-30

## Remaining product and UI limitations

- The Android login/navigation flow inspected does not expose password recovery. No placeholder link or new authentication flow was introduced.
- The professional landing destination is a profile/workspace with verification and authorized-patient information rather than a distinct professional dashboard. Its recently edited screen was left untouched.
- Patient login currently uses `rememberSaveable` for password state. Whether this should persist across process recreation needs a separate privacy review.
- This pass adds screen-level entrance motion and password-icon crossfades, but not staggered field-by-field entrance or decorative background animation. The existing design already includes role-specific login layouts, glass surfaces, shared loading/error handling, and global navigation transitions.

## Shared-worktree and integration notes

- The repository contains extensive existing uncommitted changes. The implementation here reuses current shared motion primitives and avoids modifying shared components, navigation, theme, authentication/data layers, and the recently modified professional workspace.
- Review the combined diff before integration to confirm the concurrent UI work remains compatible.
- The current source includes separate patient workflow fixes for neutral avatar fallback, saved-entry-only check-in values, and visible symptom-save failure/retry feedback. Those fixes are not part of this CalmCare motion pass.

## Runtime verification not performed

No Gradle build, tests, ADB, emulator, or device operations were run, as requested. Font scaling, TalkBack traversal, contrast, IME layout, actual reduced-motion behavior, and transition smoothness remain unverified at runtime.
