# SMA-Move Frontend Improvements

**Review date:** 2026-11-30  
**Scope:** Static inspection of patient dashboard, care plan, wellbeing journal/check-in, and accessibility patterns. No build, tests, ADB, emulator, or device operations were performed.

## Inspected screens and existing behavior

- `PatientDashboardScreen.kt`: dashboard has loading, retryable error, and empty states; daily progress; quick actions; a next-appointment card when backend data exists; task previews; wellbeing and appointment shortcuts; and TalkBack headings/labels for several controls.
- `CarePlanScreen.kt`: daily completion summary and animated progress, category filters, a filtered-empty state, task completion announcement, and an Undo snackbar. Task toggles have checkbox role/state semantics and 48 dp targets.
- `WellbeingJournalScreen.kt`: selectable reflection inputs, save-in-progress state, visible save-error banner, entry-history empty state, delete confirmation, and descriptions that entries are personal observations rather than clinical measurements or advice.
- `WellbeingJournalSymptomScreen.kt`: symptom observation inputs and a save-in-progress state; a save error state is not visibly rendered in the inspected screen.
- `CheckInConfirmationScreen.kt`: completion summary and navigation back to the dashboard or care plan.
- Related state models: `PatientDashboardViewModel.kt`, `CarePlanViewModel.kt`, and `JournalViewModel.kt`.

## Gaps found

1. **Dashboard can show an unrelated/fabricated avatar identity.** When the patient payload is absent, the dashboard passes `userId = 621` and `fullName = "shyam"` to `SmaAvatar`. This can render a wrong identity/photo and is misleading on the patient home screen. The fallback should omit the avatar or use the authenticated user's actual identity; it should never use a sample identity.
2. **Check-in confirmation invents fallback measurements.** If `latestEntry` is unavailable, the confirmation UI fills Energy with “Steady,” Physical Comfort with “Comfortable,” Fatigue with “Noticeable,” and time with “Just now.” It should show a neutral “Summary unavailable” state or only render values from the saved entry.
3. **Symptom check-in save failure visibility is unclear.** The screen disables the save action while saving but the inspected screen does not render `JournalUiState.Error`. Confirm the active implementation displays the error and preserves entered observations after a failed save.
4. **Care-plan empty state is already handled.** No new empty state was needed. Filtered empty state and completion feedback are present.
5. **Dashboard network states are already handled.** Loading, retryable error, and empty states are present. No additional fake-data shortcut should be added.

## Implementation decision

No frontend source files were changed. Every directly relevant patient screen inspected (`PatientDashboardScreen.kt`, `CarePlanScreen.kt`, `WellbeingJournalScreen.kt`, `WellbeingJournalSymptomScreen.kt`, and `CheckInConfirmationScreen.kt`) was already modified in the shared worktree when this task began. The dashboard and check-in findings require edits to those files, so changing them would violate the instruction not to touch files currently being edited. The symptom error UI is in a dirty screen and also remains untouched.

The requested improvements are documented for the active branch to incorporate after the concurrent edits settle. This is the safest completion under the explicit concurrency restriction; no new navigation, API, state-model, design-system, or backend behavior was introduced.

## Features implemented

None in Android source. This task created the three documentation artifacts only:

- `CODEX_FRONTEND_IMPROVEMENTS.md`
- `CODEX_FRONTEND_FILE_CHANGELOG.md`
- `CODEX_FRONTEND_KNOWN_LIMITATIONS.md`

## Integration risk

Low for the documentation. The unaddressed hardcoded avatar fallback is a patient identity/privacy risk, and the fabricated check-in fallback can misrepresent a patient's reflection if the saved entry is missing. Fix and review these in the active branch before submission.

