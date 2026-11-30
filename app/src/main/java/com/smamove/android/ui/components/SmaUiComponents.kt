package com.smamove.android.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import com.smamove.android.ui.animations.SmaMotion
import com.smamove.android.ui.animations.rememberSmaReducedMotion
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smamove.android.ui.theme.*

// ============================================================
// TOP APP BAR
// ============================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmaTopAppBar(
    title: String = "SMA-Move",
    onBack: (() -> Unit)? = null,
    onOpenAccessibility: (() -> Unit)? = null,
    onOpenPrivacy: (() -> Unit)? = null,
    onOpenProfile: (() -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        tonalElevation = 2.dp,
        shadowElevation = 1.dp
    ) {
        TopAppBar(
            title = {
                Text(
                    text = title,
                    style = if (title.length > 20) {
                        MaterialTheme.typography.titleMedium
                    } else {
                        MaterialTheme.typography.titleLarge
                    },
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
            },
            navigationIcon = {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .focusable()
                            .semantics {
                                contentDescription = "Go back"
                                role = Role.Button
                            }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            actions = {
                val appearance = LocalSmaThemeActions.current
                IconButton(
                    onClick = appearance.toggle,
                    modifier = Modifier
                        .size(48.dp)
                        .focusable()
                        .semantics {
                            contentDescription = if (appearance.isDark) "Switch to light appearance" else "Switch to dark appearance"
                            role = Role.Button
                        }
                ) {
                    Icon(
                        imageVector = if (appearance.isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (onOpenAccessibility != null) {
                    IconButton(
                        onClick = onOpenAccessibility,
                        modifier = Modifier
                            .size(48.dp)
                            .focusable()
                            .semantics {
                                contentDescription = "Open accessibility settings"
                                role = Role.Button
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Accessibility,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (onOpenPrivacy != null) {
                    IconButton(
                        onClick = onOpenPrivacy,
                        modifier = Modifier
                            .size(48.dp)
                            .focusable()
                            .semantics {
                                contentDescription = "Open privacy and consent centre"
                                role = Role.Button
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (onOpenProfile != null) {
                    IconButton(
                        onClick = onOpenProfile,
                        modifier = Modifier
                            .size(48.dp)
                            .focusable()
                            .semantics {
                                contentDescription = "Open profile and settings"
                                role = Role.Button
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onSurface
            )
        )
    }
}

// ============================================================
// NAVIGATION DESTINATIONS
// ============================================================

enum class SmaNavDestination {
    HOME,
    CARE_PLAN,
    WELLBEING,
    PROFILE
}

// ============================================================
// FLOATING LIQUID PATIENT NAVIGATION
// ============================================================

@Composable
fun SmaBottomNavigationBar(
    currentDestination: SmaNavDestination,
    onNavigate: (SmaNavDestination) -> Unit
) {
    val accessibility = LocalSmaAccessibility.current
    val isReducedMotion = rememberSmaReducedMotion()
    val calmColors = CalmTheme.colors

    val destinations = listOf(
        Triple(SmaNavDestination.HOME, Icons.Default.Home, "Home"),
        Triple(SmaNavDestination.CARE_PLAN, Icons.AutoMirrored.Filled.Assignment, "Care plan"),
        Triple(SmaNavDestination.WELLBEING, Icons.Default.Favorite, "Wellbeing"),
        Triple(SmaNavDestination.PROFILE, Icons.Default.AccountCircle, "Profile")
    )

    val selectedIndex = destinations.indexOfFirst { it.first == currentDestination }.coerceAtLeast(0)
    val barHeight = if (accessibility.generousTouchTargets) 84.dp else 74.dp

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 8.dp)
            .height(barHeight),
        shape = CalmShapes.Navigation,
        color = if (accessibility.highContrast) {
            MaterialTheme.colorScheme.surface
        } else {
            calmColors.glassFill
        },
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = if (accessibility.highContrast) 2.dp else 8.dp,
        tonalElevation = 2.dp,
        border = BorderStroke(
            width = if (accessibility.highContrast) 2.dp else 1.dp,
            color = if (accessibility.highContrast) {
                MaterialTheme.colorScheme.outline
            } else {
                calmColors.glassBorder
            }
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            val totalWidth = maxWidth
            val itemWidth = totalWidth / 4

            // Floating Liquid Selection Capsule Indicator
            val targetOffset = itemWidth * selectedIndex
            val animatedOffset by animateDpAsState(
                targetValue = targetOffset,
                animationSpec = if (isReducedMotion) {
                    snap()
                } else {
                    tween(
                        durationMillis = SmaMotion.STANDARD,
                        easing = SmaMotion.STANDARD_EASING
                    )
                },
                label = "FloatingLiquidIndicator"
            )

            // Liquid selection capsule backdrop
            Box(
                modifier = Modifier
                    .offset(x = animatedOffset)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .clip(CalmShapes.Selection)
                    .background(
                        if (accessibility.highContrast) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.90f)
                        }
                    )
                    .border(
                        width = if (accessibility.highContrast) 2.dp else 1.dp,
                        color = if (accessibility.highContrast) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            calmColors.deepOcean.copy(alpha = 0.20f)
                        },
                        shape = CalmShapes.Selection
                    )
            )

            // Destination Items Row
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEach { destination ->
                    val isSelected = destination.first == currentDestination

                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.08f else 1f,
                        animationSpec = if (isReducedMotion) {
                            snap()
                        } else {
                            tween(
                                durationMillis = SmaMotion.FAST,
                                easing = SmaMotion.STANDARD_EASING
                            )
                        },
                        label = "TabIconScale"
                    )

                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = if (isReducedMotion) {
                            snap()
                        } else {
                            tween(durationMillis = SmaMotion.FAST)
                        },
                        label = "TabContentColor"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CalmShapes.Selection)
                            .focusable()
                            .clickable(
                                role = Role.Tab,
                                onClick = {
                                    if (!isSelected) {
                                        onNavigate(destination.first)
                                    }
                                }
                            )
                            .semantics {
                                contentDescription = "${destination.third} tab"
                                this.role = Role.Tab
                                this.selected = isSelected
                                stateDescription = if (isSelected) "Selected" else "Not selected"
                            }
                            .padding(horizontal = 2.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = destination.second,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier
                                .size(24.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = destination.third,
                            color = contentColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// ============================================================
// STATUS CHIP
// ============================================================

@Composable
fun SmaStatusChip(
    text: String,
    icon: ImageVector? = null,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val accessibility = LocalSmaAccessibility.current
    val minHeight = if (onClick != null) 48.dp else 30.dp

    val baseModifier = modifier
        .heightIn(min = minHeight)
        .background(
            containerColor,
            RoundedCornerShape(100.dp)
        )
        .then(
            if (accessibility.highContrast) {
                Modifier.border(1.5.dp, contentColor, RoundedCornerShape(100.dp))
            } else {
                Modifier.border(0.5.dp, contentColor.copy(alpha = 0.15f), RoundedCornerShape(100.dp))
            }
        )

    val interactiveModifier = if (onClick != null) {
        baseModifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .focusable()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                this.role = Role.Button
                contentDescription = text
            }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    } else {
        baseModifier.padding(horizontal = 12.dp, vertical = 6.dp)
    }

    Row(
        modifier = interactiveModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
        }

        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

// ============================================================
// UNIFIED CONNECTION & SYNCHRONIZATION STATUS INDICATOR
// ============================================================

enum class SmaSyncStatus(
    val label: String,
    val description: String
) {
    BACKEND_SYNCED("Synced", "All records synced with clinical backend"),
    SAVED_LOCALLY("Saved Locally", "Saved in encrypted local vault"),
    QUEUED_FOR_SYNC("Queued", "Queued to sync when server is reachable"),
    OFFLINE("Offline", "Offline - local device storage active")
}

@Composable
fun SmaSyncStatusIndicator(
    status: SmaSyncStatus,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val (icon, containerColor, contentColor) = when (status) {
        SmaSyncStatus.BACKEND_SYNCED -> Triple(
            Icons.Default.CloudDone,
            colors.primaryContainer,
            colors.onPrimaryContainer
        )
        SmaSyncStatus.SAVED_LOCALLY -> Triple(
            Icons.Default.Lock,
            colors.secondaryContainer,
            colors.onSecondaryContainer
        )
        SmaSyncStatus.QUEUED_FOR_SYNC -> Triple(
            Icons.Default.CloudUpload,
            colors.surfaceVariant,
            colors.onSurfaceVariant
        )
        SmaSyncStatus.OFFLINE -> Triple(
            Icons.Default.CloudOff,
            colors.surfaceVariant.copy(alpha = 0.6f),
            colors.outline
        )
    }

    Surface(
        modifier = modifier
            .semantics {
                contentDescription = "${status.label}: ${status.description}"
            },
        shape = RoundedCornerShape(100.dp),
        color = containerColor,
        border = BorderStroke(0.5.dp, contentColor.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
        }
    }
}

// ============================================================
// PRIMARY BUTTON
// ============================================================

@Composable
fun SmaPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    val accessibility = LocalSmaAccessibility.current
    val interactionSource = remember { MutableInteractionSource() }

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .calmPressScale(interactionSource)
            .fillMaxWidth()
            .heightIn(min = accessibility.buttonMinHeightDp.dp.coerceAtLeast(48.dp))
            .focusable()
            .semantics { role = Role.Button },
        shape = CalmShapes.Control,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// ============================================================
// SECONDARY BUTTON
// ============================================================

@Composable
fun SmaSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    val accessibility = LocalSmaAccessibility.current
    val interactionSource = remember { MutableInteractionSource() }

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .calmPressScale(interactionSource)
            .fillMaxWidth()
            .heightIn(min = accessibility.buttonMinHeightDp.dp.coerceAtLeast(48.dp))
            .focusable()
            .semantics { role = Role.Button },
        shape = CalmShapes.Control,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            disabledContentColor = MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// ============================================================
// OUTLINED BUTTON
// ============================================================

@Composable
fun SmaOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    val accessibility = LocalSmaAccessibility.current
    val interactionSource = remember { MutableInteractionSource() }
    val strokeWidth = if (accessibility.highContrast) 2.dp else 1.dp
    val strokeColor = if (accessibility.highContrast) {
        MaterialTheme.colorScheme.outline
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .calmPressScale(interactionSource)
            .fillMaxWidth()
            .heightIn(min = accessibility.buttonMinHeightDp.dp.coerceAtLeast(48.dp))
            .focusable()
            .semantics { role = Role.Button },
        shape = CalmShapes.Control,
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(strokeWidth, strokeColor)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// ============================================================
// CALMCARE 2.0 GLASS BUTTON
// ============================================================

@Composable
fun SmaGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    val accessibility = LocalSmaAccessibility.current
    val calmColors = CalmTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val strokeWidth = if (accessibility.highContrast) 2.dp else 1.dp
    val strokeColor = if (accessibility.highContrast) {
        MaterialTheme.colorScheme.outline
    } else {
        calmColors.glassBorder
    }

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .calmPressScale(interactionSource)
            .fillMaxWidth()
            .heightIn(min = accessibility.buttonMinHeightDp.dp.coerceAtLeast(48.dp))
            .focusable()
            .semantics { role = Role.Button },
        shape = CalmShapes.Control,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (accessibility.highContrast) MaterialTheme.colorScheme.surface else calmColors.glassFill,
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            disabledContentColor = MaterialTheme.colorScheme.outline
        ),
        border = BorderStroke(strokeWidth, strokeColor)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// ============================================================
// CALMCARE 2.0 SECTION HEADER
// ============================================================

@Composable
fun SmaSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f, fill = false)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!actionText.isNullOrBlank() && onActionClick != null) {
            TextButton(
                onClick = onActionClick,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .focusable()
            ) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

// ============================================================
// CALMCARE 2.0 INFO CALLOUT BANNER
// ============================================================

@Composable
fun SmaInfoCallout(
    text: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector = Icons.Default.Info,
    containerColor: Color = CalmSoftMist,
    contentColor: Color = CalmDeepOcean
) {
    val accessibility = LocalSmaAccessibility.current
    val strokeWidth = if (accessibility.highContrast) 2.dp else 1.dp
    val strokeColor = if (accessibility.highContrast) {
        MaterialTheme.colorScheme.outline
    } else {
        contentColor.copy(alpha = 0.20f)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CalmShapes.CardSubtle,
        color = containerColor,
        border = BorderStroke(strokeWidth, strokeColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = contentColor
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
