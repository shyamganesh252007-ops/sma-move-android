package com.smamove.android.feature.caregiver

import android.widget.Toast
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
import com.smamove.android.core.network.dto.CareTaskData
import com.smamove.android.core.network.dto.ScheduleCareTaskRequest
import com.smamove.android.core.network.dto.UpdateCareTaskRequest
import com.smamove.android.ui.components.*
import com.smamove.android.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleCareTaskScreen(
    careCircleViewModel: CareCircleViewModel,
    editingTaskId: Int? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val uiState by careCircleViewModel.uiState.collectAsState()

    val approvedPatients = remember(uiState.caregiverPatients) {
        uiState.caregiverPatients.filter { it.accessStatus == "approved" }
    }
    var selectedPatientId by remember(uiState.selectedPatient, approvedPatients) {
        mutableStateOf(
            uiState.selectedPatient?.patientUserId
                ?: approvedPatients.firstOrNull()?.patientUserId
        )
    }
    val activePatient = approvedPatients.firstOrNull { it.patientUserId == selectedPatientId }

    val existingTask: CareTaskData? = remember(editingTaskId, uiState.selectedPatientTasks) {
        if (editingTaskId != null) {
            uiState.selectedPatientTasks.firstOrNull { it.id == editingTaskId }
        } else null
    }

    val categories = listOf(
        "Daily Routine",
        "Personal Care Assistance",
        "Comfort and Wellbeing",
        "Appointment",
        "Medication Reminder",
        "Care Plan Activity",
        "Other"
    )
    val weekdays = listOf(
        "1" to "Mon",
        "2" to "Tue",
        "3" to "Wed",
        "4" to "Thu",
        "5" to "Fri",
        "6" to "Sat",
        "7" to "Sun"
    )

    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date()) }

    var title by remember(existingTask) { mutableStateOf(existingTask?.title ?: "") }
    var description by remember(existingTask) { mutableStateOf(existingTask?.description ?: "") }
    var category by remember(existingTask) { mutableStateOf(existingTask?.category ?: categories.first()) }
    var scheduledDate by remember(existingTask) { mutableStateOf(existingTask?.scheduledDate ?: todayIso) }
    var scheduledTime by remember(existingTask) { mutableStateOf(existingTask?.scheduledTime ?: "09:00 AM") }
    var scheduleType by remember(existingTask) { mutableStateOf(existingTask?.scheduleType ?: "one_time") }
    var selectedWeekdays by remember(existingTask) {
        mutableStateOf(
            existingTask?.recurrenceDays
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?.toSet()
                ?: setOf("1", "3", "5")
        )
    }
    var reminderEnabled by remember(existingTask) { mutableStateOf(existingTask?.reminderEnabled ?: false) }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = if (existingTask != null) "Edit Scheduled Task" else "Schedule Care Task",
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (approvedPatients.isEmpty()) {
                SmaInfoCallout(
                    title = "No Linked Patient",
                    text = "Connect with an approved patient before scheduling care tasks.",
                    icon = Icons.Default.Info,
                    containerColor = CalmSoftMist,
                    contentColor = CalmDeepOcean
                )
            } else {
                // Patient Selector
                SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Patient",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            approvedPatients.forEach { p ->
                                FilterChip(
                                    selected = p.patientUserId == selectedPatientId,
                                    onClick = {
                                        selectedPatientId = p.patientUserId
                                        careCircleViewModel.selectPatient(p)
                                    },
                                    label = { Text(p.patientName) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }

                if (activePatient != null && !activePatient.canScheduleCareTasks) {
                    SmaInfoCallout(
                        title = "Scheduling Permission Required",
                        text = "${activePatient.patientName} has not granted \"Allow Scheduling Care Tasks\" permission. Ask them to enable it under Connected Caregivers.",
                        icon = Icons.Default.Lock,
                        containerColor = CalmWarningContainer,
                        contentColor = CalmOnWarningContainer
                    )
                } else if (activePatient != null) {
                    uiState.error?.let { err ->
                        SmaInfoCallout(
                            title = "Unable to Save",
                            text = err,
                            icon = Icons.Default.ErrorOutline,
                            containerColor = ClinicalErrorContainer,
                            contentColor = OnClinicalErrorContainer
                        )
                    }

                    SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("Task Title") },
                                placeholder = { Text("e.g. Evening hydration or clinic check-in") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                label = { Text("Description (Optional)") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 4
                            )

                            Text(
                                text = "Category",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                categories.forEach { cat ->
                                    FilterChip(
                                        selected = category == cat,
                                        onClick = { category = cat },
                                        label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }

                            if (category == "Medication Reminder") {
                                SmaInfoCallout(
                                    title = "Medication Reminder Safety",
                                    text = "Only enter medication schedules explicitly prescribed or provided by the patient. Never recommend or adjust dosages.",
                                    icon = Icons.Default.Medication,
                                    containerColor = CalmSoftMist,
                                    contentColor = CalmDeepOcean
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = scheduledDate,
                                    onValueChange = { scheduledDate = it },
                                    label = { Text("Date (YYYY-MM-DD)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = scheduledTime,
                                    onValueChange = { scheduledTime = it },
                                    label = { Text("Time") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Text(
                                text = "Schedule",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    "one_time" to "One-time",
                                    "daily" to "Daily",
                                    "weekly" to "Weekdays"
                                ).forEach { (key, label) ->
                                    FilterChip(
                                        selected = scheduleType == key,
                                        onClick = { scheduleType = key },
                                        label = { Text(label) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    )
                                }
                            }

                            if (scheduleType == "weekly") {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    weekdays.forEach { (num, name) ->
                                        val selected = num in selectedWeekdays
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                selectedWeekdays = if (selected && selectedWeekdays.size > 1) {
                                                    selectedWeekdays - num
                                                } else {
                                                    selectedWeekdays + num
                                                }
                                            },
                                            label = { Text(name) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Enable Task Reminder",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurface
                                )
                                Switch(
                                    checked = reminderEnabled,
                                    onCheckedChange = { reminderEnabled = it }
                                )
                            }

                            SmaPrimaryButton(
                                text = if (existingTask != null) "Save Changes" else "Schedule Care Task",
                                leadingIcon = Icons.Default.EventAvailable,
                                enabled = title.isNotBlank() && !uiState.isLoading,
                                onClick = {
                                    val recDays = if (scheduleType == "weekly") {
                                        selectedWeekdays.sorted().joinToString(",")
                                    } else null

                                    if (existingTask != null) {
                                        careCircleViewModel.updateCareTask(
                                            UpdateCareTaskRequest(
                                                taskId = existingTask.id,
                                                patientId = activePatient.patientUserId,
                                                title = title.trim(),
                                                description = description.trim(),
                                                category = category,
                                                scheduledTime = scheduledTime.trim().ifBlank { "09:00 AM" },
                                                scheduleType = scheduleType,
                                                scheduledDate = scheduledDate.trim().ifBlank { todayIso },
                                                recurrenceDays = recDays,
                                                reminderEnabled = reminderEnabled
                                            )
                                        ) {
                                            Toast.makeText(context, "Task updated.", Toast.LENGTH_SHORT).show()
                                            onBack()
                                        }
                                    } else {
                                        careCircleViewModel.scheduleCareTask(
                                            ScheduleCareTaskRequest(
                                                patientId = activePatient.patientUserId,
                                                title = title.trim(),
                                                description = description.trim(),
                                                category = category,
                                                scheduledTime = scheduledTime.trim().ifBlank { "09:00 AM" },
                                                scheduleType = scheduleType,
                                                scheduledDate = scheduledDate.trim().ifBlank { todayIso },
                                                recurrenceDays = recDays,
                                                reminderEnabled = reminderEnabled
                                            )
                                        ) {
                                            Toast.makeText(context, "Task scheduled for ${activePatient.patientName}.", Toast.LENGTH_SHORT).show()
                                            onBack()
                                        }
                                    }
                                }
                            )

                            if (existingTask != null) {
                                SmaOutlinedButton(
                                    text = "Cancel / Deactivate Task",
                                    leadingIcon = Icons.Default.Cancel,
                                    enabled = !uiState.isLoading,
                                    onClick = {
                                        careCircleViewModel.cancelCareTask(
                                            patientId = activePatient.patientUserId,
                                            taskId = existingTask.id
                                        ) {
                                            Toast.makeText(context, "Task cancelled.", Toast.LENGTH_SHORT).show()
                                            onBack()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(36.dp))
        }
    }
}
