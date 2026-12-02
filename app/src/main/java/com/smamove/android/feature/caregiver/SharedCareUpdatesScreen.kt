package com.smamove.android.feature.caregiver

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smamove.android.ui.components.*
import com.smamove.android.ui.theme.*

data class CareUpdateItem(
    val id: String,
    val author: String,
    val role: String,
    val title: String,
    val timestamp: String,
    val message: String,
    val icon: ImageVector,
    val category: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedCareUpdatesScreen(
    careCircleViewModel: CareCircleViewModel,
    onBack: () -> Unit
) {
    val circleState by careCircleViewModel.uiState.collectAsState()
    val selectedPatient = circleState.selectedPatient
    val tasks = circleState.selectedPatientTasks
    val journal = circleState.selectedPatientJournal
    val colors = MaterialTheme.colorScheme

    val updates = remember(selectedPatient, tasks, journal) {
        buildList {
            if (selectedPatient != null && selectedPatient.accessStatus == "approved") {
                if (selectedPatient.canViewCarePlan) {
                    tasks.filter { it.isTaskCompleted }.forEach { task ->
                        add(
                            CareUpdateItem(
                                id = "task_${task.id}",
                                author = selectedPatient.patientName,
                                role = "Care Plan",
                                title = "Completed: ${task.title}",
                                timestamp = task.scheduledTime?.takeIf { it.isNotBlank() } ?: "Today",
                                message = listOfNotNull(
                                    task.category?.takeIf { it.isNotBlank() },
                                    task.durationText?.takeIf { it.isNotBlank() }
                                ).joinToString(" • ").ifBlank { "Care task marked completed." },
                                icon = Icons.Default.CheckCircle,
                                category = "Care Plan"
                            )
                        )
                    }
                }

                if (journal != null) {
                    add(
                        CareUpdateItem(
                            id = "journal_${journal.id}",
                            author = selectedPatient.patientName,
                            role = "Wellbeing",
                            title = "Mood: ${journal.mood} • Comfort: ${journal.comfortLevel}",
                            timestamp = journal.entryTimestamp?.takeIf { it.isNotBlank() } ?: "Latest Entry",
                            message = journal.notes?.takeIf { it.isNotBlank() }
                                ?: journal.symptomNotes?.takeIf { it.isNotBlank() }
                                ?: "Wellbeing reflection recorded.",
                            icon = Icons.Default.Favorite,
                            category = "Wellbeing"
                        )
                    )
                }
            }
        }
    }

    var selectedFilter by remember { mutableStateOf("All") }
    val filters = listOf("All", "Care Plan", "Wellbeing")

    val filteredList = remember(selectedFilter, updates) {
        if (selectedFilter == "All") updates
        else updates.filter { it.category == selectedFilter }
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Shared Care Updates",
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
                    text = "Care Activity Timeline",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground
                )
                Text(
                    text = if (selectedPatient != null) {
                        "Authorized updates for ${selectedPatient.patientName} from Care Plan and Wellbeing records."
                    } else {
                        "Link with an approved patient to view their authorized Care Plan and Wellbeing updates."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }

            SmaInfoCallout(
                title = "Read-Only Activity Feed",
                text = "Two-way caregiver note posting is not yet supported by the care server. Only verified Care Plan and Wellbeing updates permitted by the patient are shown here.",
                icon = Icons.Default.Info,
                containerColor = CalmSoftMist,
                contentColor = CalmDeepOcean
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filters.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter) }
                    )
                }
            }

            if (filteredList.isEmpty()) {
                CalmCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.Card,
                    containerColor = colors.surfaceVariant.copy(alpha = 0.5f),
                    borderColor = colors.outlineVariant
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timeline,
                            contentDescription = null,
                            tint = colors.outline,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "No Authorized Updates Yet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = if (selectedPatient == null) {
                                "Accept a patient invitation on your Caregiver Dashboard to view updates."
                            } else {
                                "No completed tasks or permitted wellbeing entries are available yet."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            } else {
                filteredList.forEach { update ->
                    CalmCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.Card,
                        containerColor = colors.surface,
                        borderColor = colors.outlineVariant
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(colors.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = update.icon,
                                    contentDescription = null,
                                    tint = colors.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = update.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SmaStatusChip(
                                        text = update.role,
                                        containerColor = colors.surfaceVariant,
                                        contentColor = colors.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${update.author} • ${update.timestamp}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.outline
                                )
                                Text(
                                    text = update.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
