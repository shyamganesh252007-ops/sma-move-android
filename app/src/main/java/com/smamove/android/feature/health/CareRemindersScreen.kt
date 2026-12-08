package com.smamove.android.feature.health

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.smamove.android.ui.components.*
import com.smamove.android.ui.theme.*
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CareRemindersScreen(
    viewModel: WellbeingHubViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val reminders by viewModel.reminders.collectAsState()

    var showEditorDialog by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<CareReminderItem?>(null) }
    var notificationStatusNote by remember { mutableStateOf<String?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationStatusNote = if (granted) {
            "Reminder notifications enabled."
        } else {
            "Notification permission denied. Reminders are still saved in this list."
        }
    }

    fun scheduleWithPermissionCheck(item: CareReminderItem, snoozeMillis: Long? = null) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        CareReminderNotificationScheduler.schedule(context, item, snoozeMillis)
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Care Reminders",
                onBack = onBack
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingReminder = null
                    showEditorDialog = true
                },
                icon = { Icon(Icons.Default.AddAlert, contentDescription = null) },
                text = { Text("Add Reminder") },
                containerColor = colors.primary,
                contentColor = colors.onPrimary
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SmaInfoCallout(
                title = "Personal Reminder Safety Notice",
                text = "Reminders apply only to schedules explicitly entered by you or your authorized caregiver. SMA-Move never recommends medications, dosages, or treatment plans.",
                icon = Icons.Default.Info,
                containerColor = CalmSoftMist,
                contentColor = CalmDeepOcean
            )

            notificationStatusNote?.let { note ->
                SmaInfoCallout(
                    text = note,
                    icon = Icons.Default.Notifications,
                    containerColor = CalmSoftMint,
                    contentColor = CalmDeepOcean
                )
            }

            SmaSectionHeader(
                title = "Your Schedules",
                subtitle = if (reminders.isEmpty()) "No reminders created yet" else "${reminders.size} reminder(s)"
            )

            if (reminders.isEmpty()) {
                SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Tap \"Add Reminder\" to set up reminders for your appointments, care-plan routines, or personal schedules.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                reminders.forEach { reminder ->
                    SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = reminder.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        text = "${reminder.timeLabel} • ${reminder.category.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                SmaStatusChip(
                                    text = if (reminder.isCompleted) "Completed" else "Active",
                                    containerColor = if (reminder.isCompleted) CalmSuccessContainer else colors.primaryContainer,
                                    contentColor = if (reminder.isCompleted) CalmOnSuccessContainer else colors.onPrimaryContainer
                                )
                            }

                            if (reminder.notes.isNotBlank()) {
                                Text(
                                    text = reminder.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TextButton(
                                    onClick = {
                                        val updated = reminder.copy(isCompleted = !reminder.isCompleted, snoozedUntilMillis = null)
                                        viewModel.saveReminder(updated) { saved ->
                                            if (saved.isCompleted) {
                                                CareReminderNotificationScheduler.cancel(context, saved.id)
                                            } else {
                                                scheduleWithPermissionCheck(saved)
                                            }
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(if (reminder.isCompleted) "Reactivate" else "Complete")
                                }

                                if (!reminder.isCompleted) {
                                    TextButton(
                                        onClick = {
                                            val snoozeAt = System.currentTimeMillis() + 15 * 60 * 1000L
                                            val updated = reminder.copy(snoozedUntilMillis = snoozeAt)
                                            viewModel.saveReminder(updated) { saved ->
                                                scheduleWithPermissionCheck(saved, snoozeAt)
                                                notificationStatusNote = "\"${saved.title}\" snoozed for 15 minutes."
                                            }
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Snooze 15m")
                                    }
                                }

                                TextButton(
                                    onClick = {
                                        editingReminder = reminder
                                        showEditorDialog = true
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Edit")
                                }

                                TextButton(
                                    onClick = {
                                        viewModel.deleteReminder(reminder.id) {
                                            CareReminderNotificationScheduler.cancel(context, reminder.id)
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Delete", color = ClinicalError)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(84.dp))
        }
    }

    if (showEditorDialog) {
        ReminderEditorDialog(
            initial = editingReminder,
            onDismiss = { showEditorDialog = false },
            onSave = { item ->
                viewModel.saveReminder(item) { saved ->
                    scheduleWithPermissionCheck(saved)
                    showEditorDialog = false
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderEditorDialog(
    initial: CareReminderItem?,
    onDismiss: () -> Unit,
    onSave: (CareReminderItem) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: CareReminderCategory.ROUTINE) }
    var hourText by remember { mutableStateOf(String.format(Locale.US, "%02d", initial?.hourOfDay ?: 9)) }
    var minuteText by remember { mutableStateOf(String.format(Locale.US, "%02d", initial?.minute ?: 0)) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial != null) "Edit Reminder" else "New Care Reminder",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Reminder Title") },
                    placeholder = { Text("e.g. Evening hydration or clinic check-in") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CareReminderCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { if (it.length <= 2) hourText = it.filter(Char::isDigit) },
                        label = { Text("Hour (0-23)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { if (it.length <= 2) minuteText = it.filter(Char::isDigit) },
                        label = { Text("Min (0-59)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Optional Notes") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val h = (hourText.toIntOrNull() ?: 9).coerceIn(0, 23)
                    val m = (minuteText.toIntOrNull() ?: 0).coerceIn(0, 59)
                    val formattedTime = String.format(Locale.US, "%02d:%02d", h, m)
                    onSave(
                        (initial ?: CareReminderItem()).copy(
                            title = title.trim(),
                            category = category,
                            hourOfDay = h,
                            minute = m,
                            timeLabel = formattedTime,
                            notes = notes.trim(),
                            isCompleted = false,
                            snoozedUntilMillis = null
                        )
                    )
                },
                enabled = title.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
