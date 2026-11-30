package com.smamove.android.feature.caregiver

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.*

/**
 * Screen enabling authenticated caregiver to validate, review, and accept
 * a patient-issued CareCircle invitation (Workflow B).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaregiverInvitationAcceptScreen(
    onBack: () -> Unit,
    onConnected: () -> Unit,
    viewModel: CareCircleViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val focusManager = LocalFocusManager.current
    var codeInput by remember { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme

    val preview = uiState.invitationPreview

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Link with Patient",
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
            // Header Info with CalmGlassSurface
            CalmGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(colors.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = null,
                            tint = colors.onPrimaryContainer
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Patient Invitation Code",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Enter the 16-character code provided by your patient to link your caregiver account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // Error Display
            if (uiState.error != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Text(
                        text = uiState.error ?: "",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            // Code Input Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardSubtle,
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, CalmBorder)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Invitation Code",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = {
                            codeInput = it.uppercase()
                            viewModel.clearError()
                        },
                        placeholder = { Text("e.g. SMA-A1B2-C3D4-E5F6") },
                        leadingIcon = {
                            Icon(Icons.Default.VpnKey, contentDescription = null, tint = colors.outline)
                        },
                        singleLine = true,
                        enabled = !uiState.isLoading,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                viewModel.validateInvitationCode(codeInput)
                            }
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    SmaPrimaryButton(
                        text = if (uiState.isLoading && preview == null) "Validating..." else "Validate Code",
                        enabled = !uiState.isLoading && codeInput.isNotBlank(),
                        onClick = {
                            focusManager.clearFocus()
                            viewModel.validateInvitationCode(codeInput)
                        }
                    )
                }
            }

            // Validated Preview Card (if successfully validated)
            if (preview != null) {
                if (preview.status == "already_linked") {
                    // Already Linked Resolution Card (Resolves Finding C)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.CardLarge,
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CalmBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            SmaStatusChip(
                                text = "Active Caregiver Connection",
                                icon = Icons.Default.CheckCircle,
                                containerColor = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer
                            )

                            Text(
                                text = "Already Linked to ${preview.patientName}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )

                            Text(
                                text = "You are already an authorized caregiver for ${preview.patientName}. You can view their schedule, exercises, and updates from your Companion Dashboard.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )

                            SmaPrimaryButton(
                                text = "Go to Companion Dashboard",
                                leadingIcon = Icons.Default.Dashboard,
                                onClick = onConnected
                            )
                        }
                    }
                } else if (preview.status == "already_pending") {
                    // Pending Patient Authorization Resolution Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.CardLarge,
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CalmBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            SmaStatusChip(
                                text = "Authorization Pending",
                                icon = Icons.Default.HourglassTop,
                                containerColor = CalmWarningContainer,
                                contentColor = CalmOnWarningContainer
                            )

                            Text(
                                text = "Request Awaiting Patient Approval",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )

                            Text(
                                text = "Your connection request for ${preview.patientName} has already been submitted. Please ask ${preview.patientName} to approve your caregiver request in their CareCircle settings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )

                            SmaPrimaryButton(
                                text = "Return to Dashboard",
                                onClick = onConnected
                            )
                        }
                    }
                } else {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.CardLarge,
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CalmBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SmaStatusChip(
                                    text = "Valid Patient Invitation",
                                    icon = Icons.Default.CheckCircle,
                                    containerColor = colors.primaryContainer,
                                    contentColor = colors.onPrimaryContainer
                                )

                                Text(
                                    text = "Code: ${preview.invitationCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.outline
                                )
                            }

                            // Patient Identity
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .background(colors.primaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = preview.patientName.take(2).uppercase().ifBlank { "PT" },
                                        color = colors.onPrimaryContainer,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Column {
                                    Text(
                                        text = preview.patientName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        text = "Relationship: ${preview.relationshipType}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }

                            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.35f))

                            // Permission Scope
                            Text(
                                text = "Authorized Permissions",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (preview.canViewCarePlan) {
                                    SmaStatusChip(
                                        text = "Daily Care Plan",
                                        icon = Icons.Default.Check,
                                        containerColor = colors.secondaryContainer,
                                        contentColor = colors.onSecondaryContainer
                                    )
                                }
                                if (preview.canReceiveSummaries) {
                                    SmaStatusChip(
                                        text = "Weekly Digest",
                                        icon = Icons.Default.Check,
                                        containerColor = colors.secondaryContainer,
                                        contentColor = colors.onSecondaryContainer
                                    )
                                }
                                if (preview.canEditAssistance) {
                                    SmaStatusChip(
                                        text = "Assist Routines",
                                        icon = Icons.Default.Check,
                                        containerColor = colors.secondaryContainer,
                                        contentColor = colors.onSecondaryContainer
                                    )
                                }
                            }

                            Surface(
                                color = colors.surfaceVariant.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Accepting this invitation immediately links your caregiver account to ${preview.patientName}'s CareCircle.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.outline,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }

                            // Actions: Accept / Decline
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.acceptInvitation(preview.invitationCode) {
                                            onConnected()
                                        }
                                    },
                                    enabled = !uiState.isLoading,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    if (uiState.isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = colors.onPrimary
                                        )
                                    } else {
                                        Text("Accept Invitation")
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        viewModel.declineInvitation(preview.invitationCode) {
                                            viewModel.clearInvitationPreview()
                                        }
                                    },
                                    enabled = !uiState.isLoading,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Decline")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
