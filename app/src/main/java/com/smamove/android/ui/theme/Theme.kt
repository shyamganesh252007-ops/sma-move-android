package com.smamove.android.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.smamove.android.core.accessibility.AccessibilityPreferencesRepository
import com.smamove.android.core.accessibility.SmaAccessibilityState

/**
 * Shared appearance state. Screens can read this to toggle light / dark themes.
 */
data class SmaThemeActions(
    val isDark: Boolean,
    val toggle: () -> Unit
)

val LocalSmaThemeActions = staticCompositionLocalOf {
    SmaThemeActions(isDark = false, toggle = {})
}

val LocalSmaAccessibility = staticCompositionLocalOf {
    SmaAccessibilityState()
}

val LocalAccessibilityRepo = staticCompositionLocalOf<AccessibilityPreferencesRepository?> {
    null
}

/**
 * CalmCare 3.0 specialized semantic tokens for screens and custom components.
 */
data class CalmCareColors(
    val deepOcean: Color = CalmDeepOcean,
    val premiumTeal: Color = CalmPremiumTeal,
    val mint: Color = CalmMint,
    val softMint: Color = CalmSoftMint,
    val mutedSage: Color = CalmMutedSage,
    val warmIvory: Color = CalmWarmIvory,
    val softMist: Color = CalmSoftMist,
    val slateInk: Color = CalmSlateInk,
    val gentleBlue: Color = CalmGentleBlue,
    val softLavender: Color = CalmSoftLavender,
    val glassFill: Color = CalmGlassFillLight,
    val glassBorder: Color = CalmGlassBorderLight,
    val heroGradient: Brush = CalmHeroGradient,
    val secondaryGradient: Brush = CalmSecondaryGradient,
    val isDark: Boolean = false
)

val LocalCalmCareColors = staticCompositionLocalOf {
    CalmCareColors()
}

private const val APPEARANCE_PREFS = "sma_move_appearance"
private const val KEY_DARK_MODE = "dark_mode"

private val LightColorScheme = lightColorScheme(
    primary = CalmDeepOcean,
    onPrimary = Color.White,
    primaryContainer = CalmSoftMint,
    onPrimaryContainer = CalmDeepOcean,
    secondary = CalmPremiumTeal,
    onSecondary = Color.White,
    secondaryContainer = CalmSoftTeal,
    onSecondaryContainer = CalmSlateInk,
    tertiary = CalmGentleBlue,
    onTertiary = CalmSlateInk,
    tertiaryContainer = Color(0xFFE4F0F4),
    onTertiaryContainer = CalmSlateInk,
    background = CalmBackground,
    onBackground = CalmSlateInk,
    surface = CalmSurface,
    onSurface = CalmSlateInk,
    surfaceVariant = CalmSoftMist,
    onSurfaceVariant = CalmSecondaryText,
    outline = CalmBorder,
    outlineVariant = CalmBorderSubtle,
    error = CalmError,
    onError = Color.White
)

private val HighContrastLightColorScheme = lightColorScheme(
    primary = Color(0xFF163E46),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC3E0E5),
    onPrimaryContainer = Color(0xFF0D252A),
    secondary = Color(0xFF14373E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC3E0E5),
    onSecondaryContainer = Color(0xFF000000),
    tertiary = Color(0xFF283A40),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCE4E5),
    onTertiaryContainer = Color(0xFF000000),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFE8F0EF),
    onSurfaceVariant = Color(0xFF000000),
    outline = Color(0xFF000000),
    outlineVariant = Color(0xFF333333),
    error = Color(0xFF900000),
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = CalmMint,
    onPrimary = Color(0xFF092925),
    primaryContainer = Color(0xFF174743),
    onPrimaryContainer = Color(0xFFD6F5EE),
    secondary = CalmPremiumTeal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1F3539),
    onSecondaryContainer = CalmMint,
    tertiary = CalmGentleBlue,
    onTertiary = Color(0xFF142930),
    tertiaryContainer = Color(0xFF233940),
    onTertiaryContainer = CalmSoftLavender,
    background = CalmDarkBackground,
    onBackground = Color(0xFFE5EEEF),
    surface = CalmDarkSurface,
    onSurface = Color(0xFFE5EEEF),
    surfaceVariant = CalmDarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFB0C4C7),
    outline = CalmDarkOutline,
    outlineVariant = CalmDarkOutlineVariant,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val HighContrastDarkColorScheme = darkColorScheme(
    primary = Color(0xFFC7EAF1),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF16444D),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFD6EEF3),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF1C454D),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFFE0EAEB),
    onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF3E4F52),
    onTertiaryContainer = Color.White,
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF0C1011),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF1B2325),
    onSurfaceVariant = Color(0xFFFFFFFF),
    outline = Color(0xFFFFFFFF),
    outlineVariant = Color(0xFFDCE4E5),
    error = Color(0xFFFF897D),
    onError = Color.Black
)

@Composable
fun SMAAndroidTheme(
    darkTheme: Boolean? = null,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences(APPEARANCE_PREFS, Context.MODE_PRIVATE)
    }
    val accessibilityRepo = remember(context) {
        AccessibilityPreferencesRepository(context.applicationContext)
    }
    val accessibilityState by accessibilityRepo.state.collectAsState()

    val systemDark = isSystemInDarkTheme()

    var selectedDark by remember(preferences) {
        mutableStateOf(
            if (preferences.contains(KEY_DARK_MODE)) {
                preferences.getBoolean(KEY_DARK_MODE, systemDark)
            } else {
                darkTheme ?: systemDark
            }
        )
    }

    val actions = remember(selectedDark) {
        SmaThemeActions(
            isDark = selectedDark,
            toggle = {
                val next = !selectedDark
                selectedDark = next
                preferences.edit().putBoolean(KEY_DARK_MODE, next).apply()
            }
        )
    }

    val resolvedColorScheme = when {
        accessibilityState.highContrast && selectedDark -> HighContrastDarkColorScheme
        accessibilityState.highContrast -> HighContrastLightColorScheme
        selectedDark -> DarkColorScheme
        else -> LightColorScheme
    }

    val dynamicTypography = remember(accessibilityState.textScaling) {
        getSmaTypography(accessibilityState.textScaling)
    }

    val calmCareColors = remember(selectedDark, accessibilityState.highContrast) {
        if (selectedDark) {
            CalmCareColors(
                deepOcean = CalmMint,
                premiumTeal = CalmPremiumTeal,
                mint = CalmMint,
                softMint = Color(0xFF1B3639),
                mutedSage = CalmGentleBlue,
                warmIvory = CalmDarkBackground,
                softMist = CalmDarkSurfaceVariant,
                slateInk = Color(0xFFE5EEEF),
                gentleBlue = CalmGentleBlue,
                softLavender = CalmSoftLavender,
                glassFill = CalmGlassFillDark,
                glassBorder = if (accessibilityState.highContrast) Color.White else CalmGlassBorderDark,
                heroGradient = Brush.linearGradient(
                    colors = listOf(Color(0xFF1B454B), Color(0xFF1A6B65))
                ),
                secondaryGradient = Brush.linearGradient(
                    colors = listOf(Color(0xFF223A44), Color(0xFF333555))
                ),
                isDark = true
            )
        } else {
            CalmCareColors(
                deepOcean = CalmDeepOcean,
                premiumTeal = CalmPremiumTeal,
                mint = CalmMint,
                softMint = CalmSoftMint,
                mutedSage = CalmMutedSage,
                warmIvory = CalmWarmIvory,
                softMist = CalmSoftMist,
                slateInk = CalmSlateInk,
                gentleBlue = CalmGentleBlue,
                softLavender = CalmSoftLavender,
                glassFill = if (accessibilityState.highContrast) Color.White else CalmGlassFillLight,
                glassBorder = if (accessibilityState.highContrast) CalmSlateInk else CalmGlassBorderLight,
                heroGradient = CalmHeroGradient,
                secondaryGradient = CalmSecondaryGradient,
                isDark = false
            )
        }
    }

    CompositionLocalProvider(
        LocalSmaThemeActions provides actions,
        LocalSmaAccessibility provides accessibilityState,
        LocalAccessibilityRepo provides accessibilityRepo,
        LocalCalmCareColors provides calmCareColors
    ) {
        MaterialTheme(
            colorScheme = resolvedColorScheme,
            typography = dynamicTypography,
            content = content
        )
    }
}

/**
 * Direct accessor to CalmCare 2.0 specialized tokens inside any Composable.
 */
object CalmTheme {
    val colors: CalmCareColors
        @Composable
        get() = LocalCalmCareColors.current
}
