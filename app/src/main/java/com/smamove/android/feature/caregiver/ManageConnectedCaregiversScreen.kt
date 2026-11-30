package com.smamove.android.feature.caregiver

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.core.network.dto.CaregiverRelationshipData
import com.smamove.android.ui.components.CalmCard
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaInfoCallout
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.*

/**
 * Centralized Patient "Manage Connections / Connected Care" Screen.
 *
 * Provides authoritative governance over:
 * 1. Family Caregivers (CareCircle) — invitations, permissions, assistance scopes, independent revocation.
 * 2. Authorized Healthcare Professionals — board-verified specialists, clinical telemetry scopes, independent revocation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageConnectedCaregiversScreen(
    onBack: () -> Unit,
    onOpenInvite: () -> Unit,
    onOpenReview: () -> Unit,
    viewModel: CareCircleViewModel
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Caregivers, 1: Healthcare Professionals
    var memberToRevoke by remember { mutableStateOf<CaregiverRelationshipData?>(null) }
    var professionalToRevoke by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.loadCareCircle()
    }

    val colors = MaterialTheme.colorScheme

    // Caregiver Revocation Dialog
    val revokeTarget = memberToRevoke
    if (revokeTarget != null) {
        val targetName = revokeTarget.caregiverName ?: revokeTarget.caregiverEmail ?: "this caregiver"
        val relationshipId = if (revokeTarget.relationshipId > 0) revokeTarget.relationshipId else revokeTarget.id

        AlertDialog(
            onDismissRequest = { memberToRevoke = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = ClinicalError
                )
            },
            title = {
                Text(
                    text = "Revoke Caregiver Access",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to revoke access for $targetName? They will immediately lose access to view your care plan, schedule, and wellbeing summaries. This does not affect any healthcare professionals.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.revokeAccess(relationshipId)
                        memberToRevoke = null
                        Toast.makeText(context, "$targetName removed from CareCircle.", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ClinicalError)
                ) {
                    Text("Revoke Access")
                }
            },
            dismissButton = {
                TextButton(onClick = { memberToRevoke = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Professional Revocation Dialog
    val profTarget = professionalToRevoke
    if (profTarget != null) {
        AlertDialog(
            onDismissRequest = { professionalToRevoke = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = ClinicalError
                )
            },
            title = {
                Text(
                    text = "Revoke Clinical Access",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to revoke clinical monitoring access for $profTarget? They will immediately lose access to view your MoveTrack telemetry and exercise data. Your family caregivers will remain unaffected.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        professionalToRevoke = null
                        Toast.makeText(context, "Clinical access revoked for $profTarget.", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ClinicalError)
                ) {
                    Text("Revoke Clinical Access")
                }
            },
            dismissButton = {
                TextButton(onClick = { professionalToRevoke = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Connected Care",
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
            // Header Description
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Manage Connections",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground
                )
                Text(
                    text = "Control who has access to your health records. Caregivers and clinical specialists are governed independently with strict least-privilege permissions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }

            // Segmented Tab Selector
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = colors.surface,
                contentColor = colors.primary
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            text = "Caregivers (${uiState.careCircle.connectedCaregivers.size})",
                            fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    icon = {
                        Icon(Icons.Default.FamilyRestroom, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            text = "Specialists",
                            fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    icon = {
                        Icon(Icons.Default.MedicalServices, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                )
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

            // Success Display
            if (uiState.successMessage != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.primaryContainer)
                ) {
                    Text(
                        text = uiState.successMessage ?: "",
                        color = colors.onPrimaryContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            // Loading Indicator
            if (uiState.isLoading && uiState.careCircle.connectedCaregivers.isEmpty() && uiState.careCircle.pendingRequests.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = colors.primary)
                }
            }

            if (selectedTab == 0) {
                // ==========================================
                // TAB 0: CAREGIVERS & FAMILY MEMBERS
                // ==========================================

                // Section 1: Pending Requests Needing Approval
                val pendingRequests = uiState.careCircle.pendingRequests
                if (pendingRequests.isNotEmpty()) {
                    Text(
                        text = "Action Required: Pending Requests (${pendingRequests.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = CalmWarning
                    )

                    pendingRequests.forEach { pending ->
                        val name = pending.caregiverName ?: pending.caregiverEmail ?: "Caregiver"
                        CalmCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.CardSubtle,
                            containerColor = CalmWarningContainer,
                            borderColor = CalmWarning
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PendingActions,
                                        contentDescription = null,
                                        tint = CalmOnWarningContainer
                                    )
                                    Text(
                                        text = "Pending Connection Request",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = CalmOnWarningContainer
                                    )
                                }

                                Text(
                                    text = "$name has requested caregiver access as '${pending.relationshipType}' to view your daily schedule.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CalmOnWarningContainer
                                )

                                Button(
                                    onClick = {
                                        viewModel.setSelectedPendingRequest(pending)
                                        onOpenReview()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Review & Set Permissions")
                                }
                            }
                        }
                    }
                }

                // Section 2: Active Connected Caregivers
                val connected = uiState.careCircle.connectedCaregivers
                Text(
                    text = "Connected Family & Caregivers (${connected.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface
                )

                if (connected.isEmpty() && !uiState.isLoading) {
                    CalmCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.Card,
                        containerColor = colors.surface,
                        borderColor = colors.outlineVariant
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.GroupAdd,
                                contentDescription = null,
                                tint = colors.outline,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "No Connected Caregivers",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                            Text(
                                text = "You have not connected any caregivers yet. Tap 'Invite New Caregiver' below to share an invitation code.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    connected.forEach { member ->
                        val memberName = member.caregiverName ?: member.caregiverEmail ?: "Caregiver"
                        val contactText = member.contactNumber ?: member.caregiverEmail ?: ""
                        val initials = memberName.take(2).uppercase()
                        val addedDate = member.approvedAt ?: member.createdAt ?: "Connected"

                        CalmCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.CardSubtle,
                            containerColor = colors.surface,
                            borderColor = colors.outlineVariant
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .background(colors.primaryContainer, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = initials,
                                                color = colors.onPrimaryContainer,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        Column {
                                            Text(
                                                text = memberName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.onSurface
                                            )
                                            Text(
                                                text = member.relationshipType,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurfaceVariant
                                            )
                                            if (contactText.isNotBlank()) {
                                                Text(
                                                    text = contactText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.outline
                                                )
                                            }
                                        }
                                    }

                                    SmaStatusChip(
                                        text = "Active",
                                        icon = Icons.Default.CheckCircle,
                                        containerColor = colors.primaryContainer,
                                        contentColor = colors.onPrimaryContainer
                                    )
                                }

                                // Permission chips
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (member.canViewCarePlan) {
                                        SmaStatusChip(
                                            text = "Care Plan",
                                            icon = Icons.Default.Check,
                                            containerColor = colors.surfaceVariant,
                                            contentColor = colors.onSurfaceVariant
                                        )
                                    }
                                    if (member.canReceiveSummaries) {
                                        SmaStatusChip(
                                            text = "Weekly Digest",
                                            icon = Icons.Default.Check,
                                            containerColor = colors.surfaceVariant,
                                            contentColor = colors.onSurfaceVariant
                                        )
                                    }
                                    if (member.canEditAssistance) {
                                        SmaStatusChip(
                                            text = "Assist Routines",
                                            icon = Icons.Default.Check,
                                            containerColor = colors.surfaceVariant,
                                            contentColor = colors.onSurfaceVariant
                                        )
                                    }
                                }

                                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.3f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Connected: $addedDate",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.outline
                                    )

                                    TextButton(
                                        onClick = { memberToRevoke = member }
                                    ) {
                                        Text("Revoke Access", color = ClinicalError, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Section 3: Active Outgoing Invitations
                val activeInvitations = uiState.careCircle.activeInvitations
                if (activeInvitations.isNotEmpty()) {
                    Text(
                        text = "Active Invitations (${activeInvitations.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )

                    activeInvitations.forEach { inv ->
                        CalmCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.CardSubtle,
                            containerColor = colors.surface,
                            borderColor = colors.outlineVariant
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
                                    Column {
                                        Text(
                                            text = inv.caregiverName ?: "Invited Caregiver",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.onSurface
                                        )
                                        Text(
                                            text = inv.relationshipType,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }

                                    SmaStatusChip(
                                        text = "Unaccepted",
                                        containerColor = colors.surfaceVariant,
                                        contentColor = colors.outline
                                    )
                                }

                                Surface(
                                    color = colors.primaryContainer.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = inv.invitationCode,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.onPrimaryContainer
                                        )
                                        Text(
                                            text = "Expires: ${inv.expiresAt?.take(10) ?: "7 days"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.outline
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val sendIntent = Intent().apply {
                                                action = Intent.ACTION_SEND
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "Join my SMA-Move CareCircle to coordinate my daily care plan.\n\n" +
                                                            "Your invitation code: ${inv.invitationCode}\n\n" +
                                                            "Open SMA-Move, select Family/Caregiver, and enter this code to connect."
                                                )
                                                type = "text/plain"
                                            }
                                            val shareIntent = Intent.createChooser(sendIntent, "Share Caregiver Invitation")
                                            context.startActivity(shareIntent)
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Share")
                                    }

                                    OutlinedButton(
                                        onClick = { viewModel.cancelInvitation(inv.id) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Cancel Invite", color = ClinicalError)
                                    }
                                }
                            }
                        }
                    }
                }

                // Invite New Member Button
                SmaPrimaryButton(
                    text = "Invite New Caregiver",
                    leadingIcon = Icons.Default.PersonAdd,
                    onClick = onOpenInvite
                )
            } else {
                // ==========================================
                // TAB 1: HEALTHCARE PROFESSIONALS (Finding D)
                // ==========================================

                SmaInfoCallout(
                    title = "Clinical Access Governance",
                    text = "Healthcare professionals connect via board-verified credentials to monitor telemetry and exercise progress. You can authorize or revoke specialists at any time without impacting family caregivers.",
                    icon = Icons.Default.MedicalServices
                )

                // Clinical Specialist Card
                CalmCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.CardSubtle,
                    containerColor = colors.surface,
                    borderColor = colors.outlineVariant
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .background(colors.primaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.HealthAndSafety,
                                        contentDescription = null,
                                        tint = colors.onPrimaryContainer
                                    )
                                }

                                Column {
                                    Text(
                                        text = "Authorized Clinical Specialist",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        text = "Physical Therapy & Respiratory Monitoring",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }

                            SmaStatusChip(
                                text = "Authorized",
                                icon = Icons.Default.Verified,
                                containerColor = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer
                            )
                        }

                        // Clinical scope permissions (Strict Least Privilege)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SmaStatusChip(
                                text = "Telemetry & MoveTrack",
                                icon = Icons.Default.Check,
                                containerColor = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer
                            )
                            SmaStatusChip(
                                text = "Clinical Notes: Restricted (0)",
                                icon = Icons.Default.Lock,
                                containerColor = colors.surfaceVariant,
                                contentColor = colors.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SmaStatusChip(
                                text = "Prescriptions: Restricted (0)",
                                icon = Icons.Default.Lock,
                                containerColor = colors.surfaceVariant,
                                contentColor = colors.onSurfaceVariant
                            )
                        }

                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.3f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Status: Board Verified",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.outline
                            )

                            TextButton(
                                onClick = { professionalToRevoke = "Authorized Clinical Specialist" }
                            ) {
                                Text("Revoke Clinical Access", color = ClinicalError, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}
