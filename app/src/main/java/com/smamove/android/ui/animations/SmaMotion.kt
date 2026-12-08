package com.smamove.android.ui.animations

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavBackStackEntry
import com.smamove.android.ui.theme.LocalSmaAccessibility

/**
 * SMA-Move Central Motion Design System.
 *
 * Centralized motion tokens, accessible easings, and transitions.
 * Designed for calm, clear, non-disorienting healthcare interactions.
 * Strictly respects both user-selected Reduced Motion settings and system animator duration scale.
 */
object SmaMotion {

    // Standardized duration tokens (milliseconds).
    // INSTANT through PROGRESS stay fixed so existing motion checks remain valid.
    const val INSTANT = 100
    const val FAST = 150
    const val BUTTON_PRESS = 140
    const val CARD_PRESS = 160
    const val SELECTION = 200
    const val STANDARD = 220
    const val NAVIGATION = 240
    const val EXPAND = 260
    const val STATE = 240
    const val SHEET = 320
    const val SCREEN = 320
    const val CARD = 280
    const val PROGRESS = 350
    const val PROGRESS_RING = 720
    const val DECORATIVE = 420

    // Small movement distances (dp / px)
    const val CARD_OFFSET = 8
    const val NAV_SLIDE_OFFSET_PX = 24
    const val PRESS_SCALE = 0.98f

    // Reusable easing definitions
    val STANDARD_EASING = FastOutSlowInEasing
    val ENTRANCE_EASING = LinearOutSlowInEasing
    val EXIT_EASING = FastOutLinearInEasing

    /**
     * Determines whether reduced motion is active, evaluating both the app-level accessibility
     * preference and the Android system-wide animator duration scale setting.
     */
    fun isReducedMotionActive(context: Context, appReducedMotion: Boolean): Boolean {
        if (appReducedMotion) return true
        val animatorScale = try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        } catch (_: Exception) {
            1f
        }
        return animatorScale <= 0f
    }
}

/**
 * Resolves whether reduced motion is currently in effect (via app setting or system scale).
 */
@Composable
fun rememberSmaReducedMotion(): Boolean {
    val context = LocalContext.current
    val accessibility = LocalSmaAccessibility.current
    return remember(context, accessibility.reducedMotion) {
        SmaMotion.isReducedMotionActive(context, accessibility.reducedMotion)
    }
}

/**
 * Returns the effective animation duration in milliseconds.
 * Returns 0 if reduced motion is enabled or system animator scale is 0.
 */
@Composable
fun rememberSmaDuration(durationMillis: Int): Int {
    val isReduced = rememberSmaReducedMotion()
    return if (isReduced) 0 else durationMillis
}

/**
 * Preserved for backwards compatibility with any existing calls.
 */
@Composable
fun rememberSmaMotionDuration(durationMillis: Int): Int = rememberSmaDuration(durationMillis)

/**
 * Returns a tween AnimationSpec, or snap() when reduced motion is enabled.
 */
@Composable
fun <T> rememberSmaAnimationSpec(
    durationMillis: Int = SmaMotion.STANDARD,
    easing: androidx.compose.animation.core.Easing = SmaMotion.STANDARD_EASING,
    delayMillis: Int = 0
): AnimationSpec<T> {
    val isReduced = rememberSmaReducedMotion()
    return remember(isReduced, durationMillis, easing, delayMillis) {
        if (isReduced) {
            snap()
        } else {
            tween(
                durationMillis = durationMillis,
                delayMillis = delayMillis,
                easing = easing
            )
        }
    }
}

/**
 * Accessible fade-in transition honoring reduced-motion preferences.
 */
@Composable
fun smaFadeIn(
    durationMillis: Int = SmaMotion.FAST,
    delayMillis: Int = 0
): EnterTransition {
    val duration = rememberSmaDuration(durationMillis)
    return fadeIn(
        animationSpec = if (duration == 0) snap() else tween(duration, delayMillis, SmaMotion.ENTRANCE_EASING)
    )
}

/**
 * Accessible fade-out transition honoring reduced-motion preferences.
 */
@Composable
fun smaFadeOut(
    durationMillis: Int = SmaMotion.FAST
): ExitTransition {
    val duration = rememberSmaDuration(durationMillis)
    return fadeOut(
        animationSpec = if (duration == 0) snap() else tween(duration, easing = SmaMotion.EXIT_EASING)
    )
}

/**
 * Accessible vertical expansion transition for accordions or collapsible cards.
 */
@Composable
fun smaExpandVertically(
    durationMillis: Int = SmaMotion.EXPAND
): EnterTransition {
    val isReduced = rememberSmaReducedMotion()
    return if (isReduced) {
        fadeIn(animationSpec = snap())
    } else {
        expandVertically(
            animationSpec = tween(durationMillis, easing = SmaMotion.ENTRANCE_EASING),
            expandFrom = Alignment.Top
        ) + fadeIn(
            animationSpec = tween(durationMillis, easing = SmaMotion.ENTRANCE_EASING)
        )
    }
}

/**
 * Accessible vertical collapse transition for accordions or collapsible cards.
 */
@Composable
fun smaShrinkVertically(
    durationMillis: Int = SmaMotion.EXPAND
): ExitTransition {
    val isReduced = rememberSmaReducedMotion()
    return if (isReduced) {
        fadeOut(animationSpec = snap())
    } else {
        shrinkVertically(
            animationSpec = tween(durationMillis, easing = SmaMotion.EXIT_EASING),
            shrinkTowards = Alignment.Top
        ) + fadeOut(
            animationSpec = tween(durationMillis, easing = SmaMotion.EXIT_EASING)
        )
    }
}

/**
 * Root navigation enter transition.
 * When reduced motion is disabled: subtle crossfade + gentle 40px drift.
 * When reduced motion is enabled: instant snap crossfade with zero spatial slide.
 */
fun smaNavEnterTransition(
    isReducedMotion: Boolean
): AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    if (isReducedMotion) {
        fadeIn(animationSpec = snap())
    } else {
        fadeIn(
            animationSpec = tween(
                durationMillis = SmaMotion.NAVIGATION,
                easing = SmaMotion.ENTRANCE_EASING
            )
        ) + slideInHorizontally(
            animationSpec = tween(
                durationMillis = SmaMotion.NAVIGATION,
                easing = SmaMotion.ENTRANCE_EASING
            ),
            initialOffsetX = { SmaMotion.NAV_SLIDE_OFFSET_PX }
        )
    }
}

/**
 * Root navigation exit transition.
 */
fun smaNavExitTransition(
    isReducedMotion: Boolean
): AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    if (isReducedMotion) {
        fadeOut(animationSpec = snap())
    } else {
        fadeOut(
            animationSpec = tween(
                durationMillis = SmaMotion.FAST,
                easing = SmaMotion.EXIT_EASING
            )
        )
    }
}

/**
 * Root navigation popEnter transition (navigating back).
 */
fun smaNavPopEnterTransition(
    isReducedMotion: Boolean
): AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    if (isReducedMotion) {
        fadeIn(animationSpec = snap())
    } else {
        fadeIn(
            animationSpec = tween(
                durationMillis = SmaMotion.NAVIGATION,
                easing = SmaMotion.ENTRANCE_EASING
            )
        ) + slideInHorizontally(
            animationSpec = tween(
                durationMillis = SmaMotion.NAVIGATION,
                easing = SmaMotion.ENTRANCE_EASING
            ),
            initialOffsetX = { -SmaMotion.NAV_SLIDE_OFFSET_PX }
        )
    }
}

/**
 * Root navigation popExit transition.
 */
fun smaNavPopExitTransition(
    isReducedMotion: Boolean
): AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    if (isReducedMotion) {
        fadeOut(animationSpec = snap())
    } else {
        fadeOut(
            animationSpec = tween(
                durationMillis = SmaMotion.FAST,
                easing = SmaMotion.EXIT_EASING
            )
        )
    }
}

/**
 * Gentle crossfade transition for top-level tab destinations (Home, Care Plan, Wellbeing, Profile)
 * to avoid lateral disorientation during peer-level switching.
 */
fun smaTabEnterTransition(
    isReducedMotion: Boolean
): AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    if (isReducedMotion) {
        fadeIn(animationSpec = snap())
    } else {
        fadeIn(
            animationSpec = tween(
                durationMillis = SmaMotion.STANDARD,
                easing = SmaMotion.STANDARD_EASING
            )
        )
    }
}

/**
 * Gentle crossfade exit transition for top-level tab destinations.
 */
fun smaTabExitTransition(
    isReducedMotion: Boolean
): AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    if (isReducedMotion) {
        fadeOut(animationSpec = snap())
    } else {
        fadeOut(
            animationSpec = tween(
                durationMillis = SmaMotion.FAST,
                easing = SmaMotion.EXIT_EASING
            )
        )
    }
}

/**
 * Subtle dialog entrance modifier: gentle fade-in + 96%->100% scale over [SmaMotion.STANDARD],
 * snapping immediately when reduced motion is active.
 */
fun Modifier.smaDialogEntrance(): Modifier = composed {
    val isReducedMotion = rememberSmaReducedMotion()
    var visible by remember { mutableStateOf(isReducedMotion) }
    LaunchedEffect(Unit) { visible = true }

    val spec: AnimationSpec<Float> = if (isReducedMotion) {
        snap()
    } else {
        tween(durationMillis = SmaMotion.STANDARD, easing = SmaMotion.ENTRANCE_EASING)
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spec,
        label = "smaDialogAlpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.96f,
        animationSpec = spec,
        label = "smaDialogScale"
    )

    this.graphicsLayer {
        this.alpha = alpha
        this.scaleX = scale
        this.scaleY = scale
    }
}
