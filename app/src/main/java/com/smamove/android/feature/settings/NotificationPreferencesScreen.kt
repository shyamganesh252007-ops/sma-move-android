package com.smamove.android.feature.settings

import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.smamove.android.core.notifications.SmaNotificationManager
import com.smamove.android.core.permissions.NotificationRationaleDialog
import com.smamove.android.core.permissions.NotificationSettingsDialog
import com.smamove.android.core.permissions.PermissionHelper
import com.smamove.android.feature.appointments.AppointmentViewModel
import com.smamove.android.feature.careplan.CarePlanViewModel
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaSecondaryButton
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.*

private const val NOTIFICATION_PREFS = "sma_move_notification_prefs"
private const val KEY_REFLECTION_TIME = "reflection_reminder_time"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationPreferencesScreen(
    carePlanViewModel: CarePlanViewModel? = null,
    appointmentViewModel: AppointmentViewModel? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val notifPrefs = remember(context) {
        context.getSharedPreferences(NOTIFICATION_PREFS, android.content.Context.MODE_PRIVATE)
    }

    var careTaskRemindersEnabled by remember { mutableStateOf(true) }
    var appointmentAlert by remember { mutableStateOf(true) }
    var eveningReflectionAlert by remember { mutableStateOf(true) }
    var reflectionReminderTime by remember {
        mutableStateOf(notifPrefs.getString(KEY_REFLECTION_TIME, "8:00 PM") ?: "8:00 PM")
    }
    val reflectionTimeOptions = listOf("7:30 PM", "8:00 PM", "8:30 PM", "9:00 PM")
    var smsAlertsEnabled by remember { mutableStateOf(false) }

    // Patient-specific scheduled tasks from CarePlanViewModel
    val careTasks = carePlanViewModel?.tasks ?: emptyList()
    val appointmentState by (appointmentViewModel?.uiState?.collectAsState() ?: remember { mutableStateOf(null) })
    val appointments = appointmentState?.appointments ?: emptyList()

    // Per-task notification preferences map (defaults to enabled for scheduled tasks)
    val taskAlertOverrides = remember { mutableStateMapOf<Int, Boolean>() }

    // Dialog & Permission State
    var showNotificationRationaleDialog by remember { mutableStateOf(false) }
    var showNotificationSettingsDialog by remember { mutableStateOf(false) }
    var hasRequestedNotification by remember { mutableStateOf(false) }
    var isOsNotificationBlocked by remember { mutableStateOf(false) }
    var pendingToggleAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    // Re-check notification permission / OS-level status on resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isOsNotificationBlocked = !NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasRequestedNotification = true
        if (isGranted) {
            isOsNotificationBlocked = false
            pendingToggleAction?.invoke()
            pendingToggleAction = null
            Toast.makeText(context, "Notifications enabled for SMA-Move.", Toast.LENGTH_SHORT).show()
        } else {
            pendingToggleAction = null
            val activity = PermissionHelper.findActivity(context)
            if (activity != null && PermissionHelper.isPermanentlyDenied(
                    activity,
                    PermissionHelper.POST_NOTIFICATIONS_PERMISSION,
                    hasRequestedNotification
                )
            ) {
                showNotificationSettingsDialog = true
            } else {
                Toast.makeText(
                    context,
                    "Notifications remain off. You can enable them at any time.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    /**
     * Contextually verifies runtime and channel prerequisites when a reminder switch is turned ON.
     */
    fun handleToggleAttempt(targetState: Boolean, onApply: (Boolean) -> Unit) {
        if (!targetState) {
            onApply(false)
            return
        }

        // 1. Ensure notification channels are registered idempotently (API 26+)
        SmaNotificationManager.ensureNotificationChannels(context)

        // 2. Check if notifications are blocked at the OS level
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) {
            isOsNotificationBlocked = true
            pendingToggleAction = { onApply(true) }
            showNotificationSettingsDialog = true
            return
        }

        // 3. On Android 13+ (API 33+), check runtime POST_NOTIFICATIONS
        if (PermissionHelper.requiresNotificationRuntimePermission()) {
            val isGranted = ContextCompat.checkSelfPermission(
                context,
                PermissionHelper.POST_NOTIFICATIONS_PERMISSION
            ) == PackageManager.PERMISSION_GRANTED

            if (!isGranted) {
                pendingToggleAction = { onApply(true) }
                showNotificationRationaleDialog = true
                return
            }
        }

        // On Android 12 and below or if already granted on Android 13+:
        onApply(true)
    }

    val colors = MaterialTheme.colorScheme

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Notification Preferences",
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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Notification Preferences",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Manage reminder preferences for scheduled care tasks, consultations, and wellbeing check-ins.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }

            // OS-level Notification Disabled Banner (non-intrusive, accessible)
            if (isOsNotificationBlocked) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { PermissionHelper.openNotificationSettings(context) },
                    shape = CalmShapes.CardSubtle,
                    colors = CardDefaults.cardColors(containerColor = ClinicalWarningContainer.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsOff,
                            contentDescription = null,
                            tint = ClinicalWarning,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Notifications disabled in Android Settings",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                            Text(
                                text = "Tap here to open system settings and turn notifications on for scheduled reminders.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // General Notification Channels (CalmGlassSurface)
            Text(
                text = "General Channels",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground
            )

            CalmGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NotificationToggleRow(
                        title = "Care Task Reminders",
                        subtitle = "Enable reminder notifications for scheduled daily care tasks",
                        checked = careTaskRemindersEnabled,
                        onCheckedChange = { target ->
                            handleToggleAttempt(target) { careTaskRemindersEnabled = it }
                        }
                    )

                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))

                    NotificationToggleRow(
                        title = "Clinical Appointment Notices",
                        subtitle = if (appointments.isNotEmpty()) {
                            "Alert 1 hour before scheduled consultations (${appointments.size} active)"
                        } else {
                            "Alert 1 hour before scheduled consultations (No upcoming appointments)"
                        },
                        checked = appointmentAlert,
                        onCheckedChange = { target ->
                            handleToggleAttempt(target) { appointmentAlert = it }
                        }
                    )

                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))

                    NotificationToggleRow(
                        title = "Evening Wellbeing Reflection",
                        subtitle = "Daily prompt to log comfort, fatigue, and posture notes (at $reflectionReminderTime)",
                        checked = eveningReflectionAlert,
                        onCheckedChange = { target ->
                            handleToggleAttempt(target) { eveningReflectionAlert = it }
                        }
                    )

                    if (eveningReflectionAlert) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Reminder Time",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                reflectionTimeOptions.forEach { timeStr ->
                                    val isSelected = reflectionReminderTime == timeStr
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            reflectionReminderTime = timeStr
                                            notifPrefs.edit().putString(KEY_REFLECTION_TIME, timeStr).apply()
                                            Toast.makeText(context, "Reflection reminder set for $timeStr", Toast.LENGTH_SHORT).show()
                                        },
                                        label = { Text(timeStr) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = colors.primaryContainer,
                                            selectedLabelColor = colors.onPrimaryContainer,
                                            containerColor = colors.surfaceVariant,
                                            labelColor = colors.onSurfaceVariant
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Patient-Specific Scheduled Care Reminders
            Text(
                text = "Scheduled Care Reminders",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground
            )

            if (!careTaskRemindersEnabled) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.CardSubtle,
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CalmBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsOff,
                            contentDescription = null,
                            tint = colors.outline,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "Care Task Reminders Paused",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Turn on 'Care Task Reminders' above to receive alerts for your daily plan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else if (careTasks.isEmpty()) {
                // Neutral empty state when no patient-specific tasks exist
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.CardSubtle,
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CalmBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsNone,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No care reminders scheduled",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Task reminders will appear here when care tasks are added to your care plan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                // Legitimate patient-specific reminders from CarePlanViewModel
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.CardSubtle,
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CalmBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        careTasks.forEachIndexed { index, task ->
                            if (index > 0) {
                                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.3f))
                            }
                            val isTaskEnabled = taskAlertOverrides[task.id] ?: true
                            NotificationToggleRow(
                                title = "${task.title} (${task.scheduledTime})",
                                subtitle = task.description.ifBlank { "Scheduled care routine" },
                                checked = isTaskEnabled,
                                onCheckedChange = { target ->
                                    handleToggleAttempt(target) {
                                        taskAlertOverrides[task.id] = it
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // SMS Backup Channel
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardSubtle,
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, CalmBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NotificationToggleRow(
                        title = "SMS Backup Reminders (+91 Phone)",
                        subtitle = "Receive critical visit links via SMS (Standard Indian carrier rates apply)",
                        checked = smsAlertsEnabled,
                        onCheckedChange = { smsAlertsEnabled = it }
                    )
                }
            }

            SmaPrimaryButton(
                text = "Save Notification Settings",
                leadingIcon = Icons.Default.Check,
                onClick = {
                    Toast.makeText(context, "Notification preferences updated.", Toast.LENGTH_SHORT).show()
                    onBack()
                }
            )

            SmaSecondaryButton(
                text = "Back",
                onClick = onBack
            )
        }
    }

    // Pre-permission Notification Rationale Dialog (Android 13+)
    if (showNotificationRationaleDialog) {
        NotificationRationaleDialog(
            onConfirm = {
                showNotificationRationaleDialog = false
                hasRequestedNotification = true
                notificationPermissionLauncher.launch(PermissionHelper.POST_NOTIFICATIONS_PERMISSION)
            },
            onDismiss = {
                showNotificationRationaleDialog = false
                pendingToggleAction = null
            }
        )
    }

    // OS-level or permanently disabled Notification Settings Dialog
    if (showNotificationSettingsDialog) {
        NotificationSettingsDialog(
            onOpenSettings = {
                showNotificationSettingsDialog = false
                pendingToggleAction = null
                PermissionHelper.openNotificationSettings(context)
            },
            onDismiss = {
                showNotificationSettingsDialog = false
                pendingToggleAction = null
            }
        )
    }
}

@Composable
private fun NotificationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onPrimary,
                checkedTrackColor = colors.primary
            )
        )
    }
}
