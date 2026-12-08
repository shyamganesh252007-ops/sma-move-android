package com.smamove.android.feature.careplan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.ui.components.*
import com.smamove.android.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CareTaskDetailsScreen(
    taskId: Int,
    viewModel: CarePlanViewModel,
    onBack: () -> Unit
) {
    val task = viewModel.getTask(taskId)
    val colors = MaterialTheme.colorScheme

    if (task == null) {
        Scaffold(
            containerColor = colors.background,
            topBar = {
                SmaTopAppBar(
                    title = "Care Task Details",
                    onBack = onBack
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Task not found.", color = colors.onBackground)
            }
        }
        return
    }

    val taskHistory by viewModel.taskHistory.collectAsState()
    val isLoadingHistory by viewModel.isLoadingHistory.collectAsState()
    val historyError by viewModel.historyError.collectAsState()

    LaunchedEffect(task.id) {
        viewModel.loadTaskHistory(task.id)
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Care Task Details",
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
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Category & Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmaStatusChip(
                        text = task.category,
                        icon = Icons.Default.Air,
                        containerColor = colors.secondaryContainer,
                        contentColor = colors.onSecondaryContainer
                    )
                    if (task.taskSource == "caregiver") {
                        SmaStatusChip(
                            text = "Caregiver Scheduled",
                            containerColor = CalmSoftMist,
                            contentColor = CalmDeepOcean
                        )
                    }
                }

                when (task.occurrenceStatus) {
                    "assistance_provided" -> SmaStatusChip(
                        text = "Assisted Today",
                        icon = Icons.Default.Check,
                        containerColor = CalmSuccessContainer,
                        contentColor = CalmOnSuccessContainer
                    )
                    "needs_assistance" -> SmaStatusChip(
                        text = "Needs Assistance",
                        containerColor = CalmWarningContainer,
                        contentColor = CalmOnWarningContainer
                    )
                    "skipped" -> SmaStatusChip(
                        text = "Skipped",
                        containerColor = colors.surfaceVariant,
                        contentColor = colors.onSurfaceVariant
                    )
                    else -> if (task.isCompleted) {
                        SmaStatusChip(
                            text = "Completed Today",
                            icon = Icons.Default.Check,
                            containerColor = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer
                        )
                    }
                }
            }

            // Task Title Card (CalmGlassSurface)
            CalmGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        lineHeight = 22.sp
                    )
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = task.duration,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = task.verifiedBy,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Clinician Demonstration Section Placeholder
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge,
                colors = CardDefaults.cardColors(containerColor = colors.surface)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.OndemandVideo,
                            contentDescription = null,
                            tint = colors.primary
                        )
                        Text(
                            text = "Clinician Demonstration",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .background(colors.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .background(colors.primary, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Play demonstration video",
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = "Task Guide: ${task.title}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurface
                            )
                            Text(
                                text = "Standard safety procedure walkthrough",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.outline
                            )
                        }
                    }
                }
            }

            // Step-by-Step Instructions
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Step-by-Step Instructions",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground
                )

                if (task.steps.isEmpty()) {
                    Text(
                        text = "Follow the routine guidance provided by your healthcare professional.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                } else {
                    task.steps.forEach { step ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.CardSubtle,
                            colors = CardDefaults.cardColors(containerColor = colors.surface)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(colors.primary, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${step.stepNumber}",
                                        color = colors.onPrimary,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = step.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        text = step.instruction,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.onSurfaceVariant,
                                        lineHeight = 20.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            task.assistanceNote?.takeIf { it.isNotBlank() }?.let { reqNote ->
                SmaInfoCallout(
                    title = "Your Assistance Request Note",
                    text = reqNote,
                    icon = Icons.Default.SupportAgent,
                    containerColor = CalmWarningContainer.copy(alpha = 0.55f),
                    contentColor = CalmOnWarningContainer
                )
            }

            task.assistanceProviderNote?.takeIf { it.isNotBlank() }?.let { provNote ->
                SmaInfoCallout(
                    title = "Caregiver Assistance Note",
                    text = provNote,
                    icon = Icons.Default.VolunteerActivism,
                    containerColor = colors.primaryContainer.copy(alpha = 0.65f),
                    contentColor = colors.onPrimaryContainer
                )
            }

            // Past Task History
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge,
                colors = CardDefaults.cardColors(containerColor = colors.surface)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Past Task History",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    when {
                        isLoadingHistory -> {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Loading task history...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                        historyError != null -> {
                            Text(
                                text = historyError ?: "Unable to load history.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.error
                            )
                            SmaOutlinedButton(
                                text = "Retry History",
                                onClick = { viewModel.loadTaskHistory(task.id) }
                            )
                        }
                        taskHistory.isEmpty() -> {
                            Text(
                                text = "No recorded activity yet for this task.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        else -> {
                            taskHistory.take(8).forEach { entry ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.surfaceVariant.copy(alpha = 0.45f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = "${entry.occurrenceDate} • ${entry.statusTo.replace("_", " ").replaceFirstChar { it.uppercase() }}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.onSurface
                                        )
                                        Text(
                                            text = "Updated by ${entry.actorRole.replaceFirstChar { it.uppercase() }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant
                                        )
                                        entry.note?.takeIf { it.isNotBlank() }?.let { histNote ->
                                            Text(
                                                text = histNote,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Safety & Medical Disclaimer
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = colors.surfaceVariant.copy(alpha = 0.6f)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Always proceed at your own comfortable pace. If you experience discomfort or fatigue, pause and consult your care circle or clinician.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                }
            }

            // Action Buttons
            var showAssistDialog by remember { mutableStateOf(false) }
            var showSkipDialog by remember { mutableStateOf(false) }
            var actionNote by remember { mutableStateOf("") }

            if (task.isCompleted) {
                SmaSecondaryButton(
                    text = "Mark as Not Done",
                    onClick = {
                        viewModel.setTaskCompleted(task.id, false)
                    }
                )
            } else {
                SmaPrimaryButton(
                    text = "Mark Task Complete",
                    leadingIcon = Icons.Default.Check,
                    onClick = {
                        viewModel.setTaskCompleted(task.id, true)
                        onBack()
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SmaOutlinedButton(
                        text = "Request Assistance",
                        leadingIcon = Icons.Default.SupportAgent,
                        onClick = {
                            actionNote = ""
                            showAssistDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SmaOutlinedButton(
                        text = "Skip",
                        onClick = {
                            actionNote = ""
                            showSkipDialog = true
                        },
                        modifier = Modifier.weight(0.6f)
                    )
                }
            }

            if (showAssistDialog) {
                AlertDialog(
                    onDismissRequest = { showAssistDialog = false },
                    title = { Text("Request Assistance", fontWeight = FontWeight.Bold) },
                    text = {
                        OutlinedTextField(
                            value = actionNote,
                            onValueChange = { actionNote = it },
                            label = { Text("Optional Note") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 3
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.updateTaskStatus(
                                    taskId = task.id,
                                    status = "needs_assistance",
                                    note = actionNote.trim().ifBlank { null }
                                ) {
                                    showAssistDialog = false
                                    onBack()
                                }
                            }
                        ) { Text("Send Request") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAssistDialog = false }) { Text("Cancel") }
                    }
                )
            }

            if (showSkipDialog) {
                AlertDialog(
                    onDismissRequest = { showSkipDialog = false },
                    title = { Text("Skip Task Today", fontWeight = FontWeight.Bold) },
                    text = {
                        OutlinedTextField(
                            value = actionNote,
                            onValueChange = { actionNote = it },
                            label = { Text("Optional Reason") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 3
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.updateTaskStatus(
                                    taskId = task.id,
                                    status = "skipped",
                                    note = actionNote.trim().ifBlank { null }
                                ) {
                                    showSkipDialog = false
                                    onBack()
                                }
                            }
                        ) { Text("Skip Task") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showSkipDialog = false }) { Text("Cancel") }
                    }
                )
            }

            // Bottom clearance
            Spacer(Modifier.height(48.dp))
        }
    }
}

