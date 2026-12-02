package com.smamove.android.feature.health

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smamove.android.feature.careplan.CarePlanViewModel
import com.smamove.android.feature.patient.PatientDashboardUiState
import com.smamove.android.feature.patient.PatientDashboardViewModel
import com.smamove.android.ui.components.*
import com.smamove.android.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MyProgressScreen(
    healthViewModel: HealthViewModel,
    carePlanViewModel: CarePlanViewModel,
    dashboardViewModel: PatientDashboardViewModel? = null,
    onBack: () -> Unit,
    onOpenVisitSummary: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val selectedRange by healthViewModel.selectedDateRange.collectAsState()
    val allObservations by healthViewModel.observations.collectAsState()
    val careTasks = carePlanViewModel.tasks
    val dashboardUiState = dashboardViewModel?.uiState?.collectAsState()?.value

    val filtered = remember(allObservations, selectedRange) {
        healthViewModel.filteredObservations(selectedRange)
    }

    val moveTrackSessions = (dashboardUiState as? PatientDashboardUiState.Success)
        ?.data?.movetrack?.totalSessionsCompleted ?: 0

    val completedTasks = careTasks.count { it.isCompleted }
    val totalTasks = careTasks.size

    // Compute recorded observation frequency strictly from real saved entries
    val frequencyMap = remember(filtered) {
        val counts = linkedMapOf<String, Int>()
        filtered.forEach { obs ->
            obs.summaryTags().forEach { (category, value) ->
                val key = "$category: $value"
                counts[key] = (counts[key] ?: 0) + 1
            }
        }
        counts.entries.sortedByDescending { it.value }
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "My Progress",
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
            // Date Range Filter
            SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Observation Timeline",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProgressDateRange.entries.forEach { range ->
                            SmaGlassChip(
                                text = range.label,
                                selected = selectedRange == range,
                                onClick = { healthViewModel.setDateRange(range) }
                            )
                        }
                    }
                    Text(
                        text = "Showing only genuine recorded entries on this device. No scores, trends, or predictions are fabricated.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            // Care Plan & MoveTrack Real Activity Summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SmaGlassCard(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.CheckCircleOutline, contentDescription = null, tint = colors.primary)
                        Text(
                            text = if (totalTasks > 0) "$completedTasks / $totalTasks" else "No tasks",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Care Plan Tasks",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                SmaGlassCard(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = null, tint = colors.primary)
                        Text(
                            text = "$moveTrackSessions",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "MoveTrack Sessions",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            // Recorded Symptom & Comfort Frequency
            SmaSectionHeader(
                title = "Recorded Observation Frequency",
                subtitle = "${filtered.size} entries in ${selectedRange.label.lowercase()}"
            )

            if (frequencyMap.isEmpty()) {
                SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No observations in this date range",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "When you record observations in the Health Tracker, your real entry counts and calendar timeline will appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            } else {
                SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        frequencyMap.take(10).forEach { (label, count) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurface,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                SmaStatusChip(
                                    text = "$count×",
                                    containerColor = colors.primaryContainer,
                                    contentColor = colors.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                // Calendar Timeline
                SmaSectionHeader(
                    title = "Calendar Timeline",
                    subtitle = "Newest recorded observations first"
                )

                filtered.forEach { obs ->
                    ObservationHistoryCard(observation = obs)
                }
            }

            SmaGlassButton(
                text = "Prepare Doctor Visit Summary",
                leadingIcon = Icons.Default.Summarize,
                isPrimary = true,
                onClick = onOpenVisitSummary
            )

            Spacer(Modifier.height(32.dp))
        }
    }
}
