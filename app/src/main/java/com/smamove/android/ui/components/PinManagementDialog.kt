package com.smamove.android.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.smamove.android.core.security.AppLockSecurityManager
import com.smamove.android.core.security.PinVerificationResult
import com.smamove.android.ui.animations.SmaMotion
import com.smamove.android.ui.animations.rememberSmaReducedMotion
import com.smamove.android.ui.theme.*

enum class PinDialogMode {
    SETUP,
    CHANGE,
    REMOVE,
    VERIFY_TO_DISABLE
}

@Composable
fun PinManagementDialog(
    mode: PinDialogMode,
    lockManager: AppLockSecurityManager,
    onDismiss: () -> Unit,
    onSuccess: (message: String) -> Unit
) {
    // Sub-step states
    // In SETUP: 0 = Enter New, 1 = Confirm New
    // In CHANGE: 0 = Enter Current, 1 = Enter New, 2 = Confirm New
    // In REMOVE: 0 = Enter Current
    // In VERIFY_TO_DISABLE: 0 = Enter Current
    var stepIndex by remember { mutableIntStateOf(0) }
    var currentPinInput by remember { mutableStateOf("") }
    var newPinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }

    var errorMessage by remember { mutableStateOf("") }
    var lockoutRemaining by remember { mutableStateOf(lockManager.getLockoutRemainingSeconds()) }

    val activeInput = when (mode) {
        PinDialogMode.SETUP -> if (stepIndex == 0) newPinInput else confirmPinInput
        PinDialogMode.CHANGE -> when (stepIndex) {
            0 -> currentPinInput
            1 -> newPinInput
            else -> confirmPinInput
        }
        PinDialogMode.REMOVE -> currentPinInput
        PinDialogMode.VERIFY_TO_DISABLE -> currentPinInput
    }

    val titleText = when (mode) {
        PinDialogMode.SETUP -> if (stepIndex == 0) "Create Application PIN" else "Confirm Application PIN"
        PinDialogMode.CHANGE -> when (stepIndex) {
            0 -> "Verify Current PIN"
            1 -> "Enter New PIN"
            else -> "Confirm New PIN"
        }
        PinDialogMode.REMOVE -> "Enter Current PIN to Remove"
        PinDialogMode.VERIFY_TO_DISABLE -> "Verify Identity"
    }

    val subtitleText = when (mode) {
        PinDialogMode.SETUP -> if (stepIndex == 0) "Choose a 4 to 6 digit security PIN." else "Re-enter your PIN to confirm."
        PinDialogMode.CHANGE -> when (stepIndex) {
            0 -> "Enter your current PIN to authenticate."
            1 -> "Choose a new 4 to 6 digit PIN."
            else -> "Re-enter your new PIN to confirm."
        }
        PinDialogMode.REMOVE -> "Enter your PIN to remove device protection."
        PinDialogMode.VERIFY_TO_DISABLE -> "Enter your PIN to turn off application lock."
    }

    fun updateActiveInput(newVal: String) {
        when (mode) {
            PinDialogMode.SETUP -> {
                if (stepIndex == 0) newPinInput = newVal
                else confirmPinInput = newVal
            }
            PinDialogMode.CHANGE -> {
                when (stepIndex) {
                    0 -> currentPinInput = newVal
                    1 -> newPinInput = newVal
                    else -> confirmPinInput = newVal
                }
            }
            PinDialogMode.REMOVE,
            PinDialogMode.VERIFY_TO_DISABLE -> {
                currentPinInput = newVal
            }
        }
        errorMessage = ""
    }

    fun handleAdvance() {
        when (mode) {
            PinDialogMode.SETUP -> {
                if (stepIndex == 0) {
                    if (newPinInput.length < 4) {
                        errorMessage = "PIN must be at least 4 digits."
                        return
                    }
                    stepIndex = 1
                    errorMessage = ""
                } else {
                    if (confirmPinInput != newPinInput) {
                        errorMessage = "PINs do not match. Please try again."
                        confirmPinInput = ""
                        newPinInput = ""
                        stepIndex = 0
                        return
                    }
                    val result = lockManager.setupPin(newPinInput)
                    if (result is PinVerificationResult.Success) {
                        lockManager.setAppLockEnabled(true)
                        onSuccess("Application PIN configured and app lock enabled.")
                    } else if (result is PinVerificationResult.InvalidFormat) {
                        errorMessage = result.message
                        stepIndex = 0
                    }
                }
            }
            PinDialogMode.CHANGE -> {
                when (stepIndex) {
                    0 -> {
                        val result = lockManager.verifyPin(currentPinInput)
                        when (result) {
                            is PinVerificationResult.Success -> {
                                stepIndex = 1
                                errorMessage = ""
                            }
                            is PinVerificationResult.Incorrect -> {
                                currentPinInput = ""
                                errorMessage = if (result.isNowLockedOut) {
                                    "Too many attempts. Locked out for ${lockManager.getLockoutRemainingSeconds()}s."
                                } else {
                                    "Incorrect current PIN. ${result.attemptsRemaining} attempts left."
                                }
                            }
                            is PinVerificationResult.LockedOut -> {
                                currentPinInput = ""
                                errorMessage = "Locked out for ${result.secondsRemaining} seconds."
                            }
                            is PinVerificationResult.InvalidFormat -> {
                                errorMessage = result.message
                            }
                        }
                    }
                    1 -> {
                        if (newPinInput.length < 4) {
                            errorMessage = "PIN must be at least 4 digits."
                            return
                        }
                        stepIndex = 2
                        errorMessage = ""
                    }
                    2 -> {
                        if (confirmPinInput != newPinInput) {
                            errorMessage = "PINs do not match. Please try again."
                            confirmPinInput = ""
                            newPinInput = ""
                            stepIndex = 1
                            return
                        }
                        val result = lockManager.changePin(currentPinInput, newPinInput)
                        if (result is PinVerificationResult.Success) {
                            onSuccess("Application PIN changed successfully.")
                        } else {
                            errorMessage = "Unable to update PIN."
                        }
                    }
                }
            }
            PinDialogMode.REMOVE -> {
                val result = lockManager.removePin(currentPinInput)
                when (result) {
                    is PinVerificationResult.Success -> {
                        onSuccess("Application PIN removed and app lock disabled.")
                    }
                    is PinVerificationResult.Incorrect -> {
                        currentPinInput = ""
                        errorMessage = if (result.isNowLockedOut) {
                            "Too many attempts. Locked out for ${lockManager.getLockoutRemainingSeconds()}s."
                        } else {
                            "Incorrect PIN. ${result.attemptsRemaining} attempts left."
                        }
                    }
                    is PinVerificationResult.LockedOut -> {
                        currentPinInput = ""
                        errorMessage = "Locked out for ${result.secondsRemaining} seconds."
                    }
                    is PinVerificationResult.InvalidFormat -> {
                        errorMessage = result.message
                    }
                }
            }
            PinDialogMode.VERIFY_TO_DISABLE -> {
                val result = lockManager.verifyPin(currentPinInput)
                when (result) {
                    is PinVerificationResult.Success -> {
                        lockManager.setAppLockEnabled(false)
                        onSuccess("Application lock disabled.")
                    }
                    is PinVerificationResult.Incorrect -> {
                        currentPinInput = ""
                        errorMessage = if (result.isNowLockedOut) {
                            "Too many attempts. Locked out for ${lockManager.getLockoutRemainingSeconds()}s."
                        } else {
                            "Incorrect PIN. ${result.attemptsRemaining} attempts left."
                        }
                    }
                    is PinVerificationResult.LockedOut -> {
                        currentPinInput = ""
                        errorMessage = "Locked out for ${result.secondsRemaining} seconds."
                    }
                    is PinVerificationResult.InvalidFormat -> {
                        errorMessage = result.message
                    }
                }
            }
        }
    }

    val isReducedMotion = rememberSmaReducedMotion()
    var isDialogVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isDialogVisible = true
    }
    val dialogScale by animateFloatAsState(
        targetValue = if (isDialogVisible) 1f else 0.94f,
        animationSpec = if (isReducedMotion) snap() else tween(durationMillis = SmaMotion.FAST, easing = SmaMotion.ENTRANCE_EASING),
        label = "PinDialogScale"
    )
    val dialogAlpha by animateFloatAsState(
        targetValue = if (isDialogVisible) 1f else 0f,
        animationSpec = if (isReducedMotion) snap() else tween(durationMillis = SmaMotion.FAST, easing = SmaMotion.ENTRANCE_EASING),
        label = "PinDialogAlpha"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .padding(vertical = 24.dp)
                .graphicsLayer {
                    scaleX = dialogScale
                    scaleY = dialogScale
                    alpha = dialogAlpha
                },
            shape = CalmShapes.CardLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header Icon
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .background(SagePrimaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (mode == PinDialogMode.CHANGE) Icons.Default.LockReset else Icons.Default.Key,
                        contentDescription = null,
                        tint = SagePrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                // Title & Subtitle
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = OnWarmStone,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = OnWarmStoneVariant,
                        textAlign = TextAlign.Center
                    )
                }

                // PIN Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .semantics {
                            contentDescription = "${activeInput.length} of 4 to 6 digits entered"
                        }
                ) {
                    val dotCount = if (activeInput.length > 4) activeInput.length.coerceAtMost(6) else 4
                    for (i in 0 until dotCount) {
                        val isFilled = i < activeInput.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isFilled) SagePrimary
                                    else OutlineVariantColor.copy(alpha = 0.4f)
                                )
                        )
                    }
                }

                // Error Banner
                AnimatedVisibility(
                    visible = errorMessage.isNotBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ClinicalErrorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = OnClinicalErrorContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                // Numeric Keypad
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val row1 = listOf('1', '2', '3')
                    val row2 = listOf('4', '5', '6')
                    val row3 = listOf('7', '8', '9')

                    listOf(row1, row2, row3).forEach { rowDigits ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowDigits.forEach { digit ->
                                Button(
                                    onClick = {
                                        if (activeInput.length < 6) {
                                            updateActiveInput(activeInput + digit)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .semantics { contentDescription = "Digit $digit" },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SurfaceContainerLow,
                                        contentColor = OnWarmStone
                                    )
                                ) {
                                    Text(
                                        text = digit.toString(),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Row: Clear, 0, Backspace
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { updateActiveInput("") },
                            enabled = activeInput.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .semantics { contentDescription = "Clear all digits" },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SurfaceContainerLow,
                                contentColor = OnWarmStone
                            )
                        ) {
                            Text("C", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                if (activeInput.length < 6) {
                                    updateActiveInput(activeInput + '0')
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .semantics { contentDescription = "Digit 0" },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SurfaceContainerLow,
                                contentColor = OnWarmStone
                            )
                        ) {
                            Text("0", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                if (activeInput.isNotEmpty()) {
                                    updateActiveInput(activeInput.dropLast(1))
                                }
                            },
                            enabled = activeInput.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SurfaceContainerLow,
                                contentColor = OnWarmStone
                            )
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Delete",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Action Buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Cancel")
                    }

                    Button(
                        onClick = { handleAdvance() },
                        enabled = activeInput.length >= 4,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SagePrimary,
                            contentColor = OnSagePrimary
                        )
                    ) {
                        val buttonText = when (mode) {
                            PinDialogMode.SETUP -> if (stepIndex == 0) "Next" else "Save PIN"
                            PinDialogMode.CHANGE -> if (stepIndex < 2) "Next" else "Update PIN"
                            PinDialogMode.REMOVE -> "Remove"
                            PinDialogMode.VERIFY_TO_DISABLE -> "Confirm"
                        }
                        Text(buttonText, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
