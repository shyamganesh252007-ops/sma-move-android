package com.smamove.android.feature.careplan

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.core.accessibility.AccessibilityAnnouncer
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.CalmShapes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyCarePlanDetailsScreen(
    viewModel: CarePlanViewModel,
    onBack: () -> Unit,
    onOpenTaskDetails: (Int) -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val tasks = viewModel.tasks
    val completedCount by remember { derivedStateOf { viewModel.completedCount } }
    val progress = if (tasks.isEmpty()) 0f else completedCount.toFloat() / tasks.size

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Daily care plan",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "YOUR CARE, ORGANISED",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                )
                Text(
                    "Daily care plan",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Review your activities and mark them complete when you choose.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant
                )
            }

            // Daily Progress Card with CalmGlassSurface
            CalmGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "TODAY'S PROGRESS",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primary,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                if (tasks.isEmpty()) "No tasks scheduled" else "$completedCount of ${tasks.size} completed",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (tasks.isNotEmpty()) {
                            Box(
                                modifier = Modifier.size(64.dp).clip(CircleShape)
                                    .background(colors.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "${(progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    if (tasks.isNotEmpty()) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape),
                            color = colors.primary,
                            trackColor = colors.surfaceVariant
                        )
                    }
                    Text(
                        if (tasks.isEmpty()) "Your care tasks will appear here when added to your care plan."
                        else viewModel.getEncouragingMessage(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Info, null, tint = colors.primary)
                Text(
                    "Follow the care instructions agreed with your healthcare professional. This screen is an organiser, not a source of medical instructions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }

            Text(
                "Your activities",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onBackground,
                fontWeight = FontWeight.Bold
            )

            if (tasks.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.surface)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.EventNote, null, tint = colors.primary, modifier = Modifier.size(36.dp))
                        Text("No care tasks scheduled today.", style = MaterialTheme.typography.titleMedium, color = colors.onSurface, fontWeight = FontWeight.Bold)
                        Text(
                            "Your care tasks will appear here when added to your care plan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            } else {
                tasks.forEach { task ->
                    CarePlanActivityCard(
                        task = task,
                        onToggle = {
                            val nextState = !task.isCompleted
                            viewModel.toggleTask(task.id)
                            AccessibilityAnnouncer.announceTaskToggled(context, task.title, nextState)
                        },
                        onOpen = { onOpenTaskDetails(task.id) }
                    )
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun CarePlanActivityCard(
    task: CarePlanTask,
    onToggle: () -> Unit,
    onOpen: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CalmShapes.CardSubtle,
        colors = CardDefaults.cardColors(containerColor = colors.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(42.dp).clip(CircleShape)
                        .background(if (task.isCompleted) colors.primaryContainer else colors.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (task.isCompleted) Icons.Default.Check else Icons.Default.AccessTime,
                        contentDescription = null,
                        tint = if (task.isCompleted) colors.onPrimaryContainer else colors.onSecondaryContainer
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        task.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "${task.category}  •  ${task.scheduledTime}  •  ${task.duration}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                IconButton(onClick = onOpen) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "View activity details", tint = colors.onSurfaceVariant)
                }
            }
            if (task.description.isNotBlank()) {
                Text(
                    task.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.65f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (task.isCompleted) "Marked complete" else "Not completed",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (task.isCompleted) colors.primary else colors.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = onToggle,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        if (task.isCompleted) Icons.Default.Undo else Icons.Default.Check,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (task.isCompleted) "Undo" else "Mark done")
                }
            }
        }
    }
}
