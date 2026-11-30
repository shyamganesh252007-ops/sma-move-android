package com.smamove.android.feature.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaSecondaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.theme.*

@Composable
fun CheckInConfirmationScreen(
    viewModel: JournalViewModel,
    onNavigateHome: () -> Unit,
    onNavigateCarePlan: () -> Unit
) {
    val latest = viewModel.latestEntry
    val colors = MaterialTheme.colorScheme
    val energyLevel = latest?.let { entry ->
        entry.energyLevel.ifBlank { entry.mood }.takeIf { it.isNotBlank() }
    } ?: "Not available"
    val comfortLevel = latest?.comfortLevel?.takeIf { it.isNotBlank() } ?: "Not available"
    val fatigueLevel = latest?.fatigueLevel?.takeIf { it.isNotBlank() } ?: "Not available"
    val recordedAt = latest?.timestamp?.takeIf { it > 0L }?.let(viewModel::formatDate) ?: "Not available"

    Scaffold(
        containerColor = colors.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Success Icon
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .background(colors.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Success",
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(44.dp)
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = "Check-in Complete",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Your daily reflection has been recorded securely on your device for this session.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                lineHeight = 24.sp
            )

            Spacer(Modifier.height(28.dp))

            // Summary Card with CalmGlassSurface
            CalmGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge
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
                        Text(
                            text = "Recorded Summary",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        SmaStatusChip(
                            text = "Saved Locally (Encrypted)",
                            icon = Icons.Default.Lock,
                            containerColor = colors.secondaryContainer,
                            contentColor = colors.onSecondaryContainer
                        )
                    }

                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Energy Rating", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        Text(energyLevel, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Physical Comfort", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        Text(comfortLevel, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    }

                    if (!latest?.mobilityObservation.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Mobility Observation", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                            Text(latest?.mobilityObservation ?: "", fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        }
                    }

                    if (!latest?.respiratoryComfortObservation.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Respiratory Ease", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                            Text(latest?.respiratoryComfortObservation ?: "", fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Fatigue Level", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        Text(fatigueLevel, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Recorded At", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = recordedAt,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                    }
                }
            }

            Spacer(Modifier.height(32.dp))

            SmaPrimaryButton(
                text = "Back to Patient Dashboard",
                onClick = onNavigateHome
            )

            Spacer(Modifier.height(12.dp))

            SmaSecondaryButton(
                text = "View Care Plan Tasks",
                onClick = onNavigateCarePlan
            )
        }
    }
}

