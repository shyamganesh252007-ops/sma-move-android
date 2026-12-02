package com.smamove.android.feature.movetrack

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaInfoCallout
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.CalmOnSuccessContainer
import com.smamove.android.ui.theme.CalmShapes
import com.smamove.android.ui.theme.CalmSuccessContainer
import com.smamove.android.ui.theme.CalmTheme
import kotlinx.coroutines.flow.MutableStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Summary screen for genuine, live on-device MediaPipe camera tracking sessions.
 *
 * Guarantees:
 * 1. Clearly distinguished from simulated evaluation summaries via explicit "LIVE MOVEMENT TRACKING SESSION" badge.
 * 2. Reflects only real active session duration; paused duration is excluded.
 * 3. Clearly distinguishes server-synchronized sessions from offline/locally completed sessions without UI compression.
 * 4. Never displays simulated metrics, muscle strength grading, or clinical diagnostic predictions.
 * 5. Reassures patient of strict on-device camera processing with zero image or video retention.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveMoveTrackSessionSummaryScreen(
    durationSeconds: Int,
    onNavigateHome: () -> Unit,
    viewModel: MoveTrackViewModel? = null
) {
    val dateStr = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.ENGLISH).format(Date())
    val formattedDuration = formatActiveDuration(durationSeconds)
    val colors = MaterialTheme.colorScheme
    val calmColors = CalmTheme.colors

    val sessionUiState by (viewModel?.sessionUiState ?: remember { MutableStateFlow<MoveTrackSessionUiState>(MoveTrackSessionUiState.Idle) }).collectAsState()
    val isServerSynced = (sessionUiState as? MoveTrackSessionUiState.Completed)?.isServerSynced ?: false
    val syncNote = (sessionUiState as? MoveTrackSessionUiState.Completed)?.syncNote

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Session Summary",
                onBack = onNavigateHome
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live Session Completion Banner Card
            CalmGlassSurface(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Session Identification Badge
                    SmaStatusChip(
                        text = "LIVE MOVEMENT TRACKING SESSION",
                        icon = Icons.Default.CheckCircle,
                        containerColor = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer
                    )

                    // Dedicated Sync Status Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CalmShapes.CardSubtle)
                            .background(colors.surface.copy(alpha = 0.85f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Record Status",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )

                        when {
                            sessionUiState is MoveTrackSessionUiState.Completing -> {
                                SmaStatusChip(
                                    text = "SYNCING WITH BACKEND...",
                                    icon = Icons.Default.CloudUpload,
                                    containerColor = colors.secondaryContainer,
                                    contentColor = colors.onSecondaryContainer
                                )
                            }
                            isServerSynced && (sessionUiState as? MoveTrackSessionUiState.Completed)?.session != null -> {
                                SmaStatusChip(
                                    text = "BACKEND SYNCED",
                                    icon = Icons.Default.CloudDone,
                                    containerColor = CalmSuccessContainer,
                                    contentColor = CalmOnSuccessContainer
                                )
                            }
                            else -> {
                                val isQueued = syncNote?.contains("queued", ignoreCase = true) == true
                                val isFailed = syncNote?.contains("fail", ignoreCase = true) == true
                                val chipText = when {
                                    isQueued -> "QUEUED FOR SYNC"
                                    isFailed -> "SYNC PENDING"
                                    else -> "SAVED LOCALLY"
                                }
                                val chipIcon = when {
                                    isQueued -> Icons.Default.CloudUpload
                                    isFailed -> Icons.Default.SyncProblem
                                    else -> Icons.Default.CloudOff
                                }
                                SmaStatusChip(
                                    text = chipText,
                                    icon = chipIcon,
                                    containerColor = colors.surfaceVariant,
                                    contentColor = colors.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Text(
                        text = "Session Complete",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )

                    Text(
                        text = if (isServerSynced) {
                            "Your on-device posture tracking session has concluded successfully and has been recorded in your care record. Camera resources have been released."
                        } else {
                            "Your on-device posture tracking session has concluded successfully and is saved locally. Camera resources have been released."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        lineHeight = 20.sp
                    )

                    if (syncNote != null && !isServerSynced) {
                        Text(
                            text = syncNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = dateStr,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Camera Inactive",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Real Active Tracking Overview Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge,
                color = colors.surface,
                tonalElevation = 1.dp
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
                        Text(
                            text = "Active Tracking Duration",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )

                        SmaStatusChip(
                            text = "Completed",
                            containerColor = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(colors.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        Column {
                            Text(
                                text = formattedDuration,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                            Text(
                                text = "Net active posture tracking time (excluding pauses)",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // System Tracking Stability (Technical Metric Neutrality, Non-Clinical)
            val sessionData = (sessionUiState as? MoveTrackSessionUiState.Completed)?.session
            val trackingQualityDisplay = sessionData?.displayTrackingQuality ?: "Not assessed"

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardSubtle,
                color = colors.surface,
                tonalElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "System Tracking Stability",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Technical landmark stability (non-clinical)",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }

                    SmaStatusChip(
                        text = trackingQualityDisplay,
                        containerColor = colors.surfaceVariant,
                        contentColor = colors.onSurface
                    )
                }
            }

            // On-Device Privacy & Ephemeral Processing Notice
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardSubtle,
                color = colors.surface,
                tonalElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(colors.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Strict On-Device Processing",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "All vision processing ran strictly in volatile memory using Google MediaPipe Pose Landmarker on your device. Zero camera video, photos, or raw body coordinates were recorded, saved to storage, or transmitted across the internet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // Clinical Non-Diagnostic Boundary Notice
            SmaInfoCallout(
                text = "Clinical Notice: MoveTrack provides voluntary posture guidance only. It does not calculate muscle strength scores, disease severity grading, or disease progression forecasts. Always consult your qualified neuromuscular care team for medical evaluations.",
                title = "Clinical Guidance Note",
                icon = Icons.Default.Info,
                containerColor = calmColors.softMist,
                contentColor = colors.primary
            )

            // Return to Dashboard Action Button
            SmaPrimaryButton(
                text = "Return to Dashboard",
                leadingIcon = Icons.Default.Check,
                onClick = onNavigateHome
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * Formats duration in seconds to human-readable text.
 * e.g., 45 -> "45 seconds", 75 -> "1 min 15 secs", 120 -> "2 mins"
 */
internal fun formatActiveDuration(durationSeconds: Int): String {
    val nonNegative = durationSeconds.coerceAtLeast(0)
    val mins = nonNegative / 60
    val secs = nonNegative % 60
    return when {
        mins == 0 -> "$secs second${if (secs != 1) "s" else ""}"
        secs == 0 -> "$mins minute${if (mins != 1) "s" else ""}"
        else -> "$mins min $secs sec"
    }
}
