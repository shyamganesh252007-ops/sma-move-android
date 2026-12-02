package com.smamove.android.feature.movetrack

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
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
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.smamove.android.core.permissions.CameraDeniedDialog
import com.smamove.android.core.permissions.CameraPermanentlyDeniedDialog
import com.smamove.android.core.permissions.CameraRationaleDialog
import com.smamove.android.core.permissions.PermissionHelper
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaStatusChip
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.CalmShapes
import com.smamove.android.ui.theme.CalmTheme
import kotlinx.coroutines.flow.MutableStateFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveTrackConsentOptionsScreen(
    onStartTracking: () -> Unit,
    onSaveAndExit: () -> Unit = onStartTracking,
    onBack: () -> Unit,
    viewModel: MoveTrackViewModel? = null
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val calmColors = CalmTheme.colors
    val store = remember(context) { MoveTrackConsentStore(context) }
    val sessionManager = remember { MoveTrackSessionManager() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val consentUiState by (viewModel?.consentUiState ?: remember { MutableStateFlow(MoveTrackConsentUiState()) }).collectAsState()
    val sessionUiState by (viewModel?.sessionUiState ?: remember { MutableStateFlow<MoveTrackSessionUiState>(MoveTrackSessionUiState.Idle) }).collectAsState()

    var cameraOptIn by remember { mutableStateOf(false) }
    var caregiverSharingOptIn by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(loaded) {
        if (!loaded) {
            val initial = store.getChoices()
            cameraOptIn = initial?.cameraOptIn ?: false
            caregiverSharingOptIn = initial?.caregiverSharingOptIn ?: false
            loaded = true
            viewModel?.syncConsentsFromBackend()
        }
    }

    LaunchedEffect(consentUiState) {
        if (loaded && consentUiState.cameraOptIn != cameraOptIn && consentUiState.error == null) {
            cameraOptIn = consentUiState.cameraOptIn
        }
        if (loaded && consentUiState.caregiverSharingOptIn != caregiverSharingOptIn && consentUiState.error == null) {
            caregiverSharingOptIn = consentUiState.caregiverSharingOptIn
        }
    }

    // Display server session initialization error if server denied consent
    LaunchedEffect(sessionUiState) {
        if (sessionUiState is MoveTrackSessionUiState.Error) {
            val errorMsg = (sessionUiState as MoveTrackSessionUiState.Error).message
            Toast.makeText(context, errorMsg, Toast.LENGTH_LONG).show()
        }
    }

    // Dialog state
    var showCameraRationaleDialog by remember { mutableStateOf(false) }
    var showCameraDeniedDialog by remember { mutableStateOf(false) }
    var showCameraSettingsDialog by remember { mutableStateOf(false) }
    var hasRequestedCamera by remember { mutableStateOf(false) }
    var isNavigating by remember { mutableStateOf(false) }

    fun safeNavigateToTracking() {
        if (!isNavigating) {
            isNavigating = true
            onStartTracking()
        }
    }

    fun safeNavigateToExit() {
        if (!isNavigating) {
            isNavigating = true
            onSaveAndExit()
        }
    }

    // Runtime permission launcher for Android CAMERA
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasRequestedCamera = true
        if (isGranted) {
            if (cameraOptIn) {
                val started = sessionManager.startSession(
                    hasConsent = true,
                    isCameraPermissionGranted = true,
                    context = context
                )
                if (started) {
                    store.saveChoices(cameraOptIn = true, caregiverSharingOptIn = caregiverSharingOptIn)
                    if (viewModel != null) {
                        viewModel.setCaregiverSharing(caregiverSharingOptIn)
                        viewModel.setCameraConsent(true) { _ ->
                            viewModel.initializeTrackingSession { _ ->
                                safeNavigateToTracking()
                            }
                        }
                    } else {
                        Toast.makeText(context, "Camera permission granted. Starting tracking.", Toast.LENGTH_SHORT).show()
                        safeNavigateToTracking()
                    }
                } else {
                    safeNavigateToExit()
                }
            } else {
                safeNavigateToExit()
            }
        } else {
            sessionManager.stopProcessing()
            val activity = PermissionHelper.findActivity(context)
            if (activity != null && PermissionHelper.isPermanentlyDenied(
                    activity, Manifest.permission.CAMERA, hasRequestedCamera
                )
            ) {
                showCameraSettingsDialog = true
            } else {
                showCameraDeniedDialog = true
            }
        }
    }

    // Lifecycle observer to pause/stop camera frame processing on background or exit
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> {
                    sessionManager.pauseProcessing()
                }
                Lifecycle.Event.ON_RESUME -> {
                    val isGranted = PermissionHelper.isCameraGranted(context)
                    if (sessionManager.sessionState.value == MoveTrackSessionState.PAUSED) {
                        if (isGranted && cameraOptIn) {
                            sessionManager.resumeProcessing(hasConsent = true, isCameraPermissionGranted = true)
                        } else {
                            sessionManager.stopProcessing()
                        }
                    }
                }
                Lifecycle.Event.ON_DESTROY -> {
                    sessionManager.stopProcessing()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sessionManager.stopProcessing()
        }
    }

    LaunchedEffect(Unit) {
        val currentChoices = store.getChoices()
        if (currentChoices != null) {
            cameraOptIn = currentChoices.cameraOptIn
            caregiverSharingOptIn = currentChoices.caregiverSharingOptIn
        }
        loaded = true
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Consent Preferences",
                onBack = {
                    sessionManager.stopProcessing()
                    onBack()
                }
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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SmaStatusChip(
                    text = "STEP 3 OF 3: PREFERENCES",
                    icon = Icons.Default.Tune,
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Select your participation choices",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Configure each option independently. You can change or withdraw these choices at any time in the Privacy Centre.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    lineHeight = 20.sp
                )
            }

            // Option 1: Camera Vision Processing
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
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(colors.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = null,
                                    tint = colors.primary
                                )
                            }
                            Column {
                                Text(
                                    text = "Camera Vision Processing",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = "Enable on-device skeletal tracking during voluntary movement sessions.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = cameraOptIn,
                            onCheckedChange = { isChecked ->
                                cameraOptIn = isChecked
                                store.saveChoices(cameraOptIn = isChecked, caregiverSharingOptIn = caregiverSharingOptIn)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onPrimary,
                                checkedTrackColor = colors.primary
                            )
                        )
                    }

                    Surface(
                        color = colors.background,
                        shape = CalmShapes.CardSubtle,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Consent and Android runtime permission are both required before any camera guidance starts.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface
                            )
                            Text(
                                text = "Android camera permission will be requested only when you tap Start Tracking. Declining does not affect any other feature.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Option 2: Caregiver Data Sharing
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
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(colors.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Group,
                                    contentDescription = null,
                                    tint = colors.primary
                                )
                            }
                            Column {
                                Text(
                                    text = "Caregiver Update Sharing",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = "Share completed task summaries with your authorized CareCircle.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = caregiverSharingOptIn,
                            onCheckedChange = { isChecked ->
                                caregiverSharingOptIn = isChecked
                                store.saveChoices(cameraOptIn = cameraOptIn, caregiverSharingOptIn = isChecked)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onPrimary,
                                checkedTrackColor = colors.primary
                            )
                        )
                    }

                    Surface(
                        color = colors.background,
                        shape = CalmShapes.CardSubtle,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Sharing preferences are saved locally. No external accounts are granted access without your explicit in-app confirmation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Primary Action Button
            SmaPrimaryButton(
                text = if (cameraOptIn) "Start Tracking" else "Save Preferences & Exit",
                leadingIcon = if (cameraOptIn) Icons.Default.PlayArrow else Icons.Default.Save,
                onClick = {
                    val outcome = resolveTrackingAction(
                        cameraConsentOptIn = cameraOptIn,
                        isCameraPermissionGranted = PermissionHelper.isCameraGranted(context)
                    )
                    when (outcome) {
                        MoveTrackActionOutcome.ProceedWithoutCamera -> {
                            sessionManager.stopProcessing()
                            store.saveChoices(cameraOptIn = false, caregiverSharingOptIn = caregiverSharingOptIn)
                            viewModel?.setCameraConsent(false)
                            viewModel?.setCaregiverSharing(caregiverSharingOptIn)
                            Toast.makeText(context, "Preferences saved. Camera tracking disabled.", Toast.LENGTH_SHORT).show()
                            safeNavigateToExit()
                        }
                        MoveTrackActionOutcome.StartTrackingSession -> {
                            val started = sessionManager.startSession(
                                hasConsent = true,
                                isCameraPermissionGranted = true,
                                context = context
                            )
                            if (started) {
                                store.saveChoices(cameraOptIn = true, caregiverSharingOptIn = caregiverSharingOptIn)
                                if (viewModel != null) {
                                    viewModel.setCaregiverSharing(caregiverSharingOptIn)
                                    viewModel.setCameraConsent(true) { _ ->
                                        viewModel.initializeTrackingSession { _ ->
                                            safeNavigateToTracking()
                                        }
                                    }
                                } else {
                                    Toast.makeText(context, "Starting movement tracking session.", Toast.LENGTH_SHORT).show()
                                    safeNavigateToTracking()
                                }
                            } else {
                                safeNavigateToExit()
                            }
                        }
                        MoveTrackActionOutcome.RequestCameraPermission -> {
                            showCameraRationaleDialog = true
                        }
                    }
                }
            )

            SmaOutlinedButton(
                text = "Back",
                onClick = {
                    sessionManager.stopProcessing()
                    onBack()
                }
            )

            Spacer(Modifier.height(24.dp))
        }
    }

    // Pre-permission Camera Rationale Dialog
    if (showCameraRationaleDialog) {
        CameraRationaleDialog(
            onConfirm = {
                showCameraRationaleDialog = false
                hasRequestedCamera = true
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            },
            onDismiss = {
                showCameraRationaleDialog = false
            }
        )
    }

    // Permission Denied Dialog with retry
    if (showCameraDeniedDialog) {
        CameraDeniedDialog(
            onRetry = {
                showCameraDeniedDialog = false
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            },
            onDismiss = {
                showCameraDeniedDialog = false
                cameraOptIn = false
                store.saveChoices(cameraOptIn = false, caregiverSharingOptIn = caregiverSharingOptIn)
                Toast.makeText(context, "Continuing without camera tracking.", Toast.LENGTH_SHORT).show()
                onSaveAndExit()
            }
        )
    }

    // Permanently Denied Dialog with App Settings action
    if (showCameraSettingsDialog) {
        CameraPermanentlyDeniedDialog(
            onOpenSettings = {
                showCameraSettingsDialog = false
                PermissionHelper.openAppSettings(context)
            },
            onDismiss = {
                showCameraSettingsDialog = false
                cameraOptIn = false
                store.saveChoices(cameraOptIn = false, caregiverSharingOptIn = caregiverSharingOptIn)
                onSaveAndExit()
            }
        )
    }
}
