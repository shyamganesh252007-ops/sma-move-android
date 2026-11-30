package com.smamove.android.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Shared CalmCare 2.0 corner radii.
 * Clinical content uses the same harmonic family of radii so cards, sheets,
 * liquid-glass surfaces, and navigation feel cohesive and calming.
 */
object CalmShapes {
    val Chip = RoundedCornerShape(100.dp)
    val Control = RoundedCornerShape(16.dp)
    val Card = RoundedCornerShape(22.dp)
    val CardSubtle = RoundedCornerShape(18.dp)
    val CardLarge = RoundedCornerShape(24.dp)
    val GlassSurface = RoundedCornerShape(22.dp)
    val StatusBadge = RoundedCornerShape(10.dp)
    val Feature = RoundedCornerShape(26.dp)
    val Sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val Navigation = RoundedCornerShape(32.dp)
    val Selection = RoundedCornerShape(26.dp)
    val Dialog = RoundedCornerShape(28.dp)
}
