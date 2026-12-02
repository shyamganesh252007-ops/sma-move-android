package com.smamove.android.feature.caregiver

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Feed
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smamove.android.core.security.EncryptedTokenStorage
import com.smamove.android.feature.avatar.AvatarViewModel
import com.smamove.android.feature.avatar.AvatarViewModelFactory
import com.smamove.android.feature.avatar.ProfilePictureBottomSheet
import com.smamove.android.feature.avatar.ProfilePictureStorage
import com.smamove.android.feature.avatar.SmaAvatar
import com.smamove.android.feature.careplan.CarePlanViewModel
import com.smamove.android.ui.animations.SmaMotion
import com.smamove.android.ui.animations.rememberSmaDuration
import com.smamove.android.ui.animations.rememberSmaReducedMotion
import com.smamove.android.ui.components.*
import com.smamove.android.ui.theme.*

/**
 * Caregiver Companion Dashboard displaying real authorized patient care plans,
 * daily completion status, emergency contact, and wellbeing updates.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaregiverDashboardScreen(
    careCircleViewModel: CareCircleViewModel,
    carePlanViewModel: CarePlanViewModel? = null,
    onOpenSharedUpdates: () -> Unit,
    onOpenManageCaregivers: () -> Unit,
    onOpenTaskDetails: (Int) -> Unit,
    onOpenAcceptInvitation: () -> Unit = {},
    onSignOut: () -> Unit
) {
    val circleState by careCircleViewModel.uiState.collectAsState()

    val context = LocalContext.current
    val tokenStorage = remember(context) { EncryptedTokenStorage(context.applicationContext) }
    val caregiverName = remember { tokenStorage.getUserFullName() ?: "Caregiver" }
    val caregiverId = remember { tokenStorage.getUserId() ?: 0 }
    val avatarStorage = remember(context) { ProfilePictureStorage.create(context) }
    val avatarViewModel: AvatarViewModel = viewModel(
        factory = AvatarViewModelFactory(avatarStorage)
    )
    val avatarVersion by avatarViewModel.avatarVersion.collectAsState()
    var showProfilePictureSheet by remember { mutableStateOf(false) }

    LaunchedEffect(caregiverId) {
        careCircleViewModel.loadCaregiverPatients()
        careCircleViewModel.loadIncomingInvitations()
        if (caregiverId > 0) {
            avatarViewModel.syncFromCloud(caregiverId, "caregiver")
        }
    }

    val patients = circleState.caregiverPatients
    val selectedPatient = circleState.selectedPatient
    val patientSummary = circleState.selectedPatientSummary
    val tasks = circleState.selectedPatientTasks
    var assistTargetTask by remember { mutableStateOf<com.smamove.android.core.network.dto.CareTaskData?>(null) }

    val completedCount = tasks.count { it.isTaskCompleted }
    val progress = if (tasks.isEmpty()) 0f else completedCount.toFloat() / tasks.size

    val isReducedMotion = rememberSmaReducedMotion()
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = if (isReducedMotion) {
            snap()
        } else {
            tween(
                durationMillis = rememberSmaDuration(SmaMotion.PROGRESS),
                easing = SmaMotion.STANDARD_EASING
            )
        },
        label = "caregiverAdherenceProgress"
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SmaTopAppBar(
                title = "Caregiver Companion",
                onOpenProfile = onSignOut
            )
        },
        bottomBar = {
            SmaRoleBottomNavigationBar(
                currentDestination = "patients",
                destinations = listOf(
                    Triple("patients", Icons.Default.Group, "Patients"),
                    Triple("updates", Icons.Default.Notifications, "Updates"),
                    Triple("connections", Icons.Default.PersonAdd, "Invitations"),
                    Triple("logout", Icons.AutoMirrored.Filled.Logout, "Sign Out")
                ),
                onNavigate = { dest ->
                    when (dest) {
                        "patients" -> Unit
                        "updates" -> onOpenSharedUpdates()
                        "connections" -> onOpenManageCaregivers()
                        "logout" -> onSignOut()
                    }
                }
            )
        }
    ) { padding ->
        SmaAnimatedCard(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
            circleState.error?.let { errMsg ->
                SmaInfoCallout(
                    title = "Unable to Sync Caregiver Data",
                    text = errMsg,
                    icon = Icons.Default.ErrorOutline,
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
                SmaOutlinedButton(
                    text = "Retry",
                    onClick = {
                        careCircleViewModel.loadCaregiverPatients()
                        careCircleViewModel.loadIncomingInvitations()
                    }
                )
            }
            // 0. Caregiver Companion Account Card
            CalmGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.Card
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SmaAvatar(
                        userId = caregiverId,
                        role = "caregiver",
                        fullName = caregiverName,
                        size = 64.dp,
                        showEditBadge = true,
                        avatarVersion = avatarVersion,
                        onClick = { showProfilePictureSheet = true }
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = caregiverName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SmaStatusChip(
                                text = "Caregiver Account",
                                icon = Icons.Default.FamilyRestroom,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        TextButton(
                            onClick = { showProfilePictureSheet = true },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(4.dp))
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

            // Incoming Caregiver Invitations addressed to this account
            if (circleState.incomingInvitations.isNotEmpty()) {
                SmaSectionHeader(
                    title = "Incoming Invitations (${circleState.incomingInvitations.size})",
                    subtitle = "Patient invitations addressed to you"
                )
                circleState.incomingInvitations.forEach { inv ->
                    SmaGlassCard(modifier = Modifier.fillMaxWidth()) {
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
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = inv.relationshipType,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                SmaStatusChip(
                                    text = "Pending",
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
                                    onClick = {
                                        careCircleViewModel.declineInvitation(
                                            code = inv.invitationCode,
                                            onSuccess = {
                                                careCircleViewModel.loadIncomingInvitations()
                                            }
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                SmaGlassButton(
                                    text = "Accept",
                                    isPrimary = true,
                                    onClick = {
                                        careCircleViewModel.acceptInvitation(
                                            code = inv.invitationCode,
                                            onSuccess = {
                                                careCircleViewModel.loadIncomingInvitations()
                                                careCircleViewModel.loadCaregiverPatients()
                                            }
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Patient Link Header Card
            if (selectedPatient != null && selectedPatient.accessStatus == "approved") {
                CalmCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.Card,
                    containerColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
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
                                        .size(48.dp)
                                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = selectedPatient.patientName.take(2).uppercase().ifBlank { "PT" },
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = selectedPatient.patientName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        SmaStatusChip(
                                            text = "Linked Profile",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Text(
                                        text = "Role: ${selectedPatient.relationshipType}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Emergency Contact (if available)
                        val ecName = patientSummary?.emergencyContact?.name ?: selectedPatient.emergencyContactName
                        val ecPhone = patientSummary?.emergencyContact?.phone ?: selectedPatient.emergencyContactPhone
                        if (!ecName.isNullOrBlank() && !ecPhone.isNullOrBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Emergency,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Emergency Contact: $ecName",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = ecPhone,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else if (selectedPatient != null && selectedPatient.accessStatus == "pending") {
                // Pending Patient Authorization Card (Resolves Finding C & B)
                CalmCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.Card,
                    containerColor = MaterialTheme.colorScheme.surface,
                    borderColor = CalmWarning
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SmaStatusChip(
                            text = "Awaiting Patient Approval",
                            icon = Icons.Default.HourglassTop,
                            containerColor = CalmWarningContainer,
                            contentColor = CalmOnWarningContainer
                        )

                        Text(
                            text = "Connection Pending for ${selectedPatient.patientName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = "You have connected to ${selectedPatient.patientName}'s profile. For patient privacy and security, they must review and approve your caregiver access in their CareCircle before care routines, tasks, and updates can be viewed.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SmaPrimaryButton(
                                text = "Refresh Authorization Status",
                                leadingIcon = Icons.Default.Refresh,
                                onClick = { careCircleViewModel.loadCaregiverPatients(forceRefresh = true) }
                            )
                        }
                    }
                }
            } else if (selectedPatient != null && (selectedPatient.accessStatus == "revoked" || selectedPatient.accessStatus == "suspended")) {
                // Access Revoked State Card
                CalmCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.Card,
                    containerColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.error
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SmaStatusChip(
                            text = "Access Revoked",
                            icon = Icons.Default.Block,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )

                        Text(
                            text = "Caregiver Access Inactive for ${selectedPatient.patientName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = "Access to ${selectedPatient.patientName}'s care plan was revoked. If you need to re-establish your connection, ask the patient to generate a new invitation code.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        SmaPrimaryButton(
                            text = "Enter New Invitation Code",
                            leadingIcon = Icons.Default.QrCodeScanner,
                            onClick = onOpenAcceptInvitation
                        )
                    }
                }
            } else if (!circleState.isLoading) {
                // Empty State: Truly no linked patient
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Text(
                            text = "No Linked Patient",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = "Connect with a patient using their 16-character invitation code to coordinate exercises and receive weekly care digests.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            lineHeight = 20.sp
                        )

                        SmaPrimaryButton(
                            text = "Enter Patient Invitation Code",
                            leadingIcon = Icons.Default.QrCodeScanner,
                            onClick = onOpenAcceptInvitation
                        )
                    }
                }
            }

            // Daily Progress Overview (if patient linked & approved & care plan permitted)
            if (selectedPatient != null && selectedPatient.accessStatus == "approved" && selectedPatient.canViewCarePlan) {
                CalmCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.CardLarge,
                    containerColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column {
                                Text(
                                    text = "DAILY OVERVIEW",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = "Care Plan Adherence",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$completedCount/${tasks.size}",
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Text(
                            text = if (tasks.isEmpty()) {
                                "No routine exercises scheduled for today."
                            } else {
                                "$completedCount of ${tasks.size} tasks checked off today by ${selectedPatient.patientName}."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (tasks.isNotEmpty()) {
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }

                // Authorized Care Tasks Section Header
                SmaSectionHeader(
                    title = "Authorized Care Tasks",
                    actionText = "Activity Feed",
                    onActionClick = onOpenSharedUpdates
                )

                if (tasks.isEmpty()) {
                    CalmCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.CardSubtle,
                        containerColor = MaterialTheme.colorScheme.surface,
                        borderColor = MaterialTheme.colorScheme.outlineVariant
                    ) {
                        Text(
                            text = "No care tasks assigned for this date.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    tasks.forEach { task ->
                        CalmCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.CardSubtle,
                            containerColor = if (task.isTaskCompleted) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                            borderColor = MaterialTheme.colorScheme.outlineVariant
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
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
                                            .size(36.dp)
                                            .background(
                                                if (task.isTaskCompleted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (task.isTaskCompleted) Icons.Default.Check else Icons.Default.Schedule,
                                            contentDescription = null,
                                            tint = if (task.isTaskCompleted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    Column {
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${task.scheduledTime ?: ""} • ${task.durationText ?: ""} • ${task.category ?: ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (task.isTaskCompleted) {
                                    SmaStatusChip(
                                        text = "Done",
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else if (selectedPatient.canEditAssistance) {
                                    OutlinedButton(
                                        onClick = { assistTargetTask = task },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        shape = CalmShapes.Control
                                    ) {
                                        Text("Assist", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (selectedPatient != null && selectedPatient.accessStatus == "approved" && !selectedPatient.canViewCarePlan) {
                // Notice when care plan view is not permitted
                SmaInfoCallout(
                    text = "The patient has not granted permission to view detailed daily care tasks. Contact your patient to update permissions.",
                    icon = Icons.Default.Lock
                )
            }

            // Quick Actions: Link Another Patient & Shared Updates
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenAcceptInvitation,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = CalmShapes.Control
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Link Patient")
                    }
                }

                val isApproved = selectedPatient != null && selectedPatient.accessStatus == "approved"
                Button(
                    onClick = {
                        if (isApproved) {
                            onOpenSharedUpdates()
                        }
                    },
                    enabled = isApproved,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = CalmShapes.Control,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Feed, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(if (isApproved) "Shared Updates" else "Updates (Locked)")
                    }
                }
            }

            // Sign Out / Switch Role Button
            SmaSecondaryButton(
                text = "Sign Out / Switch Role",
                leadingIcon = Icons.AutoMirrored.Filled.Logout,
                onClick = onSignOut
            )

            // Bottom clearance so content is never clipped
            Spacer(Modifier.height(48.dp))
            }
        }
    }

    if (showProfilePictureSheet) {
        ProfilePictureBottomSheet(
            userId = caregiverId,
            role = "caregiver",
            fullName = caregiverName,
            viewModel = avatarViewModel,
            onDismiss = { showProfilePictureSheet = false }
        )
    }

    val activeTask = assistTargetTask
    if (activeTask != null && selectedPatient != null && selectedPatient.canEditAssistance) {
        AlertDialog(
            onDismissRequest = { assistTargetTask = null },
            title = {
                Text(
                    text = "Assist with Care Task",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = activeTask.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Patient: ${selectedPatient.patientName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val scheduleInfo = listOfNotNull(
                        activeTask.scheduledTime?.takeIf { it.isNotBlank() },
                        activeTask.durationText?.takeIf { it.isNotBlank() },
                        activeTask.category?.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    if (scheduleInfo.isNotBlank()) {
                        Text(
                            text = scheduleInfo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!activeTask.instructions.isNullOrBlank()) {
                        Text(
                            text = activeTask.instructions,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        careCircleViewModel.assistPatientTask(
                            patientId = selectedPatient.patientId,
                            taskId = activeTask.id,
                            isCompleted = true,
                            onSuccess = { assistTargetTask = null }
                        )
                    },
                    enabled = !circleState.isLoading
                ) {
                    Text("Mark Completed")
                }
            },
            dismissButton = {
                TextButton(onClick = { assistTargetTask = null }) {
                    Text("Close")
                }
            }
        )
    }
}
