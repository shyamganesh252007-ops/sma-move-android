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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smamove.android.core.accessibility.SmaPatientTabSwipeHint
import com.smamove.android.core.accessibility.smaPatientTabSwipeGesture
import com.smamove.android.ui.components.*
import com.smamove.android.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HealthTrackerScreen(
    viewModel: HealthViewModel,
    onBack: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenVisitSummary: () -> Unit,
    onOpenEnergyPacing: () -> Unit = {},
    onOpenHelpMeToday: () -> Unit = {},
    onOpenCareReminders: () -> Unit = {},
    onOpenMedicalRecords: () -> Unit = {},
    onNavigateHome: () -> Unit = {},
    onNavigateCarePlan: () -> Unit = {},
    onNavigateProfile: () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val accessibilityState = LocalSmaAccessibility.current
    val observations by viewModel.observations.collectAsState()
    val uiState by viewModel.uiState.collectAsState()

    var editingId by remember { mutableStateOf<Long?>(null) }
    var comfortAndPain by remember { mutableStateOf("") }
    var comfortNotes by remember { mutableStateOf("") }
    var energyAndFatigue by remember { mutableStateOf("") }
    var energyNotes by remember { mutableStateOf("") }
    var movementAndMobility by remember { mutableStateOf("") }
    var movementNotes by remember { mutableStateOf("") }
    var sleepAndRest by remember { mutableStateOf("") }
    var sleepNotes by remember { mutableStateOf("") }
    var breathingComfort by remember { mutableStateOf("") }
    var breathingNotes by remember { mutableStateOf("") }
    var eatingAndSwallowing by remember { mutableStateOf("") }
    var eatingNotes by remember { mutableStateOf("") }
    var emotionalWellbeing by remember { mutableStateOf("") }
    var emotionalNotes by remember { mutableStateOf("") }
    var whatWouldHelpToday by remember { mutableStateOf<Set<String>>(emptySet()) }
    var generalNotes by remember { mutableStateOf("") }
    var isOptedInToShare by remember { mutableStateOf(false) }

    var observationToDelete by remember { mutableStateOf<HealthObservation?>(null) }

    val todayFormatted = remember {
        SimpleDateFormat("EEEE, dd MMM yyyy • hh:mm a", Locale.ENGLISH).format(Date())
    }
    val todayIso = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date())
    }
    val checkedInToday = remember(observations, todayIso) {
        observations.any { it.calendarDate == todayIso }
    }

    val hasAnySelection = emotionalWellbeing.isNotBlank() ||
        comfortAndPain.isNotBlank() ||
        energyAndFatigue.isNotBlank() ||
        movementAndMobility.isNotBlank() ||
        sleepAndRest.isNotBlank() ||
        breathingComfort.isNotBlank() ||
        eatingAndSwallowing.isNotBlank() ||
        whatWouldHelpToday.isNotEmpty() ||
        generalNotes.isNotBlank()

    val showUrgentDisclaimer = breathingComfort in setOf("Effortful", "Difficulty lying flat") ||
        eatingAndSwallowing in setOf("Mild difficulty", "Choking / coughing")

    fun resetForm() {
        editingId = null
        comfortAndPain = ""
        comfortNotes = ""
        energyAndFatigue = ""
        energyNotes = ""
        movementAndMobility = ""
        movementNotes = ""
        sleepAndRest = ""
        sleepNotes = ""
        breathingComfort = ""
        breathingNotes = ""
        eatingAndSwallowing = ""
        eatingNotes = ""
        emotionalWellbeing = ""
        emotionalNotes = ""
        whatWouldHelpToday = emptySet()
        generalNotes = ""
        isOptedInToShare = false
    }

    fun loadForEdit(obs: HealthObservation) {
        editingId = obs.id
        emotionalWellbeing = obs.emotionalWellbeing
        emotionalNotes = obs.emotionalNotes
        whatWouldHelpToday = obs.whatWouldHelpToday.toSet()
        comfortAndPain = obs.comfortAndPain
        comfortNotes = obs.comfortNotes
        energyAndFatigue = obs.energyAndFatigue
        energyNotes = obs.energyNotes
        movementAndMobility = obs.movementAndMobility
        movementNotes = obs.movementNotes
        sleepAndRest = obs.sleepAndRest
        sleepNotes = obs.sleepNotes
        breathingComfort = obs.breathingComfort
        breathingNotes = obs.breathingNotes
        eatingAndSwallowing = obs.eatingAndSwallowing
        eatingNotes = obs.eatingNotes
        generalNotes = obs.generalNotes
        isOptedInToShare = obs.isOptedInToShare
        viewModel.resetSavedState()
    }

    val onTabNavigate: (SmaNavDestination) -> Unit = { destination ->
        when (destination) {
            SmaNavDestination.HOME -> onNavigateHome()
            SmaNavDestination.CARE_PLAN -> onNavigateCarePlan()
            SmaNavDestination.HEALTH -> Unit
            SmaNavDestination.PROFILE -> onNavigateProfile()
        }
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Health & Progress",
                onBack = onBack
            )
        },
        bottomBar = {
            SmaBottomNavigationBar(
                currentDestination = SmaNavDestination.HEALTH,
                onNavigate = onTabNavigate
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .smaPatientTabSwipeGesture(
                    currentDestination = SmaNavDestination.HEALTH,
                    accessibilityState = accessibilityState,
                    onNavigate = onTabNavigate
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SmaPatientTabSwipeHint(
                    currentDestination = SmaNavDestination.HEALTH,
                    onNavigate = onTabNavigate
                )

                // A. Personalized Welcome Card
                SmaGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.CardLarge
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
                            Text(
                                text = "How are you feeling today?",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics { heading() }
                            )
                            SmaStatusChip(
                                text = if (checkedInToday) "Checked in today" else "Optional check-in",
                                icon = if (checkedInToday) Icons.Default.CheckCircle else Icons.Default.Spa,
                                containerColor = if (checkedInToday) CalmSuccessContainer else colors.primaryContainer,
                                contentColor = if (checkedInToday) CalmOnSuccessContainer else colors.onPrimaryContainer
                            )
                        }
                        Text(
                            text = "Track only what feels helpful today. Everything you record stays encrypted on this device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                        Text(
                            text = todayFormatted,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary
                        )
                    }
                }

                // B. Quick Access Hub Grid (6 cards)
                SmaSectionHeader(
                    title = "Wellbeing Tools",
                    subtitle = "Explore your daily pacing, patterns, and visit prep"
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HubQuickCard(
                            title = "Energy & Pacing",
                            subtitle = "Plan rest & tasks",
                            icon = Icons.Default.BatteryChargingFull,
                            onClick = onOpenEnergyPacing,
                            modifier = Modifier.weight(1f)
                        )
                        HubQuickCard(
                            title = "Health Patterns",
                            subtitle = "View timelines",
                            icon = Icons.Default.Timeline,
                            onClick = onOpenProgress,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HubQuickCard(
                            title = "Help Me Today",
                            subtitle = "Support voice",
                            icon = Icons.Default.VolunteerActivism,
                            onClick = onOpenHelpMeToday,
                            modifier = Modifier.weight(1f)
                        )
                        HubQuickCard(
                            title = "Care Reminders",
                            subtitle = "Schedules & alerts",
                            icon = Icons.Default.NotificationsActive,
                            onClick = onOpenCareReminders,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HubQuickCard(
                            title = "Medical Records",
                            subtitle = "Scans & reports",
                            icon = Icons.Default.Description,
                            onClick = onOpenMedicalRecords,
                            modifier = Modifier.weight(1f)
                        )
                        HubQuickCard(
                            title = "Doctor Visit Prep",
                            subtitle = "Questions & PDF",
                            icon = Icons.Default.Summarize,
                            onClick = onOpenVisitSummary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                SmaSectionHeader(
                    title = if (editingId != null) "Edit Wellbeing Check-in" else "Daily Wellbeing Check-in",
                    subtitle = "Select any domains that apply today"
                )

                // Header & Local-First Privacy Badge
                SmaGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.CardLarge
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
                            Text(
                                text = if (editingId != null) "Edit Health Observation" else "Daily Health Tracker",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                modifier = Modifier.semantics { heading() }
                            )
                            SmaStatusChip(
                                text = "Local Only",
                                icon = Icons.Default.Lock,
                                containerColor = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer
                            )
                        }
                        Text(
                            text = todayFormatted,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Optional daily observations stored privately on this device. Self-reported entries help you track comfort over time and do not replace medical assessment.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                if (uiState is HealthUiState.Saved) {
                    SmaInfoCallout(
                        title = "Observation Saved Locally",
                        text = "Your health observation has been saved in encrypted on-device storage.",
                        icon = Icons.Default.CheckCircle,
                        containerColor = ClinicalSuccessContainer,
                        contentColor = OnClinicalSuccessContainer
                    )
                }

                if (uiState is HealthUiState.Error) {
                    SmaInfoCallout(
                        title = "Could Not Save",
                        text = (uiState as HealthUiState.Error).message,
                        icon = Icons.Default.ErrorOutline,
                        containerColor = ClinicalErrorContainer,
                        contentColor = OnClinicalErrorContainer
                    )
                }

                if (showUrgentDisclaimer) {
                    SmaInfoCallout(
                        title = "Seek Timely Clinical Care",
                        text = "If you are experiencing new or worsening breathing difficulty, choking, or trouble swallowing, please contact your healthcare team or urgent medical services right away.",
                        icon = Icons.Default.Warning,
                        containerColor = ClinicalWarningContainer,
                        contentColor = OnClinicalWarningContainer
                    )
                }

                // 0. Emotional wellbeing (Optional)
                ObservationSectionCard(
                    title = "Emotional wellbeing (Optional)",
                    icon = Icons.Default.Mood,
                    options = listOf("Calm", "Hopeful", "Tired", "Anxious", "Overwhelmed"),
                    selectedOption = emotionalWellbeing,
                    onSelect = { emotionalWellbeing = if (emotionalWellbeing == it) "" else it },
                    notes = emotionalNotes,
                    onNotesChange = { emotionalNotes = it },
                    notesPlaceholder = "Optional thoughts on how you are feeling emotionally..."
                )

                // What would help you today? (Optional)
                SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SupportAgent,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "What would help you today? (Optional)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                        }
                        val helpOptions = listOf(
                            "More rest",
                            "Comfort adjustment",
                            "Help with daily tasks",
                            "Quiet time",
                            "Talk to caregiver",
                            "Discuss with doctor"
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            helpOptions.forEach { option ->
                                val selected = option in whatWouldHelpToday
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        whatWouldHelpToday = if (selected) {
                                            whatWouldHelpToday - option
                                        } else {
                                            whatWouldHelpToday + option
                                        }
                                    },
                                    label = { Text(option) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }

                // 1. Comfort and pain
                ObservationSectionCard(
                    title = "Comfort and pain",
                    icon = Icons.Default.Spa,
                    options = listOf("Comfortable", "Mild discomfort", "Moderate pain", "Needs support"),
                    selectedOption = comfortAndPain,
                    onSelect = { comfortAndPain = if (comfortAndPain == it) "" else it },
                    notes = comfortNotes,
                    onNotesChange = { comfortNotes = it },
                    notesPlaceholder = "Optional note (e.g., location or posture)..."
                )

                // 2. Energy and fatigue
                ObservationSectionCard(
                    title = "Energy and fatigue",
                    icon = Icons.Default.Bolt,
                    options = listOf("Energized", "Steady", "Tiring easily", "Severe fatigue"),
                    selectedOption = energyAndFatigue,
                    onSelect = { energyAndFatigue = if (energyAndFatigue == it) "" else it },
                    notes = energyNotes,
                    onNotesChange = { energyNotes = it },
                    notesPlaceholder = "Optional note (e.g., time of day)..."
                )

                // 3. Movement and mobility
                ObservationSectionCard(
                    title = "Movement and mobility",
                    icon = Icons.Default.AccessibilityNew,
                    options = listOf("Moving well", "Stiff / slower", "Needed assistance", "Rest day"),
                    selectedOption = movementAndMobility,
                    onSelect = { movementAndMobility = if (movementAndMobility == it) "" else it },
                    notes = movementNotes,
                    onNotesChange = { movementNotes = it },
                    notesPlaceholder = "Optional note (e.g., transfers or stretches)..."
                )

                // 4. Sleep and rest
                ObservationSectionCard(
                    title = "Sleep and rest",
                    icon = Icons.Default.Bedtime,
                    options = listOf("Restful sleep", "Interrupted", "Restless", "Unrefreshed"),
                    selectedOption = sleepAndRest,
                    onSelect = { sleepAndRest = if (sleepAndRest == it) "" else it },
                    notes = sleepNotes,
                    onNotesChange = { sleepNotes = it },
                    notesPlaceholder = "Optional note (e.g., positioning or comfort)..."
                )

                // 5. Breathing comfort
                ObservationSectionCard(
                    title = "Breathing comfort",
                    icon = Icons.Default.Air,
                    options = listOf("Breathing easily", "Mild shortness", "Effortful", "Difficulty lying flat"),
                    selectedOption = breathingComfort,
                    onSelect = { breathingComfort = if (breathingComfort == it) "" else it },
                    notes = breathingNotes,
                    onNotesChange = { breathingNotes = it },
                    notesPlaceholder = "Optional note (e.g., at rest or during activity)..."
                )

                // 6. Eating and swallowing comfort
                ObservationSectionCard(
                    title = "Eating and swallowing comfort",
                    icon = Icons.Default.Restaurant,
                    options = listOf("Comfortable", "Slow / tiring", "Mild difficulty", "Choking / coughing"),
                    selectedOption = eatingAndSwallowing,
                    onSelect = { eatingAndSwallowing = if (eatingAndSwallowing == it) "" else it },
                    notes = eatingNotes,
                    onNotesChange = { eatingNotes = it },
                    notesPlaceholder = "Optional note (e.g., meal texture or fatigue)..."
                )

                // General Notes & Explicit Share Opt-In
                SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SmaGlassInput(
                            value = generalNotes,
                            onValueChange = { generalNotes = it },
                            label = "Additional personal notes (optional)",
                            placeholder = "Anything else you want to remember for your next visit...",
                            singleLine = false,
                            minLines = 2
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Include in Doctor Visit Summary",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = "Off by default. Observations stay local unless you export or explicitly share.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isOptedInToShare,
                                onCheckedChange = { isOptedInToShare = it }
                            )
                        }
                    }
                }

                // Save / Cancel Edit Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (editingId != null) {
                        SmaOutlinedButton(
                            text = "Cancel Edit",
                            onClick = { resetForm() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    SmaGlassButton(
                        text = if (editingId != null) "Update Entry" else "Save Observation",
                        leadingIcon = Icons.Default.Check,
                        isPrimary = true,
                        isLoading = uiState is HealthUiState.Saving,
                        enabled = hasAnySelection && uiState !is HealthUiState.Saving,
                        onClick = {
                            viewModel.saveObservation(
                                HealthObservation(
                                    id = editingId ?: System.currentTimeMillis(),
                                    emotionalWellbeing = emotionalWellbeing,
                                    emotionalNotes = emotionalNotes.trim(),
                                    whatWouldHelpToday = whatWouldHelpToday.toList(),
                                    comfortAndPain = comfortAndPain,
                                    comfortNotes = comfortNotes.trim(),
                                    energyAndFatigue = energyAndFatigue,
                                    energyNotes = energyNotes.trim(),
                                    movementAndMobility = movementAndMobility,
                                    movementNotes = movementNotes.trim(),
                                    sleepAndRest = sleepAndRest,
                                    sleepNotes = sleepNotes.trim(),
                                    breathingComfort = breathingComfort,
                                    breathingNotes = breathingNotes.trim(),
                                    eatingAndSwallowing = eatingAndSwallowing,
                                    eatingNotes = eatingNotes.trim(),
                                    generalNotes = generalNotes.trim(),
                                    isOptedInToShare = isOptedInToShare
                                )
                            ) {
                                resetForm()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Recent Local Observations
                SmaSectionHeader(
                    title = "Recent Observations",
                    subtitle = if (observations.isEmpty()) "No observations saved yet" else "${observations.size} stored locally on this device",
                    actionText = if (observations.isNotEmpty()) "My Progress" else null,
                    onActionClick = onOpenProgress
                )

                if (observations.isEmpty()) {
                    SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Your personal health log is empty",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                            Text(
                                text = "Select any observation above whenever you want to record how you feel today. Everything stays private on your device.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    observations.take(5).forEach { obs ->
                        ObservationHistoryCard(
                            observation = obs,
                            onEdit = { loadForEdit(obs) },
                            onDelete = { observationToDelete = obs }
                        )
                    }
                }

                Spacer(Modifier.height(96.dp))
            }
        }
    }

    observationToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { observationToDelete = null },
            icon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = ClinicalError) },
            title = { Text("Delete Observation?") },
            text = { Text("This removes the self-reported observation from your local encrypted storage on this device.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteObservation(target.id)
                        if (editingId == target.id) resetForm()
                        observationToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ClinicalError)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { observationToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ObservationSectionCard(
    title: String,
    icon: ImageVector,
    options: List<String>,
    selectedOption: String,
    onSelect: (String) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit,
    notesPlaceholder: String
) {
    val colors = MaterialTheme.colorScheme
    SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { option ->
                    SmaGlassChip(
                        text = option,
                        selected = selectedOption == option,
                        onClick = { onSelect(option) }
                    )
                }
            }

            if (selectedOption.isNotBlank() || notes.isNotBlank()) {
                SmaGlassInput(
                    value = notes,
                    onValueChange = onNotesChange,
                    label = "$title note",
                    placeholder = notesPlaceholder,
                    singleLine = true
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ObservationHistoryCard(
    observation: HealthObservation,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val dateText = remember(observation.timestamp) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(observation.timestamp))
    }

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
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.primary
                )
                if (observation.isOptedInToShare) {
                    SmaStatusChip(
                        text = "Summary Opt-In",
                        icon = Icons.Default.CheckCircle,
                        containerColor = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer
                    )
                }
            }

            val tags = observation.summaryTags()
            if (tags.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tags.forEach { (category, value) ->
                        SmaStatusChip(
                            text = "$category: $value",
                            containerColor = colors.surfaceVariant,
                            contentColor = colors.onSurface
                        )
                    }
                }
            }

            if (observation.generalNotes.isNotBlank()) {
                Text(
                    text = observation.generalNotes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }

            if (onEdit != null || onDelete != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onEdit != null) {
                        TextButton(
                            onClick = onEdit,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit")
                        }
                    }
                    if (onDelete != null) {
                        TextButton(
                            onClick = onDelete,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = ClinicalError, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", color = ClinicalError)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HubQuickCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    SmaGlassCard(
        modifier = modifier.heightIn(min = 82.dp),
        shape = CalmShapes.CardSubtle,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
