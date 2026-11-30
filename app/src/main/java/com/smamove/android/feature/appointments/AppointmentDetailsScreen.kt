
package com.smamove.android.feature.appointments

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppointmentDetailsScreen(
    viewModel: AppointmentViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val uriHandler = LocalUriHandler.current
    val colors = MaterialTheme.colorScheme

    val selectedAppointment =
        uiState.selectedAppointment ?: uiState.appointments.firstOrNull()

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Appointment Details",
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
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {

            // Error state (shown when empty and not actively refreshing)
            if (
                uiState.errorMessage != null &&
                uiState.appointments.isEmpty() &&
                !uiState.isLoadingAppointments
            ) {
                AppointmentErrorCard(
                    message = uiState.errorMessage
                        ?: "Something went wrong. Please check your network connection and try again.",
                    onRetry = {
                        viewModel.clearMessages()
                        viewModel.loadAppointments()
                    }
                )
            }

            // Empty state (retained persistently during refresh with inline button indicator)
            else if (uiState.appointments.isEmpty()) {
                AppointmentEmptyStateCard(
                    isLoading = uiState.isLoadingAppointments,
                    onRefresh = {
                        viewModel.clearMessages()
                        viewModel.loadAppointments()
                    }
                )
            }

            else {
                // Appointment list
                Text(
                    text = "Your Appointments",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground
                )

                uiState.appointments.forEach { appointment ->

                    val isSelected =
                        selectedAppointment?.id == appointment.id

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CalmShapes.CardSubtle)
                            .clickable(
                                enabled = !uiState.isLoadingDetails
                            ) {
                                viewModel.loadAppointmentDetails(
                                    appointment.id
                                )
                            },
                        shape = CalmShapes.CardSubtle,
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) {
                                colors.primaryContainer.copy(alpha = 0.5f)
                            } else {
                                colors.surface
                            }
                        ),
                        border = if (isSelected) {
                            androidx.compose.foundation.BorderStroke(
                                1.5.dp,
                                colors.primary
                            )
                        } else {
                            androidx.compose.foundation.BorderStroke(
                                1.dp,
                                CalmBorder
                            )
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(
                                        colors.primaryContainer,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Event,
                                    contentDescription = null,
                                    tint = colors.primary
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = appointment.specialistName,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface
                                )

                                Text(
                                    text = appointment.appointmentDate,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )

                                Text(
                                    text = appointment.sessionType,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }

                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Selected appointment",
                                    tint = colors.primary
                                )
                            }
                        }
                    }
                }

                if (uiState.isLoadingDetails) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = colors.primary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Loading appointment details...",
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                // Selected appointment details
                if (selectedAppointment != null) {

                    val appointment = selectedAppointment

                    // Appointment status banner with CalmGlassSurface
                    CalmGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.CardLarge
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SmaStatusChip(
                                text = appointment.status
                                    .replaceFirstChar { it.uppercase() },
                                icon = Icons.Default.Info,
                                containerColor = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer
                            )

                            Text(
                                text = appointment.sessionType,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )

                            Text(
                                text = "Appointment information provided by SMA-Move.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )

                            val meetingLink = appointment.meetingLink
                                ?.takeIf {
                                    it.startsWith(
                                        "https://",
                                        ignoreCase = true
                                    )
                                }

                            if (meetingLink != null) {
                                Button(
                                    onClick = {
                                        runCatching {
                                            uriHandler.openUri(meetingLink)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primary
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Videocam,
                                        contentDescription = null
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Join Appointment")
                                }
                            } else {
                                Text(
                                    text = "A meeting link is not currently available.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Specialist information
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.CardLarge,
                        colors = CardDefaults.cardColors(
                            containerColor = colors.surface
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CalmBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "Healthcare Professional",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .background(
                                            colors.primaryContainer,
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = colors.onPrimaryContainer,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }

                                Column {
                                    Text(
                                        text = appointment.specialistName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface
                                    )

                                    Text(
                                        text = appointment.specialistTitle
                                            ?: "Healthcare Professional",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }

                            HorizontalDivider(
                                color = colors.outlineVariant.copy(alpha = 0.4f)
                            )

                            AppointmentInfoRow(
                                icon = Icons.Default.Event,
                                label = "Appointment Date",
                                value = appointment.appointmentDate
                            )

                            AppointmentInfoRow(
                                icon = Icons.Default.CalendarMonth,
                                label = "Appointment Time",
                                value = appointment.appointmentTime
                            )

                            AppointmentInfoRow(
                                icon = Icons.Default.Videocam,
                                label = "Appointment Type",
                                value = appointment.sessionType
                            )
                        }
                    }

                    // Preparation notes from backend
                    val preparationNotes = appointment.preparationNotes
                        ?.takeIf { it.isNotBlank() }

                    if (preparationNotes != null) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.CardLarge,
                            colors = CardDefaults.cardColors(
                                containerColor = colors.surface
                            ),
                            border = androidx.compose.foundation.BorderStroke(1.dp, CalmBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Preparation Notes",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface
                                )

                                Text(
                                    text = preparationNotes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Details loading/error feedback
                    if (uiState.errorMessage != null) {
                        Text(
                            text = uiState.errorMessage!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Privacy and data notice
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = colors.primary
                    )

                    Text(
                        text = "Appointment details are retrieved from your SMA-Move account. Meeting access is shown only when an authorized link is provided.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun AppointmentInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(
                    colors.surfaceVariant.copy(alpha = 0.5f),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.outline
            )

            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
        }
    }
}

@Composable
private fun AppointmentEmptyStateCard(
    isLoading: Boolean,
    onRefresh: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CalmShapes.CardLarge,
        colors = CardDefaults.cardColors(
            containerColor = colors.surface
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, CalmBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(colors.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = "No Scheduled Appointments",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Your clinical appointments, specialist consultations, and therapy visits will appear here once scheduled by your healthcare team.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Button(
                onClick = onRefresh,
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    disabledContainerColor = colors.primary.copy(alpha = 0.65f)
                ),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .semantics {
                        role = Role.Button
                        contentDescription = if (isLoading) "Checking appointment schedule" else "Refresh appointment schedule"
                    }
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = colors.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Checking Schedule...",
                        color = colors.onPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = colors.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Refresh Schedule",
                        color = colors.onPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun AppointmentErrorCard(
    message: String,
    onRetry: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CalmShapes.CardLarge,
        colors = CardDefaults.cardColors(
            containerColor = ClinicalErrorContainer.copy(alpha = 0.35f)
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalError.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(ClinicalErrorContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CloudOff,
                    contentDescription = null,
                    tint = ClinicalError,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = "Unable to Connect to Server",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                textAlign = TextAlign.Center
            )

            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary
                ),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Retry connecting to appointment server"
                    }
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Retry Connection",
                    color = colors.onPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
