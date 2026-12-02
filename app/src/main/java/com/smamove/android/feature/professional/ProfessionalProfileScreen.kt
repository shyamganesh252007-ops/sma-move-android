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
                            if (uiState.isVerified) {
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

                    // Authorized Patients Roster
                    if (uiState.authorizedPatients.isEmpty()) {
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
                            AuthorizedPatientCard(patient = patient)
                        }
                    }
                }
            }

            // Stage 3 (140ms): Clinical Scope & Sign Out
            SmaAnimatedCard(
                delayMillis = 140,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Incoming Patient Connection Requests (requires explicit acceptance)
                    if (uiState.isVerified && uiState.pendingRequests.isNotEmpty()) {
                        SmaSectionHeader(
                            title = "Incoming Patient Requests (${uiState.pendingRequests.size})",
                            subtitle = "Accept to establish an authorized clinical connection"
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
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        SmaOutlinedButton(
                                            text = "Decline",
                                            onClick = { viewModel.respondToPatientRequest(req.patientUserId, "decline") },
                                            modifier = Modifier.weight(1f)
                                        )
                                        SmaGlassButton(
                                            text = "Accept",
                                            isPrimary = true,
                                            onClick = { viewModel.respondToPatientRequest(req.patientUserId, "accept") },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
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
private fun AuthorizedPatientCard(patient: AuthorizedPatientItem) {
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
        borderColor = MaterialTheme.colorScheme.outlineVariant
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
        }
        Spacer(Modifier.height(36.dp))
    }
}
