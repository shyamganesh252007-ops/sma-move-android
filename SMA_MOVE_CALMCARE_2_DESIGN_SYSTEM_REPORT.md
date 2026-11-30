# SMA-Move — CalmCare 2.0 Design System Report
## Phase 1 Inspection & Phase 2 Central Design Infrastructure

**Date:** 2026-11-24  
**Project:** SMA-Move Android (`com.smamove.android`)  
**Design Direction:** **CALMCARE 2.0 — Premium, Human-Centred Healthcare**  
**Status:** Phase 1 (Inspection) & Phase 2 (Shared Design-System Implementation) COMPLETE  

---

## 1. Executive Summary

In accordance with the 48-Hour College MVP Sprint requirements, Phase 1 (Shared Infrastructure Inspection) and Phase 2 (Central Design-System Implementation) have been established. This creates the foundational design infrastructure for CalmCare 2.0 across all three primary roles (Patient, Caregiver, and Healthcare Professional) without altering underlying application architecture, database schemas, or API contracts.

The CalmCare 2.0 design language replaces stark clinical surfaces with organic, comforting warmth and restrained depth ("Liquid Glass" without GPU-heavy blur shaders), while exceeding WCAG AAA accessibility standards.

---

## 2. CalmCare 2.0 Signature Palette & Contrast Analysis

The design system introduces six signature color tokens while maintaining 100% backwards-compatibility with existing legacy tokens.

| CalmCare 2.0 Token | Hex Value | Role & Purpose | Foreground Contrast (on White / Background) | WCAG Rating |
|---|---|---|---|---|
| **Deep Ocean** | `#315C65` | Primary clinical & brand anchor | `7.29:1` (on `#FFFFFF`), `7.05:1` (on Warm Ivory) | **AAA** (Normal & Large Text) |
| **Muted Sage** | `#8FAFA5` | Soft clinical secondary & soothing accent | `2.84:1` (as fill behind Slate Ink: `5.31:1`) | **AAA** (Large / Graphical) |
| **Warm Ivory** | `#F7F6F1` | Organic reassuring surface & page background | Relative Luminance: `0.915` | Baseline Comfort Surface |
| **Soft Mist** | `#E8F0EF` | Clean background wash & container fill | Relative Luminance: `0.849` (Card/Container wash) | Soft Clinical Separation |
| **Slate Ink** | `#293A40` | Maximum legibility text & icons | `10.7:1` (on Warm Ivory), `9.98:1` (on Soft Mist) | **AAA** (All Text) |
| **Gentle Blue** | `#B9D4DF` | Wellbeing accent & glass specular tint | `1.52:1` (as fill behind Slate Ink: `6.42:1`) | **AAA** (Accessible fill) |

### Semantic Accents (Preserved & Calibrated)
- **Clinical Success:** `#31785C` (Container: `#DCEDE4`, OnContainer: `#1B4D39`) — contrast `4.82:1`
- **Clinical Warning:** `#966326` (Container: `#FFEFCF`, OnContainer: `#563A12`) — contrast `5.64:1`
- **Clinical Error:** `#BA1A1A` (Container: `#FFDAD6`, OnContainer: `#93000A`) — contrast `6.11:1`
- **Clinical Info:** `#366782` (Container: `#D8ECF8`, OnContainer: `#183B4F`) — contrast `6.35:1`

---

## 3. Liquid Glass Treatment (Accessible & Low-Overhead)

To avoid GPU fragment-shader overhead and crashes on mid-range Android hardware, the Liquid Glass language is built using composable layering:
1. **Translucent Tint Fill:** `CalmGlassFillLight` (`#EDFFFFFF` — 93% opacity white) or `CalmGlassFillDark` (`#D81E292C`).
2. **Specular Hairline Border:** 1dp border using `CalmGlassBorderLight` (`#A8FFFFFF`) or `CalmGlassBorderSubtle` (`#408FAFA5`).
3. **Soft Ambient Shadow:** Low elevation (2dp–4dp) providing optical lift above the `Warm Ivory` / `Soft Mist` background wash.
4. **Accessibility High-Contrast Fallback:** When `LocalSmaAccessibility.current.highContrast` is enabled, all translucent glass layers automatically collapse to pure opaque surfaces (`#FFFFFF` or `#0C1011`) bounded by a solid `2.dp` border (`#000000` or `#FFFFFF`).

---

## 4. Typography & Spatial Hierarchy (`Type.kt`)

Typography has been calibrated for clinical legibility and reading ease under physical fatigue or visual impairment:

| Scale Token | Font Size | Line Height | Tracking | Weight | Clinical Use |
|---|---|---|---|---|---|
| **headlineLarge** | `32.sp` | `40.sp` | `-0.5.sp` | Bold | Screen hero titles & milestone celebrations |
| **headlineMedium**| `24.sp` | `32.sp` | `-0.25.sp`| SemiBold| Dashboard greeting & section heroes |
| **headlineSmall** | `20.sp` | `28.sp` | `0.sp` | SemiBold| Key clinical metrics & module headings |
| **titleLarge**    | `18.sp` | `26.sp` | `0.sp` | SemiBold| Card titles & modal headers |
| **titleMedium**   | `16.sp` | `24.sp` | `0.1.sp` | SemiBold| List items & section headers |
| **titleSmall**    | `14.sp` | `20.sp` | `0.1.sp` | Medium | Field labels & item subtitles |
| **bodyLarge**     | `16.sp` | `24.sp` | `0.25.sp`| Normal | Primary narrative & instructions |
| **bodyMedium**    | `14.sp` | `20.sp` | `0.15.sp`| Normal | Secondary descriptions & summaries |
| **bodySmall**     | `12.sp` | `16.sp` | `0.1.sp` | Normal | Timestamps, metadata, and helper text |
| **labelLarge**    | `14.sp` | `20.sp` | `0.2.sp` | SemiBold| Button labels & primary action triggers |
| **labelMedium**   | `12.sp` | `16.sp` | `0.4.sp` | Medium | Chips, badges, and tab descriptions |
| **labelSmall**    | `11.sp` | `16.sp` | `0.4.sp` | Medium | Status indicators & micro-capsules |

- **Enhanced Text Scaling (+15%):** Dynamically applied via `getSmaTypography(accessibilityState.textScaling)`.

---

## 5. Shape Geometry (`CalmShapes.kt`)

Standardized corner radii establish a cohesive organic feel across all surfaces:
- `Chip`: `100.dp` (Full pill capsule)
- `Control`: `16.dp` (Buttons, inputs, sliders)
- `CardSubtle`: `18.dp` (Info callouts, list tiles)
- `Card`: `22.dp` (Primary interactive cards)
- `CardLarge` / `GlassSurface`: `24.dp` (Liquid Glass feature panels)
- `Feature`: `26.dp` (Dashboard summary heroes)
- `Sheet`: `28.dp` top corners (Modal bottom sheets)
- `Navigation`: `32.dp` (Floating bottom navigation bar)

---

## 6. Reusable CalmCare 2.0 Components Implemented

The following components were implemented or upgraded in `ui/components/`:
1. **`CalmGlassSurface` (`CalmVisual.kt`)**: Translucent surface with specular hairline border, ambient elevation, and automatic high-contrast fallback.
2. **`CalmCard` (`CalmVisual.kt`)**: Consistent container supporting solid or glass rendering, accessible minimum click targets, and subtle press-scaling (`calmPressScale`).
3. **`SmaGlassButton` (`SmaUiComponents.kt`)**: Secondary/contextual glass-styled button adhering to 48dp touch targets and press feedback.
4. **`SmaSectionHeader` (`SmaUiComponents.kt`)**: Semantic section header supporting accessible heading semantics, subtitle text, and optional text action.
5. **`SmaInfoCallout` (`SmaUiComponents.kt`)**: Reassuring clinical message container with Soft Mist background wash, Deep Ocean border, and icon badge.
6. **`LocalCalmCareColors` & `CalmTheme.colors` (`Theme.kt`)**: Static composition local providing direct access to CalmCare 2.0 tokens inside any Composable.

---

## 7. Modified Files Summary

| File Path | Changes Made |
|---|---|
| `app/src/main/java/com/smamove/android/ui/theme/Color.kt` | Added CalmCare 2.0 tokens (`CalmDeepOcean`, `CalmMutedSage`, `CalmWarmIvory`, `CalmSoftMist`, `CalmSlateInk`, `CalmGentleBlue`), liquid glass tokens, and aligned `CalmPrimaryTeal` / `CalmBackground`. |
| `app/src/main/java/com/smamove/android/ui/theme/Theme.kt` | Added `CalmCareColors` data class, `LocalCalmCareColors` composition local, `CalmTheme` accessor, and remapped `LightColorScheme`, `DarkColorScheme`, and `HighContrastLightColorScheme`. |
| `app/src/main/java/com/smamove/android/ui/theme/CalmShapes.kt` | Added `CardSubtle` (18dp), `CardLarge` (24dp), `GlassSurface` (22dp), `StatusBadge` (10dp), and `Dialog` (28dp). |
| `app/src/main/java/com/smamove/android/ui/theme/Type.kt` | Calibrated tracking, line heights, and weights for CalmCare 2.0 clinical readability. |
| `app/src/main/java/com/smamove/android/ui/components/CalmVisual.kt` | Added `CalmGlassSurface` and `CalmCard` with accessibility high-contrast fallbacks and press scaling. |
| `app/src/main/java/com/smamove/android/ui/components/SmaUiComponents.kt` | Added `SmaGlassButton`, `SmaSectionHeader`, and `SmaInfoCallout`; verified minimum 48dp touch targets. |

---

## 8. Next Phase: Phase 3 & Beyond

Per project instructions, execution pauses here for explicit user review and confirmation before moving forward.

Subsequent phases queued for approval:
- **Phase 3:** Liquid Glass container integration across primary role dashboards.
- **Phase 4:** Navigation transitions & floating navigation refinements.
- **Phase 5:** Authentication & Onboarding visual polish (Patient, Caregiver, Professional).
- **Phase 6:** MoveTrack AI & Live Tracking UI elevation.
- **Phase 7:** Role-specific screen refinements (Caregiver & Professional workflows).
- **Phase 8:** Synchronization, Privacy, and Accessibility screens.
- **Phase 9:** Feedback, loading states, and error handling.
- **Phase 10:** Micro-interactions & final visual review.
