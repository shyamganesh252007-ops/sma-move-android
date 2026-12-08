package com.smamove.android.feature.professional

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smamove.android.core.network.dto.AuthorizedPatientItem
import com.smamove.android.core.network.dto.PendingProfessionalRequestItem
import com.smamove.android.core.security.EncryptedTokenStorage
import com.smamove.android.feature.avatar.AvatarViewModel
import com.smamove.android.feature.avatar.AvatarViewModelFactory
import com.smamove.android.feature.avatar.ProfilePictureBottomSheet
import com.smamove.android.feature.avatar.ProfilePictureStorage
import com.smamove.android.feature.avatar.SmaAvatar
import com.smamove.android.ui.components.*
import com.smamove.android.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfessionalProfileScreen(
    onSignOut: () -> Unit,
    onBack: () -> Unit,
    viewModel: ProfessionalViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    val context = LocalContext.current
    val tokenStorage = remember(context) { EncryptedTokenStorage(context.applicationContext) }
    val profId = remember { tokenStorage.getUserId() ?: 0 }
    val avatarStorage = remember(context) { ProfilePictureStorage.create(context) }
    val avatarViewModel: AvatarViewModel = viewModel(
        factory = AvatarViewModelFactory(avatarStorage)
    )
    val avatarVersion by avatarViewModel.avatarVersion.collectAsState()
    var showProfilePictureSheet by remember { mutableStateOf(false) }
    var acceptConfirmRequest by remember { mutableStateOf<PendingProfessionalRequestItem?>(null) }

    LaunchedEffect(profId) {
        viewModel.loadData()
        if (profId > 0) {
            avatarViewModel.syncFromCloud(profId, "professional")
        }
    }

    val initials = remember(uiState.userFullName) {
        val name = uiState.userFullName ?: ""
        val parts = name.trim().split(" ").filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.isNotEmpty() -> "${parts[0].first().uppercaseChar()}"
            else -> "MD"
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SmaTopAppBar(
                title = "Practitioner Workspace",
                onBack = onBack
            )
        },
        bottomBar = {
            SmaRoleBottomNavigationBar(
                currentDestination = "workspace",
                destinations = listOf(
                    Triple("workspace", Icons.Default.Badge, "Workspace"),
                    Triple("signout", Icons.AutoMirrored.Filled.Logout, "Sign Out")
                ),
                onNavigate = { dest ->
                    when (dest) {
                        "workspace" -> Unit
                        "signout" -> onSignOut()
                    }
                }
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
            if (uiState.isDemoAccount) {
                SmaInfoCallout(
                    title = "DEMO ACCOUNT — Sandbox Mode",
                    text = "Local presentation profile only. Not a legally verified medical practitioner. Displays synthetic sample patient records only.",
                    icon = Icons.Default.Science,
                    containerColor = CalmWarningContainer,
                    contentColor = CalmOnWarningContainer
                )
            }

            // Stage 1 (0ms): Clinician Profile Header Card
            SmaAnimatedCard(
                delayMillis = 0,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (uiState.isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                uiState.error?.let { errMsg ->
                    SmaInfoCallout(
                        title = "Unable to Sync Practitioner Workspace",
                        text = errMsg,
                        icon = Icons.Default.ErrorOutline,
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                    SmaOutlinedButton(
                        text = "Retry",
                        onClick = { viewModel.loadData() }
                    )
                }
                CalmGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.Card
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Centered Large Circular Avatar with Camera Edit Badge
                        SmaAvatar(
                            userId = profId,
                            role = "professional",
                            fullName = uiState.userFullName ?: "Healthcare Professional",
                            size = 100.dp,
                            showEditBadge = true,
                            avatarVersion = avatarVersion,
                            onClick = { showProfilePictureSheet = true }
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = uiState.userFullName ?: "Healthcare Professional",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            val category = uiState.professionCategory
                            val categoryLabel: String = when (category) {
                                "modern_medicine_doctor" -> "Doctor (Modern Medicine)"
                                "physiotherapist" -> "Physiotherapist"
                                "nurse" -> "Registered Nurse"
                                "allied_health_professional" -> "Allied Health Professional"
                                "occupational_therapist" -> "Occupational Therapist"
                                "other" -> "Healthcare Specialist (Other)"
                                null -> "Profession not selected"
                                else -> category
                            }

                            Text(
                                text = categoryLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (uiState.professionCategory == null) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary
                            )

                            if (!uiState.specialty.isNullOrBlank()) {
                                Text(
                                    text = uiState.specialty ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            val metaParts = listOfNotNull(
                                uiState.registrationNumber?.let { "Reg: $it" },
                                uiState.councilName,
                                uiState.institutionName
                            ).joinToString(" • ")

                            if (metaParts.isNotBlank()) {
                                Text(
                                    text = metaParts,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (!uiState.qualification.isNullOrBlank()) {
                                Text(
                                    text = uiState.qualification ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            val registryIds = listOfNotNull(
                                uiState.nmrId?.let { "NMR ID: $it" },
                                uiState.hprId?.let { "HPR ID: $it" }
                            ).joinToString(" • ")

                            if (registryIds.isNotBlank()) {
                                Text(
                                    text = registryIds,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (uiState.isDemoAccount) {
                                SmaStatusChip(
                                    text = "DEMO ACCOUNT",
                                    icon = Icons.Default.Science,
                                    containerColor = CalmWarningContainer,
                                    contentColor = CalmOnWarningContainer
                                )
                            } else if (uiState.isVerified) {
                                SmaStatusChip(
                                    text = "Verified Specialist",
                                    icon = Icons.Default.Verified,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            } else {
                                SmaStatusChip(
                                    text = when (uiState.verificationStatus) {
                                        "pending" -> "Verification Pending"
                                        "pending_documents" -> "Documents Pending"
                                        "rejected" -> "Verification Declined"
                                        "additional_info_required" -> "Action Required"
                                        "suspended" -> "Access Suspended"
                                        else -> "Unverified"
                                    },
                                    icon = Icons.Default.HourglassTop,
                                    containerColor = CalmWarningContainer,
                                    contentColor = CalmOnWarningContainer
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { showProfilePictureSheet = true },
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = CalmShapes.Control,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Edit Profile Picture",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Stage 2 (70ms): Clinical Restrictions & Patients Roster
            SmaAnimatedCard(
                delayMillis = 70,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Unverified Restriction Banner
                    if (!uiState.isVerified) {
                        SmaInfoCallout(
                            title = "Clinical Telemetry Restricted",
                            text = "Credential verification is currently pending administrative board review. Patient clinical telemetry, MoveTrack recordings, and exercise prescriptions are locked until credentials are confirmed.",
                            icon = Icons.Default.Lock,
                            containerColor = CalmWarningContainer,
                            contentColor = CalmOnWarningContainer
                        )
                    }

                    // Assigned Patients Roster Section Header
                    SmaSectionHeader(
                        title = "Assigned Patient Roster (${uiState.authorizedPatients.size} Active)",
                        actionText = "Refresh",
                        onActionClick = { viewModel.loadData(showLoadingIndicator = false) }
                    )

                    // Authorized Patients Roster (with explicit error vs true empty state)
                    if (uiState.patientsError != null) {
                        SmaInfoCallout(
                            title = "Unable to Load Assigned Patients",
                            text = uiState.patientsError ?: "Unable to retrieve assigned patients.",
                            icon = Icons.Default.ErrorOutline,
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                        SmaOutlinedButton(
                            text = "Retry Loading Patients",
                            onClick = { viewModel.loadPatients() }
                        )
                    } else if (uiState.authorizedPatients.isEmpty()) {
                        // Honest empty state
                        CalmCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.Card,
                            containerColor = MaterialTheme.colorScheme.surface,
                            borderColor = MaterialTheme.colorScheme.outlineVariant
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PeopleOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "No Patients Assigned",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (uiState.isVerified) {
                                        "Once patients grant clinical access to your verified account, their monitoring records and telemetry will appear here."
                                    } else {
                                        "Patient records are unavailable while credential verification is pending."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    } else {
                        // List of real authorized patients
                        uiState.authorizedPatients.forEach { patient ->
                            AuthorizedPatientCard(
                                patient = patient,
                                isSelected = uiState.selectedPatient?.patientUserId == patient.patientUserId,
                                onOpenWorkspace = { viewModel.openPatientWorkspace(patient) }
                            )
                        }
                    }

                    // Selected Authorized Patient Clinical Workspace
                    uiState.selectedPatient?.let { selected ->
                        AuthorizedPatientClinicalWorkspace(
                            patient = selected,
                            clinicalData = uiState.selectedPatientClinicalData,
                            isLoading = uiState.isLoadingClinicalData,
                            error = uiState.clinicalDataError,
                            isDemoAccount = uiState.isDemoAccount,
                            recommendations = uiState.patientRecommendations,
                            isLoadingRecommendations = uiState.isLoadingRecommendations,
                            isSubmittingRecommendation = uiState.isSubmittingRecommendation,
                            recommendationError = uiState.recommendationError,
                            onSubmitRecommendation = { title, desc, safety, cat, schedType, schedTime ->
                                viewModel.submitCareRecommendation(
                                    patientId = selected.patientUserId,
                                    title = title,
                                    description = desc,
                                    safetyInstructions = safety,
                                    category = cat,
                                    scheduleType = schedType,
                                    scheduledTime = schedTime
                                ) { _, _ -> }
                            },
                            onRetry = {
                                viewModel.loadPatientClinicalData(selected.patientUserId)
                                viewModel.loadPatientRecommendations(selected.patientUserId)
                            },
                            onClose = { viewModel.closePatientWorkspace() }
                        )
                    }
                }
            }

            // Stage 3 (140ms): Clinical Scope & Sign Out
            SmaAnimatedCard(
                delayMillis = 140,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Incoming Patient Connection Requests (requires explicit confirmation)
                    if (uiState.isVerified && uiState.pendingRequests.isNotEmpty()) {
                        SmaSectionHeader(
                            title = "Incoming Patient Requests (${uiState.pendingRequests.size})",
                            subtitle = "Review scope & consent before accepting"
                        )
                        uiState.pendingRequests.forEach { req ->
                            SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = req.patientName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Requested Scope: ${req.clinicalScope ?: "Clinical Monitoring"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    req.requestedAt?.takeIf { it.isNotBlank() }?.let { reqDate ->
                                        Text(
                                            text = "Requested: ${reqDate.take(16)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                    SmaStatusChip(
                                        text = if (req.clinicalConsentGranted) "Clinical Consent: Granted" else "Clinical Consent: Not Granted Yet",
                                        icon = if (req.clinicalConsentGranted) Icons.Default.CheckCircle else Icons.Default.HourglassTop,
                                        containerColor = if (req.clinicalConsentGranted) MaterialTheme.colorScheme.primaryContainer else CalmWarningContainer,
                                        contentColor = if (req.clinicalConsentGranted) MaterialTheme.colorScheme.onPrimaryContainer else CalmOnWarningContainer
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        SmaOutlinedButton(
                                            text = "Decline",
                                            onClick = { viewModel.respondToPatientRequest(req.patientUserId, "decline") },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        )
                                        SmaGlassButton(
                                            text = "Accept",
                                            isPrimary = true,
                                            onClick = { acceptConfirmRequest = req },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Connection Lifecycle History
                    if (uiState.isVerified && uiState.connectionHistory.isNotEmpty()) {
                        SmaSectionHeader(
                            title = "Connection History (${uiState.connectionHistory.size})",
                            subtitle = "Pending, approved, declined, and revoked connections"
                        )
                        uiState.connectionHistory.take(8).forEach { hist ->
                            val statusText = when {
                                hist.accessStatus == "revoked" && hist.revocationReason?.contains("Declined", ignoreCase = true) == true -> "Declined"
                                else -> hist.accessStatus.replaceFirstChar { it.uppercase() }
                            }
                            val statusColors = when (statusText) {
                                "Approved" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                                "Pending" -> CalmWarningContainer to CalmOnWarningContainer
                                else -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                            }
                            CalmCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = CalmShapes.CardSubtle,
                                containerColor = MaterialTheme.colorScheme.surface,
                                borderColor = MaterialTheme.colorScheme.outlineVariant
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = hist.patientName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = hist.clinicalScope ?: "Clinical Monitoring",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    SmaStatusChip(
                                        text = statusText,
                                        containerColor = statusColors.first,
                                        contentColor = statusColors.second
                                    )
                                }
                            }
                        }
                    }

                    // Clinical Authority Scope
                    CalmCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.CardSubtle,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        borderColor = MaterialTheme.colorScheme.outlineVariant
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Authorized Clinical Scope",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "• Observation of patient daily reflection trends and fatigue scores\n• Review of on-device skeletal coordinate stability metrics (MoveTrack)\n• Verification of designated family caregivers\n• Clinical care plan and exercise review",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 20.sp
                            )
                        }
                    }

                    // Actions
                    SmaSecondaryButton(
                        text = "Switch Role or Sign Out",
                        leadingIcon = Icons.AutoMirrored.Filled.Logout,
                        onClick = onSignOut
                    )
                }
            }

            Spacer(Modifier.height(48.dp))
        }
    }

    acceptConfirmRequest?.let { req ->
        AlertDialog(
            onDismissRequest = { acceptConfirmRequest = null },
            title = { Text("Accept Patient Connection?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Confirm connecting with ${req.patientName} for ${req.clinicalScope ?: "Clinical Monitoring"}. " +
                        "Clinical notes and care plan management remain restricted unless the patient explicitly grants them."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val pid = req.patientUserId
                        acceptConfirmRequest = null
                        viewModel.respondToPatientRequest(pid, "accept")
                    }
                ) {
                    Text("Confirm Accept")
                }
            },
            dismissButton = {
                TextButton(onClick = { acceptConfirmRequest = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showProfilePictureSheet) {
        ProfilePictureBottomSheet(
            userId = profId,
            role = "professional",
            fullName = uiState.userFullName ?: "Healthcare Professional",
            viewModel = avatarViewModel,
            onDismiss = { showProfilePictureSheet = false }
        )
    }
}

@Composable
private fun AuthorizedPatientCard(
    patient: AuthorizedPatientItem,
    isSelected: Boolean = false,
    onOpenWorkspace: () -> Unit = {}
) {
    val patientInitials = remember(patient.patientName) {
        val parts = patient.patientName.trim().split(" ").filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.isNotEmpty() -> "${parts[0].first().uppercaseChar()}"
            else -> "PT"
        }
    }

    CalmCard(
        modifier = Modifier.fillMaxWidth(),
        shape = CalmShapes.Card,
        containerColor = MaterialTheme.colorScheme.surface,
        borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            patientInitials,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column {
                        Text(
                            text = patient.patientName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = patient.clinicalScope ?: "Clinical Monitoring",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                SmaStatusChip(
                    text = "Authorized",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            // Granular Permission Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = if (patient.clinicalNotesAccess) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    shape = CalmShapes.Control,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (patient.clinicalNotesAccess) "Notes: Granted" else "Notes: Restricted",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        color = if (patient.clinicalNotesAccess) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = if (patient.carePlanManageAccess) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    shape = CalmShapes.Control,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (patient.carePlanManageAccess) "Care Plan: Manage" else "Care Plan: Read Only",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        color = if (patient.carePlanManageAccess) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!patient.patientEmail.isNullOrBlank() || !patient.preferredLanguage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = CalmShapes.Control,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        patient.patientEmail?.let {
                            Text(
                                text = "Contact: $it",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        patient.preferredLanguage?.let {
                            Text(
                                text = "Preferred Language: $it",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            SmaPrimaryButton(
                text = if (isSelected) "Clinical Workspace Open" else "Open Clinical Workspace",
                leadingIcon = Icons.Default.MedicalInformation,
                onClick = onOpenWorkspace
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun AuthorizedPatientClinicalWorkspace(
    patient: AuthorizedPatientItem,
    clinicalData: com.smamove.android.core.network.dto.PatientClinicalDataResponse?,
    isLoading: Boolean,
    error: String?,
    isDemoAccount: Boolean = false,
    recommendations: List<com.smamove.android.core.network.dto.CareTaskData> = emptyList(),
    isLoadingRecommendations: Boolean = false,
    isSubmittingRecommendation: Boolean = false,
    recommendationError: String? = null,
    onSubmitRecommendation: (String, String, String?, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var showRecommendDialog by remember { mutableStateOf(false) }
    var recTitle by remember { mutableStateOf("") }
    var recDesc by remember { mutableStateOf("") }
    var recSafety by remember { mutableStateOf("") }
    var recCategory by remember { mutableStateOf("Care Plan Activity") }
    var recScheduleType by remember { mutableStateOf("daily") }
    var recTime by remember { mutableStateOf("09:00 AM") }
    CalmCard(
        modifier = Modifier.fillMaxWidth(),
        shape = CalmShapes.CardLarge,
        containerColor = colors.surface,
        borderColor = colors.primary
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Patient Clinical Workspace",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary
                    )
                    Text(
                        text = patient.patientName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close patient workspace")
                }
            }

            when {
                isLoading -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Text("Loading authorized clinical records...", style = MaterialTheme.typography.bodySmall)
                    }
                }
                error != null -> {
                    SmaInfoCallout(
                        title = "Clinical Access Restricted or Unavailable",
                        text = "$error\n\nAsk the patient to enable Clinical Information Sharing in Connected Care → Healthcare Professionals to unlock authorized records.",
                        icon = Icons.Default.Lock,
                        containerColor = colors.errorContainer.copy(alpha = 0.5f),
                        contentColor = colors.onErrorContainer
                    )
                    SmaOutlinedButton(text = "Retry", onClick = onRetry)
                }
                clinicalData != null -> {
                    clinicalData.dataScopeNotice?.let { notice ->
                        SmaInfoCallout(
                            title = "Consent & Permission Scope",
                            text = notice,
                            icon = Icons.Default.VerifiedUser,
                            containerColor = colors.primaryContainer.copy(alpha = 0.45f),
                            contentColor = colors.onPrimaryContainer
                        )
                    }

                    // Care Plan Overview
                    val cp = clinicalData.carePlanToday
                    Surface(
                        color = colors.surfaceVariant.copy(alpha = 0.5f),
                        shape = CalmShapes.Control,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Care Plan Today", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (cp != null) {
                                Text(
                                    text = "${cp.completedTasks}/${cp.totalTasks} tasks completed (${cp.progressPercent}%) • Pending: ${cp.pendingTasks} • Needs Help: ${cp.assistanceRequests}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            } else {
                                Text("No care plan summary recorded for today.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                        }
                    }

                    // MoveTrack Session History
                    Text("MoveTrack Session History", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (clinicalData.recentMoveTrackSessions.isEmpty()) {
                        Text(
                            "No MoveTrack sessions recorded for this patient yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    } else {
                        clinicalData.recentMoveTrackSessions.forEach { s ->
                            Surface(
                                color = colors.surfaceVariant.copy(alpha = 0.45f),
                                shape = CalmShapes.Control,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${s.sessionType} • ${s.sessionStatus.replaceFirstChar { it.uppercase() }}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${s.startTime.take(16)} • ${s.durationSeconds}s • ${s.trackingQualitySummary ?: "On-device pose summary"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Patient-Reported Wellbeing Observations (gated by clinicalNotesAccess)
                    Text("Patient-Reported Wellbeing Observations", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (!clinicalData.clinicalNotesAccess) {
                        SmaInfoCallout(
                            title = "Clinical Notes Restricted",
                            text = "Patient has not granted clinical_notes_access for wellbeing reflections.",
                            icon = Icons.Default.Lock,
                            containerColor = CalmWarningContainer,
                            contentColor = CalmOnWarningContainer
                        )
                    } else if (clinicalData.recentWellbeingCheckins.isEmpty()) {
                        Text(
                            "No wellbeing check-ins recorded by this patient yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    } else {
                        clinicalData.recentWellbeingCheckins.forEach { entry ->
                            Surface(
                                color = colors.surfaceVariant.copy(alpha = 0.45f),
                                shape = CalmShapes.Control,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Self-Reported: ${entry.mood} • Comfort: ${entry.comfortLevel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    entry.notes?.takeIf { it.isNotBlank() }?.let { note ->
                                        Text(note, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    // Care Recommendations Section (Patient Approval Required)
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))
                    Text("Recommended Care Tasks", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    when {
                        isDemoAccount -> {
                            SmaInfoCallout(
                                title = "Demo / Sandbox Restriction",
                                text = "Demo / Sandbox professional accounts cannot create real clinical care recommendations.",
                                icon = Icons.Default.Science,
                                containerColor = CalmWarningContainer,
                                contentColor = CalmOnWarningContainer
                            )
                        }
                        !clinicalData.carePlanManageAccess -> {
                            SmaInfoCallout(
                                title = "Care Plan Recommendations Restricted",
                                text = "Patient has not granted care_plan_manage_access permission to your account.",
                                icon = Icons.Default.Lock,
                                containerColor = colors.surfaceVariant,
                                contentColor = colors.onSurfaceVariant
                            )
                        }
                        else -> {
                            SmaPrimaryButton(
                                text = "Add Recommended Task",
                                leadingIcon = Icons.Default.AddTask,
                                enabled = !isSubmittingRecommendation,
                                onClick = {
                                    recTitle = ""
                                    recDesc = ""
                                    recSafety = ""
                                    showRecommendDialog = true
                                }
                            )
                        }
                    }

                    recommendationError?.let { recErr ->
                        Text(
                            text = recErr,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error
                        )
                    }

                    if (isLoadingRecommendations) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else if (recommendations.isEmpty()) {
                        Text(
                            text = "No care recommendations submitted for this patient yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    } else {
                        recommendations.forEach { rec ->
                            Surface(
                                color = colors.surfaceVariant.copy(alpha = 0.45f),
                                shape = CalmShapes.Control,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "${rec.title} • ${rec.recommendationStatus.replace("_", " ").replaceFirstChar { it.uppercase() }}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${rec.category ?: "Care Plan"} • ${rec.scheduleType} (${rec.scheduledTime ?: "09:00 AM"})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                    rec.safetyInstructions?.takeIf { it.isNotBlank() }?.let { safety ->
                                        Text(
                                            text = "Safety: $safety",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRecommendDialog) {
        AlertDialog(
            onDismissRequest = { if (!isSubmittingRecommendation) showRecommendDialog = false },
            title = { Text("Add Recommended Care Task", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Educational/supportive care suggestion only (no medication or dosing). Patient approval is required before activation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = recTitle,
                        onValueChange = { recTitle = it },
                        label = { Text("Task Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = recDesc,
                        onValueChange = { recDesc = it },
                        label = { Text("Plain-Language Description") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = recSafety,
                        onValueChange = { recSafety = it },
                        label = { Text("Safety Instructions (Optional)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = recTime,
                        onValueChange = { recTime = it },
                        label = { Text("Suggested Time (e.g. 09:00 AM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSubmittingRecommendation && recTitle.isNotBlank(),
                    onClick = {
                        onSubmitRecommendation(recTitle, recDesc, recSafety.ifBlank { null }, recCategory, recScheduleType, recTime)
                        showRecommendDialog = false
                    }
                ) {
                    Text("Send Recommendation")
                }
            },
            dismissButton = {
                TextButton(enabled = !isSubmittingRecommendation, onClick = { showRecommendDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
