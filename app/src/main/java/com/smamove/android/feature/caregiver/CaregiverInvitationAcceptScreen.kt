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
import com.smamove.android.core.network.dto.CaregiverPatientItemData
import com.smamove.android.ui.components.CalmCard
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaInfoCallout
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaSectionHeader
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.*

/**
 * Unified Caregiver Invitation Centre:
 * - Incoming invitations (Accept / Decline)
 * - Link with Patient code-entry & validation preview
 * - Linked patients & pending/revoked request lifecycle (Cancel / Disconnect / Open)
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
    var cancelTarget by remember { mutableStateOf<CaregiverPatientItemData?>(null) }
    val colors = MaterialTheme.colorScheme

    val preview = uiState.invitationPreview

    LaunchedEffect(Unit) {
        viewModel.loadInvitationCentre()
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Invitation Centre",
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
            uiState.successMessage?.let { msg ->
                SmaInfoCallout(
                    title = "Updated",
                    text = msg,
                    icon = Icons.Default.CheckCircle,
                    containerColor = colors.primaryContainer.copy(alpha = 0.7f),
                    contentColor = colors.onPrimaryContainer
                )
            }

            // 1. Incoming Patient Invitations
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmaSectionHeader(
                    title = "Incoming Invitations",
                    subtitle = "Pending invitations sent to your caregiver account"
                )
                IconButton(
                    onClick = { viewModel.loadInvitationCentre() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh invitations",
                        tint = colors.primary
                    )
                }
            }

            when {
                uiState.isLoadingInvitations -> {
                    CalmCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.CardSubtle,
                        containerColor = colors.surface,
                        borderColor = CalmBorder
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            Text(
                                text = "Loading incoming invitations...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
                uiState.invitationsError != null -> {
                    CalmCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.CardSubtle,
                        containerColor = colors.errorContainer.copy(alpha = 0.4f),
                        borderColor = colors.error
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = uiState.invitationsError ?: "Unable to load invitations.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onErrorContainer
                            )
                            SmaOutlinedButton(
                                text = "Retry",
                                leadingIcon = Icons.Default.Refresh,
                                onClick = { viewModel.loadInvitationCentre() }
                            )
                        }
                    }
                }
                uiState.incomingInvitations.isEmpty() -> {
                    CalmCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.CardSubtle,
                        containerColor = colors.surface,
                        borderColor = CalmBorder
                    ) {
                        Text(
                            text = "No pending incoming invitations right now. If a patient gave you a 16-character code, enter it below.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                else -> {
                    uiState.incomingInvitations.forEach { inv ->
                        CalmCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.Card,
                            containerColor = colors.surface,
                            borderColor = CalmBorder
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = inv.patientName.ifBlank { "Patient Invitation" },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.onSurface
                                        )
                                        Text(
                                            text = buildString {
                                                append(inv.relationshipType.ifBlank { "Family Caregiver" })
                                                if (inv.expiresAt.isNotBlank()) {
                                                    append(" • Expires ${inv.expiresAt.take(10)}")
                                                }
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                    SmaStatusChip(
                                        text = inv.status.replaceFirstChar { it.uppercase() },
                                        containerColor = CalmWarningContainer,
                                        contentColor = CalmOnWarningContainer
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    SmaOutlinedButton(
                                        text = "Decline",
                                        enabled = !uiState.isLoading,
                                        onClick = { viewModel.declineInvitation(inv.invitationCode) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    )
                                    SmaPrimaryButton(
                                        text = "Accept",
                                        enabled = !uiState.isLoading,
                                        onClick = {
                                            viewModel.acceptInvitation(inv.invitationCode) {
                                                onConnected()
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Link with Patient (Code Entry)
            SmaSectionHeader(
                title = "Link with Patient",
                subtitle = "Enter a patient-issued invitation code"
            )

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

            // 3. Linked Patients & Request Lifecycle
            SmaSectionHeader(
                title = "Linked Patients (${uiState.caregiverPatients.size})",
                subtitle = "Approved links, pending access requests, and revocation controls"
            )

            SmaInfoCallout(
                title = "Invitation Ownership",
                text = "Patients issue and cancel invitation codes from their CareCircle. Any code-based access request you submit appears below until approved or cancelled.",
                icon = Icons.Default.Info,
                containerColor = colors.surfaceVariant.copy(alpha = 0.55f),
                contentColor = colors.onSurfaceVariant
            )

            if (uiState.caregiverPatients.isEmpty()) {
                CalmCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.CardSubtle,
                    containerColor = colors.surface,
                    borderColor = CalmBorder
                ) {
                    Text(
                        text = "No linked patients yet. Accept an invitation or enter a patient's invitation code above.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                uiState.caregiverPatients.forEach { patient ->
                    val statusColor = when (patient.accessStatus) {
                        "approved" -> colors.primaryContainer to colors.onPrimaryContainer
                        "pending" -> CalmWarningContainer to CalmOnWarningContainer
                        else -> colors.errorContainer to colors.onErrorContainer
                    }
                    CalmCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.Card,
                        containerColor = colors.surface,
                        borderColor = CalmBorder
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = patient.patientName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        text = patient.relationshipType,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                SmaStatusChip(
                                    text = patient.accessStatus.replaceFirstChar { it.uppercase() },
                                    containerColor = statusColor.first,
                                    contentColor = statusColor.second
                                )
                            }

                            if (patient.accessStatus == "approved") {
                                Text(
                                    text = listOfNotNull(
                                        if (patient.canViewCarePlan) "Care Plan" else null,
                                        if (patient.canEditAssistance) "Assist Tasks" else null,
                                        if (patient.canScheduleCareTasks) "Schedule Tasks" else null,
                                        if (patient.canReceiveSummaries) "Summaries" else null
                                    ).joinToString(" • ").ifBlank { "Limited access" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (patient.accessStatus == "approved") {
                                    SmaPrimaryButton(
                                        text = "Open Care Plan",
                                        onClick = {
                                            viewModel.selectPatient(patient)
                                            onConnected()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    )
                                }
                                if (patient.accessStatus == "pending" || patient.accessStatus == "approved") {
                                    SmaOutlinedButton(
                                        text = if (patient.accessStatus == "pending") "Cancel Request" else "Disconnect",
                                        onClick = { cancelTarget = patient },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            cancelTarget?.let { target ->
                AlertDialog(
                    onDismissRequest = { cancelTarget = null },
                    title = {
                        Text(
                            text = if (target.accessStatus == "pending") "Cancel Access Request?" else "Disconnect from ${target.patientName}?",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Text(
                            if (target.accessStatus == "pending") {
                                "This will withdraw your pending caregiver access request for ${target.patientName}."
                            } else {
                                "This will revoke your caregiver link with ${target.patientName}. You will need a new invitation to reconnect."
                            }
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val relId = target.relationshipId
                                cancelTarget = null
                                viewModel.cancelCaregiverRelationship(relId)
                            }
                        ) {
                            Text(if (target.accessStatus == "pending") "Cancel Request" else "Disconnect")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { cancelTarget = null }) {
                            Text("Keep")
                        }
                    }
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
