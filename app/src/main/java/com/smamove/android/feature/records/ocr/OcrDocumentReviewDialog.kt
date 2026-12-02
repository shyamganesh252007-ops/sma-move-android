package com.smamove.android.feature.records.ocr

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.smamove.android.feature.records.DocumentNameFormatter
import com.smamove.android.ui.animations.SmaMotion
import com.smamove.android.ui.animations.rememberSmaDuration
import com.smamove.android.ui.animations.rememberSmaReducedMotion
import com.smamove.android.ui.components.CalmCard
import com.smamove.android.ui.components.SmaInfoCallout
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.theme.*

/**
 * Accessible CalmCare 3.0 Clinical OCR Review Dialog.
 *
 * Implements:
 * 1. Coordinated 0.94x -> 1.0x scale and alpha entrance with reduced-motion support.
 * 2. Visual document thumbnail preview.
 * 3. Structured fields extraction review (Medications, Lab Values, Dates, Clinicians).
 * 4. 'Needs review' highlighting for ambiguous or partial fields.
 * 5. Complete user editability before confirming.
 * 6. Prominent healthcare safety disclaimers (no automated diagnosis).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OcrDocumentReviewDialog(
    fileName: String,
    initialResult: OcrExtractionResult,
    onDismiss: () -> Unit,
    onConfirm: (OcrExtractionResult, String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isReducedMotion = rememberSmaReducedMotion()

    var animatedVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        animatedVisible = true
    }

    val scale by animateFloatAsState(
        targetValue = if (animatedVisible || isReducedMotion) 1.0f else 0.94f,
        animationSpec = tween(
            durationMillis = rememberSmaDuration(SmaMotion.STANDARD),
            easing = SmaMotion.ENTRANCE_EASING
        ),
        label = "ocrDialogScale"
    )

    val alpha by animateFloatAsState(
        targetValue = if (animatedVisible || isReducedMotion) 1.0f else 0.0f,
        animationSpec = tween(
            durationMillis = rememberSmaDuration(SmaMotion.STANDARD),
            easing = SmaMotion.ENTRANCE_EASING
        ),
        label = "ocrDialogAlpha"
    )

    // Mutable state for user review and editing
    var documentType by remember { mutableStateOf(initialResult.documentType) }
    var doctorOrClinic by remember { mutableStateOf(initialResult.doctorOrClinic ?: "") }
    var documentDate by remember { mutableStateOf(initialResult.documentDate ?: "") }
    var patientName by remember { mutableStateOf(initialResult.patientName ?: "") }
    var medications by remember { mutableStateOf(initialResult.medications) }
    var investigations by remember { mutableStateOf(initialResult.investigations) }
    var rawText by remember { mutableStateOf(initialResult.rawExtractedText) }
    var editingMedIndex by remember { mutableStateOf<Int?>(null) }

    val displayFileName = remember(fileName, documentType, documentDate) {
        DocumentNameFormatter.formatDisplayName(
            rawFileName = fileName,
            categoryLabel = documentType,
            dateHint = documentDate
        )
    }
    val hasMeaningfulContent = doctorOrClinic.isNotBlank() ||
        documentDate.isNotBlank() ||
        patientName.isNotBlank() ||
        medications.isNotEmpty() ||
        investigations.isNotEmpty() ||
        rawText.isNotBlank()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Structured, 1: Extracted Text

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.92f)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    },
                shape = CalmShapes.CardLarge,
                color = colors.surface,
                tonalElevation = 6.dp,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(colors.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DocumentScanner,
                                    contentDescription = null,
                                    tint = colors.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "OCR Review & Verification",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = displayFileName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.outline,
                                    maxLines = 1
                                )
                            }
                        }

                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close dialog")
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Clinical Safety Notice Banner
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.CardSubtle,
                        color = CalmWarningContainer.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, CalmWarning.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = CalmOnWarningContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "On-device OCR extracts printed text only. It is NOT a clinical diagnosis or medical recommendation. Verify all dosages with your physician before confirming.",
                                style = MaterialTheme.typography.labelSmall,
                                color = CalmOnWarningContainer,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Tab Selector
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = colors.surface,
                        contentColor = colors.primary
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Structured Data (${medications.size + investigations.size})", fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal) },
                            icon = { Icon(Icons.Default.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Extracted Text", fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal) },
                            icon = { Icon(Icons.Default.Notes, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // Main Content Area
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (selectedTab == 0) {
                            // Structured Fields
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Core Document Attributes
                                CalmCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = CalmShapes.CardSubtle,
                                    containerColor = colors.surfaceVariant.copy(alpha = 0.5f),
                                    borderColor = colors.outlineVariant
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Document Metadata",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.primary
                                        )

                                        OutlinedTextField(
                                            value = doctorOrClinic,
                                            onValueChange = { doctorOrClinic = it },
                                            label = { Text("Doctor or Clinic Name") },
                                            placeholder = { Text("e.g. Dr. A. Sharma (AIIMS)") },
                                            modifier = Modifier.fillMaxWidth(),
                                            singleLine = true
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = documentDate,
                                                onValueChange = { documentDate = it },
                                                label = { Text("Prescription Date") },
                                                placeholder = { Text("YYYY-MM-DD") },
                                                modifier = Modifier.weight(1f),
                                                singleLine = true
                                            )
                                            OutlinedTextField(
                                                value = patientName,
                                                onValueChange = { patientName = it },
                                                label = { Text("Patient Name") },
                                                placeholder = { Text("Printed Name") },
                                                modifier = Modifier.weight(1f),
                                                singleLine = true
                                            )
                                        }
                                    }
                                }

                                // Medications List
                                if (medications.isEmpty() && investigations.isEmpty()) {
                                    SmaInfoCallout(
                                        title = "No Structured Fields Detected",
                                        text = "No medications or lab values were automatically matched from this scan. You can enter document details above or review and edit the raw text in the Extracted Text tab.",
                                        icon = Icons.Default.Info,
                                        containerColor = CalmSoftMist,
                                        contentColor = CalmDeepOcean
                                    )
                                }

                                if (medications.isNotEmpty()) {
                                    Text(
                                        text = "Extracted Medications (${medications.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface
                                    )

                                    medications.forEachIndexed { index, med ->
                                        val isEditing = editingMedIndex == index
                                        CalmCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = CalmShapes.CardSubtle,
                                            containerColor = colors.surface,
                                            borderColor = if (med.needsReview) CalmWarning else colors.outlineVariant
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "${index + 1}. ${med.medicineName}",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.onSurface,
                                                        modifier = Modifier.weight(1f)
                                                    )

                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        if (med.needsReview) {
                                                            SmaStatusChip(
                                                                text = "Needs Review",
                                                                icon = Icons.Default.Warning,
                                                                containerColor = CalmWarningContainer,
                                                                contentColor = CalmOnWarningContainer
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                editingMedIndex = if (isEditing) null else index
                                                            },
                                                            modifier = Modifier.size(32.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = if (isEditing) Icons.Default.Check else Icons.Default.Edit,
                                                                contentDescription = if (isEditing) "Done editing medication" else "Edit medication",
                                                                modifier = Modifier.size(16.dp),
                                                                tint = colors.primary
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                medications = medications.toMutableList().also { it.removeAt(index) }
                                                                if (editingMedIndex == index) editingMedIndex = null
                                                            },
                                                            modifier = Modifier.size(32.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.DeleteOutline,
                                                                contentDescription = "Remove medication",
                                                                modifier = Modifier.size(16.dp),
                                                                tint = colors.outline
                                                            )
                                                        }
                                                    }
                                                }

                                                if (isEditing) {
                                                    OutlinedTextField(
                                                        value = med.medicineName,
                                                        onValueChange = { updated ->
                                                            medications = medications.toMutableList().also {
                                                                it[index] = med.copy(medicineName = updated, needsReview = false)
                                                            }
                                                        },
                                                        label = { Text("Medicine Name") },
                                                        modifier = Modifier.fillMaxWidth(),
                                                        singleLine = true
                                                    )
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        OutlinedTextField(
                                                            value = med.dosageText,
                                                            onValueChange = { updated ->
                                                                medications = medications.toMutableList().also {
                                                                    it[index] = med.copy(dosageText = updated, needsReview = false)
                                                                }
                                                            },
                                                            label = { Text("Dose") },
                                                            modifier = Modifier.weight(1f),
                                                            singleLine = true
                                                        )
                                                        OutlinedTextField(
                                                            value = med.frequencyText,
                                                            onValueChange = { updated ->
                                                                medications = medications.toMutableList().also {
                                                                    it[index] = med.copy(frequencyText = updated, needsReview = false)
                                                                }
                                                            },
                                                            label = { Text("Frequency") },
                                                            modifier = Modifier.weight(1f),
                                                            singleLine = true
                                                        )
                                                    }
                                                } else {
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        if (med.dosageText.isNotBlank()) {
                                                            SmaStatusChip(text = "Dose: ${med.dosageText}", containerColor = colors.surfaceVariant, contentColor = colors.onSurfaceVariant)
                                                        }
                                                        if (med.frequencyText.isNotBlank()) {
                                                            SmaStatusChip(text = "Freq: ${med.frequencyText}", containerColor = colors.surfaceVariant, contentColor = colors.onSurfaceVariant)
                                                        }
                                                        if (med.durationText.isNotBlank()) {
                                                            SmaStatusChip(text = "Duration: ${med.durationText}", containerColor = colors.surfaceVariant, contentColor = colors.onSurfaceVariant)
                                                        }
                                                        if (med.instructionsText.isNotBlank()) {
                                                            SmaStatusChip(text = med.instructionsText, containerColor = colors.surfaceVariant, contentColor = colors.onSurfaceVariant)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Lab Investigations List
                                if (investigations.isNotEmpty()) {
                                    Text(
                                        text = "Laboratory Investigations (${investigations.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface
                                    )

                                    investigations.forEachIndexed { index, lab ->
                                        CalmCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = CalmShapes.CardSubtle,
                                            containerColor = colors.surface,
                                            borderColor = if (lab.isFlagged) ClinicalError else colors.outlineVariant
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(14.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = lab.testName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.onSurface
                                                    )
                                                    Text(
                                                        text = "Result: ${lab.reportedValue} ${lab.unit} (Ref: ${lab.referenceRange.ifBlank { "Standard" }})",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = colors.onSurfaceVariant
                                                    )
                                                }

                                                if (lab.isFlagged) {
                                                    SmaStatusChip(
                                                        text = "Abnormal",
                                                        containerColor = ClinicalErrorContainer,
                                                        contentColor = ClinicalError
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Verbatim Extracted Text View
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Original On-Device OCR Text (Editable)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurfaceVariant
                                )
                                Text(
                                    text = "Review or correct any misread words below. Tap \"Re-extract Fields\" to refresh structured items from your edits.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.outline
                                )

                                OutlinedTextField(
                                    value = rawText,
                                    onValueChange = { rawText = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        lineHeight = 20.sp
                                    ),
                                    placeholder = { Text("Extracted text will appear here.") }
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (rawText != initialResult.rawExtractedText) {
                                        TextButton(
                                            onClick = { rawText = initialResult.rawExtractedText }
                                        ) {
                                            Text("Reset Text")
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    OutlinedButton(
                                        onClick = {
                                            val reExtracted = OcrClinicalExtractionEngine.extractFromText(rawText)
                                            documentType = reExtracted.documentType
                                            if (!reExtracted.doctorOrClinic.isNullOrBlank()) {
                                                doctorOrClinic = reExtracted.doctorOrClinic
                                            }
                                            if (!reExtracted.documentDate.isNullOrBlank()) {
                                                documentDate = reExtracted.documentDate
                                            }
                                            if (!reExtracted.patientName.isNullOrBlank()) {
                                                patientName = reExtracted.patientName
                                            }
                                            medications = reExtracted.medications
                                            investigations = reExtracted.investigations
                                            editingMedIndex = null
                                            selectedTab = 0
                                        },
                                        enabled = rawText.isNotBlank()
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Re-extract Fields")
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // Confirmation Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SmaOutlinedButton(
                            text = "Cancel",
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )

                        SmaPrimaryButton(
                            text = "Confirm & Attach",
                            leadingIcon = Icons.Default.Check,
                            enabled = hasMeaningfulContent,
                            onClick = {
                                val updatedResult = initialResult.copy(
                                    documentType = documentType,
                                    doctorOrClinic = doctorOrClinic.ifBlank { null },
                                    documentDate = documentDate.ifBlank { null },
                                    patientName = patientName.ifBlank { null },
                                    medications = medications,
                                    investigations = investigations,
                                    rawExtractedText = rawText,
                                    isReviewedByUser = true
                                )
                                val structuredNotes = updatedResult.toStructuredClinicalNotes()
                                onConfirm(updatedResult, structuredNotes)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
