package com.smamove.android.feature.records

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.smamove.android.core.network.dto.DocumentCategory
import com.smamove.android.feature.records.ocr.OcrClinicalExtractionEngine
import com.smamove.android.feature.records.ocr.OcrDocumentReviewDialog
import com.smamove.android.feature.records.ocr.OcrExtractionResult
import com.smamove.android.feature.records.ocr.OcrProgress
import com.smamove.android.feature.records.ocr.OnDeviceOcrOutcome
import com.smamove.android.feature.records.ocr.OnDeviceOcrProcessor
import com.smamove.android.ui.components.SmaInfoCallout
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Bottom sheet guiding the patient through secure document selection via
 * Android's Storage Access Framework (SAF), category classification, and upload.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadDocumentBottomSheet(
    viewModel: MedicalRecordsViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val uploadState by viewModel.uploadState.collectAsState()

    // Observe upload success and auto-dismiss, resetting state to prevent duplicate triggers
    LaunchedEffect(uploadState) {
        if (uploadState is UploadUiState.UploadSuccess) {
            viewModel.clearUploadState()
            onDismiss()
        }
    }

    var title by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(DocumentCategory.PRESCRIPTIONS) }
    var notes by remember { mutableStateOf("") }
    var showOcrReviewDialog by remember { mutableStateOf(false) }
    var ocrResult by remember { mutableStateOf<OcrExtractionResult?>(null) }
    var isOcrRunning by remember { mutableStateOf(false) }
    var ocrProgress by remember { mutableStateOf<OcrProgress?>(null) }
    var ocrFeedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // message to isError
    var activeOcrJob by remember { mutableStateOf<Job?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val readyFile = (uploadState as? UploadUiState.FileReady)?.file

    // Camera document scanning state
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var capturedPreviewFile by remember { mutableStateOf<File?>(null) }
    var capturedPreviewUri by remember { mutableStateOf<Uri?>(null) }
    var capturedPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var activeCameraFile by remember { mutableStateOf<File?>(null) }
    var showCameraPermissionRationale by remember { mutableStateOf(false) }
    var cameraPermissionDenied by remember { mutableStateOf(false) }
    var cameraFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(readyFile?.uri, readyFile?.fileName) {
        activeOcrJob?.cancel()
        activeOcrJob = null
        isOcrRunning = false
        ocrProgress = null
        ocrFeedback = null
        ocrResult = null
        showOcrReviewDialog = false
    }

    LaunchedEffect(capturedPreviewUri) {
        val uri = capturedPreviewUri
        if (uri == null) {
            capturedPreviewBitmap?.recycle()
            capturedPreviewBitmap = null
        } else {
            capturedPreviewBitmap = withContext(Dispatchers.IO) {
                decodePreviewBitmap(context, uri)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeOcrJob?.cancel()
            capturedPreviewBitmap?.recycle()
            pendingCameraFile?.delete()
            capturedPreviewFile?.delete()
            activeCameraFile?.delete()
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        val uri = pendingCameraUri
        pendingCameraFile = null
        pendingCameraUri = null

        if (success && file != null && uri != null && file.exists() && file.length() > 0L) {
            capturedPreviewFile?.delete()
            capturedPreviewFile = file
            capturedPreviewUri = uri
            cameraFeedback = null
        } else {
            file?.delete()
            if (!success) {
                cameraFeedback = "Camera capture cancelled."
            } else {
                cameraFeedback = "Could not save the captured photo. Please try again."
            }
        }
    }

    fun startCameraCapture() {
        cameraFeedback = null
        cameraPermissionDenied = false
        try {
            val (file, uri) = createCameraScanTarget(context)
            pendingCameraFile?.delete()
            pendingCameraFile = file
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } catch (_: ActivityNotFoundException) {
            pendingCameraFile?.delete()
            pendingCameraFile = null
            pendingCameraUri = null
            cameraFeedback = "No camera app was found on this device. You can choose an existing document instead."
        } catch (_: SecurityException) {
            pendingCameraFile?.delete()
            pendingCameraFile = null
            pendingCameraUri = null
            cameraFeedback = "Camera permission is required to scan documents."
        } catch (_: Throwable) {
            pendingCameraFile?.delete()
            pendingCameraFile = null
            pendingCameraUri = null
            cameraFeedback = "Unable to open the camera right now. Please try again."
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        showCameraPermissionRationale = false
        if (granted) {
            cameraPermissionDenied = false
            startCameraCapture()
        } else {
            cameraPermissionDenied = true
            cameraFeedback = "Camera permission is needed to photograph prescriptions and reports. You can enable it in App Settings or choose an existing file."
        }
    }

    fun requestOrLaunchCamera() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            startCameraCapture()
        } else {
            showCameraPermissionRationale = true
            cameraFeedback = null
        }
    }

    val safLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onFileSelected(context, uri)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = CalmShapes.Sheet,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Upload Medical Record",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Scan a prescription or report with your camera, or choose a PDF, JPEG, or PNG.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudUpload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // File Selection Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, CalmBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (readyFile == null && capturedPreviewUri == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(MaterialTheme.colorScheme.surface, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outline
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Add a Medical Document",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Camera scan or existing PDF, JPG, PNG (Max 10 MB)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (showCameraPermissionRationale) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = CalmSoftMist,
                                border = BorderStroke(1.dp, CalmPrimaryTeal.copy(alpha = 0.25f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Camera Access for Document Scanning",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = CalmDeepOcean
                                    )
                                    Text(
                                        text = "SMA-Move uses your camera only to photograph physical prescriptions or reports on this device. Images are never uploaded automatically.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CalmDeepOcean
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        SmaOutlinedButton(
                                            text = "Not Now",
                                            onClick = { showCameraPermissionRationale = false },
                                            modifier = Modifier.weight(1f)
                                        )
                                        SmaPrimaryButton(
                                            text = "Allow Camera",
                                            onClick = {
                                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        SmaPrimaryButton(
                            text = "Scan with Camera",
                            leadingIcon = Icons.Default.CameraAlt,
                            onClick = { requestOrLaunchCamera() },
                            modifier = Modifier.fillMaxWidth()
                        )

                        SmaOutlinedButton(
                            text = "Choose Existing Document",
                            leadingIcon = Icons.Default.FileOpen,
                            onClick = {
                                cameraFeedback = null
                                showCameraPermissionRationale = false
                                safLauncher.launch(
                                    arrayOf(
                                        "application/pdf",
                                        "image/jpeg",
                                        "image/png"
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        cameraFeedback?.let { feedback ->
                            SmaInfoCallout(
                                text = feedback,
                                icon = Icons.Default.Info,
                                containerColor = CalmSoftMist,
                                contentColor = CalmDeepOcean
                            )
                            if (cameraPermissionDenied) {
                                TextButton(
                                    onClick = {
                                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.fromParts("package", context.packageName, null)
                                        }
                                        context.startActivity(intent)
                                    }
                                ) {
                                    Text("Open App Settings")
                                }
                            }
                        }
                    } else if (readyFile == null && capturedPreviewUri != null) {
                        Text(
                            text = "Captured Document Preview",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Make sure all text is sharp and readable before continuing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 220.dp, max = 300.dp),
                            shape = CalmShapes.CardSubtle,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val bmp = capturedPreviewBitmap
                                if (bmp != null && !bmp.isRecycled) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Captured medical document preview",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit
                                    )
                                } else {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        color = CalmPrimaryTeal
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SmaOutlinedButton(
                                text = "Retake",
                                leadingIcon = Icons.Default.Refresh,
                                onClick = {
                                    capturedPreviewUri = null
                                    capturedPreviewFile?.delete()
                                    capturedPreviewFile = null
                                    requestOrLaunchCamera()
                                },
                                modifier = Modifier.weight(1f)
                            )
                            SmaPrimaryButton(
                                text = "Use Photo",
                                leadingIcon = Icons.Default.Check,
                                onClick = {
                                    val uri = capturedPreviewUri ?: return@SmaPrimaryButton
                                    activeCameraFile?.delete()
                                    activeCameraFile = capturedPreviewFile
                                    capturedPreviewFile = null
                                    capturedPreviewUri = null
                                    viewModel.onFileSelected(context, uri)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else if (readyFile != null) {
                        val displayFileName = remember(readyFile.fileName, selectedCategory) {
                            DocumentNameFormatter.formatDisplayName(
                                rawFileName = readyFile.fileName,
                                categoryLabel = selectedCategory.displayName
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayFileName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${readyFile.formattedSize} • ${readyFile.mimeType}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            IconButton(onClick = {
                                activeCameraFile?.delete()
                                activeCameraFile = null
                                viewModel.clearUploadState()
                            }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove selected file",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // On-Device OCR Extraction & Verification Trigger
                        if (ocrResult?.isReviewedByUser == true) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                                        Text("OCR Structured Data Attached", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    }
                                    TextButton(onClick = { showOcrReviewDialog = true }) {
                                        Text("Edit", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        } else {
                            if (isOcrRunning) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = CalmSoftMist.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, CalmPrimaryTeal.copy(alpha = 0.25f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = CalmPrimaryTeal
                                        )
                                        val progressText = ocrProgress?.let { p ->
                                            if (p.totalPages > 1) {
                                                "Scanning page ${p.currentPage} of ${p.totalPages} on device..."
                                            } else {
                                                "Scanning document on device..."
                                            }
                                        } ?: "Preparing on-device OCR..."
                                        Text(
                                            text = progressText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CalmDeepOcean,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(
                                            onClick = {
                                                activeOcrJob?.cancel()
                                                activeOcrJob = null
                                                isOcrRunning = false
                                                ocrProgress = null
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text("Cancel")
                                        }
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        val fileUri = readyFile.uri
                                        if (fileUri == null) {
                                            ocrFeedback = "Unable to access the selected file URI. Please choose the document again." to true
                                            return@OutlinedButton
                                        }
                                        ocrFeedback = null
                                        ocrProgress = null
                                        isOcrRunning = true
                                        activeOcrJob = coroutineScope.launch {
                                            try {
                                                when (
                                                    val outcome = OnDeviceOcrProcessor.extractText(
                                                        context = context,
                                                        uri = fileUri,
                                                        mimeType = readyFile.mimeType,
                                                        onProgress = { progress -> ocrProgress = progress }
                                                    )
                                                ) {
                                                    is OnDeviceOcrOutcome.Success -> {
                                                        val extracted = OcrClinicalExtractionEngine.extractFromText(outcome.text)
                                                        ocrResult = extracted
                                                        showOcrReviewDialog = true
                                                        if (outcome.truncatedByPageCap) {
                                                            ocrFeedback = "Scanned the first ${outcome.pagesProcessed} of ${outcome.totalPages} pages on device." to false
                                                        }
                                                    }

                                                    is OnDeviceOcrOutcome.NoTextFound -> {
                                                        ocrFeedback = "No readable text was detected in this document. You can enter the title and notes manually." to false
                                                    }

                                                    is OnDeviceOcrOutcome.Error -> {
                                                        ocrFeedback = outcome.message to true
                                                    }
                                                }
                                            } catch (_: CancellationException) {
                                                ocrFeedback = "On-device scan cancelled." to false
                                            } finally {
                                                isOcrRunning = false
                                                ocrProgress = null
                                                activeOcrJob = null
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DocumentScanner,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Scan & Extract Text (OCR)")
                                }
                            }

                            ocrFeedback?.let { (message, isError) ->
                                SmaInfoCallout(
                                    text = message,
                                    icon = if (isError) Icons.Default.ErrorOutline else Icons.Default.Info,
                                    containerColor = if (isError) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f) else CalmSoftMist,
                                    contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else CalmDeepOcean
                                )
                            }
                        }
                    }
                }
            }

            // Error Display
            val uploadError = (uploadState as? UploadUiState.UploadError)?.message
            AnimatedVisibility(
                visible = !uploadError.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ClinicalErrorContainer,
                    modifier = Modifier.fillMaxWidth()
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
                            text = uploadError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnClinicalErrorContainer,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Document Title
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Document Title") },
                placeholder = { Text("e.g. Spine X-Ray Summary, Spinraza Prescription") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = CalmBorder,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                singleLine = true
            )

            // Category Selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Document Category",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                DocumentCategory.entries.chunked(2).forEach { rowCategories ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowCategories.forEach { category ->
                            val isSelected = selectedCategory == category
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCategory = category },
                                label = { Text(category.displayName) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }
            }

            // Clinical Notes (Optional)
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Clinical Notes / Instructions (Optional)") },
                placeholder = { Text("Notes from doctor consultation, dosage, or follow-up instructions.") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = CalmBorder,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                maxLines = 3
            )

            // Honest validation & upload notice
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Document is verified against size (max 10MB) and MIME format. While centralized server synchronization is pending, file metadata remains safely managed on your device.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )
                }
            }

            // Upload Submission
            val isUploading = uploadState is UploadUiState.Uploading
            if (isUploading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SmaOutlinedButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )

                SmaPrimaryButton(
                    text = if (isUploading) "Uploading..." else "Upload Record",
                    leadingIcon = if (isUploading) null else Icons.Default.Upload,
                    enabled = readyFile != null && title.isNotBlank() && !isUploading,
                    onClick = {
                        viewModel.submitUpload(
                            title = title,
                            category = selectedCategory,
                            notes = notes.ifBlank { null }
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // OCR Review Dialog
    if (showOcrReviewDialog && ocrResult != null && readyFile != null) {
        OcrDocumentReviewDialog(
            fileName = readyFile.fileName,
            initialResult = ocrResult!!,
            onDismiss = { showOcrReviewDialog = false },
            onConfirm = { confirmed, structuredNotes ->
                ocrResult = confirmed
                if (title.isBlank()) {
                    val datePart = confirmed.documentDate?.takeIf { it.isNotBlank() }
                        ?: SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
                    title = "${confirmed.documentType} – $datePart"
                }
                if (confirmed.documentType == "Laboratory Report") {
                    selectedCategory = DocumentCategory.LAB_REPORTS
                } else if (confirmed.documentType == "Clinical Report") {
                    selectedCategory = DocumentCategory.CLINICAL_REPORTS
                } else {
                    selectedCategory = DocumentCategory.PRESCRIPTIONS
                }
                notes = structuredNotes
                showOcrReviewDialog = false
            }
        )
    }
}

private fun createCameraScanTarget(context: Context): Pair<File, Uri> {
    val scanDir = File(context.cacheDir, "camera_scans").apply { mkdirs() }
    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val file = File(scanDir, "SMA_Scan_$timestamp.jpg")
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    return file to uri
}

private fun decodePreviewBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val maxDim = max(info.size.width, info.size.height)
            if (maxDim > 1280 && maxDim > 0) {
                val scale = 1280f / maxDim.toFloat()
                decoder.setTargetSize(
                    max(1, (info.size.width * scale).roundToInt()),
                    max(1, (info.size.height * scale).roundToInt())
                )
            }
        }
    } catch (_: Throwable) {
        null
    }
}
