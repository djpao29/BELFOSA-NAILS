package com.example

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.BelfosaDatabase
import com.example.data.BelfosaRepository
import com.example.data.FirestoreSyncRepository
import com.example.data.NetworkMonitor
import com.example.data.ThemePreferences
import com.example.ui.components.BelfosaBottomNav
import com.example.ui.components.BelfosaNavigationRail
import com.example.ui.components.DemoDataCleanupDialog
import com.example.ui.components.Routes
import com.example.ui.screens.AgendaScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BienvenidaScreen
import com.example.ui.screens.CalendarioBloqueosScreen
import com.example.ui.screens.ClientasScreen
import com.example.ui.screens.ConfiguracionScreen
import com.example.ui.screens.ConfirmacionCitaScreen
import com.example.ui.screens.DetalleCitaScreen
import com.example.ui.screens.DetalleClientaScreen
import com.example.ui.screens.InicioScreen
import com.example.ui.screens.MasIngresosScreen
import com.example.ui.screens.NuevaCitaScreen
import com.example.ui.screens.PrivacidadScreen
import com.example.ui.screens.ServiciosScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.onGoogleSignInClicked
import com.example.ui.screens.reauthenticateCurrentUser
import com.example.ui.screens.signOutGoogle
import com.example.ui.theme.BelfosaNailsTheme
import com.example.ui.theme.LightSurface
import com.example.util.slugifyBusinessName
import com.example.viewmodel.BelfosaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val themePrefs = remember(context) { ThemePreferences(context.applicationContext) }
            val isDarkTheme by themePrefs.isDarkTheme.collectAsStateWithLifecycle(initialValue = false)
            val appScope = rememberCoroutineScope()
            val setDarkTheme: (Boolean) -> Unit = { enabled ->
                appScope.launch { themePrefs.setDarkTheme(enabled) }
            }
            BelfosaNailsTheme(darkTheme = isDarkTheme) {
                BelfosaAuthGate(
                    isDarkTheme = isDarkTheme,
                    onSetDarkTheme = setDarkTheme
                )
            }
        }
    }
}

@Composable
private fun BelfosaAuthGate(
    isDarkTheme: Boolean,
    onSetDarkTheme: (Boolean) -> Unit,
    auth: FirebaseAuth = Firebase.auth
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("salon_display_prefs", Context.MODE_PRIVATE)
    }
    val defaultAppName = remember(context) { context.getString(R.string.app_name) }
    val cachedBusinessName = remember(prefs, defaultAppName) {
        prefs.getString("last_business_name", null)?.takeIf { it.isNotBlank() } ?: defaultAppName
    }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var showSplash by rememberSaveable { mutableStateOf(true) }

    if (showSplash) {
        SplashScreen(
            businessName = cachedBusinessName,
            onFinished = { showSplash = false }
        )
        return
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { })
        return
    }

    key(user.uid) {
        val vm: BelfosaViewModel = viewModel(
            key = user.uid,
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY]) {
                        "APPLICATION_KEY missing from CreationExtras"
                    }
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val firestore = FirebaseFirestore.getInstance(databaseId)
                    val localDb = BelfosaDatabase.getInstance(app, user.uid)
                    BelfosaViewModel(
                        repository = BelfosaRepository(localDb.dao()),
                        networkMonitor = NetworkMonitor(app),
                        firestoreSync = FirestoreSyncRepository(firestore),
                        currentUserId = user.uid,
                        currentUserEmail = user.email.orEmpty()
                    )
                }
            }
        )
        BelfosaAppRoot(
            vm = vm,
            isDarkTheme = isDarkTheme,
            onSetDarkTheme = onSetDarkTheme
        )
    }
}

@Composable
private fun BelfosaAppRoot(
    vm: BelfosaViewModel,
    isDarkTheme: Boolean,
    onSetDarkTheme: (Boolean) -> Unit
) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var showDemoCleanupDialog by remember { mutableStateOf(false) }
    var isDeletingAccount by remember { mutableStateOf(false) }

    fun deleteAccount() {
        val user = Firebase.auth.currentUser ?: return
        if (!uiState.isOnline) {
            vm.showMessage("Necesitas conexión a internet para eliminar tu cuenta.")
            return
        }
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            authenticate = ::reauthenticateCurrentUser,
            onAuthError = vm::showMessage,
            scope = scope,
            onAuthSuccess = {
                isDeletingAccount = true
                scope.launch {
                    // Deleting the login removes this screen, and the cleanup must still finish.
                    withContext(NonCancellable) {
                        val result = vm.deleteAccount {
                            withContext(Dispatchers.IO) {
                                BelfosaDatabase.getInstance(context, user.uid).clearAllTables()
                                File(context.filesDir, "backups").deleteRecursively()
                            }
                            context.getSharedPreferences("salon_display_prefs", Context.MODE_PRIVATE)
                                .edit().clear().apply()
                            // Without this, Google could sign in again by itself and create a new account.
                            runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
                            user.delete().await()
                        }
                        isDeletingAccount = false
                        if (result.isFailure) {
                            Log.e("DeleteAccount", "Account deletion failed", result.exceptionOrNull())
                            vm.showMessage("No se pudo completar el borrado. Revisa tu conexión y vuelve a intentarlo.")
                        } else {
                            Toast.makeText(context.applicationContext, "Tu cuenta y tus datos se eliminaron.", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        )
    }

    if (isDeletingAccount) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            containerColor = LightSurface,
            title = { Text("Eliminando tu cuenta…") },
            text = { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
        )
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = vm.exportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                vm.showMessage("Copia JSON exportada correctamente")
            }.onFailure {
                vm.showMessage("No se pudo guardar el archivo de respaldo")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("No se pudo leer el archivo")
            }.onSuccess { rawJson ->
                vm.importBackupJson(rawJson)
            }.onFailure {
                vm.showMessage("No se pudo abrir el archivo de respaldo")
            }
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearSnackbar()
        }
    }

    LaunchedEffect(uiState.settings.businessName) {
        val clean = uiState.settings.businessName.trim()
        if (clean.isNotEmpty()) {
            context.getSharedPreferences("salon_display_prefs", Context.MODE_PRIVATE)
                .edit()
                .putString("last_business_name", clean)
                .apply()
        }
    }

    if (!uiState.isUnlocked) {
        BienvenidaScreen(
            businessName = uiState.settings.businessName,
            defaultPinHint = uiState.settings.pinCode,
            onUnlockAttempt = { pin -> vm.unlockWithPin(pin) }
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.INICIO

    val topLevelRoutes = remember {
        setOf(Routes.INICIO, Routes.AGENDA, Routes.CLIENTAS, Routes.SERVICIOS, Routes.MAS)
    }
    val showNavigation = currentRoute in topLevelRoutes

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val todayRealCount = remember(uiState.appointments, uiState.selectedDateIso) {
        uiState.realAppointmentsForDate(uiState.selectedDateIso).size
    }
    val openNewAppointment = {
        navController.navigate(Routes.nuevaCita(date = uiState.selectedDateIso))
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(LightSurface)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = LightSurface,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showNavigation && !useRail) {
                    BelfosaBottomNav(
                        currentRoute = currentRoute,
                        onNavigate = ::navigateTopLevel,
                        onNewAppointment = openNewAppointment,
                        todayAppointmentsCount = todayRealCount
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightSurface)
                    .padding(innerPadding)
            ) {
                if (showNavigation && useRail) {
                    BelfosaNavigationRail(
                        currentRoute = currentRoute,
                        businessName = uiState.settings.businessName,
                        onNavigate = ::navigateTopLevel,
                        onNewAppointment = openNewAppointment,
                        todayAppointmentsCount = todayRealCount
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(LightSurface)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.INICIO,
                        enterTransition = { fadeIn() },
                        exitTransition = { fadeOut() }
                    ) {
                        composable(Routes.INICIO) {
                            Box(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
                                InicioScreen(
                                    uiState = uiState,
                                    onNewAppointment = { navController.navigate(Routes.nuevaCita(date = uiState.selectedDateIso)) },
                                    onOpenAppointment = { id -> navController.navigate(Routes.detalleCita(id)) },
                                    onOpenAgenda = { navigateTopLevel(Routes.AGENDA) },
                                    onOpenSettings = { navController.navigate(Routes.CONFIGURACION) },
                                    onSyncClick = { vm.syncNow() },
                                    onCleanupDemoClick = { showDemoCleanupDialog = true },
                                    onShowMessage = vm::showMessage,
                                    isDarkTheme = isDarkTheme,
                                    onToggleTheme = { onSetDarkTheme(!isDarkTheme) }
                                )
                            }
                        }

                composable(Routes.AGENDA) {
                    Box(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
                        AgendaScreen(
                            uiState = uiState,
                            onSelectDate = vm::selectDate,
                            onOpenCalendarBlocks = { navController.navigate(Routes.CALENDARIO) },
                            onReserveSlot = { dateIso, hour, minute ->
                                navController.navigate(Routes.nuevaCita(date = dateIso, hour = hour, minute = minute))
                            },
                            onOpenAppointment = { id -> navController.navigate(Routes.detalleCita(id)) },
                            onShowMessage = vm::showMessage
                        )
                    }
                }

                composable(Routes.CALENDARIO) {
                    CalendarioBloqueosScreen(
                        uiState = uiState,
                        onSelectDate = vm::selectDate,
                        onSaveBlock = { dateIso, sh, sm, eh, em, reason, fullDay ->
                            vm.addTimeBlock(dateIso, sh, sm, eh, em, reason, fullDay)
                        },
                        onDeleteBlock = vm::deleteTimeBlock,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.CLIENTAS) {
                    Box(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
                        ClientasScreen(
                            uiState = uiState,
                            onOpenClient = { id -> navController.navigate(Routes.detalleClienta(id)) },
                            onAddClient = { name, phone, notes -> vm.addClient(name, phone, notes) },
                            onUpdateClient = { client -> vm.updateClient(client) },
                            onDeleteOrArchiveClient = { client -> vm.deleteOrArchiveClient(client) },
                            onRestoreClient = { client -> vm.restoreClient(client) }
                        )
                    }
                }

                composable(
                    route = Routes.DETALLE_CLIENTA,
                    arguments = listOf(navArgument("clientId") { type = NavType.LongType })
                ) { entry ->
                    val clientId = entry.arguments?.getLong("clientId") ?: 0L
                    val info = remember(uiState.clients, uiState.appointments, uiState.services, clientId) {
                        uiState.clientsWithStats(includeArchived = true).firstOrNull { it.client.id == clientId }
                    }
                    DetalleClientaScreen(
                        clientInfo = info,
                        onBack = { navController.popBackStack() },
                        onUpdateClient = { client -> vm.updateClient(client) },
                        onDeleteOrArchiveClient = { client, onDeletedPermanently ->
                            vm.deleteOrArchiveClient(client) { archived ->
                                if (!archived) onDeletedPermanently()
                            }
                        },
                        onRestoreClient = { client -> vm.restoreClient(client) },
                        onOpenAppointment = { id -> navController.navigate(Routes.detalleCita(id)) },
                        onBookNewAppointment = { cid ->
                            navController.navigate(Routes.nuevaCita(clientId = cid, date = uiState.selectedDateIso))
                        },
                        businessName = uiState.settings.businessName,
                        onShowMessage = vm::showMessage
                    )
                }

                composable(
                    route = Routes.DETALLE_CITA,
                    arguments = listOf(navArgument("appointmentId") { type = NavType.LongType })
                ) { entry ->
                    val apptId = entry.arguments?.getLong("appointmentId") ?: 0L
                    val item = remember(uiState.appointments, uiState.clients, uiState.services, apptId) {
                        uiState.detailedAppointments().firstOrNull { it.appointment.id == apptId }
                    }
                    DetalleCitaScreen(
                        businessName = uiState.settings.businessName,
                        item = item,
                        onBack = { navController.popBackStack() },
                        onEdit = { editId -> navController.navigate(Routes.nuevaCita(editId = editId)) },
                        onOpenClient = { cid -> navController.navigate(Routes.detalleClienta(cid)) },
                        onUpdateStatus = vm::updateAppointmentStatus,
                        onRegisterPayment = vm::registerPayment,
                        onDeleteDemoAppointment = vm::deleteDemoAppointment,
                        onShowMessage = vm::showMessage
                    )
                }

                composable(
                    route = Routes.NUEVA_CITA,
                    arguments = listOf(
                        navArgument("clientId") { type = NavType.LongType; defaultValue = -1L },
                        navArgument("date") { type = NavType.StringType; defaultValue = "" },
                        navArgument("hour") { type = NavType.IntType; defaultValue = -1 },
                        navArgument("minute") { type = NavType.IntType; defaultValue = -1 },
                        navArgument("editId") { type = NavType.LongType; defaultValue = -1L }
                    )
                ) { entry ->
                    NuevaCitaScreen(
                        uiState = uiState,
                        initialClientId = entry.arguments?.getLong("clientId") ?: -1L,
                        initialDateIso = entry.arguments?.getString("date").orEmpty(),
                        initialHour = entry.arguments?.getInt("hour") ?: -1,
                        initialMinute = entry.arguments?.getInt("minute") ?: -1,
                        editAppointmentId = entry.arguments?.getLong("editId") ?: -1L,
                        onAddQuickClient = { name, phone, notes, onCreated ->
                            vm.addClient(name, phone, notes, onCreated)
                        },
                        onConfirmBooking = { existingId, clientId, serviceId, dateIso, hour, minute, duration, price, notes, status, allowOutsideHoursOverride ->
                            vm.saveAppointment(
                                existingId = existingId,
                                clientId = clientId,
                                serviceId = serviceId,
                                dateIso = dateIso,
                                hour = hour,
                                minute = minute,
                                durationMinutes = duration,
                                price = price,
                                notes = notes,
                                status = status,
                                allowOutsideHoursOverride = allowOutsideHoursOverride
                            ) { savedId ->
                                navController.navigate(Routes.confirmacion(savedId)) {
                                    popUpTo(Routes.INICIO) { saveState = true }
                                }
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.CONFIRMACION,
                    arguments = listOf(navArgument("appointmentId") { type = NavType.LongType })
                ) { entry ->
                    val apptId = entry.arguments?.getLong("appointmentId") ?: 0L
                    val item = remember(uiState.appointments, uiState.clients, uiState.services, apptId) {
                        uiState.detailedAppointments().firstOrNull { it.appointment.id == apptId }
                    }
                    ConfirmacionCitaScreen(
                        businessName = uiState.settings.businessName,
                        item = item,
                        onViewInAgenda = {
                            navController.navigate(Routes.AGENDA) {
                                popUpTo(Routes.INICIO) { saveState = false }
                                launchSingleTop = true
                            }
                        },
                        onGoHome = {
                            navController.navigate(Routes.INICIO) {
                                popUpTo(Routes.INICIO) { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                        onShowMessage = vm::showMessage
                    )
                }

                composable(Routes.SERVICIOS) {
                    Box(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
                        ServiciosScreen(
                            uiState = uiState,
                            onSaveService = vm::saveService,
                            onDeleteService = vm::deleteOrDeactivateService
                        )
                    }
                }

                composable(Routes.MAS) {
                    Box(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
                        MasIngresosScreen(
                            uiState = uiState,
                            onOpenSettings = { navController.navigate(Routes.CONFIGURACION) },
                            onOpenCalendarBlocks = { navController.navigate(Routes.CALENDARIO) },
                            onOpenAppointment = { id -> navController.navigate(Routes.detalleCita(id)) },
                            onLockApp = { vm.lockSalon() },
                            onSyncNow = { vm.syncNow() },
                            onCleanupDemoClick = { showDemoCleanupDialog = true },
                            onOpenAgenda = { navigateTopLevel(Routes.AGENDA) },
                            isDarkTheme = isDarkTheme,
                            onSetDarkTheme = onSetDarkTheme
                        )
                    }
                }

                composable(Routes.CONFIGURACION) {
                    ConfiguracionScreen(
                        settings = uiState.settings,
                        syncState = uiState.syncState,
                        pendingChangesCount = uiState.pendingChangesCount,
                        userEmail = uiState.userEmail,
                        demoSummary = uiState.demoSummary,
                        realSummary = uiState.realSummary,
                        onSaveSettings = vm::saveSettings,
                        onUpdateBusinessName = { newName, onResult ->
                            vm.updateBusinessName(newName, onResult)
                        },
                        onSyncNow = { vm.syncNow() },
                        onExportBackup = {
                            val slug = slugifyBusinessName(uiState.settings.businessName)
                            exportLauncher.launch("$slug-respaldo.json")
                        },
                        onImportBackup = {
                            importLauncher.launch(arrayOf("application/json", "text/plain"))
                        },
                        onCleanupDemoClick = { showDemoCleanupDialog = true },
                        onSignOut = {
                            scope.launch {
                                withContext(NonCancellable) {
                                    vm.flushBeforeSignOut()
                                }
                                signOutGoogle(credentialManager, scope)
                            }
                        },
                        isDarkTheme = isDarkTheme,
                        onSetDarkTheme = onSetDarkTheme,
                        onOpenPrivacy = { navController.navigate(Routes.PRIVACIDAD) },
                        onDeleteAccount = ::deleteAccount,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.PRIVACIDAD) {
                    PrivacidadScreen(onBack = { navController.popBackStack() })
                }
            }
                }
            }
        }
    }

    if (showDemoCleanupDialog) {
        DemoDataCleanupDialog(
            demoSummary = uiState.demoSummary,
            realSummary = uiState.realSummary,
            onDismiss = { showDemoCleanupDialog = false },
            onConfirm = {
                showDemoCleanupDialog = false
                vm.clearAllDemoData(
                    onBackupJson = { json ->
                        runCatching {
                            val dir = File(context.filesDir, "backups").apply { mkdirs() }
                            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                            val file = File(dir, "backup_pre_cleanup_$stamp.json")
                            file.writeText(json, Charsets.UTF_8)
                            file.name
                        }.getOrNull()
                    }
                )
            }
        )
    }
}
