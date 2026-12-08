package com.smamove.android.feature.movetrack

import android.os.SystemClock
import android.view.accessibility.AccessibilityManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.smamove.android.core.accessibility.AccessibilityAnnouncer
import com.smamove.android.core.permissions.PermissionHelper
import com.smamove.android.ui.animations.SmaMotion
import com.smamove.android.ui.animations.rememberSmaDuration
import com.smamove.android.ui.animations.rememberSmaReducedMotion
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaSecondaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.CalmOnSuccessContainer
import com.smamove.android.ui.theme.CalmShapes
import com.smamove.android.ui.theme.CalmSuccessContainer
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Distinguishes accidental session termination contexts to present tailored confirmation guidance.
 */
enum class LiveTrackingExitAction {
    END_SESSION,
    NAVIGATE_BACK
}

private enum class LiveStatusKey {
    CAMERA_UNAVAILABLE,
    INITIALIZING,
    PREPARING,
    PAUSED,
    LOW_VISIBILITY,
    PARTIAL_BODY,
    TRACKING,
    POSITION_BODY
}

private data class LiveStatusBadge(
    val key: LiveStatusKey,
    val label: String,
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color
)

/**
 * Live MoveTrack posture tracking screen housing the CameraX preview and MediaPipe landmark overlay.
 *
 * Guarantees:
 * 1. Only opened after both explicit patient consent and Android CAMERA permission are verified.
 * 2. Processes camera frames strictly on-device in memory; no video or images are recorded or uploaded.
 * 3. Immediately stops and releases camera and detector resources on backgrounding or exit.
 * 4. Displays real-time skeletal landmark vectors without clinical diagnosis or severity scoring.
 * 5. Camera preview remains unobstructed with restrained, accessible controls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveTrackLiveTrackingScreen(
    onEndSession: (durationSeconds: Int) -> Unit,
    onBack: () -> Unit = { onEndSession(0) },
    viewModel: MoveTrackViewModel? = null
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val lifecycleOwner = LocalLifecycleOwner.current
    val isReducedMotion = rememberSmaReducedMotion()
    val stateDuration = rememberSmaDuration(SmaMotion.STATE)

    var isPaused by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var detectedLandmarks by remember { mutableStateOf<List<PoseLandmarkPoint>>(emptyList()) }
    var sourceImageWidth by remember { mutableIntStateOf(0) }
    var sourceImageHeight by remember { mutableIntStateOf(0) }
    var lastDetectionTimeMs by remember { mutableLongStateOf(0L) }
    var sessionDurationSeconds by remember { mutableIntStateOf(0) }
    var isInPrep by remember { mutableStateOf(true) }
    var prepCountdownSeconds by remember { mutableIntStateOf(3) }
    var totalAnalyzedFrames by remember { mutableIntStateOf(0) }
    var detectedFrames by remember { mutableIntStateOf(0) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var isDetectorReady by remember { mutableStateOf(false) }
    var detectorError by remember { mutableStateOf<String?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var isEndingSession by remember { mutableStateOf(false) }
    var pendingExitAction by remember { mutableStateOf<LiveTrackingExitAction?>(null) }

    val accessibilityController = remember(context) {
        LiveTrackingAccessibilityController(
            onAnnounce = { message ->
                AccessibilityAnnouncer.announce(context, message)
            },
            isAccessibilityEnabled = {
                val am = context.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
                am?.isEnabled == true
            }
        )
    }

    fun computeTrackingSummary(): Pair<Int?, String> {
        if (totalAnalyzedFrames <= 0) {
            return null to "Not assessed"
        }
        val stability = ((detectedFrames * 100f) / totalAnalyzedFrames).toInt().coerceIn(0, 100)
        val label = when {
            stability >= 75 -> "Stable Landmark Detection"
            stability >= 40 -> "Intermittent Landmark Detection"
            else -> "Low Visibility / Partial Frame"
        }
        return stability to label
    }

    fun safeEndSession(duration: Int) {
        if (!isEndingSession) {
            isEndingSession = true
            accessibilityController.onSessionEnded()
            val (stabilityPercent, qualityLabel) = computeTrackingSummary()
            if (viewModel != null) {
                viewModel.endTrackingSession(
                    durationSeconds = duration,
                    consistencyPercentage = stabilityPercent,
                    trackingQualitySummary = qualityLabel
                ) { netDuration, _ ->
                    onEndSession(netDuration)
                }
            } else {
                onEndSession(duration)
            }
        }
    }

    fun safeLeaveSession() {
        if (!isEndingSession) {
            isEndingSession = true
            accessibilityController.onSessionEnded()
            viewModel?.abortCurrentSession(reason = "user_navigated_back")
            onBack()
        }
    }

    BackHandler(enabled = !isEndingSession && pendingExitAction == null) {
        pendingExitAction = LiveTrackingExitAction.NAVIGATE_BACK
    }

    LaunchedEffect(isDetectorReady, isInPrep) {
        if (isDetectorReady && !isInPrep && !isPaused && !isEndingSession) {
            accessibilityController.onTrackingStarted()
        }
    }

    LaunchedEffect(isDetectorReady, isInPrep, detectorError, cameraError) {
        if (isDetectorReady && isInPrep && detectorError == null && cameraError == null) {
            while (prepCountdownSeconds > 0 && isInPrep) {
                delay(1000L)
                prepCountdownSeconds--
            }
            isInPrep = false
        }
    }

    LaunchedEffect(isDetectorReady, isInPrep, isPaused, detectorError, cameraError, isEndingSession) {
        while (isDetectorReady && !isInPrep && !isPaused && detectorError == null && cameraError == null && !isEndingSession) {
            delay(1000L)
            sessionDurationSeconds++
        }
    }

    val targetTracker = remember { MoveTrackTargetTracker() }
    var targetTrackingState by remember { mutableStateOf(TargetTrackingState.UNINITIALIZED) }

    val poseDetector = remember(context) {
        MediaPipePoseDetector(
            context = context,
            modelPath = "models/pose_landmarker_lite.task",
            onResult = { result ->
                if (!isPaused && !isEndingSession) {
                    sourceImageWidth = result.imageWidth
                    sourceImageHeight = result.imageHeight
                    if (isDetectorReady && !isInPrep && detectorError == null && cameraError == null) {
                        totalAnalyzedFrames++
                        val evaluation = targetTracker.processFrame(
                            candidates = result.candidatePoses,
                            timestampMs = result.timestampMs
                        )
                        targetTrackingState = evaluation.state
                        detectedLandmarks = evaluation.matchedLandmarks
                        if (evaluation.isTargetFrameValid) {
                            detectedFrames++
                            lastDetectionTimeMs = SystemClock.uptimeMillis()
                        }
                    } else {
                        detectedLandmarks = emptyList()
                    }
                }
            },
            onError = { error ->
                detectorError = error
            }
        )
    }

    val cameraManager = remember(context) {
        CameraXManager(
            context = context,
            onFrameAvailable = { bitmap ->
                if (!isPaused && poseDetector.isReady.value) {
                    poseDetector.detectLiveStream(bitmap)
                }
            },
            onError = { error ->
                cameraError = error
            }
        )
    }

    val detectorReadyState by poseDetector.isReady.collectAsState()
    LaunchedEffect(detectorReadyState) {
        isDetectorReady = detectorReadyState
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> {
                    cameraManager.stopCamera()
                }
                Lifecycle.Event.ON_RESUME -> {
                    val isGranted = PermissionHelper.isCameraGranted(context)
                    if (isGranted && !isPaused) {
                        cameraError = null
                        previewViewRef?.let { pv ->
                            cameraManager.startCamera(lifecycleOwner, pv, useFrontCamera)
                        }
                    } else if (!isGranted) {
                        Toast.makeText(context, "Camera permission revoked in Settings.", Toast.LENGTH_SHORT).show()
                        safeEndSession(sessionDurationSeconds)
                    }
                }
                Lifecycle.Event.ON_DESTROY -> {
                    cameraManager.stopCamera()
                    poseDetector.close()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            accessibilityController.onSessionEnded()
            cameraManager.stopCamera()
            poseDetector.close()
        }
    }

    val isPersonDetected = detectedLandmarks.isNotEmpty() &&
            (SystemClock.uptimeMillis() - lastDetectionTimeMs < 800L)
    val visibleLandmarks = detectedLandmarks.filter { it.visibility >= 0.45f && it.presence >= 0.45f }
    val visibleLandmarkCount = visibleLandmarks.size
    val upperBodyVisibleCount = visibleLandmarks.count { it.index in 11..16 || it.index == 23 || it.index == 24 }
    val hasShoulders = visibleLandmarks.any { it.index == 11 } && visibleLandmarks.any { it.index == 12 }
    val isUpperBodyInsufficient = isPersonDetected && (!hasShoulders || upperBodyVisibleCount < 2)
    val isUpperBodyPartial = isPersonDetected && !isUpperBodyInsufficient && upperBodyVisibleCount < 4
    val liveStabilityPercent = if (totalAnalyzedFrames >= 10) {
        ((detectedFrames * 100f) / totalAnalyzedFrames).toInt().coerceIn(0, 100)
    } else {
        null
    }

    LaunchedEffect(isPersonDetected, isPaused, isDetectorReady, pendingExitAction) {
        if (isDetectorReady && !isEndingSession && pendingExitAction == null) {
            accessibilityController.onDetectionStateChanged(isPersonDetected, isPaused)
        }
    }

    val activeFailureMessage = cameraError ?: detectorError
    val statusBadge = when {
        activeFailureMessage != null -> LiveStatusBadge(
            key = LiveStatusKey.CAMERA_UNAVAILABLE,
            label = "Camera unavailable",
            icon = Icons.Default.Warning,
            containerColor = colors.errorContainer,
            contentColor = colors.onErrorContainer
        )
        !isDetectorReady -> LiveStatusBadge(
            key = LiveStatusKey.INITIALIZING,
            label = "Initializing",
            icon = Icons.Default.HourglassTop,
            containerColor = colors.surfaceVariant,
            contentColor = colors.onSurfaceVariant
        )
        isInPrep -> LiveStatusBadge(
            key = LiveStatusKey.PREPARING,
            label = "Get ready • ${prepCountdownSeconds}s",
            icon = Icons.Default.Timer,
            containerColor = colors.secondaryContainer,
            contentColor = colors.onSecondaryContainer
        )
        isPaused -> LiveStatusBadge(
            key = LiveStatusKey.PAUSED,
            label = "Tracking paused",
            icon = Icons.Default.Pause,
            containerColor = colors.surfaceVariant,
            contentColor = colors.onSurfaceVariant
        )
        targetTrackingState == TargetTrackingState.REACQUIRING -> LiveStatusBadge(
            key = LiveStatusKey.LOW_VISIBILITY,
            label = "Reacquiring target",
            icon = Icons.Default.CenterFocusStrong,
            containerColor = colors.secondaryContainer,
            contentColor = colors.onSecondaryContainer
        )
        targetTrackingState == TargetTrackingState.TARGET_LOST ||
            targetTrackingState == TargetTrackingState.UNCERTAIN -> LiveStatusBadge(
            key = LiveStatusKey.LOW_VISIBILITY,
            label = "Target not visible",
            icon = Icons.Default.VisibilityOff,
            containerColor = colors.errorContainer.copy(alpha = 0.85f),
            contentColor = colors.onErrorContainer
        )
        isPersonDetected && visibleLandmarkCount < 6 -> LiveStatusBadge(
            key = LiveStatusKey.LOW_VISIBILITY,
            label = "Target partially visible",
            icon = Icons.Default.VisibilityOff,
            containerColor = colors.errorContainer.copy(alpha = 0.85f),
            contentColor = colors.onErrorContainer
        )
        isUpperBodyInsufficient || isUpperBodyPartial ||
            targetTrackingState == TargetTrackingState.PARTIAL_TARGET -> LiveStatusBadge(
            key = LiveStatusKey.PARTIAL_BODY,
            label = "Target partially visible",
            icon = Icons.Default.CenterFocusStrong,
            containerColor = colors.secondaryContainer,
            contentColor = colors.onSecondaryContainer
        )
        isPersonDetected -> LiveStatusBadge(
            key = LiveStatusKey.TRACKING,
            label = if (liveStabilityPercent != null) "Tracking • $liveStabilityPercent%" else "Tracking",
            icon = Icons.Default.CheckCircle,
            containerColor = CalmSuccessContainer,
            contentColor = CalmOnSuccessContainer
        )
        else -> LiveStatusBadge(
            key = LiveStatusKey.POSITION_BODY,
            label = "Position your body",
            icon = Icons.Default.CenterFocusStrong,
            containerColor = colors.surfaceVariant,
            contentColor = colors.onSurfaceVariant
        )
    }

    val minutes = sessionDurationSeconds / 60
    val seconds = sessionDurationSeconds % 60
    val timerString = String.format(Locale.US, "%02d:%02d", minutes, seconds)

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "MoveTrack • Live Session",
                onBack = {
                    pendingExitAction = LiveTrackingExitAction.NAVIGATE_BACK
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Compact Live Status & Elapsed Active Timer Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedContent(
                    targetState = statusBadge,
                    transitionSpec = {
                        fadeIn(tween(stateDuration)) togetherWith fadeOut(tween(stateDuration))
                    },
                    contentKey = { it.key },
                    label = "liveStatusChipTransition",
                    modifier = Modifier.weight(1f, fill = false)
                ) { badge ->
                    SmaStatusChip(
                        text = badge.label,
                        icon = badge.icon,
                        containerColor = badge.containerColor,
                        contentColor = badge.contentColor
                    )
                }

                Surface(
                    shape = CalmShapes.Control,
                    color = colors.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Active session elapsed time: $timerString, pauses excluded"
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = timerString,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                    }
                }
            }

            // Large Responsive Camera Preview + Pose Landmark Overlay Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(CalmShapes.CardLarge)
                    .background(Color.Black)
                    .semantics {
                        contentDescription = when {
                            activeFailureMessage != null -> "Camera unavailable."
                            isPaused -> "Camera tracking paused."
                            isPersonDetected -> "Live camera tracking view with $visibleLandmarkCount visible posture landmarks."
                            else -> "Live camera tracking view. Position your body comfortably within the frame."
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                // 1. CameraX PreviewView
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            previewViewRef = this
                            cameraManager.startCamera(lifecycleOwner, this, useFrontCamera)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // 2. Composable Skeleton Overlay (active only when not paused and valid landmarks exist)
                if (!isPaused && isPersonDetected && activeFailureMessage == null) {
                    PoseLandmarkOverlay(
                        landmarks = detectedLandmarks,
                        imageWidth = sourceImageWidth,
                        imageHeight = sourceImageHeight,
                        isActiveTracking = !isInPrep && !isPaused,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // 3. Subtle On-Device Privacy Pill (top-start, non-intrusive)
                Surface(
                    shape = CalmShapes.Control,
                    color = Color.Black.copy(alpha = 0.52f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = "On-device processing only. No video is recorded or uploaded."
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "On-device • Private",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // 4. Flip Camera Floating Control (48dp accessible touch target)
                IconButton(
                    onClick = {
                        val newFacing = !useFrontCamera
                        useFrontCamera = newFacing
                        previewViewRef?.let { pv ->
                            cameraManager.toggleCamera(lifecycleOwner, pv)
                            accessibilityController.onCameraSwitched(newFacing)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                        .background(Color.Black.copy(alpha = 0.50f), CircleShape)
                        .size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FlipCameraAndroid,
                        contentDescription = if (useFrontCamera) "Switch to rear camera" else "Switch to front camera",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // 5. Gentle Alignment / Partial-Body / Low-Visibility Guidance Pill
                val showGuidancePill = !isPaused && !isInPrep && isDetectorReady && activeFailureMessage == null &&
                        (!isPersonDetected || visibleLandmarkCount < 6 || isUpperBodyInsufficient || isUpperBodyPartial)
                androidx.compose.animation.AnimatedVisibility(
                    visible = showGuidancePill,
                    enter = fadeIn(tween(stateDuration)),
                    exit = fadeOut(tween(stateDuration)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Surface(
                        shape = CalmShapes.Control,
                        color = Color(0xFF0A1424).copy(alpha = 0.94f),
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.25.dp, Color(0xFF8BB7EA).copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isPersonDetected && visibleLandmarkCount < 6) Icons.Default.VisibilityOff else Icons.Default.AccessibilityNew,
                                contentDescription = null,
                                tint = Color(0xFF8BB7EA),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = when (targetTrackingState) {
                                    TargetTrackingState.TARGET_LOST -> "Target not visible — reposition camera"
                                    TargetTrackingState.UNCERTAIN -> "Multiple people in frame — keep original target centered"
                                    TargetTrackingState.REACQUIRING -> "Reacquiring target — hold steady"
                                    TargetTrackingState.PARTIAL_TARGET -> "Target partially visible — move slightly back"
                                    else -> when {
                                        !isPersonDetected -> "Position your upper body comfortably in frame"
                                        visibleLandmarkCount < 6 -> "Low visibility — brighten room or face camera"
                                        else -> "Move slightly back to fit your upper body"
                                    }
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFF3F6FC),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2
                            )
                        }
                    }
                }

                // 6. Camera / Detector Unavailable Safe Recovery Overlay
                if (activeFailureMessage != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.80f))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = colors.error,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "Camera or Pose Model Unavailable",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = activeFailureMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.86f)
                            )
                            SmaPrimaryButton(
                                text = "Exit Session Safely",
                                onClick = {
                                    cameraManager.stopCamera()
                                    poseDetector.close()
                                    safeLeaveSession()
                                }
                            )
                        }
                    }
                } else if (isInPrep && isDetectorReady) {
                    // 7. Compact Floating Preparation Card (bottom-anchored so body stays clear)
                    val fontScale = LocalDensity.current.fontScale
                    Surface(
                        shape = CalmShapes.CardLarge,
                        color = Color(0xFF101A2B).copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            val useStackedLayout = maxWidth < 320.dp || fontScale >= 1.25f

                            val countdownCircle: @Composable () -> Unit = {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .background(colors.primary, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AnimatedContent(
                                        targetState = prepCountdownSeconds.coerceAtLeast(1),
                                        transitionSpec = {
                                            if (isReducedMotion) {
                                                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                            } else {
                                                (fadeIn(tween(180)) + scaleIn(initialScale = 0.75f, animationSpec = tween(180))) togetherWith
                                                    (fadeOut(tween(140)) + scaleOut(targetScale = 1.15f, animationSpec = tween(140)))
                                            }
                                        },
                                        label = "prepCountdownDigit"
                                    ) { digit ->
                                        Text(
                                            text = digit.toString(),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = colors.onPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            val prepTextBlock: @Composable (Modifier) -> Unit = { blockModifier ->
                                Column(
                                    modifier = blockModifier,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Get ready",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "Settle comfortably in good light.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.86f)
                                    )
                                }
                            }

                            val startNowButton: @Composable (Modifier) -> Unit = { btnModifier ->
                                Button(
                                    onClick = { isInPrep = false },
                                    shape = CalmShapes.Control,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.secondaryContainer,
                                        contentColor = colors.onSecondaryContainer
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = btnModifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = "Start Now",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }

                            if (useStackedLayout) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        countdownCircle()
                                        prepTextBlock(Modifier.weight(1f))
                                    }
                                    startNowButton(Modifier.fillMaxWidth())
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    countdownCircle()
                                    prepTextBlock(Modifier.weight(1f))
                                    startNowButton(Modifier.wrapContentWidth())
                                }
                            }
                        }
                    }
                } else if (isPaused) {
                    // 8. Paused Scrim
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.62f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PauseCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(56.dp)
                            )
                            Text(
                                text = "Tracking Paused",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Timer is paused. Resume whenever you feel ready.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                } else if (!isDetectorReady) {
                    // 9. Initializing Overlay
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.54f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = colors.primary)
                            Text(
                                text = "Preparing on-device pose model...",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // One-Handed Ergonomic Bottom Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmaSecondaryButton(
                    text = if (isPaused) "Resume" else "Pause",
                    leadingIcon = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                    enabled = !isInPrep && activeFailureMessage == null,
                    onClick = {
                        isPaused = !isPaused
                        if (isPaused) {
                            detectedLandmarks = emptyList()
                            accessibilityController.onPause()
                        } else {
                            accessibilityController.onResume()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                )

                SmaPrimaryButton(
                    text = "Stop Session",
                    leadingIcon = Icons.Default.Stop,
                    enabled = !isInPrep && activeFailureMessage == null,
                    onClick = {
                        pendingExitAction = LiveTrackingExitAction.END_SESSION
                    },
                    modifier = Modifier
                        .weight(1.25f)
                        .heightIn(min = 52.dp)
                )
            }
        }
    }

    // Active session exit & termination confirmation dialog
    pendingExitAction?.let { action ->
        LiveTrackingExitConfirmationDialog(
            exitAction = action,
            onContinueTracking = {
                pendingExitAction = null
            },
            onConfirmExit = {
                val actionToExecute = action
                pendingExitAction = null
                when (actionToExecute) {
                    LiveTrackingExitAction.END_SESSION -> {
                        cameraManager.stopCamera()
                        poseDetector.close()
                        Toast.makeText(context, "Movement tracking session complete.", Toast.LENGTH_SHORT).show()
                        safeEndSession(sessionDurationSeconds)
                    }
                    LiveTrackingExitAction.NAVIGATE_BACK -> {
                        cameraManager.stopCamera()
                        poseDetector.close()
                        safeLeaveSession()
                    }
                }
            }
        )
    }
}

/**
 * Confirmation dialog presented prior to stopping camera tracking or abandoning an active session.
 */
@Composable
fun LiveTrackingExitConfirmationDialog(
    exitAction: LiveTrackingExitAction,
    onContinueTracking: () -> Unit,
    onConfirmExit: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isEnding = exitAction == LiveTrackingExitAction.END_SESSION
    val title = if (isEnding) "Stop Tracking Session?" else "Leave Tracking Session?"
    val description = if (isEnding) {
        "Stopping this session will release the camera and open your session summary."
    } else {
        "Leaving will release the camera and return to the previous screen without saving this session."
    }
    val confirmButtonText = if (isEnding) "Stop & View Summary" else "Leave Session"
    val icon = if (isEnding) Icons.Default.StopCircle else Icons.AutoMirrored.Filled.ExitToApp

    Dialog(
        onDismissRequest = onContinueTracking,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .semantics { contentDescription = "$title confirmation dialog" },
            shape = CalmShapes.Dialog,
            color = colors.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(
                            if (isEnding) colors.primaryContainer else colors.surfaceVariant,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isEnding) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SmaPrimaryButton(
                        text = confirmButtonText,
                        onClick = onConfirmExit
                    )
                    SmaOutlinedButton(
                        text = "Continue Tracking",
                        onClick = onContinueTracking
                    )
                }
            }
        }
    }
}
