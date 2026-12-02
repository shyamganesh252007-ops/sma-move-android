package com.smamove.android.feature.careplan

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.core.accessibility.AccessibilityAnnouncer
import com.smamove.android.core.accessibility.SmaPatientTabSwipeHint
import com.smamove.android.core.accessibility.smaPatientTabSwipeGesture
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaBottomNavigationBar
import com.smamove.android.ui.components.SmaInfoCallout
import com.smamove.android.ui.components.SmaNavDestination
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CarePlanScreen(
    viewModel: CarePlanViewModel,
    onBack: () -> Unit,
    onOpenTaskDetails: (Int) -> Unit = {},
    onNavigateHome: () -> Unit = {},
    onNavigateJournal: () -> Unit = {},
    onNavigateProfile: () -> Unit = {}
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val calmColors = CalmTheme.colors
    val accessibilityState = LocalSmaAccessibility.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val tasks = viewModel.tasks
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val completedCount by remember {
        derivedStateOf { viewModel.completedCount }
    }
    val progress = if (tasks.isEmpty()) 0f else completedCount.toFloat() / tasks.size
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "CarePlanProgress"
    )

    var selectedFilter by remember { mutableStateOf("All") }
    val categories = listOf("All", "Respiratory care", "Positioning", "Hydration", "Wellbeing", "Care coordination")

    val filteredTasks = remember(selectedFilter, tasks) {
        if (selectedFilter == "All") tasks
        else tasks.filter { it.category.contains(selectedFilter, ignoreCase = true) }
    }

    val onTabNavigate: (SmaNavDestination) -> Unit = { dest ->
        when (dest) {
            SmaNavDestination.HOME -> onNavigateHome()
            SmaNavDestination.CARE_PLAN -> Unit
            SmaNavDestination.HEALTH -> onNavigateJournal()
            SmaNavDestination.PROFILE -> onNavigateProfile()
        }
    }

    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            SmaTopAppBar(
                title = "Daily Care Plan",
                onBack = onBack
            )
        },
        bottomBar = {
            SmaBottomNavigationBar(
                currentDestination = SmaNavDestination.CARE_PLAN,
                onNavigate = onTabNavigate
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .smaPatientTabSwipeGesture(
                    currentDestination = SmaNavDestination.CARE_PLAN,
                    accessibilityState = accessibilityState,
                    onNavigate = onTabNavigate
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SmaPatientTabSwipeHint(
                    currentDestination = SmaNavDestination.CARE_PLAN,
                    onNavigate = onTabNavigate
                )

                // Context header
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "TODAY'S SCHEDULE",
                        color = colors.primary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "Today's Care Plan",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = if (tasks.isEmpty()) {
                            "Your care tasks will appear here when added to your care plan."
                        } else {
                            "Check off tasks as completed or tap instructions to view details."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }

                // Progress Banner in CalmGlassSurface
                CalmGlassSurface(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Daily Progress",
                                color = colors.onSurface,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    isLoading && tasks.isEmpty() -> "Loading schedule..."
                                    errorMessage != null && tasks.isEmpty() -> "Sync issue"
                                    tasks.isEmpty() -> "No tasks scheduled"
                                    else -> "$completedCount of ${tasks.size} done"
                                },
                                color = colors.primary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (tasks.isNotEmpty()) {
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape),
                                color = colors.primary,
                                trackColor = colors.primary.copy(alpha = 0.2f)
                            )
                        }

                        Text(
                            text = when {
                                isLoading && tasks.isEmpty() -> "Checking for prescribed care tasks from your care team..."
                                errorMessage != null && tasks.isEmpty() -> "Could not refresh care plan. Please check your network connection."
                                tasks.isEmpty() -> "Your care tasks will appear here when added to your care plan."
                                else -> viewModel.getEncouragingMessage()
                            },
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                // Category Filter Chips
                if (tasks.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        categories.forEach { category ->
                            val isSelected = selectedFilter == category
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedFilter = category },
                                label = { Text(category) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.primaryContainer,
                                    selectedLabelColor = colors.onPrimaryContainer,
                                    containerColor = colors.surface,
                                    labelColor = colors.onSurfaceVariant
                                ),
                                shape = CalmShapes.Control,
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                // Task List Section
                if (tasks.isEmpty()) {
                    if (isLoading) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.CardLarge,
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(36.dp),
                                    color = colors.primary,
                                    strokeWidth = 3.dp
                                )
                                Text(
                                    text = "Loading today's care plan...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    } else if (errorMessage != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.CardLarge,
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.error.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SyncProblem,
                                    contentDescription = null,
                                    tint = colors.error,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "Unable to load care plan",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = errorMessage ?: "A network connection error occurred.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                SmaPrimaryButton(
                                    text = "Retry Loading",
                                    leadingIcon = Icons.Default.Refresh,
                                    onClick = { viewModel.loadTasks() },
                                    modifier = Modifier.fillMaxWidth(0.6f)
                                )
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.CardLarge,
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EventNote,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "No care tasks scheduled today.",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Your care tasks will appear here when added to your care plan.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                SmaOutlinedButton(
                                    text = "Check for Updates",
                                    leadingIcon = Icons.Default.Refresh,
                                    onClick = { viewModel.loadTasks() },
                                    modifier = Modifier.fillMaxWidth(0.6f)
                                )
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Care Tasks (${filteredTasks.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                modifier = Modifier.semantics { heading() }
                            )
                            if (selectedFilter != "All") {
                                Text(
                                    text = "Filtered by $selectedFilter",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.outline
                                )
                            }
                        }

                        if (filteredTasks.isEmpty()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = CalmShapes.CardSubtle,
                                color = colors.surface,
                                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FilterListOff,
                                        contentDescription = null,
                                        tint = colors.outline,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "No tasks under '$selectedFilter'",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        text = "Clear the category filter to view all scheduled care tasks.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            filteredTasks.forEach { task ->
                                CareTaskCard(
                                    task = task,
                                    onToggle = {
                                        val willBeCompleted = !task.isCompleted
                                        viewModel.toggleTask(task.id)
                                        AccessibilityAnnouncer.announceTaskToggled(context, task.title, willBeCompleted)

                                        if (willBeCompleted) {
                                            coroutineScope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                val result = snackbarHostState.showSnackbar(
                                                    message = "Completed: ${task.title}",
                                                    actionLabel = "Undo",
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (result == SnackbarResult.ActionPerformed) {
                                                    viewModel.toggleTask(task.id)
                                                    AccessibilityAnnouncer.announceTaskToggled(context, task.title, false)
                                                }
                                            }
                                        }
                                    },
                                    onOpenDetails = { onOpenTaskDetails(task.id) }
                                )
                            }
                        }
                    }
                }

                // Bottom clearance for floating bottom navigation bar
                Spacer(Modifier.height(96.dp))
            }
        }
    }
}

@Composable
private fun CareTaskCard(
    task: CarePlanTask,
    onToggle: () -> Unit,
    onOpenDetails: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val cardContainerColor by animateColorAsState(
        targetValue = if (task.isCompleted) colors.surfaceVariant.copy(alpha = 0.45f) else colors.surface,
        animationSpec = tween(durationMillis = 200),
        label = "TaskCardBg"
    )
    val checkContainerColor by animateColorAsState(
        targetValue = if (task.isCompleted) colors.primaryContainer else colors.surfaceVariant,
        animationSpec = tween(durationMillis = 200),
        label = "TaskCheckBg"
    )
    val checkmarkAlpha by animateFloatAsState(
        targetValue = if (task.isCompleted) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "CheckAlpha"
    )
    val checkmarkScale by animateFloatAsState(
        targetValue = if (task.isCompleted) 1f else 0.5f,
        animationSpec = tween(durationMillis = 200),
        label = "CheckScale"
    )

    val calmColors = CalmTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CalmShapes.CardSubtle,
        color = cardContainerColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (task.isCompleted) colors.outlineVariant.copy(alpha = 0.35f) else calmColors.glassBorder
        ),
        shadowElevation = if (task.isCompleted) 0.dp else 2.dp,
        tonalElevation = if (task.isCompleted) 0.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SmaStatusChip(
                        text = task.category,
                        containerColor = if (task.isCompleted) colors.surfaceVariant else colors.primaryContainer,
                        contentColor = if (task.isCompleted) colors.onSurfaceVariant else colors.onPrimaryContainer
                    )
                    Text(
                        text = task.scheduledTime,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.outline
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (task.isCompleted) {
                        SmaStatusChip(
                            text = "Done",
                            icon = Icons.Default.Check,
                            containerColor = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer
                        )
                    }

                    // Checkbox button with min 48dp touch target and clear accessibility semantics
                    IconButton(
                        onClick = onToggle,
                        modifier = Modifier
                            .size(48.dp)
                            .semantics {
                                contentDescription = "Toggle task: ${task.title}"
                                stateDescription = if (task.isCompleted) "Completed" else "Not completed"
                                role = Role.Checkbox
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(checkContainerColor)
                                .border(1.dp, if (task.isCompleted) colors.primary else colors.outlineVariant, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (checkmarkAlpha > 0.01f) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = colors.onPrimaryContainer,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer {
                                            alpha = checkmarkAlpha
                                            scaleX = checkmarkScale
                                            scaleY = checkmarkScale
                                        }
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (task.isCompleted) colors.onSurfaceVariant else colors.onSurface,
                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
            )

            Text(
                text = task.description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(CalmShapes.Control)
                    .clickable(role = Role.Button, onClick = onOpenDetails)
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = task.duration,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "• ${task.verifiedBy}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.outline
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Instructions",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
