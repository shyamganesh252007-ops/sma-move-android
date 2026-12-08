package com.smamove.android.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ============================================================
// SMA-Move Phase 5 Design System — Navy & Cobalt Healthcare Tokens
// ============================================================

// Light Theme Core Palette
val CalmDeepOcean = Color(0xFF172B4D)      // Primary: Deep Navy
val CalmPremiumTeal = Color(0xFF315B91)    // Secondary: Cobalt Blue
val CalmMint = Color(0xFF8BB7EA)           // Dark Primary / Soft Highlight
val CalmSoftMint = Color(0xFFE5EDF7)       // Secondary Surface / Selected Pills
val CalmGentleBlue = Color(0xFF6B9BCB)     // Accent: Soft Blue
val CalmSoftLavender = Color(0xFFD8E4F3)   // Subtle Accent Companion
val CalmWarmIvory = Color(0xFFF4F6FA)      // Background: Porcelain
val CalmSlateInk = Color(0xFF172B4D)       // Main Text: Deep Navy
val CalmMutedSage = Color(0xFF64748B)      // Secondary Text: Cool Slate
val CalmSoftMist = Color(0xFFE5EDF7)       // Secondary Surface Wash

// Restrained Healthcare Gradients (used sparingly for hero accents only)
val CalmHeroGradient = Brush.linearGradient(
    colors = listOf(CalmDeepOcean, CalmPremiumTeal)
)
val CalmSecondaryGradient = Brush.linearGradient(
    colors = listOf(CalmSoftMint, Color(0xFFF4F6FA))
)
val CalmSupportGradient = Brush.linearGradient(
    colors = listOf(CalmSoftMint, Color(0xFFFFFFFF))
)

// Dark Mode Palette Tokens (Deep Navy Layered Surfaces)
val CalmDarkBackground = Color(0xFF101A2B)
val CalmDarkSurface = Color(0xFF1B2B42)
val CalmDarkSurfaceVariant = Color(0xFF233650)
val CalmDarkSurfaceContainerHigh = Color(0xFF2A405E)
val CalmDarkOutline = Color(0xFF3A5275)
val CalmDarkOutlineVariant = Color(0xFF2B3E5A)
val CalmDarkPrimary = Color(0xFF8BB7EA)
val CalmDarkSecondary = Color(0xFFA9C7EA)
val CalmDarkMainText = Color(0xFFF3F6FC)
val CalmDarkSecondaryText = Color(0xFFB8C7DC)

// Primary Navy/Cobalt & Variations
val CalmPrimaryTeal = CalmDeepOcean
val CalmDeepTeal = CalmDeepOcean
val CalmSoftTeal = CalmSoftMint
val CalmTealDarkContainer = Color(0xFF233650)
val CalmTealLight = CalmGentleBlue

// Background & Surfaces
val CalmBackground = Color(0xFFF4F6FA) // Porcelain
val CalmSurface = Color(0xFFFFFFFF)    // Pure White
val CalmWarmSurface = Color(0xFFF8FAFC)
val CalmSurfaceContainerLow = Color(0xFFF4F6FA)
val CalmSurfaceContainerHigh = Color(0xFFE5EDF7)

// Subtle Surface Tokens (restrained depth, clean readability)
val CalmGlassFillLight = Color(0xFAFFFFFF)
val CalmGlassFillDark = Color(0xF21B2B42)
val CalmGlassBorderLight = Color(0xFFD8E2EF)
val CalmGlassBorderSubtle = Color(0xFFE5EDF7)
val CalmGlassBorderDark = Color(0xFF2E4361)

val CalmGlassGradientLight = Brush.linearGradient(
    colors = listOf(Color(0xFFFFFFFF), Color(0xFFF8FAFD))
)
val CalmGlassGradientDark = Brush.linearGradient(
    colors = listOf(Color(0xFF1E2F47), Color(0xFF1B2B42))
)

// Typography & Content
val CalmPrimaryText = Color(0xFF172B4D)
val CalmSecondaryText = Color(0xFF64748B)
val CalmTertiaryText = Color(0xFF8494A7)

// Borders & Dividers
val CalmBorder = Color(0xFFD5DFEC)
val CalmBorderSubtle = Color(0xFFE5EDF7)

// Semantic Accents (Positive Accent: Muted Emerald #2E8B83)
val CalmSuccess = Color(0xFF2E8B83)
val CalmSuccessContainer = Color(0xFFDFF2F0)
val CalmOnSuccessContainer = Color(0xFF164F4A)

val CalmWarning = Color(0xFF966326)
val CalmWarningContainer = Color(0xFFFFEFCF)
val CalmOnWarningContainer = Color(0xFF563A12)

val CalmError = Color(0xFFBA1A1A)
val CalmErrorContainer = Color(0xFFFFDAD6)
val CalmOnErrorContainer = Color(0xFF93000A)

val CalmInfo = Color(0xFF315B91)
val CalmInfoContainer = Color(0xFFE5EDF7)
val CalmOnInfoContainer = Color(0xFF172B4D)

// ============================================================
// Backwards-Compatible Legacy Brand Mappings
// ============================================================

val SagePrimary = CalmDeepOcean
val OnSagePrimary = Color(0xFFFFFFFF)
val SagePrimaryContainer = CalmSoftMint
val OnSagePrimaryContainer = CalmDeepOcean
val SagePrimaryFixed = CalmSoftMint
val SagePrimaryFixedDim = Color(0xFFC5D7EE)
val OnSagePrimaryFixed = CalmDeepOcean
val OnSagePrimaryFixedVariant = CalmDeepOcean

val DeepOliveSecondary = CalmPremiumTeal
val OnDeepOliveSecondary = Color(0xFFFFFFFF)
val OliveSecondaryContainer = CalmSoftMint
val OnOliveSecondaryContainer = CalmPrimaryText
val OliveSecondaryFixed = CalmSoftMint
val OliveSecondaryFixedDim = Color(0xFFC5D7EE)
val OnOliveSecondaryFixed = CalmPrimaryText
val OnOliveSecondaryFixedVariant = CalmDeepOcean

val TerracottaTertiary = Color(0xFFA66854)
val OnTerracottaTertiary = Color(0xFFFFFFFF)
val TerracottaTertiaryContainer = Color(0xFFF2DFD7)
val OnTerracottaTertiaryContainer = Color(0xFF5E392D)
val TerracottaTertiaryFixed = Color(0xFFF2DFD7)
val TerracottaTertiaryFixedDim = Color(0xFFE5C4B7)
val OnTerracottaTertiaryFixed = Color(0xFF49291F)
val OnTerracottaTertiaryFixedVariant = Color(0xFF784B3C)

// Background and surfaces
val WarmStoneBackground = CalmBackground
val OnWarmStone = CalmPrimaryText
val OnWarmStoneVariant = CalmSecondaryText
val SurfaceContainerLowest = CalmSurface
val SurfaceContainerLow = CalmWarmSurface
val SurfaceContainer = Color(0xFFEEF3F9)
val SurfaceContainerHigh = Color(0xFFE5EDF7)
val SurfaceContainerHighest = Color(0xFFDCE6F4)
val SurfaceDim = Color(0xFFD0DCEB)
val SurfaceBright = CalmSurface

// Inverse surfaces
val InverseSurface = CalmPrimaryText
val InverseOnSurface = CalmBackground
val InversePrimary = CalmDarkPrimary

// Borders and surface tint
val OutlineColor = CalmSecondaryText
val OutlineVariantColor = CalmBorder
val SurfaceTintColor = CalmPremiumTeal

// Wellbeing and insight accents
val LavenderAccent = Color(0xFF6B7EB8)
val LavenderContainer = Color(0xFFE8ECF8)
val OnLavenderContainer = Color(0xFF28355E)
val PowderBlueAccent = CalmPremiumTeal
val PowderBlueContainer = CalmSoftMint
val OnPowderBlueContainer = CalmDeepOcean
val PeachAccent = Color(0xFFA66854)
val PeachContainer = Color(0xFFF2DFD7)
val OnPeachContainer = Color(0xFF5E392D)
val MintAccent = CalmSuccess
val MintContainer = CalmSuccessContainer
val OnMintContainer = CalmOnSuccessContainer

// Semantic status colours
val ClinicalSuccess = CalmSuccess
val ClinicalSuccessContainer = CalmSuccessContainer
val OnClinicalSuccessContainer = CalmOnSuccessContainer
val ClinicalWarning = CalmWarning
val ClinicalWarningContainer = CalmWarningContainer
val OnClinicalWarningContainer = CalmOnWarningContainer
val ClinicalError = CalmError
val OnClinicalError = Color(0xFFFFFFFF)
val ClinicalErrorContainer = CalmErrorContainer
val OnClinicalErrorContainer = CalmOnErrorContainer

// Chart palette
val ChartTeal = CalmSuccess
val ChartBlue = CalmPremiumTeal
val ChartLavender = Color(0xFF6B9BCB)
val ChartPeach = Color(0xFFB87860)
val ChartMint = CalmSuccess
val ChartNeutral = CalmSecondaryText
