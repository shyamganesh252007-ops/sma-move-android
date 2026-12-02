package com.smamove.android.feature.movetrack

import android.os.SystemClock
import android.view.accessibility.AccessibilityManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.platform.LocalContext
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
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaSecondaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.CalmOnSuccessContainer
import com.smamove.android.ui.theme.CalmShapes
import com.smamove.android.ui.theme.CalmSuccessContainer
import com.smamove.android.ui.theme.CalmTheme
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Distinguishes accidental session termination contexts to present tailored confirmation guidance.
 */
enum class LiveTrackingExitAction {
    END_SESSION,
    NAVIGATE_BACK
}

/**
 * Live MoveTrack posture tracking screen housing the CameraX preview and MediaPipe landmark overlay.
 *
 * Guarantees:
 * 1. Only opened after both explicit patient consent and Android CAMERA permission are verified.
 * 2. Processes camera frames strictly on-device in memory; no video or images are recorded or uploaded.
 * 3. Immediately stops and releases camera and detector resources on backgrounding or exit.
 * 4. Displays real-time skeletal landmark vectors without clinical diagnosis or severity scoring.
 * 5. Camera preview remains completely unobstructed without heavy overlays or decorative blurs.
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
    val calmColors = CalmTheme.colors
    val lifecycleOwner = LocalLifecycleOwner.current

    var isPaused by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var detectedLandmarks by remember { mutableStateOf<List<PoseLandmarkPoint>>(emptyList()) }
    var sourceImageWidth by remember { mutableIntStateOf(0) }
    var sourceImageHeight by remember { mutableIntStateOf(0) }
    var lastDetectionTimeMs by remember { mutableLongStateOf(0L) }
    var sessionDurationSeconds by remember { mutableIntStateOf(0) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var isDetectorReady by remember { mutableStateOf(false) }
    var detectorError by remember { mutableStateOf<String?>(null) }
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

    fun safeEndSession(duration: Int) {
        if (!isEndingSession) {
            isEndingSession = true
            accessibilityController.onSessionEnded()
            if (viewModel != null) {
                viewModel.endTrackingSession(duration) { netDuration, _ ->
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

    LaunchedEffect(isDetectorReady) {
        if (isDetectorReady && !isPaused && !isEndingSession) {
            accessibilityController.onTrackingStarted()
        }
    }

    LaunchedEffect(isPaused) {
        while (!isPaused) {
            delay(1000L)
            sessionDurationSeconds++
        }
    }

    val poseDetector = remember(context) {
        MediaPipePoseDetector(
            context = context,
            modelPath = "models/pose_landmarker_lite.task",
            onResult = { result ->
                if (!isPaused) {
                    detectedLandmarks = result.landmarks
                    sourceImageWidth = result.imageWidth
                    sourceImageHeight = result.imageHeight
                    if (result.landmarks.isNotEmpty()) {
                        lastDetectionTimeMs = SystemClock.uptimeMillis()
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
                Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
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

    LaunchedEffect(isPersonDetected, isPaused, isDetectorReady, pendingExitAction) {
        if (isDetectorReady && !isEndingSession && pendingExitAction == null) {
            accessibilityController.onDetectionStateChanged(isPersonDetected, isPaused)
        }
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live Status & Timer Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (detectorError != null) {
                    SmaStatusChip(
                        text = "DETECTOR ERROR",
                        icon = Icons.Default.Warning,
                        containerColor = colors.errorContainer,
                        contentColor = colors.onErrorContainer
                    )
                } else if (isPaused) {
                    SmaStatusChip(
                        text = "SESSION PAUSED",
                        icon = Icons.Default.Pause,
                        containerColor = colors.surfaceVariant,
                        contentColor = colors.onSurfaceVariant
                    )
                } else if (isPersonDetected) {
                    SmaStatusChip(
                        text = "POSTURE DETECTED (33 POINTS)",
                        icon = Icons.Default.CheckCircle,
                        containerColor = CalmSuccessContainer,
                        contentColor = CalmOnSuccessContainer
                    )
                } else {
                    SmaStatusChip(
                        text = "ALIGN BODY IN FRAME",
                        icon = Icons.Default.CenterFocusStrong,
                        containerColor = colors.surfaceVariant,
                        contentColor = colors.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        contentDescription = "Session elapsed time: $timerString"
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = timerString,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                }
            }

            // Camera Preview + Pose Landmark Overlay Viewport (Unobstructed preview)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(CalmShapes.CardLarge)
                    .background(Color.Black)
                    .semantics {
                        contentDescription = if (isPersonDetected) {
                            "Live camera tracking view with 33 posture landmarks detected"
                        } else {
                            "Live camera tracking view. Please align body in frame."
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

                // 2. Composable Landmark Overlay
                if (!isPaused && isPersonDetected) {
                    PoseLandmarkOverlay(
                        landmarks = detectedLandmarks,
                        imageWidth = sourceImageWidth,
                        imageHeight = sourceImageHeight,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // 3. Floating alignment guidance pill when body is out of frame
                if (!isPaused && !isPersonDetected && isDetectorReady && detectorError == null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 20.dp)
                            .background(Color.Black.copy(alpha = 0.65f), CalmShapes.Control)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccessibilityNew,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Position upper body within frame",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // 4. Paused scrim overlay
                if (isPaused) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.60f)),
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
                                text = "Session Paused",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else if (!isDetectorReady && detectorError == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colors.primary)
                    }
                }

                // Flip Camera Floating Control (accessible 48dp minimum touch target)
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
                        .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                        .size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FlipCameraAndroid,
                        contentDescription = if (useFrontCamera) "Switch to rear camera" else "Switch to front camera",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Controls & End Session
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmaSecondaryButton(
                    text = if (isPaused) "Resume" else "Pause",
                    leadingIcon = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                    onClick = {
                        isPaused = !isPaused
                        if (isPaused) {
                            detectedLandmarks = emptyList()
                            accessibilityController.onPause()
                        } else {
                            accessibilityController.onResume()
                        }
                    },
                    modifier = Modifier.weight(1f)
                )

                SmaPrimaryButton(
                    text = "End Session",
                    leadingIcon = Icons.Default.Stop,
                    onClick = {
                        pendingExitAction = LiveTrackingExitAction.END_SESSION
                    },
                    modifier = Modifier.weight(1.3f)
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
    val title = if (isEnding) "End Tracking Session?" else "Leave Tracking Session?"
    val description = if (isEnding) {
        "Ending this session will stop camera tracking and open your session summary."
    } else {
        "Leaving will stop camera tracking and return to the previous screen without saving this session."
    }
    val confirmButtonText = if (isEnding) "End Session" else "Leave Session"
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
