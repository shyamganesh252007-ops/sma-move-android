package com.smamove.android.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.smamove.android.ui.animations.SmaMotion
import com.smamove.android.ui.animations.rememberSmaAnimationSpec
import com.smamove.android.ui.animations.rememberSmaReducedMotion
import com.smamove.android.ui.theme.CalmGlassGradientDark
import com.smamove.android.ui.theme.CalmGlassGradientLight
import com.smamove.android.ui.theme.CalmShapes
import com.smamove.android.ui.theme.CalmTheme
import com.smamove.android.ui.theme.LocalSmaAccessibility

/**
 * Soft vertical wash for healthcare screens.
 * High contrast keeps a flat surface so text separation stays strong.
 */
@Composable
fun Modifier.calmBackdrop(): Modifier {
    val colors = MaterialTheme.colorScheme
    val highContrast = LocalSmaAccessibility.current.highContrast
    if (highContrast) {
        return this.background(colors.background)
    }
    return this.background(
        Brush.verticalGradient(
            colors = listOf(
                colors.background,
                colors.surfaceVariant.copy(alpha = 0.55f),
                colors.background
            )
        )
    )
}

/**
 * Lightweight liquid-glass treatment: pale translucent fill, hairline highlight, no realtime blur.
 * Clinical reading surfaces should stay opaque. Use this for floating chrome and small overlays.
 */
@Composable
fun Modifier.calmLiquidGlass(
    shape: Shape = CalmShapes.Navigation,
    emphasis: Float = 0.92f
): Modifier {
    val colors = MaterialTheme.colorScheme
    val highContrast = LocalSmaAccessibility.current.highContrast
    val fill = if (highContrast) colors.surface else colors.surface.copy(alpha = emphasis)
    val stroke = if (highContrast) colors.outline else Color.White.copy(alpha = 0.72f)
    return this
        .clip(shape)
        .background(fill)
        .border(width = if (highContrast) 2.dp else 1.dp, color = stroke, shape = shape)
}

/**
 * Press scale tied to the real pressed state. Reduced motion holds the resting scale.
 */
@Composable
fun Modifier.calmPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = SmaMotion.PRESS_SCALE
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = rememberSmaReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (!reducedMotion && pressed) pressedScale else 1f,
        animationSpec = rememberSmaAnimationSpec(SmaMotion.BUTTON_PRESS),
        label = "CalmPressScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Clickable with the same interaction source used for press scale, so feedback matches the gesture.
 */
@Composable
fun Modifier.calmPressClickable(
    onClick: () -> Unit,
    role: Role? = Role.Button,
    enabled: Boolean = true,
    pressedScale: Float = SmaMotion.PRESS_SCALE
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val indication = LocalIndication.current
    return this
        .calmPressScale(interactionSource, pressedScale)
        .clickable(
            interactionSource = interactionSource,
            indication = indication,
            enabled = enabled,
            role = role,
            onClick = onClick
        )
}

/**
 * Decorative depth behind a screen. Shapes stay faint and are omitted in high contrast.
 */
@Composable
fun CalmDecorativeBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val highContrast = LocalSmaAccessibility.current.highContrast
    Box(modifier = modifier.calmBackdrop()) {
        if (!highContrast) {
            Box(
                modifier = Modifier
                    .size(180.dp)
                    .align(Alignment.TopEnd)
                    .offset(x = 48.dp, y = (-36).dp)
                    .background(colors.primary.copy(alpha = 0.06f), CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .align(Alignment.TopStart)
                    .offset(x = (-40).dp, y = 80.dp)
                    .background(colors.primary.copy(alpha = 0.04f), CircleShape)
            )
        }
        Box(modifier = Modifier.fillMaxSize(), content = content)
    }
}

/**
 * CalmCare 3.0 Subtle Liquid Glass surface.
 * Translucent backdrop with subtle ambient gradient, crisp 1dp hairline border, and soft shadow.
 * In high contrast mode, collapses to an opaque, highly accessible high-contrast surface.
 */
@Composable
fun CalmGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = CalmShapes.Card,
    emphasis: Float = 0.92f,
    shadowElevation: Dp = 4.dp,
    tonalElevation: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val highContrast = LocalSmaAccessibility.current.highContrast
    val calmColors = CalmTheme.colors
    val gradientBrush = when {
        highContrast -> SolidColor(MaterialTheme.colorScheme.surface)
        calmColors.isDark -> CalmGlassGradientDark
        else -> CalmGlassGradientLight
    }

    Surface(
        modifier = modifier,
        shape = shape,
        color = if (highContrast) MaterialTheme.colorScheme.surface else Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = if (highContrast) 2.dp else shadowElevation,
        tonalElevation = tonalElevation,
        border = BorderStroke(
            width = if (highContrast) 2.dp else 1.dp,
            color = if (highContrast) MaterialTheme.colorScheme.outline else calmColors.glassBorder
        )
    ) {
        Box(
            modifier = Modifier.background(gradientBrush),
            content = content
        )
    }
}

/**
 * Reusable subtle Liquid Glass container for dialogs, bottom sheets, navigation surfaces, and floating panels.
 */
@Composable
fun SmaGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = CalmShapes.Card,
    shadowElevation: Dp = 6.dp,
    tonalElevation: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    CalmGlassSurface(
        modifier = modifier,
        shape = shape,
        shadowElevation = shadowElevation,
        tonalElevation = tonalElevation,
        content = content
    )
}

/**
 * CalmCare 3.0 Subtle Liquid Glass Card.
 * Features 22–26dp rounded corners, translucent tint, soft ambient gradient, 1dp hairline border,
 * gentle shadow, safe opaque fallback in high contrast, and 48dp minimum interactive touch target.
 */
@Composable
fun SmaGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = CalmShapes.CardLarge,
    shadowElevation: Dp = 4.dp,
    containerBrush: Brush? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val highContrast = LocalSmaAccessibility.current.highContrast
    val calmColors = CalmTheme.colors
    val interactionSource = remember { MutableInteractionSource() }

    val resolvedBrush = when {
        highContrast -> SolidColor(MaterialTheme.colorScheme.surface)
        containerBrush != null -> containerBrush
        calmColors.isDark -> CalmGlassGradientDark
        else -> CalmGlassGradientLight
    }

    val interactiveModifier = if (onClick != null) {
        modifier
            .heightIn(min = 48.dp)
            .calmPressScale(interactionSource)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick
            )
            .focusable()
    } else {
        modifier
    }

    Surface(
        modifier = interactiveModifier,
        shape = shape,
        color = if (highContrast) MaterialTheme.colorScheme.surface else Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = if (highContrast) 2.dp else shadowElevation,
        tonalElevation = 1.dp,
        border = BorderStroke(
            width = if (highContrast) 2.dp else 1.dp,
            color = if (highContrast) MaterialTheme.colorScheme.outline else calmColors.glassBorder
        )
    ) {
        Column(
            modifier = Modifier.background(resolvedBrush),
            content = content
        )
    }
}

/**
 * CalmCare 2.0 Card.
 * Consistent corner radii, accessible click target (>48dp if interactive), and calm press animation.
 */
@Composable
fun CalmCard(
    modifier: Modifier = Modifier,
    shape: Shape = CalmShapes.Card,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    shadowElevation: Dp = 2.dp,
    isGlass: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val highContrast = LocalSmaAccessibility.current.highContrast
    val calmColors = CalmTheme.colors
    val interactionSource = remember { MutableInteractionSource() }

    val resolvedFill = when {
        highContrast -> MaterialTheme.colorScheme.surface
        isGlass -> calmColors.glassFill
        else -> containerColor
    }

    val resolvedBorder = when {
        highContrast -> BorderStroke(2.dp, MaterialTheme.colorScheme.outline)
        isGlass -> BorderStroke(1.dp, calmColors.glassBorder)
        else -> BorderStroke(1.dp, borderColor)
    }

    val baseModifier = if (onClick != null) {
        modifier
            .calmPressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick
            )
            .focusable()
    } else {
        modifier
    }

    Surface(
        modifier = baseModifier,
        shape = shape,
        color = resolvedFill,
        contentColor = contentColor,
        shadowElevation = if (highContrast) 2.dp else shadowElevation,
        tonalElevation = 1.dp,
        border = resolvedBorder
    ) {
        Column(content = content)
    }
}
