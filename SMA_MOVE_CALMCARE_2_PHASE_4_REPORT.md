# SMA-Move — CalmCare 2.0 Phase 4 Implementation Report
## Navigation, Transitions and Floating Navigation Refinement

**Project:** SMA-Move Android  
**Date:** 2026-11-24  
**Status:** COMPLETED & READY FOR REVIEW  

---

### Executive Summary

Phase 4 of the **CalmCare 2.0** transformation has been successfully implemented across the SMA-Move Android codebase. This phase focused on elevating the navigation experience into a calm, unified, accessible system with a floating translucent dock, consistent active/inactive destination states, subtle spatial transitions with reduced-motion support, and refined modal bottom sheets with standardized geometry.

All modifications strictly adhered to the read/edit execution restrictions: no Gradle builds, tests, ADB commands, emulators, or database changes were executed, and existing business logic, token storage, and authentication contracts remain intact.

---

### Key Architectural & Visual Refinements

#### 1. Floating Translucent Bottom Navigation Dock (`SmaBottomNavigationBar`)
- **Visual Design & Geometry**:
  - Encapsulated in a floating horizontal dock with `padding(horizontal = 16.dp, vertical = 8.dp)`.
  - Shaped with `CalmShapes.CardSubtle` (18dp corner radii).
  - Background surface uses CalmCare 2.0 glass fill (`calmColors.glassFill` = `CalmSoftMist.copy(alpha = 0.85f)` in light mode, dark glass fill in dark mode), accompanied by a 1dp stroke (`calmColors.glassBorder` = `CalmDeepOcean.copy(alpha = 0.12f)`).
  - Subtle 8dp ambient elevation shadow ensures contrast against dynamic screen content scrolling beneath the dock without heavy GPU blur.
- **Active & Inactive Destination States**:
  - **Active Tab**:
    - Smooth animated capsule indicator using `CalmShapes.Selection` (12dp corner radius).
    - Container color animates smoothly between transparent and `MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)`.
    - Active icon tint rendered in `MaterialTheme.colorScheme.primary` (`CalmDeepOcean`), scaled gently to `1.08f` (respecting reduced-motion preferences with `snap()`).
    - Active label set to `FontWeight.SemiBold`.
  - **Inactive Tab**:
    - Icon and label tinted in `MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f)` with scale `1.0f`.
    - Label set to `FontWeight.Normal`.
- **Accessibility & Hit-Target Compliance**:
  - Minimum touch targets of 52dp height and 64dp width exceeding the mandatory 48dp WCAG guideline.
  - Full TalkBack accessibility semantics: `Role.Tab`, explicit `selected = isSelected`, and `stateDescription = if (isSelected) "Selected" else "Not selected"`.

#### 2. Calibrated Spatial Transitions & Reduced-Motion (`SmaMotion.kt`)
- **Tuned Slide Displacement**:
  - Reduced `NAV_SLIDE_OFFSET_PX` from 40px down to 24px (`24.dp`), preventing excessive lateral visual displacement during standard back/forward screen navigation.
  - Maintained smooth easing curves: `ENTRANCE_EASING = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)` and `EXIT_EASING = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)`.
- **Dedicated Peer-Level Tab Transitions**:
  - Introduced `smaTabEnterTransition` and `smaTabExitTransition`.
  - Replaced lateral sliding between peer dashboard tabs (Home, Care Plan, Wellbeing Journal, Profile) with a calming crossfade (`fadeIn` 250ms with `STANDARD_EASING`, `fadeOut` 150ms with `EXIT_EASING`).
  - Completely eliminates lateral disorientation when switching top-level destinations.
- **Strict Reduced-Motion Support**:
  - When Android system reduced motion (`animator_duration_scale == 0f`) is enabled or the SMA-Move accessibility toggle is active, all transitions instantly switch to `fadeIn(animationSpec = snap())` and `fadeOut(animationSpec = snap())` with zero spatial movement or scale distortions.

#### 3. Modal Bottom Sheet & Dialog Geometry Standardization
- **`ProfilePictureBottomSheet.kt`**:
  - Sheet container geometry standardized to `CalmShapes.Sheet` (28dp top start and top end corner radius).
  - Integrated standard Material 3 drag handle: `BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outlineVariant)`.
  - Conflict resolution dialogs (`Keep Cloud` / `Overwrite Cloud`) upgraded to `CalmShapes.Dialog` (28dp corners) with minimum 48dp button touch heights.
- **`UploadDocumentBottomSheet.kt`**:
  - Sheet container shape upgraded to `CalmShapes.Sheet` (28dp corners).
  - Explicit Material 3 `DragHandle` added with `outlineVariant` styling.
  - Document type picker cards styled with `CalmShapes.CardSubtle` (18dp) and accessible TalkBack descriptions.

#### 4. Navigation Graph Integration (`AppNavigation.kt`)
- Integrated `smaTabEnterTransition` and `smaTabExitTransition` across all top-level destinations:
  - `Routes.PATIENT_DASHBOARD`
  - `Routes.CARE_PLAN`
  - `Routes.WELLBEING_JOURNAL`
  - `Routes.PROFILE_SETTINGS`
  - `Routes.CAREGIVER_DASHBOARD`
  - `Routes.PROFESSIONAL_PROFILE`
- Preserved existing back-stack management, `popUpTo` specifications, session expiry observers, biometric AppLock gates, and view model scopes without alteration.

---

### Files Modified in Phase 4

| File Path | Description of Changes |
| :--- | :--- |
| `app/src/main/java/com/smamove/android/ui/animations/SmaMotion.kt` | Reduced lateral navigation slide offset from 40px to 24px; added `smaTabEnterTransition` and `smaTabExitTransition` crossfade specs with full reduced-motion bypass. |
| `app/src/main/java/com/smamove/android/ui/components/SmaUiComponents.kt` | Transformed `SmaBottomNavigationBar` into floating translucent dock with CalmCare 2.0 glass surface, animated capsule selection indicators, scale micro-interactions, and 48dp+ accessibility targets. |
| `app/src/main/java/com/smamove/android/feature/avatar/ProfilePictureBottomSheet.kt` | Applied `CalmShapes.Sheet` (28dp top corners), added standard M3 `DragHandle`, and updated conflict dialogs to `CalmShapes.Dialog` with 48dp buttons. |
| `app/src/main/java/com/smamove/android/feature/records/UploadDocumentBottomSheet.kt` | Applied `CalmShapes.Sheet` (28dp top corners), added standard M3 `DragHandle`, and standardized document selection touch targets. |
| `app/src/main/java/com/smamove/android/navigation/AppNavigation.kt` | Hooked `smaTabEnterTransition` and `smaTabExitTransition` into top-level composable routes across Patient, Caregiver, and Professional experiences. |

---

### Verification and Compliance Summary

1. **Zero Fake Synchronization or Mocked States**: All components render based strictly on genuine ViewModel state and established repository interfaces.
2. **WCAG & Touch Target Conformance**: All navigation tabs and modal controls guarantee >= 48dp minimum interactive touch areas with explicit TalkBack roles and state descriptions.
3. **No Artificial Delays**: No synthetic timers or artificial loading delays were introduced.
4. **Clean Git State**: No backend, database, Gradle, or build configuration files were altered.

---

**Phase 4 is complete. Standing by for user review and approval before proceeding to Phase 5.**
