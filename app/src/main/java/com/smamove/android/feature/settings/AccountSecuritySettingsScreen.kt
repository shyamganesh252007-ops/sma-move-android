package com.smamove.android.feature.settings

import android.content.Context
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.smamove.android.core.security.AppLockSecurityManager
import com.smamove.android.core.security.AutoLockTimeout
import com.smamove.android.ui.components.*
import com.smamove.android.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountSecuritySettingsScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity

    val lockManager = remember(context) {
        AppLockSecurityManager.create(context)
    }

    var appLockEnabled by remember {
        mutableStateOf(lockManager.isAppLockEnabled())
    }

    var isPinConfigured by remember {
        mutableStateOf(lockManager.isPinSet())
    }

    var biometricEnabled by remember {
        mutableStateOf(lockManager.isBiometricEnabled())
    }

    var selectedAutoLockTimeout by remember {
        mutableStateOf(lockManager.getAutoLockTimeout())
    }

    var activePinDialogMode by remember {
        mutableStateOf<PinDialogMode?>(null)
    }

    var showClearDialog by remember {
        mutableStateOf(false)
    }

    val biometricManager = remember(context) {
        BiometricManager.from(context)
    }

    val biometricAvailability = biometricManager.canAuthenticate(
        BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
    )

    val biometricAvailable =
        biometricAvailability == BiometricManager.BIOMETRIC_SUCCESS

    fun authenticateBiometric(enableAfterAuthentication: Boolean) {
        if (activity == null) {
            Toast.makeText(
                context,
                "Biometric authentication is unavailable in this screen.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (!biometricAvailable) {
            val message = when (biometricAvailability) {
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                    "This device does not have supported biometric hardware."
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                    "Biometric hardware is currently unavailable."
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                    "Please enroll a fingerprint or screen lock in Android settings."
                else ->
                    "Biometric authentication is currently unavailable on this device."
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            return
        }

        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    lockManager.setBiometricEnabled(enableAfterAuthentication)
                    biometricEnabled = enableAfterAuthentication
                    val message = if (enableAfterAuthentication) {
                        "Biometric authentication enabled."
                    } else {
                        "Biometric authentication disabled."
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    Toast.makeText(context, errString, Toast.LENGTH_SHORT).show()
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    Toast.makeText(context, "Biometric not recognized. Please try again.", Toast.LENGTH_SHORT).show()
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(
                if (enableAfterAuthentication) "Enable Biometric Unlock"
                else "Disable Biometric Unlock"
            )
            .setSubtitle("Verify your identity to update security settings.")
            .setNegativeButtonText("Cancel")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
            .build()

        prompt.authenticate(promptInfo)
    }

    val colors = MaterialTheme.colorScheme

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Account Security",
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
            // Header Description
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Device Protection & Passcodes",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground
                )
                Text(
                    text = "Protect sensitive health information, clinical consultations, and care routines with an on-device application lock.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }

            // --------------------------------------------------
            // 1. Application Lock Master Setting (CalmGlassSurface)
            // --------------------------------------------------
            CalmGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Application Lock",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                            Text(
                                text = if (appLockEnabled) {
                                    "App locks when minimized or after timeout. Requires biometric or PIN."
                                } else if (!isPinConfigured) {
                                    "PIN setup required before enabling app lock."
                                } else {
                                    "Turn on to protect health data when switching apps."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }

                        Switch(
                            checked = appLockEnabled,
                            onCheckedChange = { requestedState ->
                                if (requestedState) {
                                    if (!isPinConfigured) {
                                        activePinDialogMode = PinDialogMode.SETUP
                                    } else {
                                        lockManager.setAppLockEnabled(true)
                                        appLockEnabled = true
                                        Toast.makeText(context, "App lock enabled.", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    activePinDialogMode = PinDialogMode.VERIFY_TO_DISABLE
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onPrimary,
                                checkedTrackColor = colors.primary
                            )
                        )
                    }

                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.35f))

                    // Biometric Unlock Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Biometric Authentication",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (appLockEnabled) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                            Text(
                                text = if (!biometricAvailable) {
                                    "Biometric hardware not available or enrolled on this device."
                                } else if (!appLockEnabled) {
                                    "Enable Application Lock to use biometric unlock."
                                } else {
                                    "Use fingerprint or face recognition for fast unlock."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }

                        Switch(
                            checked = biometricEnabled,
                            enabled = biometricAvailable && appLockEnabled,
                            onCheckedChange = { requestedState ->
                                authenticateBiometric(requestedState)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onPrimary,
                                checkedTrackColor = colors.primary
                            )
                        )
                    }
                }
            }

            // --------------------------------------------------
            // 2. Application PIN Management Card
            // --------------------------------------------------
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge,
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, CalmBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Security PIN Fallback",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                            Text(
                                text = if (isPinConfigured) {
                                    "4 to 6 digit salted PBKDF2 hash protected by Android Keystore."
                                } else {
                                    "No PIN configured. Set a PIN to enable app protection."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }

                        SmaStatusChip(
                            text = if (isPinConfigured) "Configured" else "Not Set",
                            icon = if (isPinConfigured) Icons.Default.CheckCircle else Icons.Default.Shield,
                            containerColor = if (isPinConfigured) colors.primaryContainer else colors.surfaceVariant,
                            contentColor = if (isPinConfigured) colors.onPrimaryContainer else colors.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!isPinConfigured) {
                            SmaPrimaryButton(
                                text = "Set Up Application PIN",
                                leadingIcon = Icons.Default.Key,
                                onClick = { activePinDialogMode = PinDialogMode.SETUP },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            SmaOutlinedButton(
                                text = "Change PIN",
                                leadingIcon = Icons.Default.LockReset,
                                onClick = { activePinDialogMode = PinDialogMode.CHANGE },
                                modifier = Modifier.weight(1f)
                            )

                            Button(
                                onClick = { activePinDialogMode = PinDialogMode.REMOVE },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ClinicalErrorContainer.copy(alpha = 0.4f),
                                    contentColor = ClinicalError
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Remove", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // --------------------------------------------------
            // 3. Auto-Lock Timeout Preference
            // --------------------------------------------------
            if (appLockEnabled) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.CardLarge,
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CalmBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Auto-Lock Timing",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Choose how quickly SMA-Move locks after moving to the background.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )

                        AutoLockTimeout.entries.forEach { timeout ->
                            val isSelected = selectedAutoLockTimeout == timeout
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(role = Role.RadioButton) {
                                        lockManager.setAutoLockTimeout(timeout)
                                        selectedAutoLockTimeout = timeout
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = timeout.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) colors.primary else colors.onSurface
                                )
                                RadioButton(
                                    selected = isSelected,
                                    onClick = {
                                        lockManager.setAutoLockTimeout(timeout)
                                        selectedAutoLockTimeout = timeout
                                    },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = colors.primary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // --------------------------------------------------
            // 4. Keystore-backed Security Status
            // --------------------------------------------------
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge,
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, CalmBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Keystore Cryptography Status",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        SmaStatusChip(
                            text = "AES-256-GCM Hardware Encrypted",
                            icon = Icons.Default.Security,
                            containerColor = colors.secondaryContainer,
                            contentColor = colors.onSecondaryContainer
                        )
                    }

                    Text(
                        text = "PIN credentials and session tokens are encrypted using hardware-backed Master Keys inside the Android Keystore. Raw PINs and plain passwords are never stored or logged.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            // --------------------------------------------------
            // 5. Data Cleanup & Navigation
            // --------------------------------------------------
            Button(
                onClick = { showClearDialog = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ClinicalErrorContainer,
                    contentColor = OnClinicalErrorContainer
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteForever,
                        contentDescription = null,
                        tint = ClinicalError
                    )
                    Text("Clear Local Demo Data & Cache")
                }
            }

            SmaSecondaryButton(
                text = "Back to Settings",
                onClick = onBack
            )
        }
    }

    // PIN Management Dialog
    activePinDialogMode?.let { mode ->
        PinManagementDialog(
            mode = mode,
            lockManager = lockManager,
            onDismiss = { activePinDialogMode = null },
            onSuccess = { successMsg ->
                activePinDialogMode = null
                isPinConfigured = lockManager.isPinSet()
                appLockEnabled = lockManager.isAppLockEnabled()
                Toast.makeText(context, successMsg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Cleanup Information Dialog
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Local Data Cleanup") },
            text = {
                Text(
                    "Local demo-data cleanup is not connected yet. No records or preferences have been deleted."
                )
            },
            confirmButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}
