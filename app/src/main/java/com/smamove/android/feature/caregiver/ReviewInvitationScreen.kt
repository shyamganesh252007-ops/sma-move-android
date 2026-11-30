package com.smamove.android.feature.caregiver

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.*

/**
 * Screen enabling patient to review, adjust permissions for, and approve or decline
 * an incoming caregiver connection request (Workflow C).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewInvitationScreen(
    onBack: () -> Unit,
    onApproved: () -> Unit,
    viewModel: CareCircleViewModel
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    // Retrieve selected pending request or fall back to first pending request in CareCircle
    val pendingRequest = uiState.selectedPendingRequest
        ?: uiState.careCircle.pendingRequests.firstOrNull()

    var permCarePlan by remember(pendingRequest) {
        mutableStateOf(pendingRequest?.canViewCarePlan ?: true)
    }
    var permSummaries by remember(pendingRequest) {
        mutableStateOf(pendingRequest?.canReceiveSummaries ?: true)
    }
    var permAssistance by remember(pendingRequest) {
        mutableStateOf(pendingRequest?.canEditAssistance ?: false)
    }

    val colors = MaterialTheme.colorScheme

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Review Request",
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
            if (pendingRequest == null) {
                // Empty state if no pending request
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.CardLarge,
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CalmBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "No Pending Requests",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "There are no pending caregiver requests awaiting your approval.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                        Button(
                            onClick = onBack,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                        ) {
                            Text("Back to CareCircle")
                        }
                    }
                }
            } else {
                val displayName = pendingRequest.caregiverName
                    ?: pendingRequest.caregiverEmail
                    ?: "Caregiver"
                val contactInfo = pendingRequest.contactNumber
                    ?: pendingRequest.caregiverEmail
                    ?: "Verified Account"
                val initials = displayName.take(2).uppercase()
                val relationshipId = if (pendingRequest.relationshipId > 0) pendingRequest.relationshipId else pendingRequest.id

                // Status Tag & ID
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SmaStatusChip(
                        text = "Pending Patient Approval",
                        icon = Icons.Default.Schedule,
                        containerColor = TerracottaTertiaryContainer,
                        contentColor = OnTerracottaTertiaryContainer
                    )
                    Text(
                        text = "ID: #REQ-$relationshipId",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.outline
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

                // Caregiver Summary Card (CalmGlassSurface)
                CalmGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.CardLarge
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(colors.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initials,
                                    color = colors.onPrimaryContainer,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Column {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = pendingRequest.relationshipType,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                                SmaStatusChip(
                                    text = contactInfo,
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
                                text = "Requested connection on ${pendingRequest.requestedAt ?: "recently"}. Only granted permissions will be accessible to this caregiver.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.outline,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                // Requested Permissions
                Text(
                    text = "Permission Scope",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.CardSubtle,
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CalmBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Daily Care Plan & Task Status", fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                                Text("View completed daily exercises and adherence.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                            Switch(
                                checked = permCarePlan,
                                onCheckedChange = { permCarePlan = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = colors.onPrimary, checkedTrackColor = colors.primary)
                            )
                        }

                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.35f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Weekly Wellbeing Summaries", fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                                Text("Receive digest of fatigue trends and comfort notes.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                            Switch(
                                checked = permSummaries,
                                onCheckedChange = { permSummaries = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = colors.onPrimary, checkedTrackColor = colors.primary)
                            )
                        }

                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.35f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Assist with Tasks", fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                                Text("Allow caregiver to mark assisted exercises as complete.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                            Switch(
                                checked = permAssistance,
                                onCheckedChange = { permAssistance = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = colors.onPrimary, checkedTrackColor = colors.primary)
                            )
                        }
                    }
                }

                // Actions
                SmaPrimaryButton(
                    text = if (uiState.isLoading) "Approving..." else "Approve & Connect Caregiver",
                    leadingIcon = Icons.Default.Check,
                    enabled = !uiState.isLoading,
                    onClick = {
                        viewModel.approvePendingRequest(
                            relationshipId = relationshipId,
                            canViewCarePlan = permCarePlan,
                            canReceiveSummaries = permSummaries,
                            canEditAssistance = permAssistance,
                            onSuccess = {
                                Toast.makeText(context, "$displayName approved.", Toast.LENGTH_SHORT).show()
                                onApproved()
                            }
                        )
                    }
                )

                SmaOutlinedButton(
                    text = "Decline Request",
                    enabled = !uiState.isLoading,
                    onClick = {
                        viewModel.rejectPendingRequest(
                            relationshipId = relationshipId,
                            onSuccess = {
                                Toast.makeText(context, "Request declined.", Toast.LENGTH_SHORT).show()
                                onBack()
                            }
                        )
                    }
                )
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}
