package com.smamove.android.core.permissions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaSecondaryButton
import com.smamove.android.ui.theme.*

/**
 * Pre-permission educational rationale dialog for Camera access.
 * Explains on-device processing, privacy guarantees, and voluntariness before invoking the system prompt.
 */
@Composable
fun CameraRationaleDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    BasePermissionDialog(
        icon = Icons.Default.Videocam,
        iconTint = SagePrimary,
        iconBackground = SagePrimaryContainer,
        title = "Camera Access for Movement Tracking",
        description = "MoveTrack uses camera vision to track voluntary movement and posture landmarks directly on your device.",
        guarantees = listOf(
            "Strict On-Device Processing: MediaPipe models evaluate posture locally. Zero camera video or photos are saved, recorded to disk, or sent over the internet.",
            "Voluntary & Non-Diagnostic: Vision guidance is strictly optional. Choosing not to allow camera access does not limit your care plan, appointments, or journal."
        ),
        confirmText = "Continue to Android Prompt",
        dismissText = "Not Now",
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

/**
 * Dialog shown when Camera permission was denied, allowing a retry or continuing without camera.
 */
@Composable
fun CameraDeniedDialog(
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    BasePermissionDialog(
        icon = Icons.Default.VideocamOff,
        iconTint = ClinicalWarning,
        iconBackground = WarmStoneBackground,
        title = "Camera Permission Was Denied",
        description = "Vision-guided movement tracking requires camera access to detect body posture. You can retry the permission request or continue using all other SMA-Move features manually.",
        confirmText = "Retry Permission Request",
        dismissText = "Continue Without Camera",
        onConfirm = onRetry,
        onDismiss = onDismiss
    )
}

/**
 * Dialog shown when Camera permission was permanently blocked ("Don't ask again" or Settings policy).
 */
@Composable
fun CameraPermanentlyDeniedDialog(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    BasePermissionDialog(
        icon = Icons.Default.Settings,
        iconTint = SagePrimary,
        iconBackground = SagePrimaryContainer,
        title = "Camera Permission Blocked in Settings",
        description = "Camera permission has been blocked for SMA-Move in Android Settings. To use on-device movement tracking, please enable Camera permission in the App Settings page.",
        confirmText = "Open App Settings",
        dismissText = "Not Now",
        onConfirm = onOpenSettings,
        onDismiss = onDismiss
    )
}

/**
 * Pre-permission educational dialog for Notification permission on Android 13+.
 */
@Composable
fun NotificationRationaleDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    BasePermissionDialog(
        icon = Icons.Default.Notifications,
        iconTint = SagePrimary,
        iconBackground = SagePrimaryContainer,
        title = "Enable Reminder Notifications",
        description = "SMA-Move uses notifications to alert you of scheduled care tasks, upcoming specialist consultations, and gentle evening wellbeing reflections.",
        guarantees = listOf(
            "Clinical Care Only: Notifications are strictly for your personalized care schedule, never for marketing or unsolicited alerts.",
            "Fully Customizable: You can adjust or pause individual reminder channels at any time in Notification Preferences."
        ),
        confirmText = "Continue to Permission Prompt",
        dismissText = "Not Now",
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

/**
 * Dialog shown when Notifications are disabled at the Android OS or Channel level.
 */
@Composable
fun NotificationSettingsDialog(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    BasePermissionDialog(
        icon = Icons.Default.NotificationsOff,
        iconTint = ClinicalWarning,
        iconBackground = WarmStoneBackground,
        title = "Notifications Disabled in Android Settings",
        description = "Notifications for SMA-Move are turned off in your system settings. To receive scheduled care task and consultation reminders, please enable notifications in App Settings.",
        confirmText = "Open Notification Settings",
        dismissText = "Dismiss",
        onConfirm = onOpenSettings,
        onDismiss = onDismiss
    )
}

@Composable
private fun BasePermissionDialog(
    icon: ImageVector,
    iconTint: androidx.compose.ui.graphics.Color,
    iconBackground: androidx.compose.ui.graphics.Color,
    title: String,
    description: String,
    guarantees: List<String> = emptyList(),
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight(),
            shape = RoundedCornerShape(24.dp),
            color = SurfaceContainerLowest,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(iconBackground, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = OnWarmStone,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnWarmStoneVariant,
                        lineHeight = 20.sp
                    )
                }

                if (guarantees.isNotEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceContainerLow
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            guarantees.forEach { guarantee ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = SagePrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = guarantee,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OnWarmStone,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SmaPrimaryButton(
                        text = confirmText,
                        onClick = onConfirm
                    )
                    SmaSecondaryButton(
                        text = dismissText,
                        onClick = onDismiss
                    )
                }
            }
        }
    }
}
