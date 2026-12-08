package com.smamove.android.navigation

import android.content.Context
import android.content.SharedPreferences
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.launch

// Animations & Motion System
import com.smamove.android.ui.animations.rememberSmaReducedMotion
import com.smamove.android.ui.animations.smaNavEnterTransition
import com.smamove.android.ui.animations.smaNavExitTransition
import com.smamove.android.ui.animations.smaNavPopEnterTransition
import com.smamove.android.ui.animations.smaNavPopExitTransition
import com.smamove.android.ui.animations.smaTabEnterTransition
import com.smamove.android.ui.animations.smaTabExitTransition

// Core Network & Security
import com.smamove.android.core.network.ApiClient
import com.smamove.android.core.network.ApiService
import com.smamove.android.core.security.AppLockSecurityManager
import com.smamove.android.core.security.EncryptedTokenStorage
import com.smamove.android.ui.components.AppLockScreen
import com.smamove.android.ui.components.SmaRoleBottomNavigationBar

// Authentication
import com.smamove.android.feature.auth.AuthRepository
import com.smamove.android.feature.auth.AuthViewModel
import com.smamove.android.feature.auth.AuthViewModelFactory
import com.smamove.android.feature.auth.CaregiverRegistrationScreen
import com.smamove.android.feature.auth.CaregiverVerificationScreen
import com.smamove.android.feature.auth.FamilyLoginScreen
import com.smamove.android.feature.auth.PatientLoginScreen
import com.smamove.android.feature.auth.PatientRegistrationScreen
import com.smamove.android.feature.auth.ProfessionalLoginScreen

// Appointment Integration
import com.smamove.android.feature.appointments.AppointmentDetailsScreen
import com.smamove.android.feature.appointments.AppointmentRepository
import com.smamove.android.feature.appointments.AppointmentViewModel
import com.smamove.android.feature.appointments.AppointmentViewModelFactory

// Medical Records Integration
import com.smamove.android.feature.records.LocalMedicalDocumentStore
import com.smamove.android.feature.records.MedicalRecordsRepository
import com.smamove.android.feature.records.MedicalRecordsViewModel
import com.smamove.android.feature.records.MedicalRecordsViewModelFactory
import com.smamove.android.feature.records.MedicalRecordsScreen

// Other Features
import com.smamove.android.feature.accessibility.AccessibilitySettingsScreen
import com.smamove.android.feature.accessibility.LiveContrastPreviewScreen
import com.smamove.android.feature.caregiver.CareCircleRepository
import com.smamove.android.feature.caregiver.CareCircleViewModel
import com.smamove.android.feature.caregiver.CareCircleViewModelFactory
import com.smamove.android.feature.caregiver.CaregiverDashboardScreen
import com.smamove.android.feature.caregiver.ScheduleCareTaskScreen
import com.smamove.android.feature.caregiver.CaregiverInvitationAcceptScreen
import com.smamove.android.feature.caregiver.InviteCaregiverScreen
import com.smamove.android.feature.caregiver.ManageConnectedCaregiversScreen
import com.smamove.android.feature.caregiver.ReviewInvitationScreen
import com.smamove.android.feature.caregiver.SharedCareUpdatesScreen
import com.smamove.android.feature.careplan.CarePlanRepository
import com.smamove.android.feature.careplan.CarePlanScreen
import com.smamove.android.feature.careplan.CarePlanViewModel
import com.smamove.android.feature.careplan.CarePlanViewModelFactory
import com.smamove.android.feature.careplan.CareTaskDetailsScreen
import com.smamove.android.feature.careplan.DailyCarePlanDetailsScreen
import com.smamove.android.feature.health.CareRemindersScreen
import com.smamove.android.feature.health.DoctorVisitSummaryScreen
import com.smamove.android.feature.health.EnergyPacingScreen
import com.smamove.android.feature.health.HealthRepository
import com.smamove.android.feature.health.HealthTrackerScreen
import com.smamove.android.feature.health.HealthViewModel
import com.smamove.android.feature.health.HelpMeTodayScreen
import com.smamove.android.feature.health.MyProgressScreen
import com.smamove.android.feature.health.WellbeingHubRepository
import com.smamove.android.feature.health.WellbeingHubViewModel
import com.smamove.android.feature.journal.CheckInConfirmationScreen
import com.smamove.android.feature.journal.JournalRepository
import com.smamove.android.feature.journal.JournalViewModel
import com.smamove.android.feature.journal.JournalViewModelFactory
import com.smamove.android.feature.movetrack.MoveTrackConsentOptionsScreen
import com.smamove.android.feature.movetrack.MoveTrackConsentScreen
import com.smamove.android.feature.movetrack.MoveTrackDetailedConsentScreen
import com.smamove.android.feature.movetrack.LiveMoveTrackSessionSummaryScreen
import com.smamove.android.feature.movetrack.MoveTrackLiveTrackingScreen
import com.smamove.android.feature.movetrack.MoveTrackPrivacySettingsScreen
import com.smamove.android.feature.movetrack.MoveTrackSessionInfoScreen
import com.smamove.android.feature.movetrack.MoveTrackSessionSummaryScreen
import com.smamove.android.feature.movetrack.MoveTrackRepository
import com.smamove.android.feature.movetrack.MoveTrackViewModel
import com.smamove.android.feature.movetrack.MoveTrackViewModelFactory
import com.smamove.android.feature.movetrack.MoveTrackConsentStore
import com.smamove.android.feature.movetrack.MoveTrackHistoryScreen
import com.smamove.android.feature.movetrack.SharedPreferencesMoveTrackSyncQueue
import com.smamove.android.feature.patient.PatientDashboardRepository
import com.smamove.android.feature.patient.PatientDashboardScreen
import com.smamove.android.feature.patient.PatientDashboardViewModel
import com.smamove.android.feature.patient.PatientDashboardViewModelFactory
import com.smamove.android.feature.professional.ProfessionalProfileScreen
import com.smamove.android.feature.professional.ProfessionalRegistrationScreen
import com.smamove.android.feature.professional.ProfessionalVerificationPendingScreen
import com.smamove.android.feature.professional.ProfessionalVerificationSubmissionScreen
import com.smamove.android.feature.roleselection.RoleSelectionScreen
import com.smamove.android.feature.roleselection.UserRole
import com.smamove.android.feature.settings.AccountSecuritySettingsScreen
import com.smamove.android.feature.settings.NotificationPreferencesScreen
import com.smamove.android.feature.settings.ProfileSettingsScreen
import com.smamove.android.feature.profile.ProfileViewModel
import com.smamove.android.feature.profile.ProfileViewModelFactory
import com.smamove.android.feature.system.SystemStatesScreen

private const val ROUTE_FAMILY_LOGIN = "family_login"
private const val ROUTE_PATIENT_REGISTRATION = "patient_registration"

/**
 * Android Keystore-backed App Lock Gate.
 *
 * Enforces automatic locking upon backgrounding and initial startup based on user
 * preferences. Completely conceals protected health records and navigation UI
 * behind [AppLockScreen] while locked, without altering the NavController back stack.
 */
@Composable
private fun AppLockGate(
    lockManager: AppLockSecurityManager,
    onSignOut: () -> Unit,
    content: @Composable () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    var isAppLockEnabled by remember {
        mutableStateOf(lockManager.isAppLockEnabled())
    }

    var isLocked by remember {
        mutableStateOf(isAppLockEnabled)
    }

    var backgroundTimestamp by remember {
        mutableStateOf(0L)
    }

    // Observe changes in Keystore-backed security preferences
    DisposableEffect(lockManager) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == AppLockSecurityManager.KEY_APP_LOCK_ENABLED ||
                key == AppLockSecurityManager.KEY_PIN_HASH
            ) {
                val enabled = lockManager.isAppLockEnabled()
                isAppLockEnabled = enabled
                if (!enabled) {
                    isLocked = false
                }
            }
        }
        lockManager.registerChangeListener(listener)
        onDispose {
            lockManager.unregisterChangeListener(listener)
        }
    }

    // Enforce auto-lock on backgrounding
    DisposableEffect(lifecycleOwner, isAppLockEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (lockManager.isAppLockEnabled()) {
                        backgroundTimestamp = System.currentTimeMillis()
                    }
                }
                Lifecycle.Event.ON_START -> {
                    if (lockManager.isAppLockEnabled() && backgroundTimestamp > 0L) {
                        val elapsed = System.currentTimeMillis() - backgroundTimestamp
                        val timeout = lockManager.getAutoLockTimeout().durationMs
                        if (elapsed >= timeout) {
                            isLocked = true
                        }
                        backgroundTimestamp = 0L
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (isAppLockEnabled && isLocked) {
        AppLockScreen(
            lockManager = lockManager,
            onUnlockSuccess = { isLocked = false },
            onSignOut = {
                isLocked = false
                onSignOut()
            }
        )
    } else {
        content()
    }
}

/**
 * Main application navigation.
 *
 * Uses a shared authenticated API service for authentication
 * and appointment-related requests.
 */
@Composable
fun AppNavigation(
    authRepository: AuthRepository? = null,
    sessionRestorationManager: SessionRestorationManager? = null
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // --------------------------------------------------
    // 1. Shared authenticated networking & security
    // --------------------------------------------------

    val storage = remember(context) {
        EncryptedTokenStorage(context.applicationContext)
    }

    val lockManager = remember(context) {
        AppLockSecurityManager.create(context)
    }

    val apiService = remember(storage) {
        val okHttpClient = ApiClient.createOkHttpClient(
            tokenStorage = storage,
            onSessionExpired = {
                SessionExpiryHandler.notifySessionExpired()
            }
        )

        ApiClient.createRetrofit(okHttpClient)
            .create(ApiService::class.java)
    }

    // --------------------------------------------------
    // 2. Session restoration manager
    // --------------------------------------------------

    val resolvedAuthRepository = remember(
        context,
        authRepository,
        apiService,
        storage
    ) {
        authRepository ?: run {
            AuthRepository.initialize(apiService, storage)
            AuthRepository(apiService, storage)
        }
    }

    val manager = remember(
        resolvedAuthRepository,
        sessionRestorationManager
    ) {
        sessionRestorationManager ?: SessionRestorationManager(resolvedAuthRepository)
    }

    var sessionState by remember {
        mutableStateOf<SessionRestorationState>(
            SessionRestorationState.Checking
        )
    }

    var retryTrigger by remember {
        mutableStateOf(0)
    }

    LaunchedEffect(retryTrigger) {
        sessionState = SessionRestorationState.Checking
        sessionState = manager.resolveInitialSession()
    }

    AppLockGate(
        lockManager = lockManager,
        onSignOut = {
            coroutineScope.launch {
                manager.performLogout()
                sessionState = SessionRestorationState.Unauthenticated
            }
        }
    ) {
        when (val state = sessionState) {

            is SessionRestorationState.Checking -> {
                SessionRestorationLoadingScreen()
            }

            is SessionRestorationState.NetworkUnavailable -> {
                SessionRestorationErrorScreen(
                    message = state.message,
                    onRetry = {
                        retryTrigger++
                    },
                    onSignOut = {
                        coroutineScope.launch {
                            manager.performLogout()
                            sessionState =
                                SessionRestorationState.Unauthenticated
                        }
                    }
                )
            }

            is SessionRestorationState.Authenticated,
            is SessionRestorationState.Unauthenticated -> {

                val startDestination = remember(state) {
                    manager.resolveStartDestination(state)
                }

                val navController = rememberNavController()

                // --------------------------------------------------
                // 4. Repositories & Shared ViewModels
                // --------------------------------------------------

                val carePlanRepository = remember(apiService, storage) {
                    CarePlanRepository(
                        apiService = apiService,
                        tokenStorage = storage,
                        securePreferences = EncryptedTokenStorage.createEncryptedPreferences(context)
                    )
                }

                val journalRepository = remember(storage) {
                    JournalRepository(
                        tokenStorage = storage,
                        securePreferences = EncryptedTokenStorage.createEncryptedPreferences(context)
                    )
                }

                val carePlanViewModel: CarePlanViewModel = viewModel(
                    factory = CarePlanViewModelFactory(carePlanRepository)
                )
                val journalViewModel: JournalViewModel = viewModel(
                    factory = JournalViewModelFactory(journalRepository)
                )
                val healthRepository = remember(storage) {
                    HealthRepository(
                        tokenStorage = storage,
                        securePreferences = EncryptedTokenStorage.createEncryptedPreferences(context)
                    )
                }
                val healthViewModel: HealthViewModel = remember(healthRepository) {
                    HealthViewModel(healthRepository)
                }

                val wellbeingHubRepository = remember(storage) {
                    WellbeingHubRepository(
                        tokenStorage = storage,
                        securePreferences = EncryptedTokenStorage.createEncryptedPreferences(context)
                    )
                }
                val wellbeingHubViewModel: WellbeingHubViewModel = remember(wellbeingHubRepository) {
                    WellbeingHubViewModel(wellbeingHubRepository)
                }

                val patientDashboardRepository = remember(apiService, storage) {
                    PatientDashboardRepository(
                        apiService = apiService,
                        tokenStorage = storage
                    )
                }

                val patientDashboardViewModel: PatientDashboardViewModel = viewModel(
                    factory = PatientDashboardViewModelFactory(patientDashboardRepository)
                )

                val moveTrackConsentStore = remember(context, storage) {
                    MoveTrackConsentStore(context.applicationContext) {
                        storage.getUserId()?.takeIf { it > 0 }
                    }
                }

                val moveTrackSyncQueue = remember(context) {
                    SharedPreferencesMoveTrackSyncQueue(context.applicationContext)
                }

                val moveTrackRepository = remember(apiService, storage, moveTrackConsentStore, moveTrackSyncQueue) {
                    MoveTrackRepository(
                        apiService = apiService,
                        tokenStorage = storage,
                        consentStore = moveTrackConsentStore,
                        syncQueue = moveTrackSyncQueue
                    )
                }

                val moveTrackViewModel: MoveTrackViewModel = viewModel(
                    factory = MoveTrackViewModelFactory(moveTrackRepository, moveTrackConsentStore)
                )

                // Appointment repository
                val appointmentRepository = remember(apiService, storage) {
                    AppointmentRepository(apiService, storage)
                }

                // Appointment ViewModel
                val appointmentViewModel: AppointmentViewModel = viewModel(
                    factory = AppointmentViewModelFactory(
                        appointmentRepository
                    )
                )

                // Auth ViewModel (shared authentication state)
                val authViewModel: AuthViewModel = viewModel(
                    factory = AuthViewModelFactory(
                        resolvedAuthRepository
                    )
                )

                // Profile ViewModel
                val profileViewModel: ProfileViewModel = viewModel(
                    factory = ProfileViewModelFactory(
                        resolvedAuthRepository
                    )
                )

                // Medical Records Repository & ViewModel
                val medicalRecordsRepository = remember(apiService, storage) {
                    MedicalRecordsRepository(apiService, storage)
                }

                val localMedicalDocumentStore = remember(context, storage) {
                    LocalMedicalDocumentStore(
                        context = context.applicationContext,
                        tokenStorage = storage,
                        securePreferences = EncryptedTokenStorage.createEncryptedPreferences(context)
                    )
                }

                val medicalRecordsViewModel: MedicalRecordsViewModel = viewModel(
                    factory = MedicalRecordsViewModelFactory(
                        medicalRecordsRepository,
                        localMedicalDocumentStore
                    )
                )

                // CareCircle Repository & ViewModel
                val careCircleRepository = remember(apiService, storage) {
                    CareCircleRepository(apiService, storage)
                }

                val careCircleViewModel: CareCircleViewModel = viewModel(
                    factory = CareCircleViewModelFactory(
                        careCircleRepository
                    )
                )

                // Shared Professional ViewModel (preserves credentials across registration & verification)
                val professionalViewModel: com.smamove.android.feature.professional.ProfessionalViewModel = viewModel()

                // Global session expiry observer (placed after all ViewModels so full cleanup runs)
                LaunchedEffect(Unit) {
                    SessionExpiryHandler.expiryEvents.collect {
                        val currentRoute = navController.currentDestination?.route
                        val isAuthRoute =
                            currentRoute == Routes.ROLE_SELECTION ||
                                    currentRoute == Routes.PATIENT_LOGIN ||
                                    currentRoute == ROUTE_PATIENT_REGISTRATION ||
                                    currentRoute == ROUTE_FAMILY_LOGIN ||
                                    currentRoute == Routes.CAREGIVER_REGISTRATION ||
                                    currentRoute?.startsWith(Routes.CAREGIVER_VERIFICATION) == true ||
                                    currentRoute == Routes.PROFESSIONAL_LOGIN ||
                                    currentRoute == Routes.PROFESSIONAL_REGISTRATION

                        if (!isAuthRoute) {
                            journalViewModel.clearInMemorySession()
                            carePlanViewModel.clearInMemorySession()
                            healthViewModel.clearInMemorySession()
                            wellbeingHubViewModel.clearInMemorySession()
                            patientDashboardViewModel.clearInMemorySession()
                            medicalRecordsViewModel.clearInMemorySession()
                            careCircleViewModel.clearInMemorySession()
                            professionalViewModel.clearInMemorySession()
                            appointmentViewModel.clearInMemorySession()
                            moveTrackViewModel.resetSession()
                            carePlanRepository.clearLocalCache()
                            manager.performLogout()

                            navController.navigate(Routes.ROLE_SELECTION) {
                                popUpTo(0) {
                                    inclusive = true
                                }
                                launchSingleTop = true
                            }
                        }
                    }
                }

                val handleSignOut: () -> Unit = {
                    coroutineScope.launch {
                        journalViewModel.clearInMemorySession()
                        carePlanViewModel.clearInMemorySession()
                        healthViewModel.clearInMemorySession()
                        wellbeingHubViewModel.clearInMemorySession()
                        patientDashboardViewModel.clearInMemorySession()
                        medicalRecordsViewModel.clearInMemorySession()
                        careCircleViewModel.clearInMemorySession()
                        professionalViewModel.clearInMemorySession()
                        appointmentViewModel.clearInMemorySession()
                        moveTrackViewModel.resetSession()
                        carePlanRepository.clearLocalCache()
                        manager.performLogout()

                        navController.navigate(Routes.ROLE_SELECTION) {
                            popUpTo(0) {
                                inclusive = true
                            }
                            launchSingleTop = true
                        }
                    }
                }

                // --------------------------------------------------
                // 6. Navigation graph with accessible transitions
                // --------------------------------------------------

                val isReducedMotion = rememberSmaReducedMotion()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route
                val currentUserRole = storage.getUserRole()

                val isCaregiverShellVisible = when {
                    currentRoute == Routes.CAREGIVER_DASHBOARD -> true
                    currentRoute == Routes.SHARED_CARE_UPDATES -> true
                    currentRoute == Routes.CAREGIVER_ACCEPT_INVITATION -> true
                    currentRoute?.startsWith("caregiver_schedule_task") == true -> true
                    currentRoute?.startsWith("care_task_details") == true && currentUserRole == "caregiver" -> true
                    else -> false
                }

                val caregiverTab = when {
                    currentRoute == Routes.SHARED_CARE_UPDATES -> "updates"
                    currentRoute == Routes.CAREGIVER_ACCEPT_INVITATION -> "connections"
                    else -> "patients"
                }

                val navigatePatientTab: (String) -> Unit = { targetRoute ->
                    if (navController.currentDestination?.route != targetRoute) {
                        navController.navigate(targetRoute) {
                            popUpTo(Routes.PATIENT_DASHBOARD) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }

                val navigateCaregiverTab: (String) -> Unit = { targetRoute ->
                    navController.navigate(targetRoute) {
                        popUpTo(Routes.CAREGIVER_DASHBOARD) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (isCaregiverShellVisible) {
                            SmaRoleBottomNavigationBar(
                                currentDestination = caregiverTab,
                                destinations = listOf(
                                    Triple("patients", Icons.Default.Group, "Patients"),
                                    Triple("updates", Icons.Default.Notifications, "Updates"),
                                    Triple("connections", Icons.Default.PersonAdd, "Invitations"),
                                    Triple("logout", Icons.AutoMirrored.Filled.Logout, "Sign Out")
                                ),
                                onNavigate = { dest ->
                                    when (dest) {
                                        "patients" -> navigateCaregiverTab(Routes.CAREGIVER_DASHBOARD)
                                        "updates" -> navigateCaregiverTab(Routes.SHARED_CARE_UPDATES)
                                        "connections" -> navigateCaregiverTab(Routes.CAREGIVER_ACCEPT_INVITATION)
                                        "logout" -> handleSignOut()
                                    }
                                }
                            )
                        }
                    }
                ) { shellPadding ->
                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    modifier = Modifier.padding(shellPadding),
                    enterTransition = smaNavEnterTransition(isReducedMotion),
                    exitTransition = smaNavExitTransition(isReducedMotion),
                    popEnterTransition = smaNavPopEnterTransition(isReducedMotion),
                    popExitTransition = smaNavPopExitTransition(isReducedMotion)
                ) {

                    // ==========================================
                    // 0. ROLE SELECTION & ONBOARDING
                    // ==========================================

                    composable(Routes.ROLE_SELECTION) {
                        RoleSelectionScreen(
                            onNavigateToRole = { role ->
                                when (role) {
                                    UserRole.PATIENT -> {
                                        navController.navigate(
                                            Routes.PATIENT_LOGIN
                                        )
                                    }

                                    UserRole.FAMILY -> {
                                        navController.navigate(
                                            ROUTE_FAMILY_LOGIN
                                        )
                                    }

                                    UserRole.PROFESSIONAL -> {
                                        navController.navigate(
                                            Routes.PROFESSIONAL_LOGIN
                                        )
                                    }
                                }
                            }
                        )
                    }

                    // Patient Login
                    composable(Routes.PATIENT_LOGIN) {
                        PatientLoginScreen(
                            viewModel = authViewModel,
                            onNavigateBack = {
                                navController.popBackStack()
                            },
                            onLoginSuccess = {
                                profileViewModel.refresh()
                                journalViewModel.loadEntries()
                                healthViewModel.loadObservations()
                                appointmentViewModel.loadAppointments()
                                moveTrackViewModel.loadLocalConsent()
                                wellbeingHubViewModel.loadAll()
                                patientDashboardViewModel.refresh()
                                carePlanViewModel.loadTasks()
                                medicalRecordsViewModel.loadDocuments(forceRefresh = true)
                                navController.navigate(Routes.PATIENT_DASHBOARD) {
                                    popUpTo(Routes.ROLE_SELECTION) {
                                        inclusive = true
                                    }
                                }
                            },
                            onNavigateToRegistration = {
                                navController.navigate(ROUTE_PATIENT_REGISTRATION)
                            }
                        )
                    }

                    // Patient Registration
                    composable(ROUTE_PATIENT_REGISTRATION) {
                        PatientRegistrationScreen(
                            onNavigateBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // Family / Caregiver Login
                    composable(ROUTE_FAMILY_LOGIN) {
                        FamilyLoginScreen(
                            viewModel = authViewModel,
                            onNavigateBack = {
                                navController.popBackStack()
                            },
                            onNavigateToRegister = {
                                navController.navigate(Routes.CAREGIVER_REGISTRATION)
                            },
                            onLoginSuccess = {
                                profileViewModel.refresh()
                                navController.navigate(
                                    Routes.CAREGIVER_DASHBOARD
                                ) {
                                    popUpTo(Routes.ROLE_SELECTION) {
                                        inclusive = true
                                    }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    // Caregiver Registration
                    composable(Routes.CAREGIVER_REGISTRATION) {
                        CaregiverRegistrationScreen(
                            viewModel = authViewModel,
                            onNavigateBack = {
                                navController.popBackStack()
                            },
                            onNavigateToLogin = {
                                navController.navigate(ROUTE_FAMILY_LOGIN) {
                                    popUpTo(ROUTE_FAMILY_LOGIN) {
                                        inclusive = true
                                    }
                                }
                            },
                            onRegistrationSuccess = { email, status ->
                                if (status.equals("pending", ignoreCase = true)) {
                                    navController.navigate("${Routes.CAREGIVER_VERIFICATION}/$email")
                                } else {
                                    navController.navigate(ROUTE_FAMILY_LOGIN) {
                                        popUpTo(ROUTE_FAMILY_LOGIN) {
                                            inclusive = true
                                        }
                                    }
                                }
                            }
                        )
                    }

                    // Caregiver Email Verification
                    composable(
                        route = "${Routes.CAREGIVER_VERIFICATION}/{email}",
                        arguments = listOf(
                            navArgument("email") {
                                type = NavType.StringType
                                defaultValue = ""
                            }
                        )
                    ) { backStackEntry ->
                        val email = backStackEntry.arguments?.getString("email") ?: ""
                        CaregiverVerificationScreen(
                            email = email,
                            viewModel = authViewModel,
                            onVerificationSuccess = {
                                navController.navigate(ROUTE_FAMILY_LOGIN) {
                                    popUpTo(Routes.ROLE_SELECTION) {
                                        inclusive = false
                                    }
                                    launchSingleTop = true
                                }
                            },
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // Caregiver Accept Patient Invitation
                    composable(Routes.CAREGIVER_ACCEPT_INVITATION) {
                        CaregiverInvitationAcceptScreen(
                            viewModel = careCircleViewModel,
                            onBack = {
                                navController.popBackStack()
                            },
                            onConnected = {
                                navController.navigate(Routes.CAREGIVER_DASHBOARD) {
                                    popUpTo(Routes.CAREGIVER_DASHBOARD) {
                                        inclusive = true
                                    }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    // ==========================================
                    // A. PATIENT EXPERIENCE (SCREENS 1 - 9)
                    // ==========================================

                    // 1. Patient Dashboard
                    composable(
                        route = Routes.PATIENT_DASHBOARD,
                        enterTransition = smaTabEnterTransition(isReducedMotion),
                        exitTransition = smaTabExitTransition(isReducedMotion),
                        popEnterTransition = smaTabEnterTransition(isReducedMotion),
                        popExitTransition = smaTabExitTransition(isReducedMotion)
                    ) {
                        PatientDashboardScreen(
                            carePlanViewModel = carePlanViewModel,
                            journalViewModel = journalViewModel,
                            dashboardViewModel = patientDashboardViewModel,

                            onOpenMoveTrack = {
                                navController.navigate(
                                    Routes.MOVETRACK_CONSENT
                                )
                            },

                            onOpenMoveTrackPrivacy = {
                                navController.navigate(
                                    Routes.MOVETRACK_PRIVACY_SETTINGS
                                )
                            },

                            onOpenCarePlan = {
                                navigatePatientTab(Routes.CARE_PLAN)
                            },

                            onOpenTaskDetails = { taskId ->
                                navController.navigate(
                                    Routes.careTaskDetails(taskId)
                                )
                            },

                            onOpenJournal = {
                                navigatePatientTab(Routes.HEALTH_TRACKER)
                            },

                            onOpenAppointments = {
                                navController.navigate(
                                    Routes.APPOINTMENT_DETAILS
                                )
                            },

                            onOpenMedicalRecords = {
                                navController.navigate(
                                    Routes.MEDICAL_RECORDS
                                )
                            },

                            onOpenProfile = {
                                navigatePatientTab(Routes.PROFILE_SETTINGS)
                            },

                            onOpenAccessibility = {
                                navController.navigate(
                                    Routes.ACCESSIBILITY_SETTINGS
                                )
                            },

                            onOpenPrivacy = {
                                navController.navigate(
                                    Routes.MOVETRACK_PRIVACY_SETTINGS
                                )
                            }
                        )
                    }

                    // 2. Daily Care Plan
                    composable(
                        route = Routes.CARE_PLAN,
                        enterTransition = smaTabEnterTransition(isReducedMotion),
                        exitTransition = smaTabExitTransition(isReducedMotion),
                        popEnterTransition = smaTabEnterTransition(isReducedMotion),
                        popExitTransition = smaTabExitTransition(isReducedMotion)
                    ) {
                        CarePlanScreen(
                            viewModel = carePlanViewModel,
                            onBack = {
                                navController.popBackStack()
                            },
                            onOpenTaskDetails = { taskId ->
                                navController.navigate(
                                    Routes.careTaskDetails(taskId)
                                )
                            },
                            onNavigateHome = {
                                navigatePatientTab(Routes.PATIENT_DASHBOARD)
                            },
                            onNavigateJournal = {
                                navigatePatientTab(Routes.HEALTH_TRACKER)
                            },
                            onNavigateProfile = {
                                navigatePatientTab(Routes.PROFILE_SETTINGS)
                            },
                            onPlanChanged = {
                                patientDashboardViewModel.refresh()
                            }
                        )
                    }

                    // 3. Daily Care Plan Details
                    composable(Routes.DAILY_CARE_PLAN_DETAILS) {
                        DailyCarePlanDetailsScreen(
                            viewModel = carePlanViewModel,
                            onBack = {
                                navController.popBackStack()
                            },
                            onOpenTaskDetails = { taskId ->
                                navController.navigate(
                                    Routes.careTaskDetails(taskId)
                                )
                            }
                        )
                    }

                    // 4. Care Task Details
                    composable(
                        route = Routes.CARE_TASK_DETAILS,
                        arguments = listOf(
                            navArgument("taskId") {
                                type = NavType.IntType
                                defaultValue = 1
                            }
                        )
                    ) { backStackEntry ->

                        val taskId =
                            backStackEntry.arguments?.getInt("taskId") ?: 1

                        CareTaskDetailsScreen(
                            taskId = taskId,
                            viewModel = carePlanViewModel,
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // 5. Health & Progress Tracker
                    composable(
                        route = Routes.HEALTH_TRACKER,
                        enterTransition = smaTabEnterTransition(isReducedMotion),
                        exitTransition = smaTabExitTransition(isReducedMotion),
                        popEnterTransition = smaTabEnterTransition(isReducedMotion),
                        popExitTransition = smaTabExitTransition(isReducedMotion)
                    ) {
                        HealthTrackerScreen(
                            viewModel = healthViewModel,
                            onBack = {
                                navController.popBackStack()
                            },
                            onOpenProgress = {
                                navController.navigate(Routes.MY_PROGRESS)
                            },
                            onOpenVisitSummary = {
                                navController.navigate(Routes.DOCTOR_VISIT_SUMMARY)
                            },
                            onOpenEnergyPacing = {
                                navController.navigate(Routes.ENERGY_PACING)
                            },
                            onOpenHelpMeToday = {
                                navController.navigate(Routes.HELP_ME_TODAY)
                            },
                            onOpenCareReminders = {
                                navController.navigate(Routes.CARE_REMINDERS)
                            },
                            onOpenMedicalRecords = {
                                navController.navigate(Routes.MEDICAL_RECORDS)
                            },
                            onNavigateHome = {
                                navigatePatientTab(Routes.PATIENT_DASHBOARD)
                            },
                            onNavigateCarePlan = {
                                navigatePatientTab(Routes.CARE_PLAN)
                            },
                            onNavigateProfile = {
                                navigatePatientTab(Routes.PROFILE_SETTINGS)
                            }
                        )
                    }

                    // 6a. Energy & Pacing Planner
                    composable(Routes.ENERGY_PACING) {
                        EnergyPacingScreen(
                            viewModel = wellbeingHubViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    // 6a2. Help Me Today
                    composable(Routes.HELP_ME_TODAY) {
                        HelpMeTodayScreen(
                            viewModel = wellbeingHubViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    // 6a3. Care Reminders
                    composable(Routes.CARE_REMINDERS) {
                        CareRemindersScreen(
                            viewModel = wellbeingHubViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    // 6. My Progress
                    composable(Routes.MY_PROGRESS) {
                        MyProgressScreen(
                            healthViewModel = healthViewModel,
                            carePlanViewModel = carePlanViewModel,
                            dashboardViewModel = patientDashboardViewModel,
                            onBack = {
                                navController.popBackStack()
                            },
                            onOpenVisitSummary = {
                                navController.navigate(Routes.DOCTOR_VISIT_SUMMARY)
                            }
                        )
                    }

                    // 6b. Doctor Visit Summary
                    composable(Routes.DOCTOR_VISIT_SUMMARY) {
                        DoctorVisitSummaryScreen(
                            healthViewModel = healthViewModel,
                            carePlanViewModel = carePlanViewModel,
                            dashboardViewModel = patientDashboardViewModel,
                            wellbeingHubViewModel = wellbeingHubViewModel,
                            medicalRecordsViewModel = medicalRecordsViewModel,
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // 7. Check-in Confirmation
                    composable(Routes.CHECK_IN_CONFIRMATION) {
                        CheckInConfirmationScreen(
                            viewModel = journalViewModel,
                            onNavigateHome = {
                                navController.navigate(
                                    Routes.PATIENT_DASHBOARD
                                ) {
                                    popUpTo(Routes.PATIENT_DASHBOARD) {
                                        inclusive = false
                                    }
                                }
                            },
                            onNavigateCarePlan = {
                                navController.navigate(Routes.CARE_PLAN)
                            }
                        )
                    }

                    // 8. Appointment Details
                    composable(Routes.APPOINTMENT_DETAILS) {
                        AppointmentDetailsScreen(
                            viewModel = appointmentViewModel,
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // 8b. Medical Records & Documents
                    composable(Routes.MEDICAL_RECORDS) {
                        MedicalRecordsScreen(
                            viewModel = medicalRecordsViewModel,
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // 9. Profile and Settings
                    composable(
                        route = Routes.PROFILE_SETTINGS,
                        enterTransition = smaTabEnterTransition(isReducedMotion),
                        exitTransition = smaTabExitTransition(isReducedMotion),
                        popEnterTransition = smaTabEnterTransition(isReducedMotion),
                        popExitTransition = smaTabExitTransition(isReducedMotion)
                    ) {
                        ProfileSettingsScreen(
                            viewModel = profileViewModel,
                            onBack = {
                                navController.popBackStack()
                            },
                            onOpenAccessibility = {
                                navController.navigate(
                                    Routes.ACCESSIBILITY_SETTINGS
                                )
                            },
                            onOpenPrivacy = {
                                navController.navigate(
                                    Routes.MOVETRACK_PRIVACY_SETTINGS
                                )
                            },
                            onOpenNotifications = {
                                navController.navigate(
                                    Routes.NOTIFICATION_PREFERENCES
                                )
                            },
                            onOpenCaregivers = {
                                navController.navigate(
                                    Routes.MANAGE_CONNECTED_CAREGIVERS
                                )
                            },
                            onOpenSecurity = {
                                navController.navigate(
                                    Routes.ACCOUNT_SECURITY_SETTINGS
                                )
                            },
                            onSignOut = handleSignOut,
                            onNavigateHome = {
                                navigatePatientTab(Routes.PATIENT_DASHBOARD)
                            },
                            onNavigateCarePlan = {
                                navigatePatientTab(Routes.CARE_PLAN)
                            },
                            onNavigateJournal = {
                                navigatePatientTab(Routes.HEALTH_TRACKER)
                            }
                        )
                    }

                    // ==========================================
                    // B. MOVETRACK & PRIVACY (SCREENS 10 - 14)
                    // ==========================================

                    // 10. MoveTrack Introduction
                    composable(Routes.MOVETRACK_CONSENT) {
                        MoveTrackConsentScreen(
                            onContinue = {
                                navController.navigate(
                                    Routes.MOVETRACK_DETAILED_CONSENT
                                )
                            },
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // 11. Detailed Informed Consent
                    composable(Routes.MOVETRACK_DETAILED_CONSENT) {
                        MoveTrackDetailedConsentScreen(
                            onContinueToPreferences = {
                                navController.navigate(
                                    Routes.MOVETRACK_CONSENT_OPTIONS
                                )
                            },
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // Session Info
                    composable(Routes.MOVETRACK_SESSION_INFO) {
                        MoveTrackSessionInfoScreen(
                            onContinue = {
                                navController.navigate(
                                    Routes.MOVETRACK_CONSENT_OPTIONS
                                )
                            },
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // 12. Consent Preferences
                    composable(Routes.MOVETRACK_CONSENT_OPTIONS) {
                        MoveTrackConsentOptionsScreen(
                            viewModel = moveTrackViewModel,
                            onStartTracking = {
                                navController.navigate(
                                    Routes.MOVETRACK_LIVE_TRACKING
                                )
                            },
                            onSaveAndExit = {
                                navController.popBackStack()
                            },
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // Live Movement Tracking with MediaPipe & CameraX
                    composable(Routes.MOVETRACK_LIVE_TRACKING) {
                        MoveTrackLiveTrackingScreen(
                            viewModel = moveTrackViewModel,
                            onEndSession = { durationSeconds ->
                                navController.navigate(
                                    Routes.moveTrackLiveSummary(durationSeconds)
                                ) {
                                    popUpTo(Routes.MOVETRACK_CONSENT_OPTIONS) {
                                        inclusive = true
                                    }
                                }
                            },
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // 13. Privacy Centre
                    composable(Routes.MOVETRACK_PRIVACY_SETTINGS) {
                        MoveTrackPrivacySettingsScreen(
                            viewModel = moveTrackViewModel,
                            onOpenHistory = {
                                navController.navigate(Routes.MOVETRACK_HISTORY)
                            },
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // 13b. MoveTrack Session History
                    composable(Routes.MOVETRACK_HISTORY) {
                        MoveTrackHistoryScreen(
                            viewModel = moveTrackViewModel,
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // 14. MoveTrack Session Summary (Simulated / Demo Preview)
                    composable(Routes.MOVETRACK_SESSION_SUMMARY) {
                        MoveTrackSessionSummaryScreen(
                            onNavigateHome = {
                                navController.navigate(
                                    Routes.PATIENT_DASHBOARD
                                ) {
                                    popUpTo(Routes.PATIENT_DASHBOARD) {
                                        inclusive = false
                                    }
                                }
                            }
                        )
                    }

                    // Actual Live MoveTrack Session Summary
                    composable(
                        route = Routes.MOVETRACK_LIVE_SUMMARY,
                        arguments = listOf(
                            navArgument("durationSeconds") {
                                type = NavType.IntType
                                defaultValue = 0
                            }
                        )
                    ) { backStackEntry ->
                        val durationSeconds =
                            backStackEntry.arguments?.getInt("durationSeconds") ?: 0
                        LiveMoveTrackSessionSummaryScreen(
                            durationSeconds = durationSeconds,
                            viewModel = moveTrackViewModel,
                            onOpenHistory = {
                                navController.navigate(Routes.MOVETRACK_HISTORY)
                            },
                            onNavigateHome = {
                                patientDashboardViewModel.refresh()
                                navController.navigate(
                                    Routes.PATIENT_DASHBOARD
                                ) {
                                    popUpTo(Routes.PATIENT_DASHBOARD) {
                                        inclusive = false
                                    }
                                }
                            }
                        )
                    }

                    // ==========================================
                    // C. FAMILY AND CAREGIVER (SCREENS 15 - 19)
                    // ==========================================

                    // 15. Invite Caregiver
                    composable(Routes.INVITE_CAREGIVER) {
                        InviteCaregiverScreen(
                            viewModel = careCircleViewModel,
                            onBack = {
                                navController.popBackStack()
                            },
                            onInvitationSent = {
                                navController.navigate(
                                    Routes.MANAGE_CONNECTED_CAREGIVERS
                                ) {
                                    popUpTo(Routes.MANAGE_CONNECTED_CAREGIVERS) {
                                        inclusive = true
                                    }
                                }
                            }
                        )
                    }

                    // 16. Review Caregiver Invitation
                    composable(Routes.REVIEW_INVITATION) {
                        ReviewInvitationScreen(
                            viewModel = careCircleViewModel,
                            onBack = {
                                navController.popBackStack()
                            },
                            onApproved = {
                                navController.navigate(
                                    Routes.MANAGE_CONNECTED_CAREGIVERS
                                ) {
                                    popUpTo(Routes.MANAGE_CONNECTED_CAREGIVERS) {
                                        inclusive = true
                                    }
                                }
                            }
                        )
                    }

                    // 17. Caregiver Dashboard
                    composable(
                        route = Routes.CAREGIVER_DASHBOARD,
                        enterTransition = smaTabEnterTransition(isReducedMotion),
                        exitTransition = smaTabExitTransition(isReducedMotion),
                        popEnterTransition = smaTabEnterTransition(isReducedMotion),
                        popExitTransition = smaTabExitTransition(isReducedMotion)
                    ) {
                        CaregiverDashboardScreen(
                            careCircleViewModel = careCircleViewModel,
                            carePlanViewModel = carePlanViewModel,
                            onOpenSharedUpdates = {
                                navigateCaregiverTab(Routes.SHARED_CARE_UPDATES)
                            },
                            onOpenManageCaregivers = {
                                navigateCaregiverTab(Routes.CAREGIVER_ACCEPT_INVITATION)
                            },
                            onOpenTaskDetails = { taskId ->
                                navController.navigate(
                                    Routes.careTaskDetails(taskId)
                                )
                            },
                            onOpenAcceptInvitation = {
                                navigateCaregiverTab(Routes.CAREGIVER_ACCEPT_INVITATION)
                            },
                            onOpenScheduleTask = { taskId ->
                                navController.navigate(
                                    Routes.caregiverScheduleTask(taskId)
                                )
                            },
                            onSignOut = handleSignOut
                        )
                    }

                    // 17b. Caregiver Schedule Task
                    composable(
                        route = Routes.CAREGIVER_SCHEDULE_TASK,
                        arguments = listOf(
                            navArgument("taskId") {
                                type = NavType.IntType
                                defaultValue = -1
                            }
                        )
                    ) { backStackEntry ->
                        val rawId = backStackEntry.arguments?.getInt("taskId") ?: -1
                        ScheduleCareTaskScreen(
                            careCircleViewModel = careCircleViewModel,
                            editingTaskId = if (rawId > 0) rawId else null,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    // 18. Shared Care Updates
                    composable(Routes.SHARED_CARE_UPDATES) {
                        SharedCareUpdatesScreen(
                            careCircleViewModel = careCircleViewModel,
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // 19. Manage Connected Caregivers
                    composable(Routes.MANAGE_CONNECTED_CAREGIVERS) {
                        ManageConnectedCaregiversScreen(
                            viewModel = careCircleViewModel,
                            onBack = {
                                navController.popBackStack()
                            },
                            onOpenInvite = {
                                navController.navigate(
                                    Routes.INVITE_CAREGIVER
                                )
                            },
                            onOpenReview = {
                                navController.navigate(
                                    Routes.REVIEW_INVITATION
                                )
                            }
                        )
                    }

                    // ==========================================
                    // D. HEALTHCARE PROFESSIONAL (SCREENS 20 - 24)
                    // ==========================================

                    // 20. Healthcare Professional Sign-In
                    composable(Routes.PROFESSIONAL_LOGIN) {
                        ProfessionalLoginScreen(
                            viewModel = authViewModel,
                            onNavigateBack = {
                                navController.popBackStack()
                            },
                            onNavigateToRegistration = {
                                navController.navigate(
                                    Routes.PROFESSIONAL_REGISTRATION
                                )
                            },
                            onLoginSuccess = {
                                profileViewModel.refresh()
                                professionalViewModel.loadData()
                                appointmentViewModel.loadAppointments()
                                navController.navigate(
                                    Routes.PROFESSIONAL_PROFILE
                                ) {
                                    popUpTo(Routes.ROLE_SELECTION) {
                                        inclusive = true
                                    }
                                }
                            }
                        )
                    }

                    // 21. Professional Registration
                    composable(Routes.PROFESSIONAL_REGISTRATION) {
                        ProfessionalRegistrationScreen(
                            onBack = {
                                navController.popBackStack()
                            },
                            onProceedToDocuments = {
                                navController.navigate(
                                    Routes.PROFESSIONAL_VERIFICATION_SUBMISSION
                                )
                            },
                            onCacheCredentials = { category, regNum, council, state, nmr, hpr, inst, spec ->
                                professionalViewModel.cacheDraftCredentials(
                                    professionCategory = category,
                                    registrationNumber = regNum,
                                    councilName = council,
                                    stateJurisdiction = state,
                                    nmrId = nmr,
                                    hprId = hpr,
                                    institutionName = inst,
                                    specialty = spec
                                )
                            },
                            viewModel = authViewModel
                        )
                    }

                    // 22. Verification Submission
                    composable(
                        Routes.PROFESSIONAL_VERIFICATION_SUBMISSION
                    ) {
                        ProfessionalVerificationSubmissionScreen(
                            onBack = {
                                navController.popBackStack()
                            },
                            onSubmitSuccess = {
                                navController.navigate(
                                    Routes.PROFESSIONAL_VERIFICATION_PENDING
                                )
                            },
                            viewModel = professionalViewModel
                        )
                    }

                    // 23. Verification Pending
                    composable(Routes.PROFESSIONAL_VERIFICATION_PENDING) {
                        ProfessionalVerificationPendingScreen(
                            onExploreWorkspace = {
                                navController.navigate(
                                    Routes.PROFESSIONAL_PROFILE
                                )
                            },
                            onBackToLogin = {
                                navController.navigate(
                                    Routes.PROFESSIONAL_LOGIN
                                ) {
                                    popUpTo(Routes.PROFESSIONAL_LOGIN) {
                                        inclusive = true
                                    }
                                }
                            }
                        )
                    }

                    // 24. Professional Profile
                    composable(
                        route = Routes.PROFESSIONAL_PROFILE,
                        enterTransition = smaTabEnterTransition(isReducedMotion),
                        exitTransition = smaTabExitTransition(isReducedMotion),
                        popEnterTransition = smaTabEnterTransition(isReducedMotion),
                        popExitTransition = smaTabExitTransition(isReducedMotion)
                    ) {
                        ProfessionalProfileScreen(
                            viewModel = professionalViewModel,
                            onSignOut = handleSignOut,
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // ==========================================
                    // E. ACCESSIBILITY & SYSTEM SCREENS (25 - 29)
                    // ==========================================

                    // 25. Accessibility Settings
                    composable(Routes.ACCESSIBILITY_SETTINGS) {
                        AccessibilitySettingsScreen(
                            onBack = {
                                navController.popBackStack()
                            },
                            onOpenLivePreview = {
                                navController.navigate(
                                    Routes.LIVE_CONTRAST_PREVIEW
                                )
                            }
                        )
                    }

                    // 26. Text-Size & Contrast Preview
                    composable(Routes.LIVE_CONTRAST_PREVIEW) {
                        LiveContrastPreviewScreen(
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // 27. Notification Preferences
                    composable(Routes.NOTIFICATION_PREFERENCES) {
                        NotificationPreferencesScreen(
                            carePlanViewModel = carePlanViewModel,
                            appointmentViewModel = appointmentViewModel,
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // 28. Account Security Settings
                    composable(Routes.ACCOUNT_SECURITY_SETTINGS) {
                        AccountSecuritySettingsScreen(
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    // 29. System States & Resilience
                    composable(Routes.SYSTEM_STATES) {
                        SystemStatesScreen(
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun SessionRestorationLoadingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "SMA-Move",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Verifying secure session...",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SessionRestorationErrorScreen(
    message: String,
    onRetry: () -> Unit,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "SMA-Move",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Care Service Unavailable",
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth(0.8f)
            ) {
                Text("Retry Connection")
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth(0.8f)
            ) {
                Text("Go to Sign In")
            }
        }
    }
}
