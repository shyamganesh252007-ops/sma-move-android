package com.smamove.android.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ============================================================
// SMA-Move CalmCare 3.0 Design System — Central Palette Tokens
// ============================================================

// CalmCare 3.0 Core Signature Palette
val CalmDeepOcean = Color(0xFF315C65)      // Deep Ocean — Primary Clinical & Calm Anchor
val CalmPremiumTeal = Color(0xFF258F88)    // Premium Teal — Hero & Radiant Accent
val CalmMint = Color(0xFFB8E2D8)           // Mint — Fresh Healing Accent
val CalmSoftMint = Color(0xFFE7F4F0)       // Soft Mint — Health Cards & Selected Pills
val CalmGentleBlue = Color(0xFFB9D4DF)     // Gentle Blue — Calming Accent & Glass Highlight
val CalmSoftLavender = Color(0xFFDCDDF7)   // Soft Lavender — Secondary Gradient Companion
val CalmWarmIvory = Color(0xFFF7F6F1)      // Warm Ivory — Organic Reassuring Surface
val CalmSlateInk = Color(0xFF293A40)       // Slate Ink — Maximum Legibility Typography
val CalmMutedSage = Color(0xFF8FAFA5)      // Muted Sage — Soft Clinical Secondary
val CalmSoftMist = Color(0xFFE8F0EF)       // Soft Mist — Background Wash & Card Base

// CalmCare 3.0 Signature Gradients
val CalmHeroGradient = Brush.linearGradient(
    colors = listOf(CalmDeepOcean, CalmPremiumTeal)
)
val CalmSecondaryGradient = Brush.linearGradient(
    colors = listOf(CalmGentleBlue, CalmSoftLavender)
)
val CalmSupportGradient = Brush.linearGradient(
    colors = listOf(CalmSoftMint, Color(0xFFF4FAF8))
)

// Dark Mode Palette Tokens (Deep Teal-Charcoal & Layered Dark Surfaces)
val CalmDarkBackground = Color(0xFF111A1C)
val CalmDarkSurface = Color(0xFF182427)
val CalmDarkSurfaceVariant = Color(0xFF1F2F33)
val CalmDarkSurfaceContainerHigh = Color(0xFF273A3E)
val CalmDarkOutline = Color(0xFF384E53)
val CalmDarkOutlineVariant = Color(0xFF28383C)

// Primary Ocean/Teal & Variations
val CalmPrimaryTeal = CalmPremiumTeal
val CalmDeepTeal = Color(0xFF315C65)
val CalmSoftTeal = Color(0xFFDCEBEC)
val CalmTealDarkContainer = Color(0xFF203F46)
val CalmTealLight = Color(0xFF8FAFA5)

// Background & Surfaces
val CalmBackground = Color(0xFFF7F6F1) // Warm Ivory base for organic comfort
val CalmSurface = Color(0xFFFFFFFF)
val CalmWarmSurface = Color(0xFFFAF9F5)
val CalmSurfaceContainerLow = Color(0xFFF2F6F5) // Soft Mist low container
val CalmSurfaceContainerHigh = Color(0xFFE4ECEB)

// Liquid Glass Tokens (Subtle Translucent Depth)
val CalmGlassFillLight = Color(0xE8FFFFFF) // 91% white fill for subtle translucency + clinical contrast
val CalmGlassFillDark = Color(0xDC182427)  // 86% deep teal-slate surface
val CalmGlassBorderLight = Color(0xB8FFFFFF) // Hairline specular white reflection
val CalmGlassBorderSubtle = Color(0x458FAFA5) // Hairline sage border
val CalmGlassBorderDark = Color(0x70384E53)  // Subtle teal-slate rim

val CalmGlassGradientLight = Brush.linearGradient(
    colors = listOf(Color(0xF2FFFFFF), Color(0xDCE7F4F0))
)
val CalmGlassGradientDark = Brush.linearGradient(
    colors = listOf(Color(0xE01F2F33), Color(0xD8182427))
)

// Typography & Content
val CalmPrimaryText = Color(0xFF293A40) // Slate Ink
val CalmSecondaryText = Color(0xFF5E7176) // High contrast secondary
val CalmTertiaryText = Color(0xFF829498)

// Borders & Dividers
val CalmBorder = Color(0xFFD2DDDE)
val CalmBorderSubtle = Color(0xFFE5ECEC)

// Semantic Accents
val CalmSuccess = Color(0xFF31785C)
val CalmSuccessContainer = Color(0xFFDCEDE4)
val CalmOnSuccessContainer = Color(0xFF1B4D39)

val CalmWarning = Color(0xFF966326)
val CalmWarningContainer = Color(0xFFFFEFCF)
val CalmOnWarningContainer = Color(0xFF563A12)

val CalmError = Color(0xFFBA1A1A)
val CalmErrorContainer = Color(0xFFFFDAD6)
val CalmOnErrorContainer = Color(0xFF93000A)

val CalmInfo = Color(0xFF366782)
val CalmInfoContainer = Color(0xFFD8ECF8)
val CalmOnInfoContainer = Color(0xFF183B4F)

// ============================================================
// Backwards-Compatible Legacy Brand Mappings
// ============================================================

// Primary — CalmCare Teal
val SagePrimary = CalmPrimaryTeal
val OnSagePrimary = Color(0xFFFFFFFF)
val SagePrimaryContainer = CalmSoftTeal
val OnSagePrimaryContainer = CalmDeepTeal
val SagePrimaryFixed = CalmSoftTeal
val SagePrimaryFixedDim = Color(0xFFBFD5D7)
val OnSagePrimaryFixed = CalmDeepTeal
val OnSagePrimaryFixedVariant = CalmDeepTeal

// Secondary — Deep Teal
val DeepOliveSecondary = CalmDeepTeal
val OnDeepOliveSecondary = Color(0xFFFFFFFF)
val OliveSecondaryContainer = CalmSoftTeal
val OnOliveSecondaryContainer = CalmPrimaryText
val OliveSecondaryFixed = CalmSoftTeal
val OliveSecondaryFixedDim = Color(0xFFC8DDDF)
val OnOliveSecondaryFixed = CalmPrimaryText
val OnOliveSecondaryFixedVariant = CalmDeepTeal

// Tertiary — Muted Terracotta & Neutral Slate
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
val SurfaceContainer = Color(0xFFF2F5F5)
val SurfaceContainerHigh = Color(0xFFE8EEF0)
val SurfaceContainerHighest = Color(0xFFDFE6E8)
val SurfaceDim = Color(0xFFD4DCDE)
val SurfaceBright = CalmSurface

// Inverse surfaces
val InverseSurface = CalmPrimaryText
val InverseOnSurface = CalmBackground
val InversePrimary = CalmTealLight

// Borders and surface tint
val OutlineColor = CalmSecondaryText
val OutlineVariantColor = CalmBorder
val SurfaceTintColor = CalmPrimaryTeal

// Wellbeing and insight accents
val LavenderAccent = Color(0xFF7E72A6)
val LavenderContainer = Color(0xFFE8E3F4)
val OnLavenderContainer = Color(0xFF41375C)
val PowderBlueAccent = Color(0xFF4C7B9E)
val PowderBlueContainer = Color(0xFFDDE8F4)
val OnPowderBlueContainer = Color(0xFF22435F)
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
val ChartTeal = CalmPrimaryTeal
val ChartBlue = Color(0xFF5A87B2)
val ChartLavender = Color(0xFF8E80B4)
val ChartPeach = Color(0xFFB87860)
val ChartMint = CalmSuccess
val ChartNeutral = CalmSecondaryText