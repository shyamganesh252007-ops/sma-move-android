package com.smamove.android.ui.components

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.smamove.android.core.accessibility.AccessibilityAnnouncer
import com.smamove.android.core.security.AppLockSecurityManager
import com.smamove.android.core.security.PinVerificationResult
import com.smamove.android.ui.theme.*
import kotlinx.coroutines.delay

/**
 * Authoritative Application Lock Screen.
 *
 * Completely replaces the application UI while locked, guaranteeing zero exposure
 * of protected clinical health information or user records.
 *
 * Provides biometric unlock as the primary path with a salted PBKDF2 PIN fallback,
 * lockout countdowns, accessible keypad targets, and independent sign-out recovery.
 */
@Composable
fun AppLockScreen(
    lockManager: AppLockSecurityManager,
    onUnlockSuccess: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity

    var enteredPin by rememberSaveable { mutableStateOf("") }
    var errorMessage by rememberSaveable { mutableStateOf("") }
    var lockoutRemaining by remember { mutableStateOf(lockManager.getLockoutRemainingSeconds()) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val biometricAvailable = remember(context) {
        val bm = BiometricManager.from(context)
        val status = bm.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
        status == BiometricManager.BIOMETRIC_SUCCESS
    }

    val isBiometricEnabled = remember(lockManager) {
        lockManager.isBiometricEnabled()
    }

    // Lockout countdown timer
    LaunchedEffect(lockoutRemaining) {
        if (lockoutRemaining > 0) {
            delay(1000L)
            lockoutRemaining = lockManager.getLockoutRemainingSeconds()
            if (lockoutRemaining == 0L) {
                errorMessage = ""
            }
        }
    }

    fun launchBiometricPrompt() {
        if (activity == null || !biometricAvailable || !isBiometricEnabled) return
        if (lockoutRemaining > 0) return

        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    lockManager.onBiometricSuccess()
                    errorMessage = ""
                    enteredPin = ""
                    AccessibilityAnnouncer.announcePinUnlockSuccess(context)
                    onUnlockSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    // If user cancelled, prompt them to use PIN without error alarm
                    if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON
                    ) {
                        errorMessage = "Use your PIN to unlock."
                    } else {
                        errorMessage = errString.toString()
                    }
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    errorMessage = "Biometric not recognized. Please try again or use PIN."
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock SMA-Move")
            .setSubtitle("Verify your identity to access patient records")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
            .setNegativeButtonText("Use PIN")
            .build()

        prompt.authenticate(promptInfo)
    }

    // Auto-prompt biometric only once per lock session (survives configuration changes)
    var hasAutoPromptedBiometric by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!hasAutoPromptedBiometric && biometricAvailable && isBiometricEnabled && lockoutRemaining == 0L) {
            hasAutoPromptedBiometric = true
            launchBiometricPrompt()
        }
    }

    fun handlePinDigit(digit: Char) {
        if (lockoutRemaining > 0) return
        if (enteredPin.length < 6) {
            val newPin = enteredPin + digit
            enteredPin = newPin
            errorMessage = ""

            // Automatic verification when reaching 4 to 6 digits if desired, or verify at 4+
            if (newPin.length >= 4) {
                // Verify candidate PIN
                when (val result = lockManager.verifyPin(newPin)) {
                    is PinVerificationResult.Success -> {
                        enteredPin = ""
                        errorMessage = ""
                        AccessibilityAnnouncer.announcePinUnlockSuccess(context)
                        onUnlockSuccess()
                    }
                    is PinVerificationResult.Incorrect -> {
                        if (result.isNowLockedOut) {
                            lockoutRemaining = lockManager.getLockoutRemainingSeconds()
                            enteredPin = ""
                            errorMessage = "Too many attempts. Locked for $lockoutRemaining seconds."
                            AccessibilityAnnouncer.announcePinLockout(context, lockoutRemaining)
                        } else {
                            if (newPin.length == 6) {
                                enteredPin = ""
                                errorMessage = "Incorrect PIN. ${result.attemptsRemaining} attempts remaining."
                            }
                        }
                    }
                    is PinVerificationResult.LockedOut -> {
                        lockoutRemaining = result.secondsRemaining
                        enteredPin = ""
                        errorMessage = "Too many attempts. Locked for $lockoutRemaining seconds."
                        AccessibilityAnnouncer.announcePinLockout(context, lockoutRemaining)
                    }
                    is PinVerificationResult.InvalidFormat -> {
                        // Keep typing if under 6
                    }
                }
            }
        }
    }

    fun handleManualVerify() {
        if (enteredPin.length < 4) {
            errorMessage = "Please enter at least 4 digits."
            return
        }
        when (val result = lockManager.verifyPin(enteredPin)) {
            is PinVerificationResult.Success -> {
                enteredPin = ""
                errorMessage = ""
                AccessibilityAnnouncer.announcePinUnlockSuccess(context)
                onUnlockSuccess()
            }
            is PinVerificationResult.Incorrect -> {
                if (result.isNowLockedOut) {
                    lockoutRemaining = lockManager.getLockoutRemainingSeconds()
                    enteredPin = ""
                    errorMessage = "Too many attempts. Locked for $lockoutRemaining seconds."
                    AccessibilityAnnouncer.announcePinLockout(context, lockoutRemaining)
                } else {
                    enteredPin = ""
                    errorMessage = "Incorrect PIN. ${result.attemptsRemaining} attempts remaining."
                }
            }
            is PinVerificationResult.LockedOut -> {
                lockoutRemaining = result.secondsRemaining
                enteredPin = ""
                errorMessage = "Too many attempts. Locked for $lockoutRemaining seconds."
                AccessibilityAnnouncer.announcePinLockout(context, lockoutRemaining)
            }
            is PinVerificationResult.InvalidFormat -> {
                errorMessage = result.message
            }
        }
    }

    fun handleBackspace() {
        if (enteredPin.isNotEmpty()) {
            enteredPin = enteredPin.dropLast(1)
            errorMessage = ""
        }
    }

    fun handleClear() {
        enteredPin = ""
        errorMessage = ""
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = WarmStoneBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // --------------------------------------------------
            // 1. Header & Identity
            // --------------------------------------------------
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(top = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(SagePrimaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (lockoutRemaining > 0) Icons.Default.LockClock else Icons.Default.Lock,
                        contentDescription = null,
                        tint = SagePrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Text(
                    text = "SMA-Move Protected Space",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = OnWarmStone,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = if (lockoutRemaining > 0) {
                        "Account locked due to repeated incorrect attempts."
                    } else if (biometricAvailable && isBiometricEnabled) {
                        "Unlock using your biometric or enter your security PIN."
                    } else {
                        "Enter your security PIN to access patient records."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnWarmStoneVariant,
                    textAlign = TextAlign.Center
                )
            }

            // --------------------------------------------------
            // 2. Biometric Action & Feedback
            // --------------------------------------------------
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(vertical = 12.dp)
            ) {
                if (biometricAvailable && isBiometricEnabled && lockoutRemaining == 0L) {
                    SmaPrimaryButton(
                        text = "Unlock with Biometrics",
                        leadingIcon = Icons.Default.Fingerprint,
                        onClick = { launchBiometricPrompt() },
                        modifier = Modifier.fillMaxWidth(0.85f)
                    )
                }

                // PIN Dots Display
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .semantics {
                            contentDescription = "PIN entry, ${enteredPin.length} digits entered"
                        }
                ) {
                    val dotCount = if (enteredPin.length > 4) enteredPin.length.coerceAtMost(6) else 4
                    for (i in 0 until dotCount) {
                        val isFilled = i < enteredPin.length
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isFilled) SagePrimary
                                    else OutlineVariantColor.copy(alpha = 0.4f)
                                )
                        )
                    }
                }

                // Error / Lockout Banner
                AnimatedVisibility(
                    visible = errorMessage.isNotBlank() || lockoutRemaining > 0,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (lockoutRemaining > 0) ClinicalWarningContainer else ClinicalErrorContainer,
                        modifier = Modifier.fillMaxWidth(0.9f)
                    ) {
                        Text(
                            text = if (lockoutRemaining > 0) {
                                "Too many incorrect attempts. Try again in $lockoutRemaining seconds."
                            } else {
                                errorMessage
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (lockoutRemaining > 0) OnClinicalWarningContainer else OnClinicalErrorContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // --------------------------------------------------
            // 3. Accessible Numeric Keypad
            // --------------------------------------------------
            val keypadEnabled = lockoutRemaining == 0L

            Column(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val row1 = listOf('1', '2', '3')
                val row2 = listOf('4', '5', '6')
                val row3 = listOf('7', '8', '9')

                listOf(row1, row2, row3).forEach { rowDigits ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowDigits.forEach { digit ->
                            KeypadButton(
                                text = digit.toString(),
                                enabled = keypadEnabled,
                                modifier = Modifier.weight(1f),
                                onClick = { handlePinDigit(digit) }
                            )
                        }
                    }
                }

                // Bottom row: Clear, 0, Backspace
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Clear / Verify Button
                    Button(
                        onClick = {
                            if (enteredPin.length >= 4) handleManualVerify()
                            else handleClear()
                        },
                        enabled = keypadEnabled && enteredPin.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (enteredPin.length >= 4) SagePrimary else SurfaceContainerLow,
                            contentColor = if (enteredPin.length >= 4) OnSagePrimary else OnWarmStone
                        )
                    ) {
                        Text(
                            text = if (enteredPin.length >= 4) "OK" else "C",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    KeypadButton(
                        text = "0",
                        enabled = keypadEnabled,
                        modifier = Modifier.weight(1f),
                        onClick = { handlePinDigit('0') }
                    )

                    // Backspace
                    Button(
                        onClick = { handleBackspace() },
                        enabled = keypadEnabled && enteredPin.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .semantics { contentDescription = "Delete last digit" },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SurfaceContainerLow,
                            contentColor = OnWarmStone
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Backspace",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            // --------------------------------------------------
            // 4. Emergency / Sign Out Action
            // --------------------------------------------------
            SmaOutlinedButton(
                text = "Switch Role or Sign Out",
                leadingIcon = Icons.AutoMirrored.Filled.Logout,
                onClick = { showSignOutDialog = true },
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .padding(top = 12.dp)
            )
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = {
                Text("Sign Out of SMA-Move?")
            },
            text = {
                Text(
                    "Signing out will terminate your current session on this device. " +
                    "You will return to the sign-in screen and can re-authenticate anytime."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ClinicalError,
                        contentColor = Color.White
                    )
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun KeypadButton(
    text: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .height(58.dp)
            .semantics { contentDescription = "Digit $text" },
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SurfaceContainerLow,
            contentColor = OnWarmStone,
            disabledContainerColor = SurfaceContainerLow.copy(alpha = 0.5f),
            disabledContentColor = OnWarmStoneVariant.copy(alpha = 0.4f)
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp)
    ) {
        Text(
            text = text,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
