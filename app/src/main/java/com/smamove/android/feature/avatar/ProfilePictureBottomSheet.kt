package com.smamove.android.feature.avatar

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaSecondaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.theme.*

/**
 * CalmCare Profile Picture Management Bottom Sheet.
 *
 * Provides:
 * - Image selection via Android Photo Picker / SAF (zero broad storage permission)
 * - Validation for JPG, PNG, WebP formats and 5 MB file size limit
 * - Square avatar preview before saving
 * - Replacing existing avatar
 * - Removing avatar with confirmation
 * - Role-isolated local persistence
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilePictureBottomSheet(
    userId: Int,
    role: String,
    fullName: String,
    viewModel: AvatarViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(userId, role) {
        viewModel.loadSyncStatus(userId, role)
    }

    // Launcher for modern visual media picker / SAF without broad storage permissions
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onImageSelected(context, uri)
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            viewModel.cancelPreview()
            onDismiss()
        },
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
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (val state = uiState) {
                is AvatarUiState.Preview -> {
                    // =========================================================
                    // 1. PREVIEW STATE (Before Confirming Save)
                    // =========================================================
                    Text(
                        text = "Preview Profile Picture",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )

                    Text(
                        text = "Your image has been framed into a 1:1 square avatar. Review below before saving.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    // Large circular preview
                    Box(
                        modifier = Modifier
                            .size(140.dp)
                            .clip(CircleShape)
                            .border(BorderStroke(3.dp, MaterialTheme.colorScheme.primary), CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = state.bitmap.asImageBitmap(),
                            contentDescription = "Cropped avatar preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ) {
                        Text(
                            text = "Size: ${state.sizeKb} KB • Square 1:1 Framing",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    // Action buttons
                    SmaPrimaryButton(
                        text = "Save as Profile Picture",
                        leadingIcon = Icons.Default.Check,
                        onClick = {
                            viewModel.confirmSaveAvatar(userId, role) {
                                Toast.makeText(context, "Profile picture saved.", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }
                        }
                    )

                    SmaSecondaryButton(
                        text = "Choose Different Photo",
                        leadingIcon = Icons.Default.PhotoLibrary,
                        onClick = {
                            imagePickerLauncher.launch("image/*")
                        }
                    )

                    SmaOutlinedButton(
                        text = "Cancel",
                        onClick = {
                            viewModel.cancelPreview()
                        }
                    )
                }

                is AvatarUiState.Saving -> {
                    // =========================================================
                    // 2. SAVING / PROCESSING STATE
                    // =========================================================
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Processing profile picture...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                else -> {
                    // =========================================================
                    // 3. DEFAULT STATE (Choose, Replace, Remove)
                    // =========================================================
                    Text(
                        text = "Profile Picture",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )

                    Text(
                        text = "Personalise your ${role.replaceFirstChar { it.uppercase() }} profile across the care workspace.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    // Current Avatar Preview
                    SmaAvatar(
                        userId = userId,
                        role = role,
                        fullName = fullName,
                        size = 110.dp,
                        showEditBadge = false,
                        avatarVersion = viewModel.avatarVersion.collectAsState().value
                    )

                    // Cloud Synchronization Status Indicator
                    when (syncStatus) {
                        AvatarSyncStatus.SYNCED -> {
                            SmaStatusChip(
                                text = "Synced with Cloud",
                                icon = Icons.Default.CloudDone,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        AvatarSyncStatus.UPLOADING -> {
                            Surface(
                                shape = RoundedCornerShape(100.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Uploading to cloud...",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        AvatarSyncStatus.SAVED_LOCALLY_OFFLINE -> {
                            SmaStatusChip(
                                text = "Saved locally (Offline)",
                                icon = Icons.Default.CloudOff,
                                containerColor = ClinicalWarningContainer,
                                contentColor = OnClinicalWarningContainer
                            )
                        }
                        AvatarSyncStatus.SYNC_PENDING -> {
                            SmaStatusChip(
                                text = "Sync Pending",
                                icon = Icons.Default.Sync,
                                containerColor = ClinicalWarningContainer,
                                contentColor = OnClinicalWarningContainer,
                                onClick = {
                                    viewModel.retryPendingSync(userId, role)
                                }
                            )
                        }
                        AvatarSyncStatus.UPLOAD_FAILED -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SmaStatusChip(
                                    text = "Upload Failed",
                                    icon = Icons.Default.ErrorOutline,
                                    containerColor = ClinicalError.copy(alpha = 0.12f),
                                    contentColor = ClinicalError
                                )
                                TextButton(
                                    onClick = { viewModel.retryPendingSync(userId, role) }
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Retry", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        AvatarSyncStatus.CONFLICT -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ClinicalWarningContainer.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, ClinicalWarning.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = CalmDeepTeal,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "Sync Conflict Detected",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = CalmDeepTeal
                                        )
                                    }
                                    Text(
                                        text = "Another device updated your profile picture. Would you like to keep the cloud version or overwrite it with this device's photo?",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        SmaSecondaryButton(
                                            text = "Keep Cloud",
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                viewModel.resolveConflictKeepCloud(userId, role)
                                            }
                                        )
                                        SmaPrimaryButton(
                                            text = "Overwrite",
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                viewModel.resolveConflictOverwriteCloud(userId, role)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        AvatarSyncStatus.IDLE -> Unit
                    }

                    // Error banner if any
                    if (state is AvatarUiState.Error) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ClinicalError.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = ClinicalError,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ClinicalError
                                )
                            }
                        }
                    }

                    // Explanatory guidance
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Supported formats: JPG, PNG, WebP • Max 5 MB",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Images are automatically framed into a circular avatar and stored securely on this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Choose / Replace Button
                    val hasExistingAvatar = viewModel.hasAvatar(userId, role)
                    SmaPrimaryButton(
                        text = if (hasExistingAvatar) "Change Photo" else "Choose Photo",
                        leadingIcon = Icons.Default.PhotoLibrary,
                        onClick = {
                            viewModel.resetState()
                            imagePickerLauncher.launch("image/*")
                        }
                    )

                    // Remove Button (if avatar exists)
                    if (hasExistingAvatar) {
                        SmaOutlinedButton(
                            text = "Remove Photo",
                            leadingIcon = Icons.Default.Delete,
                            onClick = { showDeleteConfirm = true }
                        )
                    }

                    SmaOutlinedButton(
                        text = "Close",
                        onClick = onDismiss
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    // Confirmation dialog for removing profile picture
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = CalmShapes.Dialog,
            icon = {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = ClinicalError
                )
            },
            title = {
                Text(
                    text = "Remove Profile Picture?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Your profile picture will be removed. Your profile will revert to displaying your initials.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.removeAvatar(userId, role) {
                            Toast.makeText(context, "Profile picture removed.", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = CalmShapes.Control,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ClinicalError,
                        contentColor = Color.White
                    )
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = CalmShapes.Control
                ) {
                    Text("Keep Photo")
                }
            }
        )
    }
}
