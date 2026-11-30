package com.smamove.android.feature.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WellbeingJournalSymptomScreen(
    viewModel: JournalViewModel,
    onBack: () -> Unit,
    onCheckInConfirmed: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var upperBackTension by remember { mutableStateOf("Mild tension") }
    var respiratoryComfort by remember { mutableStateOf("Comfortable") }
    var mobilityEase by remember { mutableStateOf("Normal baseline") }
    var assistanceNeeded by remember { mutableStateOf(false) }
    var symptomNotes by remember { mutableStateOf("") }
    var hasAttemptedSave by remember { mutableStateOf(false) }

    val tensionOptions = listOf("None", "Mild tension", "Moderate ache", "Significant discomfort")
    val respiratoryOptions = listOf("Comfortable", "Mild secretions", "Shortness of breath", "Need cough assist")
    val mobilityOptions = listOf("Feeling stronger", "Normal baseline", "More fatigued than usual")

    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Symptom & Mobility Check",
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
            // Header Info Card (CalmGlassSurface)
            CalmGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = colors.primary
                    )
                    Text(
                        text = "Detailed symptom observations help your physiotherapist track respiratory clearance and posture trends.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurface
                    )
                }
            }

            // Upper Back & Shoulders
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardSubtle,
                colors = CardDefaults.cardColors(containerColor = colors.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Upper Body & Neck Tension",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    tensionOptions.forEach { option ->
                        val isSelected = upperBackTension == option
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) colors.primaryContainer else colors.surfaceVariant.copy(alpha = 0.4f))
                                .semantics {
                                    role = Role.RadioButton
                                    this.selected = isSelected
                                    this.contentDescription = option
                                }
                                .clickable(role = Role.RadioButton) { upperBackTension = option }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { upperBackTension = option },
                                colors = RadioButtonDefaults.colors(selectedColor = colors.primary)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) colors.onPrimaryContainer else colors.onSurface
                            )
                        }
                    }
                }
            }

            // Respiratory Comfort
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardSubtle,
                colors = CardDefaults.cardColors(containerColor = colors.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Respiratory & Airway Ease",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    respiratoryOptions.forEach { option ->
                        val isSelected = respiratoryComfort == option
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) colors.primaryContainer else colors.surfaceVariant.copy(alpha = 0.4f))
                                .semantics {
                                    role = Role.RadioButton
                                    this.selected = isSelected
                                    this.contentDescription = option
                                }
                                .clickable(role = Role.RadioButton) { respiratoryComfort = option }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { respiratoryComfort = option },
                                colors = RadioButtonDefaults.colors(selectedColor = colors.primary)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) colors.onPrimaryContainer else colors.onSurface
                            )
                        }
                    }
                }
            }

            // Mobility Baseline
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardSubtle,
                colors = CardDefaults.cardColors(containerColor = colors.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Mobility & Dexterity Baseline",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    mobilityOptions.forEach { option ->
                        val isSelected = mobilityEase == option
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) colors.primaryContainer else colors.surfaceVariant.copy(alpha = 0.4f))
                                .semantics {
                                    role = Role.RadioButton
                                    this.selected = isSelected
                                    this.contentDescription = option
                                }
                                .clickable(role = Role.RadioButton) { mobilityEase = option }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { mobilityEase = option },
                                colors = RadioButtonDefaults.colors(selectedColor = colors.primary)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) colors.onPrimaryContainer else colors.onSurface
                            )
                        }
                    }
                }
            }

            // Assistance Needed Toggle
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardSubtle,
                colors = CardDefaults.cardColors(containerColor = colors.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Assistance Needed Today",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Flag for caregiver review during afternoon transfer",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = assistanceNeeded,
                        onCheckedChange = { assistanceNeeded = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onPrimary,
                            checkedTrackColor = colors.primary
                        )
                    )
                }
            }

            // Freeform Symptom Notes
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Specific Clinical or Posture Notes",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface
                )
                OutlinedTextField(
                    value = symptomNotes,
                    onValueChange = { symptomNotes = it },
                    placeholder = { Text("Note any muscle fatigue, seating discomfort, or changes...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp),
                    minLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = CalmBorder,
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.surface
                    )
                )
            }

            (uiState as? JournalUiState.Error)
                ?.takeIf { hasAttemptedSave }
                ?.let { saveError ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        shape = CalmShapes.CardSubtle,
                        colors = CardDefaults.cardColors(containerColor = colors.errorContainer)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = colors.error
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Save failed",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onErrorContainer
                                )
                                Text(
                                    text = saveError.message.ifBlank { "Please try again." },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onErrorContainer
                                )
                                Text(
                                    text = "Your entries are still here. You can try again.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onErrorContainer
                                )
                            }
                        }
                    }
            }

            // Submit Button
            val isSaving = uiState is JournalUiState.Saving
            SmaPrimaryButton(
                text = if (isSaving) "Saving to Secure Storage..." else "Save Symptoms & Confirm Check-In",
                leadingIcon = if (isSaving) null else Icons.Default.Check,
                enabled = !isSaving,
                onClick = {
                    hasAttemptedSave = true
                    viewModel.saveEntry(
                        comfortLevel = respiratoryComfort,
                        mobilityObservation = mobilityEase,
                        respiratoryComfortObservation = respiratoryComfort,
                        upperBodyTensionObservation = upperBackTension,
                        fatigueLevel = if (mobilityEase.contains("fatigued")) "Heavy" else "Moderate",
                        symptomNotes = symptomNotes.trim(),
                        personalNotes = if (upperBackTension.isNotBlank() || respiratoryComfort.isNotBlank()) "Tension: $upperBackTension; Airway: $respiratoryComfort" else "",
                        mobilityAssistanceNeeded = assistanceNeeded,
                        onSuccess = {
                            onCheckInConfirmed()
                        }
                    )
                }
            )
        }
    }
}

