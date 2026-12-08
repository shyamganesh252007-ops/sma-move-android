package com.smamove.android.feature.health

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smamove.android.core.security.EncryptedTokenStorage
import com.smamove.android.feature.careplan.CarePlanViewModel
import com.smamove.android.feature.patient.PatientDashboardUiState
import com.smamove.android.feature.patient.PatientDashboardViewModel
import com.smamove.android.feature.records.MedicalRecordsUiState
import com.smamove.android.feature.records.MedicalRecordsViewModel
import com.smamove.android.ui.components.*
import com.smamove.android.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DoctorVisitSummaryScreen(
    healthViewModel: HealthViewModel,
    carePlanViewModel: CarePlanViewModel,
    dashboardViewModel: PatientDashboardViewModel? = null,
    wellbeingHubViewModel: WellbeingHubViewModel? = null,
    medicalRecordsViewModel: MedicalRecordsViewModel? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val tokenStorage = remember(context) { EncryptedTokenStorage(context.applicationContext) }
    val patientName = remember { tokenStorage.getUserFullName() ?: "Patient" }

    val selectedRange by healthViewModel.selectedDateRange.collectAsState()
    val allObservations by healthViewModel.observations.collectAsState()
    val careTasks = carePlanViewModel.tasks
    val dashboardUiState = dashboardViewModel?.uiState?.collectAsState()?.value
    val savedPrep = wellbeingHubViewModel?.visitPrep?.collectAsState()?.value ?: VisitPrepData()
    val recordsUiState = medicalRecordsViewModel?.uiState?.collectAsState()?.value
    val availableDocuments = (recordsUiState as? MedicalRecordsUiState.Success)?.allDocuments ?: emptyList()

    var questionsToAsk by remember(savedPrep.questionsToAsk) { mutableStateOf(savedPrep.questionsToAsk) }
    var changesNoticed by remember(savedPrep.changesNoticed) { mutableStateOf(savedPrep.changesNoticed) }
    var personalNotes by remember(savedPrep.personalNotes) { mutableStateOf(savedPrep.personalNotes) }
    var selectedDocIds by remember(savedPrep.selectedDocumentIds) { mutableStateOf(savedPrep.selectedDocumentIds.toSet()) }

    var includeObservations by remember { mutableStateOf(true) }
    var includeOnlyOptedIn by remember { mutableStateOf(false) }
    var includeCarePlan by remember { mutableStateOf(true) }
    var includeMoveTrack by remember { mutableStateOf(true) }
    var includeQuestionsAndNotes by remember { mutableStateOf(true) }
    var includeSelectedDocuments by remember { mutableStateOf(true) }

    var exportedPdfUri by remember { mutableStateOf<Uri?>(null) }
    var exportStatusMessage by remember { mutableStateOf<String?>(null) }
    var exportError by remember { mutableStateOf<String?>(null) }

    val filtered = remember(allObservations, selectedRange, includeOnlyOptedIn) {
        val base = healthViewModel.filteredObservations(selectedRange)
        if (includeOnlyOptedIn) base.filter { it.isOptedInToShare } else base
    }

    val moveTrackSessions = (dashboardUiState as? PatientDashboardUiState.Success)
        ?.data?.movetrack?.totalSessionsCompleted ?: 0

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val result = VisitSummaryPdfExporter.writePdfToUri(
                context = context,
                uri = uri,
                patientName = patientName,
                dateRangeLabel = selectedRange.label,
                observations = filtered,
                careTasks = careTasks,
                moveTrackSessionsCompleted = moveTrackSessions,
                includeObservations = includeObservations,
                includeCarePlan = includeCarePlan,
                includeMoveTrack = includeMoveTrack,
                questionsToAsk = questionsToAsk.trim(),
                changesNoticed = changesNoticed.trim(),
                personalNotes = personalNotes.trim(),
                selectedDocuments = availableDocuments.filter { it.id in selectedDocIds },
                includeQuestionsAndNotes = includeQuestionsAndNotes,
                includeSelectedDocuments = includeSelectedDocuments
            )
            result.onSuccess {
                exportedPdfUri = uri
                exportError = null
                exportStatusMessage = "Patient-generated PDF saved. You can now explicitly share it if you choose."
            }.onFailure { err ->
                exportError = err.message ?: "Unable to export PDF."
                exportStatusMessage = null
            }
        }
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Doctor Visit Summary",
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
            SmaInfoCallout(
                title = "Patient-Generated Summary",
                text = "Self-reported observations are clearly labelled as patient-reported and are separate from verified clinical measurements. Nothing is shared until you export and initiate sharing.",
                icon = Icons.Default.VerifiedUser
            )

            // Date Range Selection
            SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "1. Select Date Range",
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
                }
            }

            // Included Sections
            SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "2. Choose Included Sections",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )

                    SectionToggleRow(
                        title = "Patient-Reported Observations (${filtered.size})",
                        checked = includeObservations,
                        onCheckedChange = { includeObservations = it }
                    )
                    if (includeObservations) {
                        SectionToggleRow(
                            title = "Only entries marked \"Include in Summary\"",
                            checked = includeOnlyOptedIn,
                            onCheckedChange = { includeOnlyOptedIn = it }
                        )
                    }
                    SectionToggleRow(
                        title = "Care-Plan Completion (${careTasks.count { it.isCompleted }}/${careTasks.size} tasks)",
                        checked = includeCarePlan,
                        onCheckedChange = { includeCarePlan = it }
                    )
                    SectionToggleRow(
                        title = "MoveTrack Guided Sessions ($moveTrackSessions completed)",
                        checked = includeMoveTrack,
                        onCheckedChange = { includeMoveTrack = it }
                    )
                    SectionToggleRow(
                        title = "Questions & Visit Preparation Notes",
                        checked = includeQuestionsAndNotes,
                        onCheckedChange = { includeQuestionsAndNotes = it }
                    )
                    if (availableDocuments.isNotEmpty()) {
                        SectionToggleRow(
                            title = "Selected Medical Documents (${selectedDocIds.size})",
                            checked = includeSelectedDocuments,
                            onCheckedChange = { includeSelectedDocuments = it }
                        )
                    }
                }
            }

            // User-Entered Visit Preparation Notes
            SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Prepare for Your Visit (User-Entered)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    OutlinedTextField(
                        value = questionsToAsk,
                        onValueChange = { questionsToAsk = it },
                        label = { Text("Questions I want to ask") },
                        placeholder = { Text("e.g. Ask about stretching routine or breathing support...") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4
                    )
                    OutlinedTextField(
                        value = changesNoticed,
                        onValueChange = { changesNoticed = it },
                        label = { Text("Changes I have noticed") },
                        placeholder = { Text("e.g. More fatigue in the afternoon...") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4
                    )
                    OutlinedTextField(
                        value = personalNotes,
                        onValueChange = { personalNotes = it },
                        label = { Text("Personal notes") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4
                    )
                    if (availableDocuments.isNotEmpty()) {
                        Text(
                            text = "Select Medical Documents to Reference",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        availableDocuments.take(8).forEach { doc ->
                            val isSelected = doc.id in selectedDocIds
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        selectedDocIds = if (checked) {
                                            selectedDocIds + doc.id
                                        } else {
                                            selectedDocIds - doc.id
                                        }
                                    }
                                )
                                Text(
                                    text = "${doc.title} (${doc.resolvedCategory.displayName})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    if (wellbeingHubViewModel != null) {
                        SmaOutlinedButton(
                            text = "Save Visit Prep Notes Locally",
                            leadingIcon = Icons.Default.Save,
                            onClick = {
                                wellbeingHubViewModel.saveVisitPrep(
                                    VisitPrepData(
                                        questionsToAsk = questionsToAsk.trim(),
                                        changesNoticed = changesNoticed.trim(),
                                        personalNotes = personalNotes.trim(),
                                        selectedDocumentIds = selectedDocIds.toList()
                                    )
                                )
                            }
                        )
                    }
                }
            }

            if (exportStatusMessage != null) {
                SmaInfoCallout(
                    title = "PDF Exported",
                    text = exportStatusMessage!!,
                    icon = Icons.Default.PictureAsPdf,
                    containerColor = ClinicalSuccessContainer,
                    contentColor = OnClinicalSuccessContainer
                )
            }

            if (exportError != null) {
                SmaInfoCallout(
                    title = "Export Failed",
                    text = exportError!!,
                    icon = Icons.Default.ErrorOutline,
                    containerColor = ClinicalErrorContainer,
                    contentColor = OnClinicalErrorContainer
                )
            }

            // Export & Explicit Share Actions
            val defaultFileName = remember(selectedRange) {
                val stamp = SimpleDateFormat("yyyyMMdd", Locale.ENGLISH).format(Date())
                "SMA_Move_Visit_Summary_$stamp.pdf"
            }

            SmaGlassButton(
                text = "Export Patient-Generated PDF",
                leadingIcon = Icons.Default.PictureAsPdf,
                isPrimary = true,
                enabled = includeObservations || includeCarePlan || includeMoveTrack,
                onClick = { createPdfLauncher.launch(defaultFileName) }
            )

            if (exportedPdfUri != null) {
                SmaGlassButton(
                    text = "Share Exported PDF",
                    leadingIcon = Icons.Default.Share,
                    isPrimary = false,
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, exportedPdfUri)
                            putExtra(Intent.EXTRA_SUBJECT, "SMA-Move Patient-Generated Visit Summary")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share Visit Summary PDF"))
                    }
                )
            }

            // Preview Section
            SmaSectionHeader(
                title = "Summary Preview",
                subtitle = "Patient-reported entries included in this export"
            )

            if (includeObservations) {
                if (filtered.isEmpty()) {
                    SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No self-reported observations match your current filter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    filtered.take(5).forEach { obs ->
                        ObservationHistoryCard(observation = obs)
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SectionToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        )
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
