package com.smamove.android.feature.movetrack

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.History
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
import com.smamove.android.ui.animations.SmaMotion
import com.smamove.android.ui.animations.rememberSmaReducedMotion
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaAnimatedCard
import com.smamove.android.ui.components.SmaInfoCallout
import com.smamove.android.ui.components.SmaOutlinedButton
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
 * 5. Responsive layout that remains readable on narrow phone widths and large font scales.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LiveMoveTrackSessionSummaryScreen(
    durationSeconds: Int,
    onNavigateHome: () -> Unit,
    onOpenHistory: (() -> Unit)? = null,
    viewModel: MoveTrackViewModel? = null
) {
    val dateStr = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.ENGLISH).format(Date())
    val formattedDuration = formatActiveDuration(durationSeconds)
    val colors = MaterialTheme.colorScheme
    val calmColors = CalmTheme.colors
    val isReducedMotion = rememberSmaReducedMotion()

    val sessionUiState by (viewModel?.sessionUiState ?: remember { MutableStateFlow<MoveTrackSessionUiState>(MoveTrackSessionUiState.Idle) }).collectAsState()
    val completedState = sessionUiState as? MoveTrackSessionUiState.Completed
    val isServerSynced = completedState?.isServerSynced ?: false
    val syncNote = completedState?.syncNote

    val sessionData = completedState?.session
    val trackingQualityDisplay = sessionData?.displayTrackingQuality
        ?: completedState?.trackingQualitySummary?.takeIf { it.isNotBlank() }
        ?: "Not assessed"
    val stabilityPercent = sessionData?.consistencyPercentage ?: completedState?.consistencyPercentage

    val animatedStability by animateFloatAsState(
        targetValue = (stabilityPercent?.coerceIn(0, 100)?.div(100f)) ?: 0f,
        animationSpec = if (isReducedMotion) snap() else tween(durationMillis = SmaMotion.PROGRESS, easing = SmaMotion.STANDARD_EASING),
        label = "summaryTrackingStabilityProgress"
    )

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Session Summary",
                onBack = onNavigateHome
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
                // 1. Live Session Completion Header Card
                CalmGlassSurface(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SmaStatusChip(
                            text = "LIVE MOVEMENT TRACKING SESSION",
                            icon = Icons.Default.CheckCircle,
                            containerColor = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer
                        )

                        Text(
                            text = "Session Complete",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            modifier = Modifier.semantics { heading() }
                        )

                        Text(
                            text = if (isServerSynced) {
                                "Your on-device posture guidance session has concluded and been recorded in your care record. Camera resources have been released."
                            } else {
                                "Your on-device posture guidance session has concluded and is saved locally. Camera resources have been released."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            lineHeight = 20.sp
                        )

                        // Backend Sync Status Row (responsive FlowRow for narrow screens)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.CardSubtle,
                            color = colors.surface.copy(alpha = 0.88f)
                        ) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Record Sync",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )

                                when {
                                    sessionUiState is MoveTrackSessionUiState.Completing -> {
                                        SmaStatusChip(
                                            text = "SYNCING...",
                                            icon = Icons.Default.CloudUpload,
                                            containerColor = colors.secondaryContainer,
                                            contentColor = colors.onSecondaryContainer
                                        )
                                    }
                                    isServerSynced && sessionData != null -> {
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
                        }

                        if (syncNote != null && !isServerSynced) {
                            Text(
                                text = syncNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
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
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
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

                // 2. Active Tracking Duration Card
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
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Active Tracking Duration",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )

                            SmaStatusChip(
                                text = "Completed",
                                icon = Icons.Default.CheckCircle,
                                containerColor = CalmSuccessContainer,
                                contentColor = CalmOnSuccessContainer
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
                                    text = "Net active posture tracking time (pauses excluded)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // 3. Technical Tracking Stability Card (responsive, non-squeezed on narrow screens)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.CardLarge,
                    color = colors.surface,
                    tonalElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Technical Tracking Stability",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            modifier = Modifier.semantics { heading() }
                        )

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (stabilityPercent != null) {
                                Text(
                                    text = "${stabilityPercent.coerceIn(0, 100)}%",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.primary,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                            SmaStatusChip(
                                text = trackingQualityDisplay,
                                containerColor = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer
                            )
                        }

                        if (stabilityPercent != null) {
                            val clampedProgress = animatedStability.coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(colors.surfaceVariant)
                            ) {
                                if (clampedProgress > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(clampedProgress)
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(colors.primary)
                                    )
                                }
                            }
                        }

                        Text(
                            text = if (stabilityPercent != null) {
                                "Detected upper-body landmarks in ${stabilityPercent.coerceIn(0, 100)}% of valid active frames (excludes preparation, pauses, and errors). This is a technical camera and lighting metric, not a clinical assessment."
                            } else {
                                "Reflects technical camera and landmark visibility only (excludes preparation, pauses, and errors) — not a clinical assessment or strength score."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                    }
                }

                // 4. On-Device Privacy & Ephemeral Processing Notice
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

                // 5. Clinical Non-Diagnostic Boundary Notice
                SmaInfoCallout(
                    text = "Clinical Notice: MoveTrack provides voluntary posture guidance only. It does not prove clinical improvement, measure muscle strength, or assess disease progression. Always consult your neuromuscular care team for medical evaluations.",
                    title = "Clinical Guidance Note",
                    icon = Icons.Default.Info,
                    containerColor = calmColors.softMist,
                    contentColor = colors.primary
                )

                // 6. Actions
                if (onOpenHistory != null) {
                    SmaOutlinedButton(
                        text = "View Session History",
                        leadingIcon = Icons.Default.History,
                        onClick = onOpenHistory
                    )
                }

                SmaPrimaryButton(
                    text = "Return to Dashboard",
                    leadingIcon = Icons.Default.Check,
                    onClick = onNavigateHome
                )

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/**
 * Formats duration in seconds to human-readable text.
 * e.g., 45 -> "45 seconds", 75 -> "1 min 15 sec", 120 -> "2 minutes"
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
