package com.smamove.android.feature.accessibility

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.core.accessibility.AccessibilityAnnouncer
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccessibilitySettingsScreen(
    onBack: () -> Unit,
    onOpenLivePreview: () -> Unit = {}
) {
    val context = LocalContext.current
    val accessibilityState = LocalSmaAccessibility.current
    val accessibilityRepo = LocalAccessibilityRepo.current

    val colors = MaterialTheme.colorScheme

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Accessibility Settings",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Intro Banner with CalmGlassSurface
            CalmGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(colors.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessibilityNew,
                            contentDescription = null,
                            tint = colors.onPrimary
                        )
                    }

                    Column {
                        Text(
                            text = "Comfort & Accessibility First",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "Engineered for varying muscle strength, tremor, reduced range of motion, and fatigue.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            // Live Accessibility Service Status Chip
            if (accessibilityState.isTouchExplorationActive || accessibilityState.isAccessibilityServiceActive) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SagePrimaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = OnSagePrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (accessibilityState.isTouchExplorationActive) {
                                "TalkBack touch exploration active. Gesture swiping automatically defers to screen-reader gestures."
                            } else {
                                "Android Accessibility service detected."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = OnSagePrimaryContainer,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Vision & Display Section
            Text(
                text = "Vision & Display",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AccessibilityToggleRow(
                        icon = Icons.Default.FormatSize,
                        title = "Enhanced Font Scaling (+15%)",
                        subtitle = "Increases body and label text sizing for effortless reading.",
                        checked = accessibilityState.textScaling,
                        onCheckedChange = { checked ->
                            accessibilityRepo?.setTextScaling(checked)
                            AccessibilityAnnouncer.announce(
                                context,
                                if (checked) "Enhanced font scaling enabled" else "Enhanced font scaling disabled"
                            )
                        }
                    )

                    HorizontalDivider(color = OutlineVariantColor.copy(alpha = 0.3f))

                    AccessibilityToggleRow(
                        icon = Icons.Default.Contrast,
                        title = "High Contrast Mode",
                        subtitle = "Sharpens borders, deepens charcoal text, and darkens surfaces.",
                        checked = accessibilityState.highContrast,
                        onCheckedChange = { checked ->
                            accessibilityRepo?.setHighContrast(checked)
                            AccessibilityAnnouncer.announce(
                                context,
                                if (checked) "High contrast mode enabled" else "High contrast mode disabled"
                            )
                        }
                    )

                    HorizontalDivider(color = OutlineVariantColor.copy(alpha = 0.3f))

                    AccessibilityToggleRow(
                        icon = Icons.Default.MotionPhotosOff,
                        title = "Reduced Motion & Transitions",
                        subtitle = "Eliminates rapid transitions and sliding animations.",
                        checked = accessibilityState.reducedMotion,
                        onCheckedChange = { checked ->
                            accessibilityRepo?.setReducedMotion(checked)
                            AccessibilityAnnouncer.announce(
                                context,
                                if (checked) "Reduced motion enabled" else "Reduced motion disabled"
                            )
                        }
                    )
                }
            }

            // Motor & Touch Targets Section
            Text(
                text = "Motor & Touch Targets",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AccessibilityToggleRow(
                        icon = Icons.Default.TouchApp,
                        title = "Generous Touch Targets (56dp)",
                        subtitle = "Expands all buttons, bottom navigation, and chips for easier tapping.",
                        checked = accessibilityState.generousTouchTargets,
                        onCheckedChange = { checked ->
                            accessibilityRepo?.setGenerousTouchTargets(checked)
                            AccessibilityAnnouncer.announce(
                                context,
                                if (checked) "Generous touch targets enabled" else "Generous touch targets set to standard"
                            )
                        }
                    )

                    HorizontalDivider(color = OutlineVariantColor.copy(alpha = 0.3f))

                    AccessibilityToggleRow(
                        icon = Icons.Default.Swipe,
                        title = "Optional Swipe Tab Navigation",
                        subtitle = "Allows horizontal swiping between primary patient tabs (Home, Care Plan, Wellbeing, Profile).",
                        checked = accessibilityState.gestureNavigationEnabled,
                        onCheckedChange = { checked ->
                            accessibilityRepo?.setGestureNavigationEnabled(checked)
                            AccessibilityAnnouncer.announce(
                                context,
                                if (checked) "Swipe tab navigation enabled" else "Swipe tab navigation disabled"
                            )
                        }
                    )

                    HorizontalDivider(color = OutlineVariantColor.copy(alpha = 0.3f))

                    AccessibilityToggleRow(
                        icon = Icons.Default.CheckCircleOutline,
                        title = "Single-Tap Task Completion",
                        subtitle = "Avoids drag-and-drop, swiping, or multi-finger holds.",
                        checked = accessibilityState.singleTapConfirmation,
                        onCheckedChange = { checked ->
                            accessibilityRepo?.setSingleTapConfirmation(checked)
                            AccessibilityAnnouncer.announce(
                                context,
                                if (checked) "Single-tap mode active" else "Single-tap mode disabled"
                            )
                        }
                    )
                }
            }

            // Screen Reader & Voice Guidance Cards
            Text(
                text = "Assisted Navigation Guidance",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    GuidanceRow(
                        icon = Icons.Default.RecordVoiceOver,
                        title = "TalkBack Screen Reader",
                        desc = "All screens feature explicit semantic roles, state announcements (e.g. Completed vs Not Completed), and logical heading hierarchies. Decorative icons are hidden from traversal."
                    )
                    HorizontalDivider(color = OutlineVariantColor.copy(alpha = 0.3f))
                    GuidanceRow(
                        icon = Icons.Default.Mic,
                        title = "Voice Access Compatibility",
                        desc = "Every button, field, and dialog has a unique, unambiguous visible text label. Say 'Tap [Button Name]' or 'Show numbers' to navigate completely hands-free."
                    )
                    HorizontalDivider(color = OutlineVariantColor.copy(alpha = 0.3f))
                    GuidanceRow(
                        icon = Icons.Default.Gamepad,
                        title = "Switch Access & D-Pad Keyboard",
                        desc = "All interactive components support hardware keyboard and adaptive switch traversal. Focus rings indicate the currently active control."
                    )
                }
            }

            // Android System Settings Link
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceContainerHigh)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = SagePrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Android System Accessibility Settings",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Text(
                        text = "TalkBack, Voice Access, Switch Access, system-wide font size, and display magnification are official Android OS features. Open your device settings below to configure them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )

                    SmaOutlinedButton(
                        text = "Open Android Accessibility Settings",
                        leadingIcon = Icons.AutoMirrored.Filled.OpenInNew,
                        onClick = {
                            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            try {
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                Toast.makeText(
                                    context,
                                    "Open Settings > Accessibility on your device.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }
            }

            // Save confirmation
            SmaPrimaryButton(
                text = "Apply Accessibility Preferences",
                leadingIcon = Icons.Default.Check,
                onClick = {
                    AccessibilityAnnouncer.announce(context, "Accessibility preferences saved successfully.")
                    onBack()
                }
            )

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun AccessibilityToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusable()
            .clickable(
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            )
            .semantics {
                this.role = Role.Switch
                contentDescription = "$title, $subtitle"
                stateDescription = if (checked) "On" else "Off"
            }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val colors = MaterialTheme.colorScheme
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(colors.surfaceVariant.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Switch(
            checked = checked,
            onCheckedChange = null, // Handled by row click to enlarge touch target
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
private fun GuidanceRow(
    icon: ImageVector,
    title: String,
    desc: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(SagePrimaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = OnSagePrimaryContainer,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
        }
    }
}
