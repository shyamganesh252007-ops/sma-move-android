package com.smamove.android.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    HEALTH,
    PROFILE
}

// ============================================================
// FLOATING LIQUID ROLE BOTTOM NAVIGATION
// ============================================================

@Composable
fun <T> SmaRoleBottomNavigationBar(
    currentDestination: T,
    destinations: List<Triple<T, ImageVector, String>>,
    onNavigate: (T) -> Unit
) {
    val accessibility = LocalSmaAccessibility.current
    val isReducedMotion = rememberSmaReducedMotion()
    val calmColors = CalmTheme.colors

    val selectedIndex = destinations.indexOfFirst { it.first == currentDestination }.coerceAtLeast(0)
    val barHeight = if (accessibility.generousTouchTargets) 82.dp else 70.dp

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .height(barHeight),
        shape = RoundedCornerShape(32.dp),
        color = if (accessibility.highContrast) {
            MaterialTheme.colorScheme.surface
        } else if (calmColors.isDark) {
            CalmDarkSurface
        } else {
            Color.White
        },
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = if (accessibility.highContrast) 1.dp else 4.dp,
        tonalElevation = 1.dp,
        border = BorderStroke(
            width = if (accessibility.highContrast) 2.dp else 1.dp,
            color = if (accessibility.highContrast) {
                MaterialTheme.colorScheme.outline
            } else if (calmColors.isDark) {
                CalmDarkOutlineVariant
            } else {
                CalmBorderSubtle
            }
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            val totalWidth = maxWidth
            val itemCount = destinations.size.coerceAtLeast(1)
            val itemWidth = totalWidth / itemCount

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
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        if (accessibility.highContrast || calmColors.isDark) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            CalmSoftMint
                        }
                    )
                    .border(
                        width = if (accessibility.highContrast) 2.dp else 1.dp,
                        color = if (accessibility.highContrast) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                        },
                        shape = RoundedCornerShape(24.dp)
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
                            if (calmColors.isDark) CalmMint else CalmPremiumTeal
                        } else {
                            if (calmColors.isDark) Color(0xFF88A0A4) else CalmSecondaryText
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
                            .clip(RoundedCornerShape(24.dp))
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
                            .padding(horizontal = 2.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = destination.second,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier
                                .size(22.dp)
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

@Composable
fun SmaBottomNavigationBar(
    currentDestination: SmaNavDestination,
    onNavigate: (SmaNavDestination) -> Unit
) {
    val destinations = listOf(
        Triple(SmaNavDestination.HOME, Icons.Default.Home, "Home"),
        Triple(SmaNavDestination.CARE_PLAN, Icons.AutoMirrored.Filled.Assignment, "Care Plan"),
        Triple(SmaNavDestination.HEALTH, Icons.Default.HealthAndSafety, "Health"),
        Triple(SmaNavDestination.PROFILE, Icons.Default.AccountCircle, "Profile")
    )
    SmaRoleBottomNavigationBar(
        currentDestination = currentDestination,
        destinations = destinations,
        onNavigate = onNavigate
    )
}

// ============================================================
// SIGNATURE HERO CARD
// ============================================================

@Composable
fun SmaHeroCard(
    modifier: Modifier = Modifier,
    tag: String? = "CALMCARE 3.0",
    title: String,
    subtitle: String,
    icon: ImageVector = Icons.Default.Favorite,
    badgeText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val calmColors = CalmTheme.colors
    val accessibility = LocalSmaAccessibility.current

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = CalmShapes.CardLarge,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (accessibility.highContrast) {
                        SolidColor(MaterialTheme.colorScheme.primaryContainer)
                    } else {
                        calmColors.heroGradient
                    }
                )
                .then(
                    if (onActionClick != null) {
                        Modifier.clickable(onClick = onActionClick)
                    } else {
                        Modifier
                    }
                )
                .padding(22.dp)
        ) {
            // Elegant background depth rings
            Box(
                modifier = Modifier
                    .size(180.dp)
                    .align(Alignment.CenterEnd)
                    .offset(x = 40.dp, y = 20.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
            )
            Box(
                modifier = Modifier
                    .size(130.dp)
                    .align(Alignment.CenterEnd)
                    .offset(x = 10.dp, y = 20.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.09f))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!tag.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = tag.uppercase(),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                letterSpacing = 1.sp
                            )
                        }
                    }

                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        lineHeight = 30.sp
                    )

                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f),
                        lineHeight = 20.sp
                    )

                    if (!badgeText.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(CalmMint, CircleShape)
                            )
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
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
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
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
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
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
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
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
// CALMCARE 3.0 GLASS BUTTON, CHIP & INPUT
// ============================================================

@Composable
fun SmaGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    isPrimary: Boolean = false,
    leadingIcon: ImageVector? = null
) {
    val accessibility = LocalSmaAccessibility.current
    val calmColors = CalmTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val strokeWidth = if (accessibility.highContrast) 2.dp else 1.dp
    val strokeColor = when {
        accessibility.highContrast -> MaterialTheme.colorScheme.outline
        isPrimary -> CalmPremiumTeal
        else -> calmColors.glassBorder
    }
    val containerColor = when {
        accessibility.highContrast && isPrimary -> MaterialTheme.colorScheme.primary
        accessibility.highContrast -> MaterialTheme.colorScheme.surface
        isPrimary -> CalmPremiumTeal
        else -> calmColors.glassFill
    }
    val contentColor = when {
        isPrimary -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }

    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        interactionSource = interactionSource,
        modifier = modifier
            .calmPressScale(interactionSource)
            .fillMaxWidth()
            .heightIn(min = accessibility.buttonMinHeightDp.dp.coerceAtLeast(48.dp))
            .focusable()
            .semantics {
                role = Role.Button
                contentDescription = if (isLoading) "$text, loading" else text
            },
        shape = CalmShapes.Control,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            disabledContentColor = MaterialTheme.colorScheme.outline
        ),
        border = BorderStroke(strokeWidth, strokeColor)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = contentColor
                )
            } else if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (isPrimary) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SmaGlassChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    val accessibility = LocalSmaAccessibility.current
    val calmColors = CalmTheme.colors
    val isReducedMotion = rememberSmaReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }

    val targetContainer = when {
        accessibility.highContrast && selected -> MaterialTheme.colorScheme.primaryContainer
        accessibility.highContrast -> MaterialTheme.colorScheme.surface
        selected && calmColors.isDark -> Color(0xFF1B383C)
        selected -> CalmSoftMint
        calmColors.isDark -> CalmDarkSurfaceVariant.copy(alpha = 0.72f)
        else -> Color.White.copy(alpha = 0.85f)
    }
    val targetBorder = when {
        accessibility.highContrast && selected -> MaterialTheme.colorScheme.primary
        accessibility.highContrast -> MaterialTheme.colorScheme.outline
        selected && calmColors.isDark -> CalmMint
        selected -> CalmPremiumTeal
        calmColors.isDark -> CalmDarkOutline
        else -> CalmBorder
    }
    val targetContent = when {
        accessibility.highContrast && selected -> MaterialTheme.colorScheme.onPrimaryContainer
        selected && calmColors.isDark -> CalmMint
        selected -> CalmDeepOcean
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val containerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = if (isReducedMotion) snap() else tween(durationMillis = SmaMotion.SELECTION),
        label = "GlassChipContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = if (isReducedMotion) snap() else tween(durationMillis = SmaMotion.SELECTION),
        label = "GlassChipBorder"
    )

    Surface(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .calmPressScale(interactionSource)
            .clip(CalmShapes.Chip)
            .focusable()
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                role = Role.Tab,
                onClick = onClick
            )
            .semantics {
                this.role = Role.Tab
                this.selected = selected
                contentDescription = text
                stateDescription = if (selected) "Selected" else "Not selected"
            },
        shape = CalmShapes.Chip,
        color = containerColor,
        contentColor = targetContent,
        border = BorderStroke(
            width = if (selected || accessibility.highContrast) 1.5.dp else 1.dp,
            color = borderColor
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = targetContent,
                    modifier = Modifier.size(16.dp)
                )
            } else if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = targetContent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SmaGlassInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    helperText: String? = null,
    errorText: String? = null,
    leadingIcon: ImageVector? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None
) {
    val calmColors = CalmTheme.colors
    val colors = MaterialTheme.colorScheme
    val isError = !errorText.isNullOrBlank()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            placeholder = placeholder?.let { { Text(it) } },
            leadingIcon = leadingIcon?.let {
                {
                    Icon(
                        imageVector = it,
                        contentDescription = null,
                        tint = if (isError) colors.error else colors.primary
                    )
                }
            },
            trailingIcon = trailingIcon,
            singleLine = singleLine,
            minLines = minLines,
            enabled = enabled,
            isError = isError,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
            shape = CalmShapes.Control,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = if (calmColors.isDark) CalmDarkSurfaceVariant else CalmSoftMint.copy(alpha = 0.45f),
                unfocusedContainerColor = if (calmColors.isDark) CalmDarkSurface else Color.White.copy(alpha = 0.80f),
                focusedBorderColor = if (calmColors.isDark) CalmMint else CalmPremiumTeal,
                unfocusedBorderColor = if (calmColors.isDark) CalmDarkOutline else CalmBorder,
                errorBorderColor = colors.error
            ),
            modifier = Modifier.fillMaxWidth()
        )

        if (isError) {
            Text(
                text = errorText!!,
                style = MaterialTheme.typography.bodySmall,
                color = colors.error,
                modifier = Modifier.padding(start = 4.dp)
            )
        } else if (!helperText.isNullOrBlank()) {
            Text(
                text = helperText,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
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

/**
 * Lightweight skeleton placeholder card for slow-network loading states.
 * Respects reduced-motion settings without heavy shader overhead.
 */
@Composable
fun SmaLoadingSkeletonCard(
    modifier: Modifier = Modifier,
    lines: Int = 2
) {
    val isReducedMotion = rememberSmaReducedMotion()
    val alpha = if (isReducedMotion) {
        0.55f
    } else {
        val transition = rememberInfiniteTransition(label = "skeletonPulse")
        val animated by transition.animateFloat(
            initialValue = 0.42f,
            targetValue = 0.78f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "skeletonAlpha"
        )
        animated
    }
    val placeholderColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CalmShapes.CardLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(16.dp)
                    .clip(CircleShape)
                    .background(placeholderColor)
            )
            repeat(lines.coerceAtLeast(1)) { idx ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (idx % 2 == 0) 0.92f else 0.72f)
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(placeholderColor)
                )
            }
        }
    }
}
