package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppointmentStatus
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.SyncState
import com.example.ui.components.DemoDataBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthlyRevenueChartCard
import com.example.ui.components.PopularServicesChartCard
import com.example.ui.components.SyncStatusPill
import com.example.ui.theme.Disponible
import com.example.ui.theme.DisponibleContainer
import com.example.ui.theme.DoradoSuave
import com.example.ui.theme.LightOutlineVariant
import com.example.ui.theme.LightPrimary
import com.example.ui.theme.LightPrimaryContainer
import com.example.ui.theme.LightSurface
import com.example.ui.theme.LightSurfaceContainerLow
import com.example.ui.theme.OnDisponibleContainer
import com.example.ui.theme.OnPendienteContainer
import com.example.ui.theme.PendienteContainer
import com.example.util.computeMonthlyRevenue
import com.example.util.computePopularServices
import com.example.util.formatRD
import com.example.util.formatShortDateEs
import com.example.viewmodel.SalonUiState

@Composable
fun MasIngresosScreen(
    uiState: SalonUiState,
    onOpenSettings: () -> Unit,
    onOpenCalendarBlocks: () -> Unit,
    onOpenAppointment: (Long) -> Unit,
    onLockApp: () -> Unit,
    onSyncNow: () -> Unit = {},
    onCleanupDemoClick: () -> Unit = {},
    onOpenAgenda: () -> Unit = {},
    isDarkTheme: Boolean = false,
    onSetDarkTheme: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Strictly exclude demo appointments from all financial stats and reports
    val activeAppointments = remember(uiState.appointments) {
        uiState.appointments.filter { !it.isDemo && it.status != AppointmentStatus.CANCELADA.name }
    }
    val completedCount = remember(activeAppointments) {
        activeAppointments.count { it.status == AppointmentStatus.COMPLETADA.name }
    }
    val collectedTotal = remember(activeAppointments) {
        activeAppointments.filter { it.paymentStatus == PaymentStatus.PAGADO.name }.sumOf { it.price }
    }
    val pendingTotal = remember(activeAppointments) {
        activeAppointments.filter { it.paymentStatus == PaymentStatus.PENDIENTE.name }.sumOf { it.price }
    }
    val todayIncome = remember(uiState.appointments, uiState.selectedDateIso) {
        uiState.todayIncome(uiState.selectedDateIso)
    }
    val averageTicket = remember(activeAppointments) {
        if (activeAppointments.isEmpty()) 0 else activeAppointments.sumOf { it.price } / activeAppointments.size
    }
    val topServiceName = remember(activeAppointments, uiState.services) {
        val topId = activeAppointments
            .groupingBy { it.serviceId }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
        uiState.serviceMap[topId]?.name ?: "Sin datos"
    }
    val monthlyRevenuePoints = remember(uiState.appointments, uiState.selectedDateIso) {
        computeMonthlyRevenue(
            appointments = uiState.appointments,
            anchorDateIso = uiState.selectedDateIso,
            monthsCount = 6
        )
    }
    val popularServices = remember(uiState.appointments, uiState.services) {
        computePopularServices(
            appointments = uiState.appointments,
            services = uiState.services,
            limit = 5
        )
    }

    val byMethod = remember(activeAppointments) {
        val paid = activeAppointments.filter { it.paymentStatus == PaymentStatus.PAGADO.name }
        val total = paid.sumOf { it.price }.coerceAtLeast(1)
        PaymentMethod.entries.map { m ->
            val sum = paid.filter { it.paymentMethod == m.name }.sumOf { it.price }
            Triple(m.label, sum, sum.toFloat() / total.toFloat())
        }
    }

    val recentPaid = remember(uiState.appointments, uiState.clients, uiState.services) {
        uiState.detailedAppointments()
            .filter { !it.appointment.isDemo && it.appointment.paymentStatus == PaymentStatus.PAGADO.name }
            .sortedByDescending { it.appointment.dateIso }
            .take(5)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(LightSurface),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                Text(
                    text = uiState.settings.businessName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = OnPendienteContainer
                )
                Text("Ingresos y más", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onSurface)
                Text("Resumen financiero y gestión del estudio", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (uiState.hasDemoData) {
            item {
                DemoDataBanner(
                    demoSummary = uiState.demoSummary,
                    onCleanupClick = onCleanupDemoClick,
                    modifier = Modifier.widthIn(max = 760.dp)
                )
            }
        }

        // Highlight card: Ingresos cobrados
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = LightPrimaryContainer,
                border = BorderStroke(1.dp, LightOutlineVariant),
                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Payments, contentDescription = null, tint = LightPrimary, modifier = Modifier.size(20.dp))
                            Text("TOTAL COBRADO", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        SyncStatusPill(
                            syncState = uiState.syncState,
                            pendingChangesCount = uiState.pendingChangesCount,
                            onClick = onSyncNow
                        )
                    }
                    Text(formatRD(collectedTotal), style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                        Surface(shape = CircleShape, color = DisponibleContainer) {
                            Text(
                                text = "Hoy: ${formatRD(todayIncome)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnDisponibleContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        Surface(shape = CircleShape, color = PendienteContainer) {
                            Text(
                                text = "Por cobrar: ${formatRD(pendingTotal)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnPendienteContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // Estadísticas KPI grid
        item {
            Column(
                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Estadísticas", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatKpiCard("Citas activas", activeAppointments.size.toString(), Modifier.weight(1f))
                    StatKpiCard("Completadas", completedCount.toString(), Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatKpiCard("Ticket promedio", formatRD(averageTicket), Modifier.weight(1f))
                    StatKpiCard("Más solicitado", topServiceName, Modifier.weight(1f))
                }
            }
        }

        // Interactive native Compose Canvas charts
        item {
            MonthlyRevenueChartCard(
                points = monthlyRevenuePoints,
                modifier = Modifier.widthIn(max = 760.dp)
            )
        }

        item {
            PopularServicesChartCard(
                services = popularServices,
                modifier = Modifier.widthIn(max = 760.dp)
            )
        }

        // Sync offline-first card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = LightSurfaceContainerLow,
                border = BorderStroke(1.dp, LightOutlineVariant),
                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Almacenamiento local y nube", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            text = if (uiState.isOnline) "Listo para sincronizar · Última: ${uiState.settings.lastBackupLabel}"
                            else "Modo sin conexión activo · ${uiState.pendingChangesCount} cambio(s) en cola",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onSyncNow,
                        enabled = uiState.syncState != SyncState.SYNCING,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("more_sync_button")
                    ) {
                        Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Sincronizar", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Payment method distribution
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = LightSurface,
                border = BorderStroke(1.dp, LightOutlineVariant),
                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Métodos de pago", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    byMethod.forEachIndexed { idx, (label, amount, ratio) ->
                        val barColor = when (idx) {
                            0 -> LightPrimary
                            1 -> Disponible
                            else -> DoradoSuave
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatRD(amount), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(LightSurfaceContainerLow)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(ratio.coerceIn(0f, 1f))
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(barColor)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Management Menu
        item {
            Text(
                text = "Administración",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = LightSurface,
                border = BorderStroke(1.dp, LightOutlineVariant),
                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
            ) {
                Column {
                    MoreMenuRow(
                        icon = Icons.Outlined.Settings,
                        title = "Configuración del salón",
                        subtitle = "Horarios, días laborables, PIN y respaldos",
                        testTag = "more_settings_row",
                        onClick = onOpenSettings
                    )
                    HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)
                    MoreMenuRow(
                        icon = Icons.Outlined.EventBusy,
                        title = "Calendario y bloqueos",
                        subtitle = "Días feriados, almuerzos y pausas",
                        testTag = "more_calendar_row",
                        onClick = onOpenCalendarBlocks
                    )
                    HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSetDarkTheme(!isDarkTheme) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("more_theme_row"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(LightSurfaceContainerLow),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                                    contentDescription = null,
                                    tint = LightPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text("Apariencia", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    text = if (isDarkTheme) "Modo negro activado" else "Modo claro activado",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = isDarkTheme,
                            onCheckedChange = onSetDarkTheme,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = LightPrimary,
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("more_theme_switch")
                        )
                    }
                    HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)
                    MoreMenuRow(
                        icon = Icons.Outlined.Lock,
                        title = "Bloquear estudio",
                        subtitle = "Volver a la pantalla de acceso con PIN",
                        testTag = "more_lock_row",
                        onClick = onLockApp
                    )
                }
            }
        }

        // Recent paid transactions
        item {
            Text(
                text = "Cobros recientes",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
            )
        }
        if (recentPaid.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Payments,
                    title = "No hay pagos registrados",
                    subtitle = "Cuando registres el cobro de una cita real aparecerá aquí y se reflejará en tus estadísticas.",
                    actionLabel = "Ir a la agenda",
                    onAction = onOpenAgenda,
                    actionTestTag = "more_empty_payments_cta",
                    modifier = Modifier.widthIn(max = 760.dp)
                )
            }
        } else {
            items(recentPaid, key = { it.appointment.id }) { item ->
                val methodLabel = runCatching { PaymentMethod.valueOf(item.appointment.paymentMethod).label }.getOrDefault("Efectivo")
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = LightSurfaceContainerLow,
                    border = BorderStroke(1.dp, LightOutlineVariant),
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenAppointment(item.appointment.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.client?.name ?: "Clienta", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                text = "${item.service?.name ?: "Servicio"} · ${formatShortDateEs(item.appointment.dateIso)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatRD(item.appointment.price), style = MaterialTheme.typography.labelMedium, color = Disponible)
                            Text(methodLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(LightSurfaceContainerLow),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = LightPrimary, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun StatKpiCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = LightSurface,
        border = BorderStroke(1.dp, LightOutlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
