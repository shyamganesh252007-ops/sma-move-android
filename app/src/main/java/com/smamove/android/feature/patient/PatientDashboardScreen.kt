package com.smamove.android.feature.patient

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.core.accessibility.AccessibilityAnnouncer
import com.smamove.android.core.accessibility.SmaPatientTabSwipeHint
import com.smamove.android.core.accessibility.smaPatientTabSwipeGesture
import com.smamove.android.core.network.dto.AppointmentData
import com.smamove.android.core.network.dto.CareTaskData
import com.smamove.android.core.network.dto.PatientDashboardResponseData
import com.smamove.android.feature.avatar.SmaAvatar
import com.smamove.android.feature.careplan.CarePlanTask
import com.smamove.android.feature.careplan.CarePlanViewModel
import com.smamove.android.feature.journal.JournalViewModel
import com.smamove.android.ui.animations.SmaMotion
import com.smamove.android.ui.animations.rememberSmaAnimationSpec
import com.smamove.android.ui.components.*
import com.smamove.android.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatientDashboardScreen(
    carePlanViewModel: CarePlanViewModel,
    journalViewModel: JournalViewModel,
    dashboardViewModel: PatientDashboardViewModel? = null,
    onOpenMoveTrack: () -> Unit = {},
    onOpenMoveTrackPrivacy: () -> Unit = {},
    onOpenCarePlan: () -> Unit = {},
    onOpenTaskDetails: (Int) -> Unit = {},
    onOpenJournal: () -> Unit = {},
    onOpenAppointments: () -> Unit = {},
    onOpenMedicalRecords: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenAccessibility: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val accessibilityState = LocalSmaAccessibility.current
    val uiState = dashboardViewModel?.uiState?.collectAsState()?.value
    val dashboardData = (uiState as? PatientDashboardUiState.Success)?.data

    val journalEntries by journalViewModel.entriesState.collectAsState()
    val sevenDaysAgo = remember { System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000 }
    val weeklyReflectionsCount = remember(journalEntries) {
        journalEntries.count { it.timestamp >= sevenDaysAgo }
    }

    val tasks = carePlanViewModel.tasks
    val completedCount by remember(dashboardData, carePlanViewModel.completedCount) {
        derivedStateOf {
            dashboardData?.carePlan?.completedTasks ?: carePlanViewModel.completedCount
        }
    }
    val totalCount = dashboardData?.carePlan?.totalTasks ?: tasks.size
    val progress = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = rememberSmaAnimationSpec(SmaMotion.PROGRESS_RING),
        label = "careProgress"
    )
    val progressPercent = (animatedProgress * 100).toInt()
    val encouragingMessage by remember(completedCount, totalCount) {
        derivedStateOf {
            when {
                totalCount == 0 -> "No tasks scheduled for today."
                completedCount == totalCount -> "All tasks completed! Wonderful effort today."
                completedCount > 0 -> "Making steady progress! Keep going."
                else -> "Ready when you are. Take it one step at a time."
            }
        }
    }
    val dateLabel = remember(dashboardData) {
        dashboardData?.currentDate ?: SimpleDateFormat("EEEE, d MMMM", Locale.ENGLISH).format(Date())
    }

    val onTabNavigate: (SmaNavDestination) -> Unit = { destination ->
        when (destination) {
            SmaNavDestination.HOME -> Unit
            SmaNavDestination.CARE_PLAN -> onOpenCarePlan()
            SmaNavDestination.WELLBEING -> onOpenJournal()
            SmaNavDestination.PROFILE -> onOpenProfile()
        }
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "SMA-Move",
                onOpenAccessibility = onOpenAccessibility,
                onOpenPrivacy = onOpenPrivacy,
                onOpenProfile = onOpenProfile
            )
        },
        bottomBar = {
            SmaBottomNavigationBar(
                currentDestination = SmaNavDestination.HOME,
                onNavigate = onTabNavigate
            )
        }
    ) { innerPadding ->
        when (uiState) {
            is PatientDashboardUiState.Loading -> {
                DashboardLoadingState(modifier = Modifier.padding(innerPadding))
            }
            is PatientDashboardUiState.Error -> {
                DashboardErrorState(
                    message = uiState.message,
                    onRetry = { dashboardViewModel?.retry() },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            is PatientDashboardUiState.Empty -> {
                DashboardEmptyState(
                    onRefresh = { dashboardViewModel?.loadDashboard(forceRefresh = true) },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            is PatientDashboardUiState.Success, null -> {
                CalmDecorativeBackdrop(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .smaPatientTabSwipeGesture(
                            currentDestination = SmaNavDestination.HOME,
                            accessibilityState = accessibilityState,
                            onNavigate = onTabNavigate
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(22.dp)
                    ) {
                        SmaPatientTabSwipeHint(
                            currentDestination = SmaNavDestination.HOME,
                            onNavigate = onTabNavigate
                        )

                        CalmSectionEntrance {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = dateLabel.uppercase(Locale.ENGLISH),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.primary,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
                                )
                                Text(
                                    text = if (!dashboardData?.patient?.fullName.isNullOrBlank()) {
                                        "Hello, ${dashboardData?.patient?.fullName}."
                                    } else {
                                        "Your care, at your pace."
                                    },
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = colors.onBackground,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.semantics { heading() }
                                )
                                Text(
                                    text = "A calmer place to organise the things that matter today.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.onSurfaceVariant
                                )
                            }

                            Spacer(Modifier.width(16.dp))

                            // Use only the authenticated patient's identity from the dashboard response.
                            val patient = dashboardData?.patient
                            if (patient != null && patient.id > 0 && patient.fullName.isNotBlank()) {
                                SmaAvatar(
                                    userId = patient.id,
                                    role = "patient",
                                    fullName = patient.fullName,
                                    size = 56.dp,
                                    showEditBadge = false,
                                    onClick = onOpenProfile,
                                    contentDescription = "Profile photo for ${patient.fullName}. Tap to open profile settings."
                                )
                            } else {
                                IconButton(
                                    onClick = onOpenProfile,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .semantics {
                                            contentDescription = "Open profile settings"
                                        }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccountCircle,
                                        contentDescription = null,
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.size(48.dp)
                                    )
                                }
                            }
                        }
                        }

                        DashboardHeroCard(patientName = dashboardData?.patient?.fullName)

                        // Feature 3: Home Quick Actions
                        HomeQuickActionsCard(
                            onOpenCarePlan = onOpenCarePlan,
                            onOpenJournal = onOpenJournal,
                            onOpenMedicalRecords = onOpenMedicalRecords,
                            onOpenMoveTrack = onOpenMoveTrack
                        )

                        // Feature 2: Weekly Reflection Summary (displayed when reflections exist)
                        if (weeklyReflectionsCount > 0) {
                            WeeklyReflectionHomeCard(
                                reflectionCount = weeklyReflectionsCount,
                                onClick = onOpenJournal
                            )
                        }

                        // Today's Progress is derived dynamically from the current care-plan data, never hard-coded.
                        TodaysProgressCard(
                            tasks = tasks,
                            completedCount = completedCount,
                            totalCountOverride = dashboardData?.carePlan?.totalTasks,
                            animatedProgress = animatedProgress,
                            progressPercent = progressPercent,
                            encouragingMessage = encouragingMessage,
                            onOpenCarePlan = onOpenCarePlan
                        )

                        MoveTrackCard(
                            onStart = onOpenMoveTrack,
                            onPrivacy = onOpenMoveTrackPrivacy,
                            totalSessionsCompleted = dashboardData?.movetrack?.totalSessionsCompleted ?: 0,
                            cameraConsentGranted = dashboardData?.movetrack?.cameraConsentGranted ?: false
                        )

                        // Next Scheduled Appointment (if available from PHP/MariaDB)
                        if (dashboardData?.nextAppointment != null) {
                            UpcomingAppointmentCard(
                                appointment = dashboardData.nextAppointment,
                                onClick = onOpenAppointments
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            val previewTasks = remember(dashboardData, tasks) {
                                if (dashboardData != null) {
                                    dashboardData.carePlan.tasksPreview.map { it.toCarePlanTask() }
                                } else {
                                    tasks.take(3)
                                }
                            }
                            val remainingCount = dashboardData?.carePlan?.remainingCount
                                ?: tasks.count { !it.isCompleted }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Today's tasks",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.onBackground,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.semantics { heading() }
                                )
                                Text(
                                    "$remainingCount remaining",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant
                                )
                            }

                            if (previewTasks.isEmpty()) {
                                EmptyTasksCard(onOpenCarePlan)
                            } else {
                                previewTasks.forEach { task ->
                                    CareTaskDashboardRow(
                                        task = task,
                                        onToggle = {
                                            val nextState = !task.isCompleted
                                            carePlanViewModel.toggleTask(task.id)
                                            dashboardViewModel?.loadDashboard(forceRefresh = true)
                                            AccessibilityAnnouncer.announceTaskToggled(context, task.title, nextState)
                                        },
                                        onOpenDetails = { onOpenTaskDetails(task.id) }
                                    )
                                }
                                val totalTasksCount = dashboardData?.carePlan?.totalTasks ?: tasks.size
                                TextButton(
                                    onClick = onOpenCarePlan,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("See all $totalTasksCount tasks")
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                "Your support space",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.onBackground,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.semantics { heading() }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val wellbeingSubtitle = if (dashboardData?.wellbeing?.hasCheckedInToday == true) {
                                    val moodText = dashboardData.wellbeing.latestEntry?.mood
                                    if (!moodText.isNullOrBlank()) "Checked in today • $moodText" else "Checked in today"
                                } else {
                                    "Check in with yourself"
                                }
                                SupportShortcut(
                                    modifier = Modifier.weight(1f),
                                    title = "Wellbeing",
                                    subtitle = wellbeingSubtitle,
                                    icon = Icons.Default.Favorite,
                                    onClick = onOpenJournal
                                )
                                val appointmentSubtitle = if (dashboardData?.nextAppointment != null) {
                                    "Next: ${dashboardData.nextAppointment.appointmentDate}"
                                } else {
                                    "View your visits"
                                }
                                SupportShortcut(
                                    modifier = Modifier.weight(1f),
                                    title = "Appointments",
                                    subtitle = appointmentSubtitle,
                                    icon = Icons.Default.Event,
                                    onClick = onOpenAppointments
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                SupportShortcut(
                                    modifier = Modifier.weight(1f),
                                    title = "Medical Records",
                                    subtitle = "Prescriptions & reports",
                                    icon = Icons.Default.Description,
                                    onClick = onOpenMedicalRecords
                                )
                                val emergencyContact = dashboardData?.patient?.emergencyContact
                                if (!emergencyContact?.name.isNullOrBlank()) {
                                    SupportShortcut(
                                        modifier = Modifier.weight(1f),
                                        title = "Emergency",
                                        subtitle = "${emergencyContact?.name}: ${emergencyContact?.phone ?: "On file"}",
                                        icon = Icons.Default.Phone,
                                        onClick = {}
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }

                        Text(
                            "SMA-Move supports care organisation and personal tracking. It does not replace advice from your healthcare professional.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp, bottom = 28.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodaysProgressCard(
    tasks: List<CarePlanTask>,
    completedCount: Int,
    totalCountOverride: Int? = null,
    animatedProgress: Float,
    progressPercent: Int,
    encouragingMessage: String,
    onOpenCarePlan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val accessibilityState = LocalSmaAccessibility.current
    val totalCount = totalCountOverride ?: tasks.size
    val hasTasks = totalCount > 0

    val cardDescription = if (hasTasks) {
        "Today's Progress: $completedCount of $totalCount care tasks completed, $progressPercent percent. $encouragingMessage. Tap to open care plan."
    } else {
        "Today's Progress: No care tasks scheduled today. Tap to open care plan."
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .calmPressClickable(onClick = onOpenCarePlan, role = Role.Button)
            .semantics {
                this.role = Role.Button
                this.contentDescription = cardDescription
            },
        shape = CalmShapes.CardLarge,
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(
            width = if (accessibilityState.highContrast) 2.dp else 1.dp,
            color = if (accessibilityState.highContrast) colors.outline else colors.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header: Overline + Title + Completed vs Total Task Count alongside Circular Progress
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "DAILY CARE RHYTHM",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )

                    Text(
                        text = "Today's Progress",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )

                    Text(
                        text = if (hasTasks) {
                            "$completedCount of $totalCount care tasks completed"
                        } else {
                            "No care tasks scheduled today"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }

                Spacer(Modifier.width(12.dp))

                // Circular Progress Indicator / Badge
                Box(
                    modifier = Modifier.size(68.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (hasTasks) {
                        CalmProgressRing(
                            progress = animatedProgress,
                            modifier = Modifier.fillMaxSize(),
                            color = colors.primary,
                            trackColor = colors.surfaceVariant,
                            strokeWidth = 6.dp,
                            contentDescription = "$progressPercent percent of today's care tasks"
                        )
                        Text(
                            text = "$progressPercent%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(colors.surfaceVariant.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.EventBusy,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }

            // Horizontal Progress Bar
            if (hasTasks) {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = colors.primary,
                    trackColor = colors.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
            }

            // Encouraging Message Surface
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = if (hasTasks && completedCount == totalCount) {
                    colors.primaryContainer.copy(alpha = 0.6f)
                } else {
                    colors.surfaceVariant.copy(alpha = 0.5f)
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when {
                            !hasTasks -> Icons.Default.Info
                            completedCount == totalCount -> Icons.Default.CheckCircle
                            completedCount > 0 -> Icons.Default.TrendingUp
                            else -> Icons.Default.WbSunny
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (hasTasks && completedCount == totalCount) {
                            colors.primary
                        } else {
                            colors.onSurfaceVariant
                        }
                    )
                    Text(
                        text = encouragingMessage,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = if (hasTasks && completedCount == totalCount) {
                            colors.onPrimaryContainer
                        } else {
                            colors.onSurfaceVariant
                        }
                    )
                }
            }

            // Non-diagnostic informational note
            Text(
                text = "Routine progress is for personal daily care organisation and is not a clinical or medical measurement.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.outline
            )

            // Action Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "View care plan details",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun DashboardHeroCard(patientName: String? = null) {
    val colors = MaterialTheme.colorScheme
    val calmColors = CalmTheme.colors
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CalmShapes.Feature,
        colors = CardDefaults.cardColors(containerColor = colors.primary)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            calmColors.deepOcean,
                            calmColors.deepOcean.copy(alpha = 0.94f),
                            calmColors.mutedSage.copy(alpha = 0.82f)
                        )
                    )
                )
                .padding(22.dp)
        ) {
            // Decorative layered rings create depth without implying a clinical 3D scan.
            Box(
                modifier = Modifier
                    .size(170.dp)
                    .align(Alignment.CenterEnd)
                    .offset(x = 34.dp, y = 22.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.07f))
            )
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .align(Alignment.CenterEnd)
                    .offset(x = 12.dp, y = 22.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        if (!patientName.isNullOrBlank()) "WELCOME, ${patientName.uppercase(Locale.ENGLISH)}" else "WELCOME TO YOUR CARE SPACE",
                        color = Color.White.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        if (!patientName.isNullOrBlank()) "Small steps, $patientName.\nYour own rhythm." else "Small steps.\nYour own rhythm.",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 30.sp
                    )
                    Text(
                        "Support that moves with you.",
                        color = Color.White.copy(alpha = 0.88f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Favorite,
                        contentDescription = "Care and wellbeing",
                        tint = Color.White,
                        modifier = Modifier.size(43.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MoveTrackCard(
    onStart: () -> Unit,
    onPrivacy: () -> Unit,
    totalSessionsCompleted: Int = 0,
    cameraConsentGranted: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CalmShapes.CardLarge,
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(
            width = if (LocalSmaAccessibility.current.highContrast) 2.dp else 1.dp,
            color = if (LocalSmaAccessibility.current.highContrast) colors.outline else colors.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CalmShapes.Control)
                        .background(colors.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.AccessibilityNew,
                        contentDescription = null,
                        tint = colors.primary
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "MoveTrack",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    val sessionsText = if (totalSessionsCompleted > 0) {
                        "$totalSessionsCompleted session${if (totalSessionsCompleted == 1) "" else "s"} completed"
                    } else {
                        "Optional movement support"
                    }
                    Text(
                        sessionsText,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Surface(
                    color = colors.surfaceVariant,
                    shape = CalmShapes.Chip
                ) {
                    val badgeLabel = if (cameraConsentGranted) "CONSENT: ACTIVE" else "OPTIONAL"
                    Text(
                        badgeLabel,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                "Explore an optional posture and mobility check. Camera access requires your permission. No camera recording should be assumed to be active unless the app explicitly tells you it is.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                lineHeight = 21.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SmaPrimaryButton(
                    text = "Explore",
                    leadingIcon = Icons.Default.PlayArrow,
                    onClick = onStart,
                    modifier = Modifier.weight(1f)
                )
                SmaOutlinedButton(
                    text = "Privacy & consent",
                    onClick = onPrivacy,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun EmptyTasksCard(onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    CalmCard(
        modifier = Modifier.fillMaxWidth(),
        shape = CalmShapes.CardSubtle,
        containerColor = colors.surface,
        borderColor = colors.outlineVariant,
        onClick = onOpen
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.EventNote, null, tint = colors.primary)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("No tasks to show", fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                Text("Open your care plan to review its current contents.", color = colors.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, null, tint = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun SupportShortcut(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    CalmCard(
        modifier = modifier,
        shape = CalmShapes.Card,
        containerColor = colors.surface,
        borderColor = colors.outlineVariant,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = colors.primary)
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CareTaskDashboardRow(
    task: CarePlanTask,
    onToggle: () -> Unit,
    onOpenDetails: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val accessibility = LocalSmaAccessibility.current
    val cardColor by animateColorAsState(
        targetValue = if (task.isCompleted) colors.surfaceVariant else colors.surface,
        animationSpec = tween(220),
        label = "taskCardColor"
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CalmShapes.CardSubtle,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(
            width = if (accessibility.highContrast) 2.dp else 1.dp,
            color = if (accessibility.highContrast) colors.outline else colors.outlineVariant.copy(alpha = 0.6f)
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggle,
                modifier = Modifier.size(48.dp).semantics {
                    contentDescription = "Toggle ${task.title}"
                    stateDescription = if (task.isCompleted) "Completed" else "Not completed"
                    role = Role.Checkbox
                }
            ) {
                Box(
                    modifier = Modifier.size(34.dp).clip(CircleShape)
                        .background(if (task.isCompleted) colors.primary else colors.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (task.isCompleted) {
                        Icon(Icons.Default.Check, null, tint = colors.onPrimary)
                    } else {
                        Icon(Icons.Default.Circle, null, tint = colors.outline.copy(alpha = 0.5f), modifier = Modifier.size(13.dp))
                    }
                }
            }
            Column(
                modifier = Modifier.weight(1f).calmPressClickable(onClick = onOpenDetails, role = Role.Button).padding(horizontal = 7.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        task.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(task.scheduledTime, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
                Text(
                    task.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onOpenDetails,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "View details for ${task.title}",
                    tint = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun UpcomingAppointmentCard(
    appointment: AppointmentData,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    CalmCard(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                this.role = Role.Button
                this.contentDescription = "Upcoming appointment with ${appointment.specialistName} on ${appointment.appointmentDate} at ${appointment.appointmentTime}. Tap to open appointments."
            },
        shape = CalmShapes.Card,
        containerColor = colors.surface,
        borderColor = colors.outlineVariant,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Event,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "NEXT APPOINTMENT",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = appointment.specialistName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface
                )
                Text(
                    text = "${appointment.appointmentDate} at ${appointment.appointmentTime} • ${appointment.sessionType}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DashboardLoadingState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CalmLoadingIndicator(message = "Loading your care space...")
        }
    }
}

@Composable
private fun DashboardErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Unable to load dashboard",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Retry")
                }
            }
        }
    }
}

@Composable
private fun DashboardEmptyState(
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Inbox,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "No records to display",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "No dashboard records were found for your account. Please check back later or refresh.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onRefresh,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Refresh")
                }
            }
        }
    }
}

private fun CareTaskData.toCarePlanTask(): CarePlanTask = CarePlanTask(
    id = id,
    title = title,
    description = description ?: "",
    category = category ?: "General",
    duration = durationText ?: "15 mins",
    scheduledTime = scheduledTime ?: "09:00 AM",
    verifiedBy = prescribedBy ?: "Prescribed Regimen",
    isCompleted = isCompleted
)

@Composable
private fun HomeQuickActionsCard(
    onOpenCarePlan: () -> Unit,
    onOpenJournal: () -> Unit,
    onOpenMedicalRecords: () -> Unit,
    onOpenMoveTrack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val accessibility = LocalSmaAccessibility.current

    CalmGlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = CalmShapes.Card,
        shadowElevation = if (accessibility.highContrast) 2.dp else 4.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "QUICK ACTIONS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = colors.primary,
                letterSpacing = 1.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionItem(
                    title = "Care Plan",
                    icon = Icons.AutoMirrored.Filled.Assignment,
                    onClick = onOpenCarePlan,
                    modifier = Modifier.weight(1f)
                )
                QuickActionItem(
                    title = "Check-in",
                    icon = Icons.Default.Favorite,
                    onClick = onOpenJournal,
                    modifier = Modifier.weight(1f)
                )
                QuickActionItem(
                    title = "Records",
                    icon = Icons.Default.Description,
                    onClick = onOpenMedicalRecords,
                    modifier = Modifier.weight(1f)
                )
                QuickActionItem(
                    title = "MoveTrack",
                    icon = Icons.Default.Videocam,
                    onClick = onOpenMoveTrack,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun QuickActionItem(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val accessibility = LocalSmaAccessibility.current
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .heightIn(min = 72.dp)
            .clip(CalmShapes.Control)
            .calmPressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick
            )
            .focusable()
            .semantics {
                this.role = Role.Button
                contentDescription = "$title shortcut"
            },
        shape = CalmShapes.Control,
        color = if (accessibility.highContrast) colors.surfaceVariant else colors.primaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(
            width = if (accessibility.highContrast) 2.dp else 1.dp,
            color = if (accessibility.highContrast) colors.outline else colors.primary.copy(alpha = 0.22f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WeeklyReflectionHomeCard(
    reflectionCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val accessibility = LocalSmaAccessibility.current

    CalmCard(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                this.role = Role.Button
                contentDescription = "Weekly reflection: $reflectionCount check-in${if (reflectionCount != 1) "s" else ""} in the past 7 days. Tap to open Wellbeing Journal."
            },
        shape = CalmShapes.Card,
        isGlass = !accessibility.highContrast,
        containerColor = colors.surfaceVariant,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(colors.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Insights,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Weekly Reflection Summary",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface
                )
                Text(
                    text = "$reflectionCount check-in${if (reflectionCount != 1) "s" else ""} recorded in the past 7 days. Tap to review your personal comfort trends.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = colors.outline
            )
        }
    }
}
