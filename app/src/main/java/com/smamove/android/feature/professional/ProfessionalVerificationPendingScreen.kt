package com.smamove.android.feature.professional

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaInfoCallout
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.CalmShapes
import com.smamove.android.ui.theme.CalmTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfessionalVerificationPendingScreen(
    onExploreWorkspace: () -> Unit,
    onBackToLogin: () -> Unit,
    viewModel: ProfessionalViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val colors = MaterialTheme.colorScheme
    val calmColors = CalmTheme.colors

    LaunchedEffect(Unit) {
        viewModel.loadData(showLoadingIndicator = false)
    }

    val status = uiState.verificationStatus.lowercase().trim()

    val (badgeText, badgeIcon, headerContainerColor, headerContentColor, titleText, descText) = when (status) {
        "verified" -> VerificationUiConfig(
            badgeText = "VERIFIED CLINICAL SPECIALIST",
            badgeIcon = Icons.Default.CheckCircle,
            containerColor = calmColors.softMist,
            contentColor = colors.primary,
            title = "Verification Approved",
            description = "Your professional credentials have been verified by clinical administrators. You now have authorized clinical access to assigned patient care records and telemetry."
        )
        "rejected" -> VerificationUiConfig(
            badgeText = "VERIFICATION REJECTED",
            badgeIcon = Icons.Default.Cancel,
            containerColor = colors.errorContainer,
            contentColor = colors.onErrorContainer,
            title = "Credential Verification Declined",
            description = uiState.verificationNotes?.takeIf { it.isNotBlank() }
                ?: "Your submitted credentials could not be verified by the clinical administrative board. Please contact administration or resubmit valid documentation."
        )
        "additional_info_required" -> VerificationUiConfig(
            badgeText = "ACTION REQUIRED",
            badgeIcon = Icons.Default.Warning,
            containerColor = colors.tertiaryContainer,
            contentColor = colors.onTertiaryContainer,
            title = "Additional Information Required",
            description = uiState.verificationNotes?.takeIf { it.isNotBlank() }
                ?: "Administrative reviewers require updated or clearer documentation. Please review notes and submit required details."
        )
        "suspended" -> VerificationUiConfig(
            badgeText = "ACCOUNT SUSPENDED",
            badgeIcon = Icons.Default.Block,
            containerColor = colors.errorContainer,
            contentColor = colors.onErrorContainer,
            title = "Clinical Access Suspended",
            description = "This professional account has been temporarily suspended by system administrators. Patient clinical records are restricted."
        )
        "pending_documents", "not_submitted" -> VerificationUiConfig(
            badgeText = "REGISTRATION INCOMPLETE",
            badgeIcon = Icons.Default.Info,
            containerColor = colors.surfaceVariant,
            contentColor = colors.onSurfaceVariant,
            title = "Document Submission Incomplete",
            description = "Your account is created, but clinical verification documents have not yet been submitted for board review."
        )
        "pending" -> VerificationUiConfig(
            badgeText = "VERIFICATION IN PROGRESS",
            badgeIcon = Icons.Default.HourglassTop,
            containerColor = colors.primaryContainer.copy(alpha = 0.70f),
            contentColor = colors.onPrimaryContainer,
            title = "Verification Under Review",
            description = "Your clinical licensing credentials and submitted proof of registration have been queued for administrative board review. Patient records remain restricted until verified."
        )
        else -> VerificationUiConfig(
            badgeText = "REGISTRATION INCOMPLETE",
            badgeIcon = Icons.Default.Info,
            containerColor = colors.surfaceVariant,
            contentColor = colors.onSurfaceVariant,
            title = "Unverified Account",
            description = "Your account has not yet submitted statutory credentials for verification."
        )
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Verification Status",
                onBack = onBackToLogin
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
            // Status Header
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge,
                color = headerContainerColor,
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SmaStatusChip(
                        text = badgeText,
                        icon = badgeIcon,
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    )

                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = headerContentColor,
                        modifier = Modifier.semantics { heading() }
                    )

                    Text(
                        text = descText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = headerContentColor.copy(alpha = 0.9f),
                        lineHeight = 20.sp
                    )

                    if (!uiState.registrationNumber.isNullOrBlank()) {
                        Surface(
                            color = colors.surface.copy(alpha = 0.85f),
                            shape = CalmShapes.CardSubtle,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Council Reg. No: ${uiState.registrationNumber}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface
                                )
                                if (!uiState.institutionName.isNullOrBlank()) {
                                    Text(
                                        text = "Affiliation: ${uiState.institutionName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                if (!uiState.hprId.isNullOrBlank()) {
                                    Text(
                                        text = "HPR ID: ${uiState.hprId}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Verification Timeline Steps
            Text(
                text = "Credentialing Workflow",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground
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
                    val hasDocs = uiState.documents.isNotEmpty()
                    val isPending = status == "pending"
                    val isApproved = status == "verified"

                    AuditStepRow(
                        stepNumber = "1",
                        title = "Documentation Submitted",
                        desc = if (hasDocs) "${uiState.documents.size} verification document(s) uploaded." else "Pending document upload.",
                        isDone = hasDocs
                    )
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))
                    AuditStepRow(
                        stepNumber = "2",
                        title = "Administrative Board Review",
                        desc = when {
                            isApproved -> "Credentials reviewed and approved by administrative board."
                            isPending -> "Actively undergoing administrative verification."
                            status == "rejected" -> "Verification rejected by board."
                            else -> "Awaiting submission."
                        },
                        isDone = isApproved,
                        isInProgress = isPending
                    )
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))
                    AuditStepRow(
                        stepNumber = "3",
                        title = "Clinical Patient Telemetry Access",
                        desc = if (isApproved) "Authorized clinical workspace active." else "Clinical patient telemetry locked until verification is approved.",
                        isDone = isApproved,
                        isPending = !isApproved
                    )
                }
            }

            // Clinical Protection Policy Disclosure
            SmaInfoCallout(
                text = "Patient telemetry, MoveTrack recordings, and care plans are protected medical data. Direct access is exclusively enabled after administrative board verification.",
                title = "Clinical Protection Policy",
                icon = Icons.Default.Info,
                containerColor = calmColors.softMist,
                contentColor = colors.primary
            )

            // Actions
            if (status == "verified") {
                SmaPrimaryButton(
                    text = "Open Practitioner Workspace",
                    leadingIcon = Icons.AutoMirrored.Filled.ArrowForward,
                    onClick = onExploreWorkspace
                )
            } else {
                SmaPrimaryButton(
                    text = if (uiState.isRefreshing) "Checking Status..." else "Refresh Verification Status",
                    leadingIcon = Icons.Default.Refresh,
                    enabled = !uiState.isRefreshing,
                    onClick = { viewModel.loadData(showLoadingIndicator = false) }
                )
            }

            SmaOutlinedButton(
                text = "Return to Sign In",
                onClick = onBackToLogin
            )

            Spacer(Modifier.height(32.dp))
        }
    }
}

private data class VerificationUiConfig(
    val badgeText: String,
    val badgeIcon: ImageVector,
    val containerColor: Color,
    val contentColor: Color,
    val title: String,
    val description: String
)

@Composable
private fun AuditStepRow(
    stepNumber: String,
    title: String,
    desc: String,
    isDone: Boolean = false,
    isInProgress: Boolean = false,
    isPending: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val calmColors = CalmTheme.colors

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(
                    when {
                        isDone -> colors.primaryContainer
                        isInProgress -> colors.tertiaryContainer
                        else -> colors.surfaceVariant
                    },
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isDone) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Text(
                    text = stepNumber,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isInProgress) colors.onTertiaryContainer else colors.onSurfaceVariant
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}
