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
import com.smamove.android.ui.components.*
import com.smamove.android.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EnergyPacingScreen(
    viewModel: WellbeingHubViewModel,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val energyLevel by viewModel.energyLevel.collectAsState()
    val items by viewModel.pacingItems.collectAsState()
    val error by viewModel.error.collectAsState()

    var showEditorDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<EnergyPacingItem?>(null) }

    val energyOptions = listOf("Steady", "Moderate", "Low", "Resting Today")
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date()) }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Energy & Pacing",
                onBack = onBack
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingItem = null
                    showEditorDialog = true
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add Activity") },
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
                title = "Personal Pacing Tool",
                text = "Plan your day at your own pace. This is a personal organizer stored offline on your device and is not a medical exercise prescription.",
                icon = Icons.Default.BatteryChargingFull,
                containerColor = CalmSoftMist,
                contentColor = CalmDeepOcean
            )

            error?.let { err ->
                SmaInfoCallout(
                    title = "Storage Notice",
                    text = err,
                    icon = Icons.Default.ErrorOutline,
                    containerColor = ClinicalErrorContainer,
                    contentColor = OnClinicalErrorContainer
                )
            }

            // Self-Reported Energy Level
            SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "How is your energy today?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        energyOptions.forEach { option ->
                            val selected = energyLevel == option
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.updateEnergyLevel(if (selected) "" else option) },
                                label = { Text(option) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }

            SmaSectionHeader(
                title = "Daily Timeline",
                subtitle = if (items.isEmpty()) "No planned activities or rest breaks yet" else "${items.size} item(s) saved locally"
            )

            if (items.isEmpty()) {
                SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Plan your day gently",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Add personal activities or rest breaks to pace your energy comfortably.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            } else {
                items.forEach { item ->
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (item.isRestBreak) Icons.Default.Hotel else Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = colors.primary
                                    )
                                    Column {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.onSurface
                                        )
                                        Text(
                                            text = buildString {
                                                append(item.timeLabel.ifBlank { "Anytime" })
                                                if (item.isRestBreak) append(" • Rest Break")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                }
                                SmaStatusChip(
                                    text = item.status.label,
                                    containerColor = when (item.status) {
                                        EnergyPacingStatus.COMPLETED -> CalmSuccessContainer
                                        EnergyPacingStatus.NEEDS_ASSISTANCE -> CalmWarningContainer
                                        else -> colors.surfaceVariant
                                    },
                                    contentColor = when (item.status) {
                                        EnergyPacingStatus.COMPLETED -> CalmOnSuccessContainer
                                        EnergyPacingStatus.NEEDS_ASSISTANCE -> CalmOnWarningContainer
                                        else -> colors.onSurfaceVariant
                                    }
                                )
                            }

                            if (item.notes.isNotBlank()) {
                                Text(
                                    text = item.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                EnergyPacingStatus.entries.forEach { status ->
                                    FilterChip(
                                        selected = item.status == status,
                                        onClick = { viewModel.savePacingItem(item.copy(status = status)) },
                                        label = { Text(status.label, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        editingItem = item
                                        showEditorDialog = true
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Edit")
                                }
                                TextButton(
                                    onClick = { viewModel.deletePacingItem(item.id) },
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
        PacingItemEditorDialog(
            initial = editingItem,
            defaultDate = todayIso,
            onDismiss = { showEditorDialog = false },
            onSave = { saved ->
                viewModel.savePacingItem(saved) {
                    showEditorDialog = false
                }
            }
        )
    }
}

@Composable
private fun PacingItemEditorDialog(
    initial: EnergyPacingItem?,
    defaultDate: String,
    onDismiss: () -> Unit,
    onSave: (EnergyPacingItem) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var timeLabel by remember { mutableStateOf(initial?.timeLabel ?: "10:00") }
    var isRestBreak by remember { mutableStateOf(initial?.isRestBreak ?: false) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial != null) "Edit Activity" else "New Pacing Activity",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Activity or Rest Title") },
                    placeholder = { Text("e.g. Afternoon rest or reading") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = timeLabel,
                    onValueChange = { timeLabel = it },
                    label = { Text("Time (e.g. 10:00)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Mark as Rest Break", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isRestBreak, onCheckedChange = { isRestBreak = it })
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
                    onSave(
                        (initial ?: EnergyPacingItem(date = defaultDate)).copy(
                            title = title.trim(),
                            timeLabel = timeLabel.trim().ifBlank { "Anytime" },
                            isRestBreak = isRestBreak,
                            notes = notes.trim()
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
