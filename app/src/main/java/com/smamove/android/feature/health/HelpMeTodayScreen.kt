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
fun HelpMeTodayScreen(
    viewModel: WellbeingHubViewModel,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val helpItems by viewModel.helpItems.collectAsState()

    val supportOptions = listOf(
        "I need help with daily activities",
        "I need more rest",
        "I need assistance getting comfortable",
        "I want help communicating something",
        "I want my caregiver to know something",
        "I want to discuss something with my healthcare professional",
        "Other personal request"
    )

    var selectedCategory by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedPriority by remember { mutableStateOf(HelpPriority.MEDIUM) }
    var savedBanner by remember { mutableStateOf(false) }

    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date()) }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Help Me Today",
                onBack = onBack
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
                title = "Patient-Local Support Voice",
                text = "Record what would help you today. Entries stay encrypted on this device and are never shared automatically with caregivers or clinicians.",
                icon = Icons.Default.Lock,
                containerColor = CalmSoftMist,
                contentColor = CalmDeepOcean
            )

            if (savedBanner) {
                SmaInfoCallout(
                    title = "Saved Locally",
                    text = "Your support preference was saved on this device.",
                    icon = Icons.Default.CheckCircle,
                    containerColor = CalmSuccessContainer,
                    contentColor = CalmOnSuccessContainer
                )
            }

            SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "What would help you today?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        supportOptions.forEach { option ->
                            val selected = selectedCategory == option
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    savedBanner = false
                                    selectedCategory = if (selected) "" else option
                                },
                                label = { Text(option) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    Text(
                        text = "Priority",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HelpPriority.entries.forEach { priority ->
                            FilterChip(
                                selected = selectedPriority == priority,
                                onClick = { selectedPriority = priority },
                                label = { Text(priority.label) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = {
                            savedBanner = false
                            notes = it
                        },
                        label = { Text("Optional Notes") },
                        placeholder = { Text("Add any details you want to remember or share...") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4
                    )

                    SmaPrimaryButton(
                        text = "Save Support Note",
                        leadingIcon = Icons.Default.Check,
                        enabled = selectedCategory.isNotBlank() || notes.isNotBlank(),
                        onClick = {
                            val item = HelpMeTodayItem(
                                calendarDate = todayIso,
                                category = selectedCategory.ifBlank { "Other personal request" },
                                notes = notes.trim(),
                                priority = selectedPriority
                            )
                            viewModel.saveHelpItem(item) {
                                selectedCategory = ""
                                notes = ""
                                selectedPriority = HelpPriority.MEDIUM
                                savedBanner = true
                            }
                        }
                    )
                }
            }

            SmaSectionHeader(
                title = "Saved Support Preferences",
                subtitle = if (helpItems.isEmpty()) "No saved support requests yet" else "${helpItems.size} stored locally"
            )

            if (helpItems.isEmpty()) {
                SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Select any support preference above whenever you want to capture what would help you today.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                helpItems.forEach { item ->
                    SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.category,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                SmaStatusChip(
                                    text = if (item.isResolved) "Resolved" else item.priority.label,
                                    containerColor = when {
                                        item.isResolved -> CalmSuccessContainer
                                        item.priority == HelpPriority.URGENT -> CalmWarningContainer
                                        else -> colors.surfaceVariant
                                    },
                                    contentColor = when {
                                        item.isResolved -> CalmOnSuccessContainer
                                        item.priority == HelpPriority.URGENT -> CalmOnWarningContainer
                                        else -> colors.onSurfaceVariant
                                    }
                                )
                            }

                            if (item.calendarDate.isNotBlank()) {
                                Text(
                                    text = item.calendarDate,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.outline
                                )
                            }

                            if (item.notes.isNotBlank()) {
                                Text(
                                    text = item.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = { viewModel.saveHelpItem(item.copy(isResolved = !item.isResolved)) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(if (item.isResolved) "Reopen" else "Mark Resolved")
                                }
                                TextButton(
                                    onClick = { viewModel.deleteHelpItem(item.id) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Delete", color = ClinicalError)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(48.dp))
        }
    }
}
