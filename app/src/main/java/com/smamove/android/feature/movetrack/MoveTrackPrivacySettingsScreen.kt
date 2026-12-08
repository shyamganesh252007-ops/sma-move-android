package com.smamove.android.feature.movetrack

import android.widget.Toast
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaInfoCallout
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.CalmShapes
import com.smamove.android.ui.theme.CalmTheme
import kotlinx.coroutines.flow.MutableStateFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveTrackPrivacySettingsScreen(
    onBack: () -> Unit,
    onOpenHistory: (() -> Unit)? = null,
    viewModel: MoveTrackViewModel? = null
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val calmColors = CalmTheme.colors
    val store = remember(context) { MoveTrackConsentStore(context) }

    var record by remember { mutableStateOf(store.getChoices()) }
    var showWithdrawDialog by remember { mutableStateOf(false) }
    val consentUiState by (viewModel?.consentUiState ?: remember { MutableStateFlow(MoveTrackConsentUiState()) }).collectAsState()

    val isCameraGranted = if (viewModel != null) consentUiState.cameraOptIn else (record?.cameraOptIn == true)
    val isCaregiverSharingGranted = if (viewModel != null) consentUiState.caregiverSharingOptIn else (record?.caregiverSharingOptIn == true)

    LaunchedEffect(Unit) {
        viewModel?.loadLocalConsent()
        viewModel?.syncConsentsFromBackend()
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Privacy Centre",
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
            // Header Card
            CalmGlassSurface(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(colors.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "Privacy by Design • Local-First Storage",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                    }

                    Text(
                        text = "Your journal reflections, care-plan progress, and session settings are saved locally on this device. Designed with principles of digital personal data protection in mind; no telemetry is transmitted without your consent.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                }
            }

            // Active Consents Section
            Text(
                text = "Active MoveTrack Consents",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
                modifier = Modifier.semantics { heading() }
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge,
                color = colors.surface,
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Camera Consent Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(colors.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = null,
                                    tint = colors.primary
                                )
                            }
                            Column {
                                Text(
                                    text = "Camera Vision Tracking",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = if (isCameraGranted) "Active: Consent granted" else "Inactive: Not opted in",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }

                        if (isCameraGranted) {
                            OutlinedButton(
                                onClick = {
                                    store.withdrawCameraConsent()
                                    record = store.getChoices()
                                    viewModel?.setCameraConsent(false)
                                    Toast.makeText(context, "Camera consent revoked.", Toast.LENGTH_SHORT).show()
                                },
                                shape = CalmShapes.Control,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Revoke", color = colors.error, style = MaterialTheme.typography.labelSmall)
                            }
                        } else {
                            SmaStatusChip(
                                text = "Revoked / Off",
                                containerColor = colors.surfaceVariant,
                                contentColor = colors.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))

                    // Caregiver Sharing Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(colors.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Group,
                                    contentDescription = null,
                                    tint = colors.primary
                                )
                            }
                            Column {
                                Text(
                                    text = "Caregiver Data Sharing",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = if (isCaregiverSharingGranted) "Active: Caregiver summaries enabled" else "Disabled",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }

                        if (isCaregiverSharingGranted) {
                            OutlinedButton(
                                onClick = {
                                    store.withdrawCaregiverSharing()
                                    record = store.getChoices()
                                    viewModel?.setCaregiverSharing(false)
                                    Toast.makeText(context, "Caregiver sharing preference revoked.", Toast.LENGTH_SHORT).show()
                                },
                                shape = CalmShapes.Control,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Revoke", color = colors.error, style = MaterialTheme.typography.labelSmall)
                            }
                        } else {
                            SmaStatusChip(
                                text = "Disabled",
                                containerColor = colors.surfaceVariant,
                                contentColor = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Data Retention & Actions
            Text(
                text = "Local Storage & Data Actions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardSubtle,
                color = colors.surface,
                tonalElevation = 1.dp
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (onOpenHistory != null) {
                        Button(
                            onClick = onOpenHistory,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = CalmShapes.Control,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.surfaceVariant,
                                contentColor = colors.onSurfaceVariant
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Download, contentDescription = null, tint = colors.primary)
                                Text("View MoveTrack Session History")
                            }
                        }
                    }

                    Button(
                        onClick = { showWithdrawDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = CalmShapes.Control,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.errorContainer,
                            contentColor = colors.onErrorContainer
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.DeleteOutline, contentDescription = null, tint = colors.error)
                            Text("Withdraw All Consents & Clear Store")
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showWithdrawDialog) {
        AlertDialog(
            onDismissRequest = { showWithdrawDialog = false },
            shape = CalmShapes.Dialog,
            containerColor = colors.surface,
            title = {
                Text(
                    text = "Withdraw All Consent Choices?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "This will reset all MoveTrack camera and caregiver sharing preferences on this device. You will need to review consent again if you wish to participate.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        store.withdrawAllChoices()
                        viewModel?.withdrawAllConsents()
                        record = store.getChoices()
                        showWithdrawDialog = false
                        Toast.makeText(context, "All MoveTrack consents withdrawn.", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = CalmShapes.Control,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.error)
                ) {
                    Text("Confirm Reset")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showWithdrawDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = colors.primary)
                }
            }
        )
    }
}
