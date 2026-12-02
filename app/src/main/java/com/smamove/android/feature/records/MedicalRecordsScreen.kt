package com.smamove.android.feature.records

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smamove.android.core.network.dto.DocumentCategory
import com.smamove.android.core.network.dto.MedicalDocumentDto
import com.smamove.android.ui.components.*
import com.smamove.android.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicalRecordsScreen(
    viewModel: MedicalRecordsViewModel = viewModel(),
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val localDocumentIds by viewModel.localDocumentIds.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<DocumentCategory?>(null) }
    var showUploadSheet by remember { mutableStateOf(false) }
    var selectedDocumentForDetails by remember { mutableStateOf<MedicalDocumentDto?>(null) }

    val docCountText = when (val s = uiState) {
        is MedicalRecordsUiState.Success -> "${s.filteredDocuments.size} document${if (s.filteredDocuments.size != 1) "s" else ""}"
        is MedicalRecordsUiState.BackendUnavailable -> "0 records (Vault pending)"
        is MedicalRecordsUiState.Empty -> "0 records"
        else -> "Checking..."
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SmaTopAppBar(
                title = "Medical Records",
                onBack = onBack
            )
        },
        floatingActionButton = {
            if (uiState is MedicalRecordsUiState.Success && (uiState as MedicalRecordsUiState.Success).filteredDocuments.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { showUploadSheet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp),
                    icon = {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = null
                        )
                    },
                    text = { Text("Upload Record", fontWeight = FontWeight.Bold) }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Explanation Card (CalmCare Design)
            CalmGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MedicalInformation,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Medical Records",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.semantics { heading() }
                                )
                                Text(
                                    text = docCountText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        SmaStatusChip(
                            text = "Private Space",
                            icon = Icons.Default.Lock,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    Text(
                        text = "Review verified SMA prescriptions, lab reports, and clinical document metadata on your device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                    )
                }
            }

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    viewModel.updateSearchQuery(it)
                },
                placeholder = { Text("Search by document title or clinical notes...") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = {
                            searchQuery = ""
                            viewModel.updateSearchQuery("")
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = CalmShapes.Control,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Category Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = {
                        selectedCategory = null
                        viewModel.selectCategory(null)
                    },
                    label = { Text("All Documents", maxLines = 1, softWrap = false) },
                    shape = CalmShapes.Control,
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        containerColor = MaterialTheme.colorScheme.surface,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )

                DocumentCategory.entries.forEach { category ->
                    val isSelected = selectedCategory == category
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedCategory = category
                            viewModel.selectCategory(category)
                        },
                        label = { Text(category.displayName, maxLines = 1, softWrap = false) },
                        shape = CalmShapes.Control,
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }

            // Main Content Area based on UI State
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (val state = uiState) {
                    is MedicalRecordsUiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "Connecting to medical document vault...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    is MedicalRecordsUiState.BackendUnavailable -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 80.dp)
                        ) {
                            BackendUnavailableCard(
                                message = state.message,
                                onUploadClicked = { showUploadSheet = true },
                                onRetry = { viewModel.retry() }
                            )
                        }
                    }

                    is MedicalRecordsUiState.Empty -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 80.dp)
                        ) {
                            EmptyRecordsCard(
                                message = state.message,
                                onUploadClicked = { showUploadSheet = true }
                            )
                        }
                    }

                    is MedicalRecordsUiState.Error -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 80.dp)
                        ) {
                            ErrorCard(
                                message = state.message,
                                onRetry = { viewModel.retry() }
                            )
                        }
                    }

                    is MedicalRecordsUiState.Success -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 80.dp)
                        ) {
                            if (state.refreshWarning != null) {
                                item {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = CalmShapes.CardSubtle,
                                        color = CalmWarningContainer,
                                        border = BorderStroke(1.dp, CalmWarning)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.SyncProblem,
                                                contentDescription = null,
                                                tint = CalmOnWarningContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = state.refreshWarning,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = CalmOnWarningContainer
                                            )
                                        }
                                    }
                                }
                            }

                            items(state.filteredDocuments, key = { it.id }) { document ->
                                MedicalDocumentCard(
                                    document = document,
                                    isSavedLocally = document.id in localDocumentIds,
                                    onClick = { selectedDocumentForDetails = document }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Upload Bottom Sheet
    if (showUploadSheet) {
        UploadDocumentBottomSheet(
            viewModel = viewModel,
            onDismiss = {
                showUploadSheet = false
                viewModel.clearUploadState()
            }
        )
    }

    // Document Details Dialog
    selectedDocumentForDetails?.let { doc ->
        val localEntry = remember(doc.id, localDocumentIds) {
            viewModel.getLocalDocumentEntry(doc.id)
        }
        DocumentDetailsDialog(
            document = doc,
            localDocumentEntry = localEntry,
            onDismiss = { selectedDocumentForDetails = null },
            onDeleteConfirmed = { docId ->
                viewModel.deleteDocument(
                    documentId = docId,
                    onSuccess = {
                        selectedDocumentForDetails = null
                        Toast.makeText(context, "Document deleted successfully.", Toast.LENGTH_SHORT).show()
                    },
                    onError = { error ->
                        Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                    }
                )
            }
        )
    }
}

@Composable
private fun MedicalDocumentCard(
    document: MedicalDocumentDto,
    isSavedLocally: Boolean = false,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CalmShapes.CardSubtle)
            .clickable(onClick = onClick),
        shape = CalmShapes.CardSubtle,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, CalmBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (document.resolvedCategory) {
                        DocumentCategory.PRESCRIPTIONS -> Icons.Default.Medication
                        DocumentCategory.LAB_REPORTS -> Icons.Default.Biotech
                        DocumentCategory.CLINICAL_REPORTS -> Icons.Default.Assignment
                        DocumentCategory.DISCHARGE_SUMMARIES -> Icons.Default.LocalHospital
                        DocumentCategory.IMAGING_REPORTS -> Icons.Default.Image
                        DocumentCategory.OTHER -> Icons.Default.Description
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = document.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = "${document.resolvedCategory.displayName} • ${document.uploadedAt}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val friendlyFileName = DocumentNameFormatter.formatDisplayName(
                    rawFileName = document.fileName,
                    categoryLabel = document.resolvedCategory.displayName,
                    dateHint = document.documentDate ?: document.uploadedAt
                )
                Text(
                    text = "$friendlyFileName • ${document.formattedSize}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
                if (isSavedLocally) {
                    Spacer(Modifier.height(4.dp))
                    SmaStatusChip(
                        text = "Saved on Device (Local Only)",
                        icon = Icons.Default.PhoneAndroid,
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "View details",
                tint = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
private fun BackendUnavailableCard(
    message: String,
    onUploadClicked: () -> Unit,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CalmShapes.CardLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, CalmBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CloudSync,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Text(
                text = "Clinical Vault Service Offline",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Text(
                text = "The medical document repository is currently unreachable. In accordance with clinical data integrity standards, no simulated or unverified records are displayed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Text(
                text = "On-device document selection (SAF) and clinical format/size validation (PDF, JPG, PNG up to 10 MB) remain fully functional.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SmaPrimaryButton(
                    text = "Test Local Document Selection & Validation",
                    leadingIcon = Icons.Default.UploadFile,
                    onClick = onUploadClicked,
                    modifier = Modifier.fillMaxWidth()
                )

                SmaOutlinedButton(
                    text = "Retry Server Connection",
                    leadingIcon = Icons.Default.Refresh,
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun EmptyRecordsCard(
    message: String,
    onUploadClicked: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CalmShapes.CardLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, CalmBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Text(
                text = "No Documents Found",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            SmaPrimaryButton(
                text = "Upload First Record",
                leadingIcon = Icons.Default.UploadFile,
                onClick = onUploadClicked,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ErrorCard(
    message: String,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CalmShapes.CardLarge,
        colors = CardDefaults.cardColors(containerColor = ClinicalErrorContainer.copy(alpha = 0.3f)),
        border = BorderStroke(1.dp, ClinicalError.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = ClinicalError,
                modifier = Modifier.size(32.dp)
            )

            Text(
                text = "Unable to Load Records",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            SmaOutlinedButton(
                text = "Retry",
                leadingIcon = Icons.Default.Refresh,
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
