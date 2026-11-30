# Patient Workflow Fix Plan

**Review:** 2026-11-30. Static source and Git diff review only. No source files were edited.

## Findings

| Issue | Current status | File and function/composable | Source root cause | Minimal correction |
|---|---|---|---|---|
| Dashboard avatar fallback | **Still present** | `feature/patient/PatientDashboardScreen.kt`, `PatientDashboardScreen` (lines 221–229) | Current code passes `dashboardData?.patient?.id ?: 621` and `dashboardData?.patient?.fullName ?: "shyam"` to `SmaAvatar`. The screen can therefore render a hardcoded/sample identity when dashboard identity is unavailable. The active diff introduces this avatar and these fallbacks. | Render `SmaAvatar` only when a real patient ID and nonblank authenticated patient name are available. Otherwise omit it or show a neutral, non-personal profile icon that still opens the profile. Do not add sample identity values. |
| Confirmation summary fallback values | **Still present** | `feature/journal/CheckInConfirmationScreen.kt`, `CheckInConfirmationScreen` (lines 112–121, 148–160) | The displayed Energy uses `latest?.displayEnergy ?: "Steady"`; Comfort uses `latest?.comfortLevel?.ifBlank { "Comfortable" } ?: "Comfortable"`; Fatigue uses `latest?.fatigueLevel?.ifBlank { "Noticeable" } ?: "Noticeable"`; time uses `latest?.let { ... } ?: "Just now"`. Thus a missing entry or blank field is represented as a patient response. The active diff adds/retains these defaults. | For each field, render the saved value only when nonblank; otherwise show “Not available” or omit it. Show a recorded time only when a saved entry and valid timestamp exist. Keep current success title and navigation buttons. |
| Symptom check-in error visibility and retry | **Partially fixed** | `feature/journal/WellbeingJournalSymptomScreen.kt`, `WellbeingJournalSymptomScreen` (lines 47, 300–318); `feature/journal/JournalViewModel.kt`, `saveEntry` (lines 84–151) | The screen now collects `uiState` and disables/relabels Save while `Saving`, but contains no `JournalUiState.Error` rendering. `JournalViewModel.saveEntry` catches save exceptions, stores the message, and sets `JournalUiState.Error` (lines 143–146). The input values are local `remember` state, are not cleared on failure, and Save becomes enabled again when the state is no longer `Saving`, so a retry is possible while the composable remains. The success navigation is only in the `onSuccess` callback; no false success is shown for caught backend failures. | Add a visible, accessible error callout when state is `JournalUiState.Error` (include the state message and a clear “Save failed” label). Keep form state intact and leave retry available. Preserve navigation only in `onSuccess`; do not navigate or show success for Error. |

## Uncommitted-change conflicts

Git reports all three requested source files as modified:

- `PatientDashboardScreen.kt` — uncommitted dashboard and avatar changes; the incorrect hardcoded ID/name are present in the added code.
- `CheckInConfirmationScreen.kt` — uncommitted confirmation-card changes; the fallback values are present in the added/current code.
- `WellbeingJournalSymptomScreen.kt` — uncommitted visual/accessibility changes; state collection and saving indicator were added, but no Error branch was added.

The staged diff for these paths was empty; the changes are in the working tree. These diffs were inspected and left untouched. This report does not attribute the edits beyond the shared-worktree conflict described in the request.

## Can the fixes be applied safely later?

**Yes, after Antigravity finishes and the files are re-inspected.** All three corrections can be isolated to the named Compose screens without changing APIs, repositories, navigation, or backend contracts. Re-check status and diff first, then apply the smallest changes on top of the final screen implementations. The symptom screen can use the existing `JournalUiState.Error` state and preserve its current local field state.

No build, test, Gradle, device, or database operation was performed. No fix is claimed as applied or runtime-verified.
