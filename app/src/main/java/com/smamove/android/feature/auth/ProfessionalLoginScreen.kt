package com.smamove.android.feature.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import com.smamove.android.ui.animations.smaFadeIn
import com.smamove.android.ui.animations.smaFadeOut
import com.smamove.android.ui.animations.smaExpandVertically
import com.smamove.android.ui.animations.smaShrinkVertically
import android.util.Patterns
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smamove.android.ui.animations.SmaMotion
import com.smamove.android.ui.animations.rememberSmaDuration
import com.smamove.android.ui.components.SmaAnimatedCard
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaInfoCallout
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.CalmShapes
import com.smamove.android.ui.theme.CalmTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfessionalLoginScreen(
    onNavigateBack: () -> Unit,
    onNavigateToRegistration: () -> Unit,
    onLoginSuccess: () -> Unit,
    viewModel: AuthViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val colors = MaterialTheme.colorScheme
    val calmColors = CalmTheme.colors

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }

    var councilJurisdiction by remember {
        mutableStateOf("Delhi Medical Council (DMC)")
    }

    val councilOptions = listOf(
        "Delhi Medical Council (DMC)",
        "Maharashtra Medical Council (MMC)",
        "Tamil Nadu Medical Council (TNMC)",
        "Karnataka Medical Council (KMC)",
        "All India Institute of Physical Medicine & Rehab (AIIPMR)",
        "Indian Association of Physical Therapists (IAP)"
    )

    LaunchedEffect(uiState.isSuccess) {
        if (uiState.isSuccess) {
            viewModel.resetState()
            onLoginSuccess()
        }
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Practitioner Portal",
                onBack = onNavigateBack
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
            // Stage 1 (0ms): Header Information in CalmGlassSurface
            SmaAnimatedCard(
                delayMillis = 0,
                modifier = Modifier.fillMaxWidth()
            ) {
                CalmGlassSurface(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(colors.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Healthcare Professional Portal",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                modifier = Modifier.semantics { heading() }
                            )

                            Text(
                                text = "Secure access for SMA-Move authorized physical therapists and clinical specialists in India.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }

            // Smooth vertical expansion for error callouts
            AnimatedVisibility(
                visible = !uiState.error.isNullOrBlank(),
                enter = smaFadeIn() + smaExpandVertically(),
                exit = smaFadeOut() + smaShrinkVertically()
            ) {
                SmaInfoCallout(
                    text = uiState.error ?: "",
                    title = "Authentication Error",
                    containerColor = colors.errorContainer,
                    contentColor = colors.onErrorContainer
                )
            }

            // Stage 2 (70ms): Clinical Credentials Input Card
            SmaAnimatedCard(
                delayMillis = 70,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CalmShapes.CardLarge,
                    color = colors.surface,
                    tonalElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "Sign In with Clinical Credentials",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )

                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                viewModel.clearError()
                            },
                            label = { Text("Professional Hospital Email") },
                            placeholder = { Text("name@hospital.com") },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Mail,
                                    contentDescription = null,
                                    tint = colors.onSurfaceVariant
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.Control,
                            singleLine = true,
                            enabled = !uiState.isLoading,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = colors.onSurface,
                                unfocusedTextColor = colors.onSurface,
                                focusedLabelColor = colors.primary,
                                unfocusedLabelColor = colors.onSurfaceVariant,
                                focusedBorderColor = colors.primary,
                                unfocusedBorderColor = colors.outlineVariant,
                                cursorColor = colors.primary
                            )
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                viewModel.clearError()
                            },
                            label = { Text("Password") },
                            placeholder = { Text("Enter your account password") },
                            visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = colors.onSurfaceVariant
                                )
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { isPasswordVisible = !isPasswordVisible },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Crossfade(
                                        targetState = isPasswordVisible,
                                        animationSpec = tween(
                                            durationMillis = rememberSmaDuration(SmaMotion.FAST)
                                        ),
                                        label = "Password visibility"
                                    ) { passwordVisible ->
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                            tint = colors.onSurfaceVariant
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.Control,
                            singleLine = true,
                            enabled = !uiState.isLoading,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = colors.onSurface,
                                unfocusedTextColor = colors.onSurface,
                                focusedLabelColor = colors.primary,
                                unfocusedLabelColor = colors.onSurfaceVariant,
                                focusedBorderColor = colors.primary,
                                unfocusedBorderColor = colors.outlineVariant,
                                cursorColor = colors.primary
                            )
                        )

                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Medical / PT Council Jurisdiction (India)",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )

                            councilOptions.take(3).forEach { option ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (!uiState.isLoading) councilJurisdiction = option
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = councilJurisdiction == option,
                                        onClick = {
                                            councilJurisdiction = option
                                        },
                                        enabled = !uiState.isLoading,
                                        colors = RadioButtonDefaults.colors(
                                            selectedColor = colors.primary
                                        )
                                    )

                                    Spacer(Modifier.width(6.dp))

                                    Text(
                                        text = option,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Stage 3 (140ms): Primary Sign In Button
            SmaAnimatedCard(
                delayMillis = 140,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                SmaPrimaryButton(
                    text = if (uiState.isLoading) {
                        "Authenticating..."
                    } else {
                        "Authenticate & Sign In"
                    },
                    leadingIcon = Icons.AutoMirrored.Filled.Login,
                    enabled = !uiState.isLoading,
                    onClick = {
                        val normalizedEmail = email.trim()

                        when {
                            normalizedEmail.isBlank() -> {
                                Toast.makeText(
                                    context,
                                    "Please enter your professional email.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }

                            !Patterns.EMAIL_ADDRESS.matcher(
                                normalizedEmail
                            ).matches() -> {
                                Toast.makeText(
                                    context,
                                    "Please enter a valid email address.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }

                            password.isBlank() -> {
                                Toast.makeText(
                                    context,
                                    "Please enter your password.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }

                                else -> {
                                viewModel.submitLogin(
                                    normalizedEmail,
                                    password,
                                    expectedRole = "professional"
                                )
                            }
                        }
                    }
                )

                var showForgotDialog by remember { mutableStateOf(false) }
                var resetEmail by remember { mutableStateOf("") }
                var resetToken by remember { mutableStateOf("") }
                var resetNewPassword by remember { mutableStateOf("") }
                var resetStep by remember { mutableStateOf(1) }
                var resetMessage by remember { mutableStateOf<String?>(null) }
                var resetBusy by remember { mutableStateOf(false) }

                TextButton(
                    onClick = {
                        resetEmail = email
                        resetToken = ""
                        resetNewPassword = ""
                        resetStep = 1
                        resetMessage = null
                        showForgotDialog = true
                    },
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Forgot Password?")
                }

                if (showForgotDialog) {
                    AlertDialog(
                        onDismissRequest = { if (!resetBusy) showForgotDialog = false },
                        title = {
                            Text(
                                text = if (resetStep == 1) "Reset Password" else "Enter Reset Token",
                                fontWeight = FontWeight.Bold
                            )
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (resetStep == 1) {
                                    OutlinedTextField(
                                        value = resetEmail,
                                        onValueChange = { resetEmail = it },
                                        label = { Text("Registered Email") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    OutlinedTextField(
                                        value = resetToken,
                                        onValueChange = { resetToken = it },
                                        label = { Text("Reset Token") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = resetNewPassword,
                                        onValueChange = { resetNewPassword = it },
                                        label = { Text("New Password") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                resetMessage?.let { msg ->
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.primary
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                enabled = !resetBusy,
                                onClick = {
                                    resetBusy = true
                                    if (resetStep == 1) {
                                        viewModel.requestPasswordReset(resetEmail) { ok, msg, devToken ->
                                            resetBusy = false
                                            resetMessage = msg
                                            if (ok) {
                                                if (!devToken.isNullOrBlank()) {
                                                    resetToken = devToken
                                                }
                                                resetStep = 2
                                            }
                                        }
                                    } else {
                                        viewModel.resetPassword(resetToken, resetNewPassword) { ok, msg ->
                                            resetBusy = false
                                            resetMessage = msg
                                            if (ok) {
                                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                                showForgotDialog = false
                                            }
                                        }
                                    }
                                }
                            ) {
                                Text(if (resetStep == 1) "Send Reset Request" else "Update Password")
                            }
                        },
                        dismissButton = {
                            TextButton(
                                enabled = !resetBusy,
                                onClick = { showForgotDialog = false }
                            ) {
                                Text("Cancel")
                            }
                        }
                    )
                }
                }
            }

            // Stage 4 (210ms): New Specialist Registration & Verification Notice
            SmaAnimatedCard(
                delayMillis = 210,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    // New Practitioner Registration
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.CardSubtle,
                        color = colors.surface,
                        tonalElevation = 1.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "New Specialist Registration",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )

                            Text(
                                text = "Need to register your HPR ID and submit clinical registration documents for verification?",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )

                            SmaOutlinedButton(
                                text = "Register Clinical Identity & HPR ID",
                                leadingIcon = Icons.Default.Badge,
                                onClick = onNavigateToRegistration
                            )
                        }
                    }

                    // Verification Notice
                    SmaInfoCallout(
                        text = "Access to patient care plans is intended for verified clinical specialists with appropriate credentials. Registration does not automatically grant access to patient records until administrative verification completes.",
                        title = "Verification Notice",
                        icon = Icons.Default.GppMaybe,
                        containerColor = calmColors.softMist,
                        contentColor = colors.primary
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
