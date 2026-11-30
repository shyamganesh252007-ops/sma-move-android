package com.smamove.android.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.smamove.android.ui.animations.SmaMotion
import com.smamove.android.ui.animations.rememberSmaAnimationSpec
import com.smamove.android.ui.animations.rememberSmaReducedMotion
import com.smamove.android.ui.animations.smaFadeIn
import com.smamove.android.ui.theme.CalmBorder
import com.smamove.android.ui.theme.CalmShapes

/**
 * Indeterminate indicator used only while a real operation is in progress.
 */
@Composable
fun CalmLoadingIndicator(
    message: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.semantics {
            contentDescription = message
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CircularProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 3.dp,
            modifier = Modifier.size(36.dp)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Single-select choice with a restrained scale and colour change.
 * Selection is also exposed to TalkBack through the selected semantic.
 */
@Composable
fun CalmChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = label,
    selectedContainer: Color = MaterialTheme.colorScheme.primaryContainer,
    selectedContent: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedBorder: Color = MaterialTheme.colorScheme.primary
) {
    val reducedMotion = rememberSmaReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (!reducedMotion && selected) 1.04f else 1f,
        animationSpec = rememberSmaAnimationSpec(SmaMotion.SELECTION),
        label = "ChoiceScale"
    )
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics {
                role = Role.RadioButton
                this.selected = selected
                this.contentDescription = contentDescription
            }
            .calmPressClickable(onClick = onClick, role = Role.RadioButton),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) selectedContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) selectedBorder else CalmBorder
        )
    ) {
        Box(
            modifier = Modifier
                .height(48.dp)
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) selectedContent else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Seven-day count bars drawn only from supplied counts. Zero days stay visible as an empty track.
 */
@Composable
fun CalmCountBars(
    counts: List<Int>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    caption: String = "Check-ins recorded on each of the past seven days"
) {
    val peak = (counts.maxOrNull() ?: 0).coerceAtLeast(1)
    val reducedMotion = rememberSmaReducedMotion()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = caption },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        counts.forEachIndexed { index, count ->
            val fraction = count.toFloat() / peak.toFloat()
            val heightFraction by animateFloatAsState(
                targetValue = if (count == 0) 0.08f else fraction.coerceIn(0.18f, 1f),
                animationSpec = rememberSmaAnimationSpec(
                    durationMillis = if (reducedMotion) 0 else SmaMotion.PROGRESS_RING,
                    delayMillis = if (reducedMotion) 0 else index * 40
                ),
                label = "Bar$index"
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .height(64.dp)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp * heightFraction)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (count == 0) {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                                }
                            )
                    )
                }
                Text(
                    text = labels.getOrElse(index) { "" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun CalmEmptyState(
    title: String,
    message: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(36.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * One-shot fade (and a short rise when motion is allowed) for a section entering a screen.
 */
@Composable
fun CalmSectionEntrance(
    modifier: Modifier = Modifier,
    delayMillis: Int = 0,
    content: @Composable () -> Unit
) {
    val reducedMotion = rememberSmaReducedMotion()
    val fade = smaFadeIn(SmaMotion.SCREEN, delayMillis)
    val rise: FiniteAnimationSpec<IntOffset> = tween(
        durationMillis = SmaMotion.SCREEN,
        delayMillis = delayMillis,
        easing = SmaMotion.STANDARD_EASING
    )
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (reducedMotion) {
            fade
        } else {
            fade + slideInVertically(
                animationSpec = rise,
                initialOffsetY = { 12 }
            )
        }
    ) {
        content()
    }
}
