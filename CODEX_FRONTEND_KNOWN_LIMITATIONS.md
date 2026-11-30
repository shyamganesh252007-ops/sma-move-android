# Frontend Known Limitations

**As of:** 2026-11-30

## Must address before submission

- In `PatientDashboardScreen.kt`, the avatar fallback hardcodes patient ID `621` and name `shyam`. Remove the sample identity fallback or provide only the authenticated patient's real identity. Check for any cached avatar cross-account behavior after role/account changes.
- In `CheckInConfirmationScreen.kt`, missing `latestEntry` currently produces default energy, comfort, fatigue, and timestamp values. Do not show these as the user's saved reflection; render a neutral unavailable state or only values from the confirmed saved entry.
- In `WellbeingJournalSymptomScreen.kt`, verify that `JournalUiState.Error` is visible and user-entered observations remain intact after a save failure. The inspected screen showed an in-progress state, but no visible error branch.

These screens were already dirty in the shared worktree and were intentionally not edited by this task.

## Existing useful interactions observed

- Dashboard offers task, journal, medical-record, MoveTrack, appointment, profile, and accessibility shortcuts, with backend-driven progress and retryable dashboard states.
- Care Plan offers progress visibility, category filtering, filtered-empty messaging, TalkBack completion announcements, checkbox semantics, and a short Undo action after completion.
- Wellbeing Journal offers input selection semantics, a visible save error on the main journal screen, a history empty state, and delete confirmation.

No duplicate implementation of those existing interactions was added.

## Work intentionally left untouched

- No changes to dashboard/care plan/journal screens or ViewModels because the files were already modified.
- No changes to `AppNavigation.kt`, routes, shared components, themes, API clients, DTOs, repositories, or backend contracts.
- No new dependencies and no clinical advice, diagnosis, scoring, medication guidance, or treatment recommendations.

## Manual review after concurrent work settles

1. Apply the identity and confirmation-summary fixes in the active screen files without losing the other agent's changes.
2. Confirm the symptom save error is rendered and the form remains recoverable after failure.
3. On the OnePlus Nord 5, inspect small/large fonts, TalkBack labels/selected states, tap targets, progress feedback, retry, empty states, and check-in confirmation after process recreation.
4. Then run the user-owned build and test/device checks. No compilation or runtime success is claimed here.

