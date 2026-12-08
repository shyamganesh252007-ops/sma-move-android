package com.smamove.android.feature.professional

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.smamove.android.feature.auth.AuthViewModel
import com.smamove.android.ui.components.CalmGlassSurface
import com.smamove.android.ui.components.SmaInfoCallout
import com.smamove.android.ui.components.SmaOutlinedButton
import com.smamove.android.ui.components.SmaPrimaryButton
import com.smamove.android.ui.components.SmaTopAppBar
import com.smamove.android.ui.theme.CalmShapes
import com.smamove.android.ui.theme.CalmTheme

/**
 * Healthcare Professional Registration Screen with India-specific clinical credential validation.
 *
 * Supports:
 * - Modern Medicine Doctor (Allopathic) [MBBS / MD / MS / DM / MCh]
 * - Physiotherapist (BPT / MPT)
 * - Nurse (GNM / BSc Nursing)
 * - Allied Health Professional / Occupational Therapist
 *
 * Captures State Council Registration, State Jurisdiction, Council Name,
 * National Medical Register (NMR) ID for doctors, and Healthcare Professionals Registry (HPR) ID (ABDM).
 * Strictly zero Aadhaar entry or storage.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfessionalRegistrationScreen(
    onBack: () -> Unit,
    onProceedToDocuments: () -> Unit,
    onCacheCredentials: (
        professionCategory: String,
        registrationNumber: String,
        councilName: String,
        stateJurisdiction: String,
        nmrId: String,
        hprId: String,
        institutionName: String,
        specialty: String
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    viewModel: AuthViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val colors = MaterialTheme.colorScheme
    val calmColors = CalmTheme.colors

    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }

    // Profession Category
    val professionCategories = listOf(
        "modern_medicine_doctor" to "Modern Medicine Doctor (MBBS / MD / MS)",
        "physiotherapist" to "Physiotherapist (BPT / MPT)",
        "nurse" to "Registered Nurse (GNM / BSc)",
        "occupational_therapist" to "Occupational Therapist (BOT / MOT)",
        "allied_health_professional" to "Allied Health Professional"
    )
    var selectedCategory by remember { mutableStateOf("modern_medicine_doctor") }

    // Credential details
    var registrationNumber by remember { mutableStateOf("") }
    var councilName by remember { mutableStateOf("") }
    var stateJurisdiction by remember { mutableStateOf("") }
    var nmrId by remember { mutableStateOf("") }
    var hprId by remember { mutableStateOf("") }
    var hospital by remember { mutableStateOf("") }
    var selectedSpecialty by remember { mutableStateOf("Physical Therapy & Rehabilitation") }

    // Track registration & auto-login progression
    var pendingAutoLogin by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.isSuccess) {
        if (uiState.isSuccess) {
            if (pendingAutoLogin) {
                pendingAutoLogin = false
                viewModel.submitLogin(email.trim(), password)
            } else if (uiState.user != null) {
                viewModel.resetState()
                onCacheCredentials(
                    selectedCategory,
                    registrationNumber.trim(),
                    councilName.trim(),
                    stateJurisdiction.trim(),
                    nmrId.trim(),
                    hprId.trim(),
                    hospital.trim(),
                    selectedSpecialty.trim()
                )
                Toast.makeText(context, "Clinical account created. Please proceed to upload verification documents.", Toast.LENGTH_LONG).show()
                onProceedToDocuments()
            }
        }
    }

    val specialties = when (selectedCategory) {
        "physiotherapist" -> listOf(
            "Musculoskeletal & Postural Rehabilitation",
            "Neuro-Rehabilitation & Mobility Training",
            "Cardiorespiratory Physical Therapy",
            "Pediatric Rehabilitation"
        )
        "nurse" -> listOf(
            "Critical Care & Respiratory Support",
            "Palliative & Neuromuscular Nursing",
            "Home Healthcare & Patient Monitoring",
            "General Clinical Practice"
        )
        "allied_health_professional" -> listOf(
            "Occupational Therapy & Assistive Tech",
            "Orthotics & Assistive Mobility",
            "Clinical Nutrition & Dietetics",
            "Speech & Swallow Rehabilitation"
        )
        else -> listOf(
            "Physical Medicine & Rehabilitation (PMR)",
            "Neuromuscular Medicine & Clinical Neurology",
            "Pulmonology & Respiratory Medicine",
            "Pediatrics & Developmental Medicine"
        )
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SmaTopAppBar(
                title = "Clinical Registration",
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
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header Info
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
                            imageVector = Icons.Default.MedicalServices,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Healthcare Professional Verification",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "Register your clinical credentials to access authorized patient care plans and telemetry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // Zero Aadhaar & Privacy Callout
            SmaInfoCallout(
                title = "Privacy & Verification Compliance",
                text = "Under Indian health data privacy regulations, SMA-Move verifies credentials via State Professional Councils, National Medical Register (NMR), and ABDM HPR. Never enter or upload Aadhaar numbers.",
                icon = Icons.Default.VerifiedUser
            )

            // Error Display
            if (uiState.error != null) {
                SmaInfoCallout(
                    text = uiState.error ?: "",
                    title = "Registration Note",
                    containerColor = colors.errorContainer,
                    contentColor = colors.onErrorContainer
                )
            }

            // 1. Profession Category Selection
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge,
                color = colors.surface,
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Clinical Profession Category",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )

                    professionCategories.forEach { (catKey, catLabel) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (!uiState.isLoading) {
                                        selectedCategory = catKey
                                        selectedSpecialty = when (catKey) {
                                            "physiotherapist" -> "Musculoskeletal & Postural Rehabilitation"
                                            "nurse" -> "Critical Care & Respiratory Support"
                                            "allied_health_professional" -> "Occupational Therapy & Assistive Tech"
                                            else -> "Physical Medicine & Rehabilitation (PMR)"
                                        }
                                    }
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedCategory == catKey,
                                onClick = {
                                    selectedCategory = catKey
                                    selectedSpecialty = when (catKey) {
                                        "physiotherapist" -> "Musculoskeletal & Postural Rehabilitation"
                                        "nurse" -> "Critical Care & Respiratory Support"
                                        "allied_health_professional" -> "Occupational Therapy & Assistive Tech"
                                        else -> "Physical Medicine & Rehabilitation (PMR)"
                                    }
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = colors.primary),
                                enabled = !uiState.isLoading
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(catLabel, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                        }
                    }
                }
            }

            // 2. Identity & Account Credentials
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge,
                color = colors.surface,
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Practitioner Identity & Login",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Legal Name (as per council registration) *") },
                        placeholder = { Text("e.g. Dr. Jane Doe") },
                        leadingIcon = {
                            Icon(Icons.Default.Person, contentDescription = null, tint = colors.onSurfaceVariant)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.Control,
                        enabled = !uiState.isLoading,
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Clinical Email Address *") },
                        placeholder = { Text("doctor@hospital.org") },
                        leadingIcon = {
                            Icon(Icons.Default.Email, contentDescription = null, tint = colors.onSurfaceVariant)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.Control,
                        singleLine = true,
                        enabled = !uiState.isLoading
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Account Password *") },
                        placeholder = { Text("Enter a secure password") },
                        leadingIcon = {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = colors.onSurfaceVariant)
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { isPasswordVisible = !isPasswordVisible },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isPasswordVisible) "Hide password" else "Show password",
                                    tint = colors.onSurfaceVariant
                                )
                            }
                        },
                        visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.Control,
                        singleLine = true,
                        enabled = !uiState.isLoading
                    )
                }
            }

            // 3. Official Regulatory & Council Credentials
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CalmShapes.CardLarge,
                color = colors.surface,
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Statutory Regulatory Registration",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )

                    val regLabel = when (selectedCategory) {
                        "physiotherapist" -> "State Council / Association Registration No. *"
                        "nurse" -> "State Nursing Council Registration No. *"
                        "allied_health_professional" -> "State Allied Health Council Reg No. *"
                        else -> "State Medical Council Registration No. *"
                    }

                    OutlinedTextField(
                        value = registrationNumber,
                        onValueChange = { registrationNumber = it },
                        label = { Text(regLabel) },
                        placeholder = { Text("e.g. MMC/2018/12345 or DCP/PT/456") },
                        leadingIcon = {
                            Icon(Icons.Default.CardMembership, contentDescription = null, tint = colors.onSurfaceVariant)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.Control,
                        enabled = !uiState.isLoading,
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = councilName,
                        onValueChange = { councilName = it },
                        label = { Text("Registering Council / Board Name") },
                        placeholder = { Text("e.g. Maharashtra Medical Council / Delhi Council for PT") },
                        leadingIcon = {
                            Icon(Icons.Default.AccountBalance, contentDescription = null, tint = colors.onSurfaceVariant)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.Control,
                        enabled = !uiState.isLoading,
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = stateJurisdiction,
                        onValueChange = { stateJurisdiction = it },
                        label = { Text("State / Jurisdiction") },
                        placeholder = { Text("e.g. Maharashtra, Karnataka, Delhi, All-India") },
                        leadingIcon = {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = colors.onSurfaceVariant)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.Control,
                        enabled = !uiState.isLoading,
                        singleLine = true
                    )

                    // Doctor-Specific: National Medical Register (NMR) ID
                    if (selectedCategory == "modern_medicine_doctor") {
                        OutlinedTextField(
                            value = nmrId,
                            onValueChange = { nmrId = it },
                            label = { Text("National Medical Register (NMR) ID (Optional)") },
                            placeholder = { Text("Issued by National Medical Commission (NMC)") },
                            leadingIcon = {
                                Icon(Icons.Default.Verified, contentDescription = null, tint = colors.onSurfaceVariant)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = CalmShapes.Control,
                            enabled = !uiState.isLoading,
                            singleLine = true
                        )

                        TextButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://nmr.nmc.org.in/"))
                                context.startActivity(intent)
                            },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Verify or look up on NMC National Medical Register portal", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    // Healthcare Professionals Registry (HPR ID via ABDM)
                    OutlinedTextField(
                        value = hprId,
                        onValueChange = { hprId = it },
                        label = { Text("ABDM Healthcare Professionals Registry (HPR ID - Optional)") },
                        placeholder = { Text("e.g. 14-digit ID or drname@hpr.abdm") },
                        leadingIcon = {
                            Icon(Icons.Default.Pin, contentDescription = null, tint = colors.onSurfaceVariant)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.Control,
                        enabled = !uiState.isLoading,
                        singleLine = true
                    )

                    TextButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://hpr.abdm.gov.in/"))
                            context.startActivity(intent)
                        },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Learn more about ABDM Healthcare Professionals Registry", style = MaterialTheme.typography.bodySmall)
                    }

                    OutlinedTextField(
                        value = hospital,
                        onValueChange = { hospital = it },
                        label = { Text("Hospital / Clinical Affiliation *") },
                        placeholder = { Text("e.g. Specialty Hospital, Rehabilitation Center") },
                        leadingIcon = {
                            Icon(Icons.Default.Business, contentDescription = null, tint = colors.onSurfaceVariant)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CalmShapes.Control,
                        enabled = !uiState.isLoading,
                        singleLine = true
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Clinical Focus / Specialty",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurfaceVariant
                        )
                        specialties.forEach { spec ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (!uiState.isLoading) selectedSpecialty = spec
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedSpecialty == spec,
                                    onClick = { selectedSpecialty = spec },
                                    colors = RadioButtonDefaults.colors(selectedColor = colors.primary),
                                    enabled = !uiState.isLoading
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(spec, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                            }
                        }
                    }
                }
            }

            // Action Button
            SmaPrimaryButton(
                text = if (uiState.isLoading) "Creating Clinical Account..." else "Continue to Document Submission",
                leadingIcon = Icons.AutoMirrored.Filled.ArrowForward,
                enabled = !uiState.isLoading,
                onClick = {
                    val regRequired = selectedCategory in listOf("modern_medicine_doctor", "physiotherapist", "nurse")
                    if (fullName.isBlank() || email.isBlank() || password.isBlank() || hospital.isBlank() || (regRequired && registrationNumber.isBlank())) {
                        Toast.makeText(context, "Please complete all mandatory clinical identity fields.", Toast.LENGTH_SHORT).show()
                    } else {
                        pendingAutoLogin = true
                        viewModel.submitSignup(fullName, email, password, "professional")
                    }
                }
            )

            SmaOutlinedButton(
                text = "Back to Sign In",
                onClick = onBack
            )

            Spacer(Modifier.height(32.dp))
        }
    }
}
