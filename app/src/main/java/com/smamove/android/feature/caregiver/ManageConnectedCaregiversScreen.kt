package com.smamove.android.feature.caregiver

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.core.network.dto.CaregiverRelationshipData
import com.smamove.android.core.network.dto.ProfessionalAccessItemData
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
 * Centralized Patient "Manage Connections / Connected Care" Screen.
 *
 * Provides authoritative governance over:
 * 1. Family Caregivers (CareCircle) — invitations, permissions, assistance scopes, independent revocation.
 * 2. Authorized Healthcare Professionals — board-verified specialists, clinical telemetry scopes, independent revocation.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    var professionalToRevoke by remember { mutableStateOf<ProfessionalAccessItemData?>(null) }
    var showAuthorizeDialog by remember { mutableStateOf(false) }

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
        val profName = profTarget.professionalName ?: "this specialist"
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
                    text = "Are you sure you want to revoke clinical monitoring access for $profName? They will immediately lose access to view your MoveTrack telemetry and clinical data. Your family caregivers will remain unaffected.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.revokeProfessional(profTarget.professionalUserId)
                        professionalToRevoke = null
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

    // Identity-Aware Find Healthcare Professional Dialog
    if (showAuthorizeDialog) {
        var searchQuery by remember { mutableStateOf("") }
        var selectedProf by remember { mutableStateOf<com.smamove.android.core.network.dto.DirectoryProfessionalItem?>(null) }
        var isSubmitting by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            viewModel.searchProfessionals("")
        }

        AlertDialog(
            onDismissRequest = { showAuthorizeDialog = false },
            icon = {
                Icon(Icons.Default.PersonSearch, contentDescription = null, tint = colors.primary)
            },
            title = {
                Text("Find Healthcare Professional", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Search by name, registration number, HPR/NMR ID, or specialty. Only verified practitioners can accept clinical connections.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            viewModel.searchProfessionals(it)
                        },
                        label = { Text("Search directory") },
                        placeholder = { Text("Name, reg. number, or specialty") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    if (uiState.isSearchingProfessionals) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        }
                    } else if (uiState.directoryProfessionals.isEmpty()) {
                        Text(
                            text = "No matching healthcare professionals found.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.directoryProfessionals.forEach { prof ->
                                val isSelected = selectedProf?.professionalUserId == prof.professionalUserId
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { selectedProf = prof },
                                    shape = CalmShapes.CardSubtle,
                                    color = if (isSelected) colors.primaryContainer else colors.surfaceVariant.copy(alpha = 0.5f),
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) colors.primary else colors.outlineVariant
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = prof.fullName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.onSurface,
                                                modifier = Modifier.weight(1f).padding(end = 6.dp)
                                            )
                                            SmaStatusChip(
                                                text = if (prof.isVerified) "Verified" else "Pending Verification",
                                                icon = if (prof.isVerified) Icons.Default.Verified else Icons.Default.HourglassEmpty,
                                                containerColor = if (prof.isVerified) ClinicalSuccessContainer else CalmWarningContainer,
                                                contentColor = if (prof.isVerified) OnClinicalSuccessContainer else CalmOnWarningContainer
                                            )
                                        }
                                        val meta = listOfNotNull(
                                            prof.specialty?.takeIf { it.isNotBlank() },
                                            prof.institutionName?.takeIf { it.isNotBlank() }
                                        ).joinToString(" • ")
                                        if (meta.isNotBlank()) {
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurfaceVariant
                                            )
                                        }
                                        if (!prof.registrationNumber.isNullOrBlank()) {
                                            Text(
                                                text = "Reg: ${prof.registrationNumber}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.outline
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = selectedProf
                        if (target != null) {
                            isSubmitting = true
                            viewModel.requestProfessionalConnection(
                                professionalUserId = target.professionalUserId,
                                onComplete = {
                                    isSubmitting = false
                                    showAuthorizeDialog = false
                                }
                            )
                        }
                    },
                    enabled = selectedProf != null && !isSubmitting
                ) {
                    Text(if (isSubmitting) "Sending..." else "Send Request")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAuthorizeDialog = false }) {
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
                            text = "Specialists (${uiState.careCircle.connectedProfessionals.size})",
                            fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    },
                    icon = {
                        Icon(Icons.Default.MedicalServices, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = {
                        val reqCount = uiState.careCircle.pendingRequests.size + uiState.careCircle.pendingProfessionals.size + uiState.careCircle.activeInvitations.size
                        Text(
                            text = if (reqCount > 0) "Requests ($reqCount)" else "Requests",
                            fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    },
                    icon = {
                        Icon(Icons.Default.PendingActions, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                )
            }

            // Refresh Warning (Non-destructive)
            if (uiState.refreshWarning != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.CardSubtle,
                    color = CalmWarningContainer,
                    border = BorderStroke(1.dp, CalmWarning)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SyncProblem,
                            contentDescription = null,
                            tint = CalmOnWarningContainer
                        )
                        Text(
                            text = uiState.refreshWarning ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = CalmOnWarningContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.loadCareCircle(forceRefresh = true) }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Retry", tint = CalmOnWarningContainer)
                        }
                    }
                }
            }

            // Error Display
            if (uiState.error != null) {
                val hasExisting = uiState.careCircle.connectedCaregivers.isNotEmpty() ||
                        uiState.careCircle.activeInvitations.isNotEmpty() ||
                        uiState.careCircle.connectedProfessionals.isNotEmpty()
                if (!hasExisting) {
                    CalmCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.Card,
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                        borderColor = MaterialTheme.colorScheme.error
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "Unable to Load Connected Care",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                            Text(
                                text = uiState.error ?: "Unable to connect to care server.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            SmaOutlinedButton(
                                text = "Retry Connection",
                                leadingIcon = Icons.Default.Refresh,
                                onClick = { viewModel.loadCareCircle(forceRefresh = true) }
                            )
                        }
                    }
                } else {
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
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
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

                                // Responsive Permission chips (FlowRow ensures no squeezed text)
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                    if (member.canScheduleCareTasks) {
                                        SmaStatusChip(
                                            text = "Schedule Care Tasks",
                                            icon = Icons.Default.EventRepeat,
                                            containerColor = colors.primaryContainer,
                                            contentColor = colors.onPrimaryContainer
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = "Allow Scheduling Care Tasks",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.onSurface
                                        )
                                        Text(
                                            text = "Lets this caregiver add or update tasks in your Care Plan.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = member.canScheduleCareTasks,
                                        onCheckedChange = { granted ->
                                            viewModel.updateCaregiverPermissions(
                                                relationshipId = member.relationshipId,
                                                canScheduleCareTasks = granted
                                            ) { _, msg ->
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Receive Progress & MoveTrack Summaries",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.onSurface
                                        )
                                        Text(
                                            text = "Lets this caregiver view completed MoveTrack & daily summary updates.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = member.canReceiveSummaries,
                                        onCheckedChange = { granted ->
                                            viewModel.updateCaregiverPermissions(
                                                relationshipId = member.relationshipId,
                                                canReceiveSummaries = granted
                                            ) { _, msg ->
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Assist with Appointments",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.onSurface
                                        )
                                        Text(
                                            text = "Lets this caregiver view scheduled appointments & reminders.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = member.canAssistAppointments,
                                        onCheckedChange = { granted ->
                                            viewModel.updateCaregiverPermissions(
                                                relationshipId = member.relationshipId,
                                                canAssistAppointments = granted
                                            ) { _, msg ->
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "View Health Observations",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.onSurface
                                        )
                                        Text(
                                            text = "Lets this caregiver view non-diagnostic wellbeing observations.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = member.canViewHealthObservations,
                                        onCheckedChange = { granted ->
                                            viewModel.updateCaregiverPermissions(
                                                relationshipId = member.relationshipId,
                                                canViewHealthObservations = granted
                                            ) { _, msg ->
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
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
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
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
                                        text = "Pending Acceptance",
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
            } else if (selectedTab == 1) {
                // ==========================================
                // TAB 1: HEALTHCARE PROFESSIONALS (Specialists)
                // ==========================================

                SmaInfoCallout(
                    title = "Clinical Access Governance",
                    text = "Healthcare professionals connect via board-verified credentials to monitor telemetry and exercise progress. You can authorize or revoke specialists at any time without impacting family caregivers.",
                    icon = Icons.Default.MedicalServices
                )

                // Patient-controlled Clinical Sharing Consent (DPDP Act 2023)
                CalmCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.CardSubtle,
                    containerColor = colors.surface,
                    borderColor = if (uiState.clinicalSharingGranted) colors.primary else CalmWarning
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Clinical Information Sharing Consent",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                            Text(
                                text = if (uiState.clinicalSharingGranted) {
                                    "Granted: Approved specialists can view permitted Care Plan and MoveTrack summaries."
                                } else {
                                    "Not Granted: Specialists cannot open your Clinical Workspace until you enable this consent."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.clinicalSharingGranted,
                            enabled = !uiState.isUpdatingConsent,
                            onCheckedChange = { granted ->
                                viewModel.setClinicalSharingConsent(granted)
                            }
                        )
                    }
                }

                val specialists = uiState.careCircle.connectedProfessionals
                val pendingSpecialists = uiState.careCircle.pendingProfessionals

                if (pendingSpecialists.isNotEmpty()) {
                    Text(
                        text = "Pending Specialist Requests (${pendingSpecialists.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    pendingSpecialists.forEach { pendingProf ->
                        CalmCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.CardSubtle,
                            containerColor = colors.surface,
                            borderColor = CalmWarning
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
                                            text = pendingProf.professionalName ?: "Healthcare Professional",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.onSurface
                                        )
                                        val meta = listOfNotNull(
                                            pendingProf.specialty?.takeIf { it.isNotBlank() },
                                            pendingProf.institutionName?.takeIf { it.isNotBlank() }
                                        ).joinToString(" • ")
                                        if (meta.isNotBlank()) {
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurfaceVariant
                                            )
                                        }
                                    }
                                    SmaStatusChip(
                                        text = "Pending Approval",
                                        containerColor = CalmWarningContainer,
                                        contentColor = CalmOnWarningContainer
                                    )
                                }
                                Text(
                                    text = "Requested Scope: ${pendingProf.clinicalScope.ifBlank { "Clinical Monitoring" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                                SmaOutlinedButton(
                                    text = "Cancel Request",
                                    onClick = { viewModel.revokeProfessional(pendingProf.professionalUserId) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }

                if (specialists.isEmpty()) {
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
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.HealthAndSafety,
                                contentDescription = null,
                                tint = colors.outline,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "No Clinical Specialists Connected",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Verified clinicians must register and be board-verified by an administrator before requesting access to your telemetry. You can also explicitly authorize a verified practitioner below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )

                            SmaPrimaryButton(
                                text = "Authorize Verified Specialist",
                                leadingIcon = Icons.Default.AddModerator,
                                onClick = { showAuthorizeDialog = true }
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Authorized Clinical Specialists (${specialists.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )

                    specialists.forEach { prof ->
                        val profName = prof.professionalName ?: "Healthcare Professional"
                        val regText = if (!prof.registrationNumber.isNullOrBlank()) {
                            "${prof.councilJurisdiction ?: "Medical Council"}: ${prof.registrationNumber}"
                        } else {
                            prof.hospitalAffiliation ?: "Board Verified Specialist"
                        }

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
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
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
                                                text = profName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.onSurface
                                            )
                                            Text(
                                                text = prof.clinicalScope,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurfaceVariant
                                            )
                                            Text(
                                                text = regText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.outline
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

                                // Clinical scope permissions (Strict Least Privilege via FlowRow)
                                val consentActive = uiState.clinicalSharingGranted || prof.clinicalConsentGranted
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SmaStatusChip(
                                        text = if (consentActive) "Clinical Consent: Granted" else "Clinical Consent: Not Granted",
                                        icon = if (consentActive) Icons.Default.Check else Icons.Default.Lock,
                                        containerColor = if (consentActive) colors.primaryContainer else CalmWarningContainer,
                                        contentColor = if (consentActive) colors.onPrimaryContainer else CalmOnWarningContainer
                                    )
                                    val moveTrackAllowed = consentActive && prof.movetrackAccess
                                    SmaStatusChip(
                                        text = if (moveTrackAllowed) "MoveTrack Telemetry: Granted" else "MoveTrack Telemetry: Restricted",
                                        icon = if (moveTrackAllowed) Icons.Default.Check else Icons.Default.Lock,
                                        containerColor = if (moveTrackAllowed) colors.primaryContainer else colors.surfaceVariant,
                                        contentColor = if (moveTrackAllowed) colors.onPrimaryContainer else colors.onSurfaceVariant
                                    )
                                    val notesAllowed = consentActive && prof.clinicalNotesAccess
                                    SmaStatusChip(
                                        text = if (notesAllowed) "Clinical Notes: Granted" else "Clinical Notes: Restricted",
                                        icon = if (notesAllowed) Icons.Default.Check else Icons.Default.Lock,
                                        containerColor = if (notesAllowed) colors.primaryContainer else colors.surfaceVariant,
                                        contentColor = if (notesAllowed) colors.onPrimaryContainer else colors.onSurfaceVariant
                                    )
                                    val carePlanManageAllowed = consentActive && prof.carePlanManageAccess
                                    SmaStatusChip(
                                        text = when {
                                            carePlanManageAllowed -> "Care Plan: Manage"
                                            consentActive -> "Care Plan: Read Only"
                                            else -> "Care Plan: Restricted"
                                        },
                                        icon = if (carePlanManageAllowed) Icons.Default.Check else Icons.Default.Lock,
                                        containerColor = if (carePlanManageAllowed) colors.primaryContainer else colors.surfaceVariant,
                                        contentColor = if (carePlanManageAllowed) colors.onPrimaryContainer else colors.onSurfaceVariant
                                    )
                                }

                                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.3f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Authorized: ${prof.authorizedAt?.take(10) ?: "Active"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.outline
                                    )

                                    TextButton(
                                        onClick = { professionalToRevoke = prof }
                                    ) {
                                        Text("Revoke Clinical Access", color = ClinicalError, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }

                    SmaPrimaryButton(
                        text = "Find Healthcare Professional",
                        leadingIcon = Icons.Default.PersonSearch,
                        onClick = { showAuthorizeDialog = true }
                    )
                }
            } else {
                // ==========================================
                // TAB 2: CONNECTION REQUESTS & INVITATION HISTORY
                // ==========================================
                val pendingCaregivers = uiState.careCircle.pendingRequests
                val pendingProfs = uiState.careCircle.pendingProfessionals
                val history = uiState.careCircle.invitationHistory

                if (pendingCaregivers.isEmpty() && pendingProfs.isEmpty() && history.isEmpty()) {
                    CalmGlassSurface(modifier = Modifier.fillMaxWidth(), shape = CalmShapes.Card) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Inbox, contentDescription = null, tint = colors.primary, modifier = Modifier.size(36.dp))
                            Text("No Connection Requests", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Outgoing caregiver invitations, incoming caregiver requests, and pending specialist requests appear here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    if (pendingCaregivers.isNotEmpty()) {
                        SmaSectionHeader(title = "Incoming Caregiver Requests", subtitle = "Requires your explicit approval")
                        pendingCaregivers.forEach { req ->
                            CalmCard(modifier = Modifier.fillMaxWidth(), shape = CalmShapes.CardSubtle) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(req.caregiverName ?: "Caregiver", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(req.relationshipType, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                    }
                                    SmaOutlinedButton(
                                        text = "Review",
                                        onClick = {
                                            viewModel.setSelectedPendingRequest(req)
                                            onOpenReview()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (pendingProfs.isNotEmpty()) {
                        SmaSectionHeader(title = "Pending Specialist Requests", subtitle = "Awaiting practitioner acceptance")
                        pendingProfs.forEach { prof ->
                            CalmCard(modifier = Modifier.fillMaxWidth(), shape = CalmShapes.CardSubtle) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(prof.professionalName ?: "Healthcare Professional", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(prof.specialty ?: prof.clinicalScope, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                    }
                                    SmaStatusChip(
                                        text = "Pending",
                                        icon = Icons.Default.HourglassEmpty,
                                        containerColor = CalmWarningContainer,
                                        contentColor = CalmOnWarningContainer
                                    )
                                }
                            }
                        }
                    }

                    if (history.isNotEmpty()) {
                        SmaSectionHeader(title = "Caregiver Invitations", subtitle = "Persistent invitation lifecycle")
                        history.forEach { inv ->
                            val statusLower = inv.status.lowercase()
                            val (badgeColor, badgeTextColor) = when (statusLower) {
                                "accepted" -> ClinicalSuccessContainer to OnClinicalSuccessContainer
                                "active" -> colors.primaryContainer to colors.onPrimaryContainer
                                "declined", "cancelled" -> ClinicalErrorContainer to OnClinicalErrorContainer
                                else -> CalmWarningContainer to CalmOnWarningContainer
                            }
                            CalmCard(modifier = Modifier.fillMaxWidth(), shape = CalmShapes.CardSubtle) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = inv.caregiverName?.takeIf { it.isNotBlank() } ?: (inv.caregiverContact ?: "Caregiver Invitation"),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = inv.caregiverContact ?: inv.relationshipType,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurfaceVariant
                                            )
                                        }
                                        SmaStatusChip(
                                            text = statusLower.replaceFirstChar { it.uppercase() },
                                            containerColor = badgeColor,
                                            contentColor = badgeTextColor
                                        )
                                    }
                                    if (statusLower == "active") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Expires: ${inv.expiresAt?.take(10) ?: "Soon"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.outline
                                            )
                                            TextButton(onClick = { viewModel.cancelInvitation(inv.id) }) {
                                                Text("Cancel Invitation", color = ClinicalError)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}
