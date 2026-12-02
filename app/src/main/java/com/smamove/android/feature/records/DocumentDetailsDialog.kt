package com.smamove.android.feature.records

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.smamove.android.core.network.dto.MedicalDocumentDto
import com.smamove.android.ui.animations.SmaMotion
import com.smamove.android.ui.animations.rememberSmaDuration
import com.smamove.android.ui.animations.rememberSmaReducedMotion
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun DocumentDetailsDialog(
    document: MedicalDocumentDto,
    localDocumentEntry: LocalMedicalDocumentEntry? = null,
    onDismiss: () -> Unit,
    onDeleteConfirmed: (documentId: String) -> Unit
) {
    val context = LocalContext.current
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showLocalImageViewer by remember { mutableStateOf(false) }

    val isReducedMotion = rememberSmaReducedMotion()
    var isVisible by remember { mutableStateOf(isReducedMotion) }
    LaunchedEffect(Unit) {
        if (!isReducedMotion) {
            isVisible = true
        }
    }

    val animDuration = rememberSmaDuration(SmaMotion.STANDARD)
    val scale by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0.94f,
        animationSpec = tween(
            durationMillis = animDuration,
            easing = SmaMotion.ENTRANCE_EASING
        ),
        label = "dialogScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(
            durationMillis = animDuration,
            easing = SmaMotion.ENTRANCE_EASING
        ),
        label = "dialogAlpha"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .padding(vertical = 24.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                },
            shape = RoundedCornerShape(24.dp),
            color = WarmStoneBackground,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(SagePrimaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = SagePrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    SmaStatusChip(
                        text = document.resolvedCategory.displayName,
                        icon = Icons.Default.Folder,
                        containerColor = OliveSecondaryContainer,
                        contentColor = OnOliveSecondaryContainer
                    )
                }

                // Title & File Info
                val friendlyFileName = DocumentNameFormatter.formatDisplayName(
                    rawFileName = document.fileName,
                    categoryLabel = document.resolvedCategory.displayName,
                    dateHint = document.documentDate ?: document.uploadedAt
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = document.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = OnWarmStone
                    )
                    Text(
                        text = "$friendlyFileName • ${document.formattedSize}",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnWarmStoneVariant
                    )
                }

                HorizontalDivider(color = OutlineVariantColor.copy(alpha = 0.25f))

                // Metadata Details
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (DocumentNameFormatter.isHashLike(document.fileName)) {
                        DetailRow(label = "Original File ID", value = document.fileName)
                    }
                    DetailRow(label = "Upload Date", value = document.uploadedAt)
                    if (!document.documentDate.isNullOrBlank()) {
                        DetailRow(label = "Clinical Date", value = document.documentDate)
                    }
                    DetailRow(label = "Format", value = document.mimeType)
                    val ocrDisplay = when (document.ocrStatus) {
                        "reviewed" -> "Reviewed & Verified by Patient (On-Device OCR)"
                        "extracted" -> "Extracted (On-Device Engine)"
                        else -> "Available (On-Device Privacy Engine)"
                    }
                    DetailRow(
                        label = "OCR Extraction",
                        value = ocrDisplay
                    )
                    DetailRow(
                        label = "Document Storage",
                        value = if (localDocumentEntry != null) {
                            "Saved locally on this device only (not cloud-backed)"
                        } else {
                            "Metadata on care server (original file not stored on this device)"
                        }
                    )
                }

                // Notes
                if (!document.notes.isNullOrBlank()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceContainerLow)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Clinical Notes",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = OnWarmStone
                            )
                            Text(
                                text = document.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = OnWarmStoneVariant
                            )
                        }
                    }
                }

                // Privacy & Medical Disclaimer Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceContainerLow)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = SagePrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Medical documents are protected under Indian DPDP Act guidelines. Accessible only by you and explicitly authorized clinicians.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnWarmStoneVariant
                        )
                    }
                }

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showDeleteConfirmDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ClinicalErrorContainer.copy(alpha = 0.4f),
                            contentColor = ClinicalError
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Delete", fontWeight = FontWeight.SemiBold)
                    }

                    SmaPrimaryButton(
                        text = if (localDocumentEntry != null) "View Local File" else "Open File",
                        leadingIcon = Icons.Default.Visibility,
                        onClick = {
                            if (localDocumentEntry != null) {
                                val localFile = File(localDocumentEntry.localFilePath)
                                if (!localFile.exists() || localFile.length() <= 0L) {
                                    Toast.makeText(
                                        context,
                                        "The locally saved file is missing or unreadable.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } else if (localDocumentEntry.mimeType.startsWith("image/", ignoreCase = true)) {
                                    showLocalImageViewer = true
                                } else {
                                    try {
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            localFile
                                        )
                                        val intent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(uri, localDocumentEntry.mimeType)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "No app found to open this local document.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            } else if (!document.downloadUrl.isNullOrBlank()) {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(document.downloadUrl))
                                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                try {
                                    context.startActivity(intent)
                                } catch (_: Exception) {
                                    Toast.makeText(context, "No app found to open this document.", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(
                                    context,
                                    "Original file is not stored on this device or cloud server.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                SmaOutlinedButton(
                    text = "Close",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    // Confirmation Alert before deletion
    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = {
                Text("Delete Medical Record?")
            },
            text = {
                Text(
                    "Are you sure you want to permanently delete \"${document.title}\"? " +
                    "This action cannot be undone and will delete the record from the care server."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onDeleteConfirmed(document.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ClinicalError,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
    if (showLocalImageViewer && localDocumentEntry != null) {
        LocalScannedImageViewerDialog(
            title = document.title,
            filePath = localDocumentEntry.localFilePath,
            onDismiss = { showLocalImageViewer = false }
        )
    }
}

@Composable
private fun LocalScannedImageViewerDialog(
    title: String,
    filePath: String,
    onDismiss: () -> Unit
) {
    var bitmap by remember(filePath) { mutableStateOf<Bitmap?>(null) }
    var loadError by remember(filePath) { mutableStateOf<String?>(null) }
    var isLoading by remember(filePath) { mutableStateOf(true) }

    LaunchedEffect(filePath) {
        isLoading = true
        loadError = null
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(filePath)
                if (!file.exists() || file.length() <= 0L) {
                    throw IllegalStateException("Local file is missing.")
                }
                val source = ImageDecoder.createSource(file)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val maxDim = max(info.size.width, info.size.height)
                    if (maxDim > 2048 && maxDim > 0) {
                        val scale = 2048f / maxDim.toFloat()
                        decoder.setTargetSize(
                            max(1, (info.size.width * scale).roundToInt()),
                            max(1, (info.size.height * scale).roundToInt())
                        )
                    }
                }
            }
        }
        loaded.onSuccess { bmp ->
            bitmap = bmp
        }.onFailure { err ->
            loadError = err.localizedMessage ?: "Unable to display local image."
        }
        isLoading = false
    }

    DisposableEffect(filePath) {
        onDispose {
            bitmap?.recycle()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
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
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "Saved locally on this device only",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close viewer")
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isLoading -> CircularProgressIndicator()
                        loadError != null -> Text(
                            text = loadError!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        bitmap != null && !bitmap!!.isRecycled -> Image(
                            bitmap = bitmap!!.asImageBitmap(),
                            contentDescription = "Original scanned document",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = OnWarmStoneVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = OnWarmStone,
            modifier = Modifier.weight(2f)
        )
    }
}
