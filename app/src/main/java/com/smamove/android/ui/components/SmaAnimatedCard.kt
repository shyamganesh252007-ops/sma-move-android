
package com.smamove.android.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.Modifier
import com.smamove.android.ui.animations.SmaMotion
import com.smamove.android.ui.animations.rememberSmaReducedMotion

/**
 * SMA-Move reusable animated card.
 *
 * Gentle entrance animation with reduced-motion support.
 * The card content remains accessible and interactive.
 */
@Composable
fun SmaAnimatedCard(
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    delayMillis: Int = 0,
    cornerRadius: Int = 24,
    content: @Composable BoxScope.() -> Unit
) {
    val reducedMotion = rememberSmaReducedMotion()

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (reducedMotion) {
            fadeIn(animationSpec = androidx.compose.animation.core.snap())
        } else {
            fadeIn(
                animationSpec = androidx.compose.animation.core.tween(
                    durationMillis = SmaMotion.CARD,
                    delayMillis = delayMillis,
                    easing = SmaMotion.STANDARD_EASING
                )
            ) + slideInVertically(
                animationSpec = androidx.compose.animation.core.tween(
                    durationMillis = SmaMotion.CARD,
                    delayMillis = delayMillis,
                    easing = SmaMotion.STANDARD_EASING
                ),
                initialOffsetY = { SmaMotion.CARD_OFFSET }
            )
        }
    ) {
        Box(
            modifier = Modifier,
            content = content
        )
    }
}
