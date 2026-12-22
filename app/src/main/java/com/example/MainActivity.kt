package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.BelfosaDatabase
import com.example.data.BelfosaRepository
import com.example.data.NetworkMonitor
import com.example.ui.components.BelfosaBottomNav
import com.example.ui.components.BelfosaNavigationRail
import com.example.ui.components.Routes
import com.example.ui.screens.AgendaScreen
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
import com.example.ui.screens.ServiciosScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.BelfosaNailsTheme
import com.example.ui.theme.LightSurface
import com.example.viewmodel.BelfosaViewModel
import com.example.viewmodel.BelfosaViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = BelfosaDatabase.getInstance(applicationContext)
        val repository = BelfosaRepository(db.dao())
        val networkMonitor = NetworkMonitor(applicationContext)

        setContent {
            BelfosaNailsTheme {
                val vm: BelfosaViewModel = viewModel(
                    factory = BelfosaViewModelFactory(
                        repository = repository,
                        networkMonitor = networkMonitor
                    )
                )
                BelfosaAppRoot(vm = vm)
            }
        }
    }
}

@Composable
private fun BelfosaAppRoot(vm: BelfosaViewModel) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSplash by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearSnackbar()
        }
    }

    if (showSplash) {
        SplashScreen(
            businessName = uiState.settings.businessName,
            onFinished = { showSplash = false }
        )
        return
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
                        onNavigate = ::navigateTopLevel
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
                        onNavigate = ::navigateTopLevel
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
                                    onSyncClick = { vm.syncNow() }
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
                            onOpenAppointment = { id -> navController.navigate(Routes.detalleCita(id)) }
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
                            onAddClient = { name, phone, notes -> vm.addClient(name, phone, notes) }
                        )
                    }
                }

                composable(
                    route = Routes.DETALLE_CLIENTA,
                    arguments = listOf(navArgument("clientId") { type = NavType.LongType })
                ) { entry ->
                    val clientId = entry.arguments?.getLong("clientId") ?: 0L
                    val info = remember(uiState.clients, uiState.appointments, uiState.services, clientId) {
                        uiState.clientsWithStats().firstOrNull { it.client.id == clientId }
                    }
                    DetalleClientaScreen(
                        clientInfo = info,
                        onBack = { navController.popBackStack() },
                        onUpdateClient = vm::updateClient,
                        onOpenAppointment = { id -> navController.navigate(Routes.detalleCita(id)) },
                        onBookNewAppointment = { cid ->
                            navController.navigate(Routes.nuevaCita(clientId = cid, date = uiState.selectedDateIso))
                        }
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
                        item = item,
                        onBack = { navController.popBackStack() },
                        onEdit = { editId -> navController.navigate(Routes.nuevaCita(editId = editId)) },
                        onOpenClient = { cid -> navController.navigate(Routes.detalleClienta(cid)) },
                        onUpdateStatus = vm::updateAppointmentStatus,
                        onRegisterPayment = vm::registerPayment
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
                        onConfirmBooking = { existingId, clientId, serviceId, dateIso, hour, minute, duration, price, notes ->
                            vm.saveAppointment(
                                existingId = existingId,
                                clientId = clientId,
                                serviceId = serviceId,
                                dateIso = dateIso,
                                hour = hour,
                                minute = minute,
                                durationMinutes = duration,
                                price = price,
                                notes = notes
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
                        }
                    )
                }

                composable(Routes.SERVICIOS) {
                    Box(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
                        ServiciosScreen(
                            uiState = uiState,
                            onSaveService = vm::saveService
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
                            onSyncNow = { vm.syncNow() }
                        )
                    }
                }

                composable(Routes.CONFIGURACION) {
                    ConfiguracionScreen(
                        settings = uiState.settings,
                        syncState = uiState.syncState,
                        pendingChangesCount = uiState.pendingChangesCount,
                        onSaveSettings = vm::saveSettings,
                        onSyncNow = { vm.syncNow() },
                        onBack = { navController.popBackStack() }
                    )
                }
            }
                }
            }
        }
    }
}
