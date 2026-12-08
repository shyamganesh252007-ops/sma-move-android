package com.smamove.android.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smamove.android.core.accessibility.SmaPatientTabSwipeHint
import com.smamove.android.core.accessibility.smaPatientTabSwipeGesture
import com.smamove.android.core.network.dto.CaregiverProfileDetails
import com.smamove.android.core.network.dto.PatientProfileDetails
import com.smamove.android.core.network.dto.ProfessionalProfileDetails
import com.smamove.android.core.network.dto.UserData
import com.smamove.android.feature.avatar.AvatarViewModel
import com.smamove.android.feature.avatar.AvatarViewModelFactory
import com.smamove.android.feature.avatar.ProfilePictureBottomSheet
import com.smamove.android.feature.avatar.ProfilePictureStorage
import com.smamove.android.feature.avatar.SmaAvatar
import com.smamove.android.feature.profile.ProfileUiState
import com.smamove.android.feature.profile.ProfileViewModel
import com.smamove.android.ui.animations.smaDialogEntrance
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaBottomNavigationBar
import com.smamove.android.ui.components.SmaNavDestination
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileSettingsScreen(
    viewModel: ProfileViewModel = viewModel(),
    onBack: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenCaregivers: () -> Unit,
    onOpenSecurity: () -> Unit,
    onSignOut: () -> Unit,
    onNavigateHome: () -> Unit = {},
    onNavigateCarePlan: () -> Unit = {},
    onNavigateJournal: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val accessibilityState = LocalSmaAccessibility.current
    var showSignOutConfirmation by remember { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val avatarStorage = remember(context) { ProfilePictureStorage.create(context) }
    val avatarViewModel: AvatarViewModel = viewModel(
        factory = AvatarViewModelFactory(avatarStorage)
    )
    val avatarVersion by avatarViewModel.avatarVersion.collectAsState()
    var showProfilePictureSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (uiState is ProfileUiState.Empty ||
            (uiState is ProfileUiState.Error && !(uiState as ProfileUiState.Error).isSessionExpired)
        ) {
            viewModel.loadProfile()
        }
    }

    LaunchedEffect(uiState) {
        if (uiState is ProfileUiState.Success) {
            val user = (uiState as ProfileUiState.Success).user
            avatarViewModel.syncFromCloud(user.id, user.role)
        }
    }

    val onTabNavigate: (SmaNavDestination) -> Unit = { dest ->
        when (dest) {
            SmaNavDestination.HOME -> onNavigateHome()
            SmaNavDestination.CARE_PLAN -> onNavigateCarePlan()
            SmaNavDestination.HEALTH -> onNavigateJournal()
            SmaNavDestination.PROFILE -> Unit
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            SmaTopAppBar(
                title = "Profile & Settings",
                onBack = onBack
            )
        },
        bottomBar = {
            SmaBottomNavigationBar(
                currentDestination = SmaNavDestination.PROFILE,
                onNavigate = onTabNavigate
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .smaPatientTabSwipeGesture(
                    currentDestination = SmaNavDestination.PROFILE,
                    accessibilityState = accessibilityState,
                    onNavigate = onTabNavigate
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .padding(
                        start = 20.dp,
                        end = 20.dp,
                        top = 16.dp,
                        bottom = padding.calculateBottomPadding() + 24.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                SmaPatientTabSwipeHint(
                    currentDestination = SmaNavDestination.PROFILE,
                    onNavigate = onTabNavigate
                )

                // --------------------------------------------------
                // 1. Authenticated Profile Header Card (Dynamic States)
                // --------------------------------------------------
                when (val state = uiState) {
                    is ProfileUiState.Loading -> {
                        ProfileLoadingCard()
                    }

                    is ProfileUiState.Error -> {
                        ProfileErrorCard(
                            message = state.message,
                            isSessionExpired = state.isSessionExpired,
                            onRetry = { viewModel.retry() },
                            onSignOut = onSignOut
                        )
                    }

                    is ProfileUiState.Empty -> {
                        ProfileEmptyCard(
                            message = state.message,
                            onRetry = { viewModel.retry() }
                        )
                    }

                    is ProfileUiState.Success -> {
                        ProfileSuccessCard(
                            user = state.user,
                            isProfileEmpty = state.isProfileEmpty,
                            avatarVersion = avatarVersion,
                            onEditProfilePicture = { showProfilePictureSheet = true },
                            onRefresh = { viewModel.refresh() }
                        )
                    }
                }

                // --------------------------------------------------
                // 2. Preferences & Management Section
                // --------------------------------------------------
                Text(
                    text = "Preferences & Management",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    SettingNavigationRow(
                        icon = Icons.Default.Accessibility,
                        title = "Accessibility Settings",
                        subtitle = "High contrast, generous touch targets & text scaling",
                        onClick = onOpenAccessibility
                    )
                    HorizontalDivider(
                        color = OutlineVariantColor.copy(alpha = 0.2f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    SettingNavigationRow(
                        icon = Icons.Default.Security,
                        title = "Privacy & Consent Centre",
                        subtitle = "MoveTrack camera consent & data sharing choices",
                        onClick = onOpenPrivacy
                    )
                    HorizontalDivider(
                        color = OutlineVariantColor.copy(alpha = 0.2f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    SettingNavigationRow(
                        icon = Icons.Default.Notifications,
                        title = "Notification Preferences",
                        subtitle = "Care task alerts, check-in reminders & visit notices",
                        onClick = onOpenNotifications
                    )
                    HorizontalDivider(
                        color = OutlineVariantColor.copy(alpha = 0.2f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    SettingNavigationRow(
                        icon = Icons.Default.Group,
                        title = "Connected CareCircle",
                        subtitle = "Manage family and authorized caregiver permissions",
                        onClick = onOpenCaregivers
                    )
                    HorizontalDivider(
                        color = OutlineVariantColor.copy(alpha = 0.2f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    SettingNavigationRow(
                        icon = Icons.Default.Lock,
                        title = "Account Security & Credentials",
                        subtitle = "Local passcode, biometric authentication & backup",
                        onClick = onOpenSecurity
                    )
                }
            }

            // --------------------------------------------------
            // 3. Sign Out / Switch Role Action (Protected with Confirmation)
            // --------------------------------------------------
            SmaOutlinedButton(
                text = "Switch Role or Sign Out",
                leadingIcon = Icons.AutoMirrored.Filled.Logout,
                onClick = { showSignOutConfirmation = true }
            )
        }
    }
}

    if (showSignOutConfirmation) {
        AlertDialog(
            modifier = Modifier.smaDialogEntrance(),
            onDismissRequest = { showSignOutConfirmation = false },
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = SagePrimary
                )
            },
            title = {
                Text(
                    text = "Sign Out of SMA-Move?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to sign out? You will need your credentials to sign in again to access your care plan and personal records.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirmation = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ClinicalError,
                        contentColor = Color.White
                    )
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showSignOutConfirmation = false }) {
                    Text("Stay Signed In")
                }
            }
        )
    }

    if (showProfilePictureSheet && uiState is ProfileUiState.Success) {
        val user = (uiState as ProfileUiState.Success).user
        ProfilePictureBottomSheet(
            userId = user.id,
            role = user.role,
            fullName = user.fullName,
            viewModel = avatarViewModel,
            onDismiss = { showProfilePictureSheet = false }
        )
    }
}

// =========================================================================
// Profile State Composables
// =========================================================================

/**
 * Loading state: Clean, accessible progress indicator inside the profile header.
 * Strictly prevents placeholder or fabricated user names from appearing.
 */
@Composable
private fun ProfileLoadingCard() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Loading user profile from care server" },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .background(SagePrimaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = SagePrimary,
                    strokeWidth = 2.5.dp
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Loading profile...",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Connecting to authenticated session...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Error state: Displays clear error feedback with a retry action, keeping the interface stable.
 */
@Composable
private fun ProfileErrorCard(
    message: String,
    isSessionExpired: Boolean,
    onRetry: () -> Unit,
    onSignOut: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Profile loading error: $message" },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSessionExpired) ClinicalWarningContainer.copy(alpha = 0.35f)
            else ClinicalErrorContainer.copy(alpha = 0.25f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            if (isSessionExpired) ClinicalWarningContainer else ClinicalErrorContainer,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSessionExpired) Icons.Default.LockReset else Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = if (isSessionExpired) ClinicalWarning else ClinicalError,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isSessionExpired) "Session Expired" else "Unable to Load Profile",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isSessionExpired) {
                SmaPrimaryButton(
                    text = "Sign In Again",
                    leadingIcon = Icons.AutoMirrored.Filled.Login,
                    onClick = onSignOut
                )
            } else {
                SmaOutlinedButton(
                    text = "Retry",
                    leadingIcon = Icons.Default.Refresh,
                    onClick = onRetry
                )
            }
        }
    }
}

/**
 * Empty state: Informative display when profile records are missing or uninitialized.
 */
@Composable
private fun ProfileEmptyCard(
    message: String,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Profile information unavailable" },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .background(SagePrimaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PersonOutline,
                    contentDescription = null,
                    tint = SagePrimary,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = "Profile Unavailable",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SmaOutlinedButton(
                text = "Check Again",
                leadingIcon = Icons.Default.Refresh,
                onClick = onRetry
            )
        }
    }
}

/**
 * Success state: Displays authoritative user and role-specific profile information.
 * Uses real user details, formatted initials, and role badges without fictional placeholders.
 */
@Composable
private fun ProfileSuccessCard(
    user: UserData,
    isProfileEmpty: Boolean,
    avatarVersion: Long,
    onEditProfilePicture: () -> Unit,
    onRefresh: () -> Unit
) {
    val roleTitle = resolveRoleTitle(user.role)
    val roleIcon = resolveRoleIcon(user.role)

    CalmGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Profile card for ${user.fullName}, $roleTitle" },
        shape = CalmShapes.CardLarge
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top row with Refresh Action aligned to end
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                // Centered Large Circular Avatar with Camera Edit Badge
                SmaAvatar(
                    userId = user.id,
                    role = user.role,
                    fullName = user.fullName,
                    size = 100.dp,
                    showEditBadge = true,
                    avatarVersion = avatarVersion,
                    onClick = onEditProfilePicture
                )

                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                        .semantics { contentDescription = "Refresh profile information" }
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // User Display Name and Email
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = user.fullName.ifBlank { "User Account" },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                Text(
                    text = user.email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }

            // Edit Profile Picture Action
            TextButton(
                onClick = onEditProfilePicture,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Edit Profile Picture",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Status & Role Badges (Responsive FlowRow wrapping cleanly on narrow screens)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Role Badge
                SmaStatusChip(
                    text = roleTitle,
                    icon = roleIcon,
                    containerColor = SagePrimaryContainer,
                    contentColor = OnSagePrimaryContainer
                )

                // Account Status Badge
                if (user.accountStatus.equals("active", ignoreCase = true)) {
                    SmaStatusChip(
                        text = "Active",
                        icon = Icons.Default.CheckCircle,
                        containerColor = ClinicalSuccessContainer,
                        contentColor = ClinicalSuccess
                    )
                } else {
                    SmaStatusChip(
                        text = user.accountStatus.replaceFirstChar { it.uppercase() },
                        icon = Icons.Default.Info,
                        containerColor = ClinicalWarningContainer,
                        contentColor = ClinicalWarning
                    )
                }

                // Email Verified Badge
                if (user.isEmailVerified) {
                    SmaStatusChip(
                        text = "Verified",
                        icon = Icons.Default.Verified,
                        containerColor = OliveSecondaryContainer,
                        contentColor = OnOliveSecondaryContainer
                    )
                }
            }

            HorizontalDivider(
                color = OutlineVariantColor.copy(alpha = 0.25f),
                modifier = Modifier.fillMaxWidth()
            )

            // --------------------------------------------------
            // Role-Specific Profile Details (Real backend fields only)
            // --------------------------------------------------
            when (user.role.lowercase().trim()) {
                "patient" -> {
                    PatientProfileDetailsSection(
                        profile = user.patientProfile,
                        isProfileEmpty = isProfileEmpty
                    )
                }

                "caregiver" -> {
                    CaregiverProfileDetailsSection(
                        profile = user.caregiverProfile,
                        isProfileEmpty = isProfileEmpty
                    )
                }

                "professional" -> {
                    ProfessionalProfileDetailsSection(
                        profile = user.professionalProfile,
                        isProfileEmpty = isProfileEmpty
                    )
                }

                else -> {
                    if (isProfileEmpty) {
                        ProfileNoticeRow(
                            icon = Icons.Default.Info,
                            text = "Standard member account on SMA-Move network."
                        )
                    }
                }
            }

            // Account Metadata Footer
            Text(
                text = "Account ID: #${user.id}${formatMemberSince(user.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        }
    }
}

// =========================================================================
// Role-Specific Profile Sections
// =========================================================================

@Composable
private fun PatientProfileDetailsSection(
    profile: PatientProfileDetails?,
    isProfileEmpty: Boolean
) {
    if (profile == null || isProfileEmpty) {
        ProfileNoticeRow(
            icon = Icons.Default.Info,
            text = "Optional emergency contact and clinical preferences have not been set."
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!profile.preferredLanguage.isNullOrBlank()) {
            ProfileDetailRow(
                icon = Icons.Default.Language,
                label = "Preferred Language",
                value = profile.preferredLanguage
            )
        }

        if (!profile.dateOfBirth.isNullOrBlank()) {
            ProfileDetailRow(
                icon = Icons.Default.Cake,
                label = "Date of Birth",
                value = profile.dateOfBirth
            )
        }

        if (!profile.emergencyContactName.isNullOrBlank()) {
            val contactValue = if (!profile.emergencyContactPhone.isNullOrBlank()) {
                "${profile.emergencyContactName} • ${profile.emergencyContactPhone}"
            } else {
                profile.emergencyContactName
            }
            ProfileDetailRow(
                icon = Icons.Default.Emergency,
                label = "Emergency Contact",
                value = contactValue
            )
        }
    }
}

@Composable
private fun CaregiverProfileDetailsSection(
    profile: CaregiverProfileDetails?,
    isProfileEmpty: Boolean
) {
    if (profile == null || isProfileEmpty) {
        ProfileNoticeRow(
            icon = Icons.Default.Info,
            text = "Caregiver relationship and contact information have not been recorded."
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!profile.relationshipDescription.isNullOrBlank()) {
            ProfileDetailRow(
                icon = Icons.Default.FamilyRestroom,
                label = "Care Role",
                value = profile.relationshipDescription
            )
        }

        if (!profile.contactNumber.isNullOrBlank()) {
            ProfileDetailRow(
                icon = Icons.Default.Phone,
                label = "Contact Phone",
                value = profile.contactNumber
            )
        }
    }
}

@Composable
private fun ProfessionalProfileDetailsSection(
    profile: ProfessionalProfileDetails?,
    isProfileEmpty: Boolean
) {
    if (profile == null || isProfileEmpty) {
        ProfileNoticeRow(
            icon = Icons.Default.Info,
            text = "Clinical credential records have not been submitted for review."
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val titleAndQual = listOfNotNull(profile.professionalTitle, profile.qualification)
            .filter { it.isNotBlank() }
            .joinToString(", ")
        if (titleAndQual.isNotBlank()) {
            ProfileDetailRow(
                icon = Icons.Default.School,
                label = "Credentials",
                value = titleAndQual
            )
        }

        if (!profile.institutionName.isNullOrBlank()) {
            ProfileDetailRow(
                icon = Icons.Default.LocalHospital,
                label = "Affiliation",
                value = profile.institutionName
            )
        }

        if (!profile.registrationNumber.isNullOrBlank()) {
            ProfileDetailRow(
                icon = Icons.Default.Badge,
                label = "Registration ID",
                value = profile.registrationNumber
            )
        }

        if (!profile.verificationStatus.isNullOrBlank()) {
            ProfileDetailRow(
                icon = Icons.Default.VerifiedUser,
                label = "Verification",
                value = profile.verificationStatus.replace('_', ' ').replaceFirstChar { it.uppercase() }
            )
        }
    }
}

@Composable
private fun ProfileDetailRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SagePrimary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ProfileNoticeRow(
    icon: ImageVector,
    text: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// =========================================================================
// Setting Navigation Row
// =========================================================================

@Composable
private fun SettingNavigationRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(SurfaceContainerHigh, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SagePrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = OutlineColor
        )
    }
}

// =========================================================================
// Helper Functions
// =========================================================================

private fun extractInitials(fullName: String): String {
    return fullName
        .trim()
        .split("\\s+".toRegex())
        .filter { it.isNotBlank() }
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercase() }
        .joinToString("")
        .ifBlank { "U" }
}

private fun resolveRoleTitle(role: String): String {
    return when (role.lowercase().trim()) {
        "patient" -> "Patient Account"
        "caregiver" -> "Family Caregiver"
        "professional" -> "Healthcare Professional"
        else -> role.replaceFirstChar { it.uppercase() }
    }
}

private fun resolveRoleIcon(role: String): ImageVector {
    return when (role.lowercase().trim()) {
        "patient" -> Icons.Default.Person
        "caregiver" -> Icons.Default.Group
        "professional" -> Icons.Default.MedicalServices
        else -> Icons.Default.AccountCircle
    }
}

private fun formatMemberSince(createdAt: String?): String {
    if (createdAt.isNullOrBlank()) return ""
    return " • Registered $createdAt"
}
