package com.smamove.android.feature.journal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.core.accessibility.AccessibilityAnnouncer
import com.smamove.android.core.accessibility.SmaPatientTabSwipeHint
import com.smamove.android.core.accessibility.smaPatientTabSwipeGesture
import com.smamove.android.ui.components.*
import com.smamove.android.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WellbeingJournalScreen(
    viewModel: JournalViewModel,
    onBack: () -> Unit,
    onOpenSymptomNotes: () -> Unit = {},
    onCheckInConfirmed: () -> Unit = {},
    onNavigateHome: () -> Unit = {},
    onNavigateCarePlan: () -> Unit = {},
    onNavigateProfile: () -> Unit = {}
) {
    val context = LocalContext.current
    val accessibilityState = LocalSmaAccessibility.current
    val uiState by viewModel.uiState.collectAsState()
    val entries by viewModel.entriesState.collectAsState()
    var entryToDelete by remember { mutableStateOf<JournalEntry?>(null) }

    var selectedMood by remember { mutableStateOf("Okay") }
    var selectedEnergy by remember { mutableStateOf("Steady") }
    var selectedFatigue by remember { mutableStateOf("Noticeable") }
    var selectedComfort by remember { mutableStateOf("Comfortable") }
    var notes by remember { mutableStateOf("") }

    val moodOptions = listOf("Very difficult", "Difficult", "Okay", "Good", "Very good")
    val energyOptions = listOf("Low", "Mild", "Steady", "Good", "High")
    val fatigueOptions = listOf("Minimal", "Noticeable", "Heavy", "Severe")
    val comfortOptions = listOf("Comfortable", "Some discomfort", "Assistance needed")

    // Weekly Reflection Feature — Calculated strictly from real on-device records
    val sevenDaysAgo = remember { System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000 }
    val weeklyEntries = remember(entries) {
        entries.filter { it.timestamp >= sevenDaysAgo }
    }
    val weeklyCount = weeklyEntries.size
    val mostCommonEnergy = remember(weeklyEntries) {
        if (weeklyEntries.isEmpty()) null
        else weeklyEntries.groupBy { it.displayEnergy }.maxByOrNull { it.value.size }?.key
    }

    val onTabNavigate: (SmaNavDestination) -> Unit = { dest ->
        when (dest) {
            SmaNavDestination.HOME -> onNavigateHome()
            SmaNavDestination.CARE_PLAN -> onNavigateCarePlan()
            SmaNavDestination.WELLBEING -> Unit
            SmaNavDestination.PROFILE -> onNavigateProfile()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SmaTopAppBar(
                title = "Wellbeing Journal",
                onBack = onBack
            )
        },
        bottomBar = {
            SmaBottomNavigationBar(
                currentDestination = SmaNavDestination.WELLBEING,
                onNavigate = onTabNavigate
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .smaPatientTabSwipeGesture(
                    currentDestination = SmaNavDestination.WELLBEING,
                    accessibilityState = accessibilityState,
                    onNavigate = onTabNavigate
                )
        ) {
            SmaAnimatedCard(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                SmaPatientTabSwipeHint(
                    currentDestination = SmaNavDestination.WELLBEING,
                    onNavigate = onTabNavigate
                )

                // Welcoming CalmCare Header Section
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "DAILY REFLECTION",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "How are you feeling today?",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Observations are stored privately on this device for your personal reflection and care team check-ins. SMA-Move does not interpret entries as clinical measurements, diagnostic scores, or medical advice.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                }

                // Mood / Overall Feeling Selector
                CalmGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.CardLarge
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mood,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Overall Feeling",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            SmaStatusChip(
                                text = selectedMood,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            moodOptions.forEach { mood ->
                                val isSelected = selectedMood == mood
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .semantics {
                                            role = Role.RadioButton
                                            this.selected = isSelected
                                            this.contentDescription = "$mood overall feeling"
                                        }
                                        .clickable(role = Role.RadioButton) { selectedMood = mood },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else CalmBorder
                                    )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = mood,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Energy Level Selector
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Energy Level",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            SmaStatusChip(
                                text = selectedEnergy,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            energyOptions.forEach { energy ->
                                val isSelected = selectedEnergy == energy
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .semantics {
                                            role = Role.RadioButton
                                            this.selected = isSelected
                                            this.contentDescription = "$energy energy level"
                                        }
                                        .clickable(role = Role.RadioButton) { selectedEnergy = energy },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else CalmBorder
                                    )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = energy,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Fatigue Level Selector
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Psychology,
                                    contentDescription = null,
                                    tint = TerracottaTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Fatigue Level",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            SmaStatusChip(
                                text = selectedFatigue,
                                containerColor = TerracottaTertiaryFixed,
                                contentColor = OnTerracottaTertiaryFixed
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            fatigueOptions.forEach { fatigue ->
                                val isSelected = selectedFatigue == fatigue
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .semantics {
                                            role = Role.RadioButton
                                            this.selected = isSelected
                                            this.contentDescription = "$fatigue fatigue level"
                                        }
                                        .clickable(role = Role.RadioButton) { selectedFatigue = fatigue },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) TerracottaTertiaryContainer else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) TerracottaTertiary else CalmBorder
                                    )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = fatigue,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) OnTerracottaTertiaryContainer else MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Physical Comfort Radio Group
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Physical Comfort",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        comfortOptions.forEach { option ->
                            val isSelected = selectedComfort == option
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                    .border(
                                        width = if (isSelected) 1.dp else 0.5.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else CalmBorder,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .semantics {
                                        role = Role.RadioButton
                                        this.selected = isSelected
                                        this.contentDescription = option
                                    }
                                    .clickable(role = Role.RadioButton) { selectedComfort = option }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { selectedComfort = option },
                                    colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = option,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Reflection Notes Field with 500-Character Counter
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Personal Reflection (Optional)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${notes.length} / 500",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (notes.length > 450) CalmWarning else MaterialTheme.colorScheme.outline
                        )
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = {
                            if (it.length <= 500) {
                                notes = it
                            }
                        },
                        placeholder = { Text("Write about your breathing, sleep, posture, or daily moments...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 104.dp),
                        minLines = 3,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = CalmBorder,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        supportingText = {
                            Text(
                                text = "Encrypted locally on this device. Never uploaded to the cloud or shared without your explicit consent.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    )
                }

                // Deep Symptom Logger Link
                SmaOutlinedButton(
                    text = "Detailed Symptom & Mobility Notes",
                    leadingIcon = Icons.Default.Healing,
                    onClick = onOpenSymptomNotes
                )

                // Error banner if save fails
                if (uiState is JournalUiState.Error) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = ClinicalErrorContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = ClinicalError
                            )
                            Text(
                                text = (uiState as JournalUiState.Error).message,
                                style = MaterialTheme.typography.bodySmall,
                                color = OnClinicalErrorContainer
                            )
                        }
                    }
                }

                // Save Reflection Button
                val isSaving = uiState is JournalUiState.Saving
                SmaPrimaryButton(
                    text = if (isSaving) "Saving to Secure Storage..." else "Save Today's Reflection",
                    leadingIcon = if (isSaving) null else Icons.Default.Check,
                    enabled = !isSaving,
                    onClick = {
                        viewModel.saveEntry(
                            mood = selectedMood,
                            energyLevel = selectedEnergy,
                            fatigueLevel = selectedFatigue,
                            comfortLevel = selectedComfort,
                            personalNotes = notes.trim(),
                            onSuccess = {
                                AccessibilityAnnouncer.announceWellbeingSaved(context)
                                notes = ""
                                onCheckInConfirmed()
                            }
                        )
                    }
                )

                // Weekly Personal Reflection (Feature 2)
                if (weeklyCount > 0) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Insights,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Weekly Reflection Summary",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                SmaStatusChip(
                                    text = "$weeklyCount check-in${if (weeklyCount != 1) "s" else ""}",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }

                            Text(
                                text = "You recorded $weeklyCount reflection${if (weeklyCount != 1) "s" else ""} in the past 7 days${if (mostCommonEnergy != null) " with steady or positive energy levels most frequently reported ($mostCommonEnergy)" else ""}. Consistent self-reflection provides you and your care team with honest context during visits.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 18.sp
                            )

                            Text(
                                text = "Descriptive summary of self-reported reflections. No diagnostic calculations applied.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }

                // Previous Entries Section
                Text(
                    text = "Recent Journal Records",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )

                if (entries.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "No saved check-ins yet",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Your daily entries will appear here once saved.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    entries.forEach { entry ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, CalmBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        SmaStatusChip(
                                            text = "${entry.displayEnergy} Energy",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        if (entry.comfortLevel.isNotBlank()) {
                                            SmaStatusChip(
                                                text = entry.comfortLevel,
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = viewModel.formatDate(entry.timestamp),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                        IconButton(
                                            onClick = { entryToDelete = entry },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Delete reflection from ${viewModel.formatDate(entry.timestamp)}",
                                                tint = MaterialTheme.colorScheme.outline,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                if (entry.personalNotes.isNotBlank() || entry.notes.isNotBlank()) {
                                    Text(
                                        text = entry.personalNotes.ifBlank { entry.notes },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (entry.symptomNotes.isNotBlank()) {
                                    Text(
                                        text = "Symptom Note: ${entry.symptomNotes}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TerracottaTertiary
                                    )
                                }
                            }
                        }
                    }
                }

                if (entryToDelete != null) {
                    AlertDialog(
                        onDismissRequest = { entryToDelete = null },
                        title = { Text("Delete Reflection?") },
                        text = { Text("This will permanently remove this reflection from your device. This cannot be undone.") },
                        confirmButton = {
                            Button(
                                onClick = {
                                    entryToDelete?.let { viewModel.deleteEntry(it.id) }
                                    entryToDelete = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ClinicalError)
                            ) {
                                Text("Delete")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { entryToDelete = null }) {
                                Text("Cancel")
                            }
                        }
                    )
                }

                // Generous bottom clearance so content is never obscured by the floating bottom nav
                Spacer(Modifier.height(96.dp))
                }
            }
        }
    }
}
