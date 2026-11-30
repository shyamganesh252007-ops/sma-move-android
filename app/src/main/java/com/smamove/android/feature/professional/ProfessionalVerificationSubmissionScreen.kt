package com.smamove.android.feature.professional

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smamove.android.core.network.dto.ProfessionalDocumentData
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaInfoCallout
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.CalmShapes
import com.smamove.android.ui.theme.CalmTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfessionalVerificationSubmissionScreen(
    onBack: () -> Unit,
    onSubmitSuccess: () -> Unit,
    viewModel: ProfessionalViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val colors = MaterialTheme.colorScheme
    val calmColors = CalmTheme.colors

    var regNumber by remember { mutableStateOf(uiState.registrationNumber ?: "") }
    var hospital by remember { mutableStateOf(uiState.institutionName ?: "") }
    var hprId by remember { mutableStateOf(uiState.hprId ?: "") }

    LaunchedEffect(uiState.registrationNumber, uiState.institutionName, uiState.hprId) {
        if (regNumber.isBlank() && !uiState.registrationNumber.isNullOrBlank()) {
            regNumber = uiState.registrationNumber ?: ""
        }
        if (hospital.isBlank() && !uiState.institutionName.isNullOrBlank()) {
            hospital = uiState.institutionName ?: ""
        }
        if (hprId.isBlank() && !uiState.hprId.isNullOrBlank()) {
            hprId = uiState.hprId ?: ""
        }
    }

    LaunchedEffect(uiState.submissionSuccess) {
        if (uiState.submissionSuccess) {
            viewModel.resetSubmissionSuccess()
            Toast.makeText(context, "Verification package submitted for administrative review.", Toast.LENGTH_LONG).show()
            onSubmitSuccess()
        }
    }

    // Launchers for picking document files (PDF or Images)
    val councilCertLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.uploadDocument(context, it, "council_registration") }
    }

    val hospitalIdLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.uploadDocument(context, it, "institutional_id") }
    }

    // Document matches
    val councilDoc = uiState.documents.find { it.documentType == "council_registration" }
    val hospitalDoc = uiState.documents.find { it.documentType == "institutional_id" }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Document Verification",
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
            CalmGlassSurface(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(colors.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Credential Document Checklist",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "Upload authentic proof of active licensure for board administrative verification. Supported formats: PDF, PNG, JPG (up to 10 MB).",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            // Credential Metadata Form
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge,
                color = colors.surface,
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Registration Details",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )

                    OutlinedTextField(
                        value = regNumber,
                        onValueChange = { regNumber = it },
                        label = { Text("Medical / PT Council Reg. No. *") },
                        placeholder = { Text("e.g. State Medical Council Reg No.") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.Control,
                        singleLine = true,
                        enabled = !uiState.isLoading
                    )

                    OutlinedTextField(
                        value = hospital,
                        onValueChange = { hospital = it },
                        label = { Text("Hospital / Institution Affiliation *") },
                        placeholder = { Text("e.g. City General Hospital") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.Control,
                        singleLine = true,
                        enabled = !uiState.isLoading
                    )

                    OutlinedTextField(
                        value = hprId,
                        onValueChange = { hprId = it },
                        label = { Text("National HPR ID (Optional)") },
                        placeholder = { Text("e.g. 14-digit National Healthcare Professional ID") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.Control,
                        singleLine = true,
                        enabled = !uiState.isLoading
                    )
                }
            }

            // Document 1: Statutory Professional Council Registration Certificate (Mandatory)
            DocumentUploadCard(
                title = "Professional Council Registration Certificate *",
                subtitle = "Active statutory registration certificate issued by State Council or National Commission",
                document = councilDoc,
                isUploading = uiState.isUploadingDocument && uiState.uploadingDocType == "council_registration",
                onSelectFile = { councilCertLauncher.launch("*/*") }
            )

            // Document 2: Clinical Workplace / Institutional ID (Optional)
            DocumentUploadCard(
                title = "Clinical Workplace / Institutional ID (Optional)",
                subtitle = "Hospital employment badge or appointment letter confirming clinical affiliation",
                document = hospitalDoc,
                isUploading = uiState.isUploadingDocument && uiState.uploadingDocType == "institutional_id",
                onSelectFile = { hospitalIdLauncher.launch("*/*") }
            )

            if (uiState.error != null) {
                SmaInfoCallout(
                    text = uiState.error ?: "",
                    title = "Upload Note",
                    containerColor = colors.errorContainer,
                    contentColor = colors.onErrorContainer
                )
            }

            if (uiState.message != null) {
                SmaInfoCallout(
                    text = uiState.message ?: "",
                    title = "Notice",
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer
                )
            }

            // Submit Button
            SmaPrimaryButton(
                text = if (uiState.isLoading) "Submitting Package..." else "Submit Verification Package",
                leadingIcon = Icons.Default.CloudUpload,
                enabled = !uiState.isLoading && !uiState.isUploadingDocument && regNumber.isNotBlank() && hospital.isNotBlank(),
                onClick = {
                    if (regNumber.isBlank() || hospital.isBlank()) {
                        Toast.makeText(context, "Council registration number and hospital affiliation are required.", Toast.LENGTH_SHORT).show()
                    } else if (councilDoc == null) {
                        Toast.makeText(context, "Please upload your Council Registration Certificate before submitting.", Toast.LENGTH_LONG).show()
                    } else {
                        viewModel.submitVerification(
                            registrationNumber = regNumber,
                            institutionName = hospital,
                            professionCategory = uiState.professionCategory,
                            councilName = uiState.councilName,
                            stateJurisdiction = uiState.stateJurisdiction,
                            hprId = hprId.takeIf { it.isNotBlank() },
                            nmrId = uiState.nmrId,
                            specialty = uiState.specialty
                        )
                    }
                }
            )

            SmaOutlinedButton(
                text = "Back",
                onClick = onBack
            )

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun DocumentUploadCard(
    title: String,
    subtitle: String,
    document: ProfessionalDocumentData?,
    isUploading: Boolean,
    onSelectFile: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val calmColors = CalmTheme.colors

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CalmShapes.CardSubtle,
        color = colors.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }

                if (document != null) {
                    SmaStatusChip(
                        text = "Attached",
                        containerColor = calmColors.softMist,
                        contentColor = colors.primary
                    )
                } else if (isUploading) {
                    SmaStatusChip(
                        text = "Uploading",
                        containerColor = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer
                    )
                } else {
                    SmaStatusChip(
                        text = "Not Attached",
                        containerColor = colors.surfaceVariant,
                        contentColor = colors.onSurfaceVariant
                    )
                }
            }

            if (isUploading) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = colors.primary
                    )
                    Text(
                        text = "Uploading document to secure clinical server...",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            } else if (document != null) {
                Surface(
                    color = colors.background,
                    shape = CalmShapes.CardSubtle,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = colors.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = document.fileName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface
                            )
                            val kb = document.fileSize / 1024.0
                            val mb = kb / 1024.0
                            val sizeStr = if (mb >= 1.0) "%.1f MB".format(mb) else "%.0f KB".format(kb)
                            Text(
                                text = "$sizeStr • Ready for verification",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }

                        TextButton(
                            onClick = onSelectFile,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Replace", color = colors.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                SmaOutlinedButton(
                    text = "Select & Upload Document",
                    leadingIcon = Icons.Default.UploadFile,
                    onClick = onSelectFile
                )
            }
        }
    }
}
