package com.smamove.android.core.accessibility

import android.content.Context
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smamove.android.ui.components.SmaNavDestination
import com.smamove.android.ui.theme.LocalSmaAccessibility
import com.smamove.android.ui.theme.SagePrimary
import kotlin.math.abs

/**
 * Modifier for optional, accessible single-finger horizontal swipe navigation
 * between the primary patient dashboard tabs.
 *
 * Guarantees:
 * 1. Safe edge exclusions (avoids Android 10+ predictive back edge triggers).
 * 2. Pure horizontal drag detection (never consumes or interferes with vertical list scrolling).
 * 3. TalkBack touch-exploration safety (deactivates automatically when screen readers are exploring).
 * 4. User preference toggle (disabled when user disables gesture navigation).
 * 5. Full preservation of equivalent visible bottom-bar controls.
 */
@Composable
fun Modifier.smaPatientTabSwipeGesture(
    currentDestination: SmaNavDestination,
    accessibilityState: SmaAccessibilityState,
    onNavigate: (SmaNavDestination) -> Unit
): Modifier {
    val context = LocalContext.current
    val density = LocalDensity.current

    // Safety checks: If gestures are disabled or TalkBack touch exploration is active, do nothing
    if (!accessibilityState.gestureNavigationEnabled || accessibilityState.isTouchExplorationActive) {
        return this
    }

    val minSwipeDistancePx = with(density) { 65.dp.toPx() }
    val edgeMarginPx = with(density) { 32.dp.toPx() }

    return this.pointerInput(currentDestination, accessibilityState.gestureNavigationEnabled) {
        val screenWidth = size.width.toFloat()

        var totalDragX = 0f
        var startedNearEdge = false

        detectHorizontalDragGestures(
            onDragStart = { startOffset ->
                totalDragX = 0f
                // Exclude touches starting near left/right screen edges to prevent collision with system back gestures
                startedNearEdge = (startOffset.x < edgeMarginPx || startOffset.x > (screenWidth - edgeMarginPx))
            },
            onDragEnd = {
                if (!startedNearEdge && abs(totalDragX) >= minSwipeDistancePx) {
                    if (totalDragX < 0) {
                        // Drag left -> Navigate to NEXT tab
                        val nextTab = getNextDestination(currentDestination)
                        if (nextTab != null && nextTab != currentDestination) {
                            AccessibilityAnnouncer.announceTabNavigated(context, getDestinationLabel(nextTab))
                            onNavigate(nextTab)
                        }
                    } else {
                        // Drag right -> Navigate to PREVIOUS tab
                        val prevTab = getPreviousDestination(currentDestination)
                        if (prevTab != null && prevTab != currentDestination) {
                            AccessibilityAnnouncer.announceTabNavigated(context, getDestinationLabel(prevTab))
                            onNavigate(prevTab)
                        }
                    }
                }
                totalDragX = 0f
                startedNearEdge = false
            },
            onDragCancel = {
                totalDragX = 0f
                startedNearEdge = false
            },
            onHorizontalDrag = { change, dragAmount ->
                totalDragX += dragAmount
                if (abs(totalDragX) > edgeMarginPx) {
                    change.consume()
                }
            }
        )
    }
}

internal fun getNextDestination(current: SmaNavDestination): SmaNavDestination? = when (current) {
    SmaNavDestination.HOME -> SmaNavDestination.CARE_PLAN
    SmaNavDestination.CARE_PLAN -> SmaNavDestination.WELLBEING
    SmaNavDestination.WELLBEING -> SmaNavDestination.PROFILE
    SmaNavDestination.PROFILE -> null
}

internal fun getPreviousDestination(current: SmaNavDestination): SmaNavDestination? = when (current) {
    SmaNavDestination.HOME -> null
    SmaNavDestination.CARE_PLAN -> SmaNavDestination.HOME
    SmaNavDestination.WELLBEING -> SmaNavDestination.CARE_PLAN
    SmaNavDestination.PROFILE -> SmaNavDestination.WELLBEING
}

internal fun getDestinationLabel(destination: SmaNavDestination): String = when (destination) {
    SmaNavDestination.HOME -> "Home"
    SmaNavDestination.CARE_PLAN -> "Daily Care Plan"
    SmaNavDestination.WELLBEING -> "Wellbeing Journal"
    SmaNavDestination.PROFILE -> "Profile and Settings"
}

internal fun getShortDestinationLabel(destination: SmaNavDestination): String = when (destination) {
    SmaNavDestination.HOME -> "Home"
    SmaNavDestination.CARE_PLAN -> "Care Plan"
    SmaNavDestination.WELLBEING -> "Journal"
    SmaNavDestination.PROFILE -> "Profile"
}

/**
 * Accessible visual gesture indicator for primary patient tabs.
 * Redesigned as a compact, non-obstructive 34dp pill that does not crowd content,
 * while preserving full TalkBack semantics and accessible clickable navigation targets
 * for motor accessibility and Voice Access ("Tap Previous Tab", "Tap Next Tab").
 */
@Composable
fun SmaPatientTabSwipeHint(
    currentDestination: SmaNavDestination,
    onNavigate: (SmaNavDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val accessibility = LocalSmaAccessibility.current
    if (!accessibility.gestureNavigationEnabled || accessibility.isTouchExplorationActive) {
        return
    }

    val prev = getPreviousDestination(currentDestination)
    val next = getNextDestination(currentDestination)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 36.dp)
            .semantics {
                this.contentDescription = "Swipe navigation available. Current section: ${getDestinationLabel(currentDestination)}."
            },
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (prev != null) {
                TextButton(
                    onClick = { onNavigate(prev) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .semantics {
                            this.role = Role.Button
                            this.contentDescription = "Swipe right or tap to go to ${getDestinationLabel(prev)}"
                        }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = SagePrimary
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = getShortDestinationLabel(prev),
                        style = MaterialTheme.typography.labelSmall,
                        color = SagePrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Swipe,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
                Text(
                    text = "Swipe tabs",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }

            if (next != null) {
                TextButton(
                    onClick = { onNavigate(next) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .semantics {
                            this.role = Role.Button
                            this.contentDescription = "Swipe left or tap to go to ${getDestinationLabel(next)}"
                        }
                ) {
                    Text(
                        text = getShortDestinationLabel(next),
                        style = MaterialTheme.typography.labelSmall,
                        color = SagePrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = SagePrimary
                    )
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }
        }
    }
}
