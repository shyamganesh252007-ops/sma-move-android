package com.smamove.android.feature.movetrack

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smamove.android.core.network.dto.MoveTrackSessionData
import com.smamove.android.ui.components.SmaAnimatedCard
import com.smamove.android.ui.components.SmaInfoCallout
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.CalmOnSuccessContainer
import com.smamove.android.ui.theme.CalmShapes
import com.smamove.android.ui.theme.CalmSuccessContainer
import com.smamove.android.ui.theme.CalmTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private enum class MoveTrackHistoryFilter(val label: String, val days: Long?) {
    ALL("All", null),
    LAST_7_DAYS("Last 7 Days", 7L),
    LAST_30_DAYS("Last 30 Days", 30L)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MoveTrackHistoryScreen(
    viewModel: MoveTrackViewModel,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val calmColors = CalmTheme.colors

    val sessions by viewModel.sessionHistory.collectAsState()
    val isLoading by viewModel.isLoadingHistory.collectAsState()
    val error by viewModel.historyError.collectAsState()
    val disclaimer by viewModel.historyDisclaimer.collectAsState()

    var selectedFilter by remember { mutableStateOf(MoveTrackHistoryFilter.ALL) }

    LaunchedEffect(Unit) {
        viewModel.loadSessionHistory()
    }

    val filteredSessions = remember(sessions, selectedFilter) {
        val days = selectedFilter.days ?: return@remember sessions
        val cutoffMs = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(days)
        val parser = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        sessions.filter { session ->
            val raw = session.startTime.takeIf { it.isNotBlank() } ?: return@filter true
            val parsed = runCatching { parser.parse(raw)?.time }.getOrNull() ?: return@filter true
            parsed >= cutoffMs
        }
    }

    val groupedSessions = remember(filteredSessions) {
        groupSessionsByRecency(filteredSessions)
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "MoveTrack History",
                onBack = onBack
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Your Recorded Sessions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground,
                        modifier = Modifier.semantics { heading() }
                    )
                    IconButton(onClick = { viewModel.loadSessionHistory() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh session history"
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MoveTrackHistoryFilter.entries.forEach { filter ->
                        val isSelected = selectedFilter == filter
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedFilter = filter },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            label = { Text(filter.label) }
                        )
                    }
                }

                when {
                    isLoading && sessions.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 44.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = colors.primary)
                        }
                    }
                    error != null && sessions.isEmpty() -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.CardLarge,
                            color = colors.errorContainer.copy(alpha = 0.35f)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Unable to load session history",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = error ?: "Please check your connection and try again.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                                SmaOutlinedButton(
                                    text = "Retry",
                                    leadingIcon = Icons.Default.Refresh,
                                    onClick = { viewModel.loadSessionHistory() }
                                )
                            }
                        }
                    }
                    filteredSessions.isEmpty() -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.CardLarge,
                            color = colors.surface,
                            tonalElevation = 1.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "No sessions in this range",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = "Completed MoveTrack sessions store duration and technical landmark stability metadata only—never video or camera frames.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                    else -> {
                        groupedSessions.forEach { (groupTitle, items) ->
                            Text(
                                text = groupTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .semantics { heading() }
                            )
                            items.forEach { session ->
                                MoveTrackHistorySessionCard(session = session)
                            }
                        }
                    }
                }

                SmaInfoCallout(
                    text = disclaimer
                        ?: "MoveTrack records voluntary posture guidance duration and technical landmark stability only. It does not diagnose SMA, measure muscle strength, or assess disease progression.",
                    title = "Non-Diagnostic Scope",
                    icon = Icons.Default.Info,
                    containerColor = calmColors.softMist,
                    contentColor = colors.primary
                )

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveTrackHistorySessionCard(session: MoveTrackSessionData) {
    val colors = MaterialTheme.colorScheme
    val isCompleted = session.sessionStatus.equals("completed", ignoreCase = true)
    val formattedDate = remember(session.startTime) { formatSessionDateTime(session.startTime) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CalmShapes.CardLarge,
        color = colors.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = session.sessionType,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                SmaStatusChip(
                    text = if (isCompleted) "Completed" else session.sessionStatus.replaceFirstChar { it.uppercase() },
                    icon = if (isCompleted) Icons.Default.CheckCircle else Icons.Default.Info,
                    containerColor = if (isCompleted) CalmSuccessContainer else colors.surfaceVariant,
                    contentColor = if (isCompleted) CalmOnSuccessContainer else colors.onSurfaceVariant
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .background(colors.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = formatActiveDuration(session.durationSeconds),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                }

                if (formattedDate.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardSubtle,
                color = colors.background
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Tracking Stability (Technical)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurfaceVariant
                        )
                        Text(
                            text = buildString {
                                append(session.displayTrackingQuality)
                                if (session.consistencyPercentage != null) {
                                    append(" • ${session.consistencyPercentage}%")
                                }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                    }
                    if (session.consistencyPercentage != null) {
                        LinearProgressIndicator(
                            progress = { (session.consistencyPercentage.coerceIn(0, 100) / 100f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(CircleShape),
                            color = colors.primary,
                            trackColor = colors.surfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun formatSessionDateTime(raw: String): String {
    if (raw.isBlank()) return ""
    val parser = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    val formatter = SimpleDateFormat("dd MMM yyyy • h:mm a", Locale.ENGLISH)
    val parsed = runCatching { parser.parse(raw) }.getOrNull() ?: return raw
    return formatter.format(parsed)
}

private fun groupSessionsByRecency(sessions: List<MoveTrackSessionData>): List<Pair<String, List<MoveTrackSessionData>>> {
    if (sessions.isEmpty()) return emptyList()
    val parser = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    val todayCal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val startOfTodayMs = todayCal.timeInMillis
    val startOfWeekMs = startOfTodayMs - TimeUnit.DAYS.toMillis(6)

    val todayList = mutableListOf<MoveTrackSessionData>()
    val weekList = mutableListOf<MoveTrackSessionData>()
    val olderList = mutableListOf<MoveTrackSessionData>()

    sessions.forEach { session ->
        val timeMs = session.startTime.takeIf { it.isNotBlank() }?.let {
            runCatching { parser.parse(it)?.time }.getOrNull()
        }
        when {
            timeMs == null -> olderList.add(session)
            timeMs >= startOfTodayMs -> todayList.add(session)
            timeMs >= startOfWeekMs -> weekList.add(session)
            else -> olderList.add(session)
        }
    }

    return buildList {
        if (todayList.isNotEmpty()) add("Today" to todayList)
        if (weekList.isNotEmpty()) add("Earlier This Week" to weekList)
        if (olderList.isNotEmpty()) add("Older Sessions" to olderList)
    }
}
