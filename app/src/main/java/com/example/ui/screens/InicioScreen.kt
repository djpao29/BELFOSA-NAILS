package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppointmentStatus
import com.example.ui.components.AppointmentStatusBadge
import com.example.ui.components.BelfosaGradientPillButton
import com.example.ui.components.DemoBadge
import com.example.ui.components.DemoDataBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.WhatsAppReminderIconButton
import com.example.ui.theme.Disponible
import com.example.ui.theme.DoradoSuave
import com.example.ui.theme.LightOutlineVariant
import com.example.ui.theme.LightPrimary
import com.example.ui.theme.LightPrimaryContainer
import com.example.ui.theme.LightSurface
import com.example.ui.theme.LightSurfaceContainerLow
import com.example.ui.theme.OnPendienteContainer
import com.example.ui.theme.RosaEmpolvado
import com.example.util.formatLongDateEs
import com.example.util.formatRD
import com.example.util.formatTime12h
import com.example.util.formatTimeNumberOnly
import com.example.util.launchWhatsAppReminder
import com.example.viewmodel.AppointmentDetailItem
import com.example.viewmodel.SalonUiState

@Composable
fun InicioScreen(
    uiState: SalonUiState,
    onNewAppointment: () -> Unit,
    onOpenAppointment: (Long) -> Unit,
    onOpenAgenda: () -> Unit,
    onOpenSettings: () -> Unit,
    onSyncClick: () -> Unit = {},
    onCleanupDemoClick: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    isDarkTheme: Boolean = false,
    onToggleTheme: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val today = uiState.selectedDateIso
    val todayAppointments = remember(uiState.appointments, uiState.clients, uiState.services, today) {
        uiState.realAppointmentsForDate(today)
    }
    val todayDemoAppointments = remember(uiState.appointments, uiState.clients, uiState.services, today) {
        uiState.appointmentsForDate(today).filter { it.appointment.isDemo }
    }
    val nextAppointment = remember(todayAppointments) {
        todayAppointments.firstOrNull { it.appointment.status != AppointmentStatus.COMPLETADA.name }
            ?: todayAppointments.firstOrNull()
    }
    val freeSlots = remember(uiState.appointments, uiState.timeBlocks, uiState.settings, today) {
        uiState.availableSlotsCount(today)
    }
    val confirmedCount = remember(todayAppointments) {
        todayAppointments.count {
            it.appointment.status == AppointmentStatus.CONFIRMADA.name ||
                it.appointment.status == AppointmentStatus.COMPLETADA.name
        }
    }
    val todayIncome = remember(todayAppointments) {
        todayAppointments.sumOf { it.appointment.price }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(LightSurface),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = formatLongDateEs(today),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SyncStatusPill(
                            syncState = uiState.syncState,
                            pendingChangesCount = uiState.pendingChangesCount,
                            onClick = onSyncClick
                        )
                    }
                    Text(
                        text = uiState.settings.businessName,
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("home_business_name_title")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("home_theme_toggle_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(LightSurfaceContainerLow),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = if (isDarkTheme) "Cambiar a modo claro" else "Cambiar a modo negro",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(LightSurfaceContainerLow),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Configuración del salón",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Demo banner (only visible while demo records exist)
        if (uiState.hasDemoData) {
            item {
                DemoDataBanner(
                    demoSummary = uiState.demoSummary,
                    onCleanupClick = onCleanupDemoClick,
                    modifier = Modifier.widthIn(max = 760.dp)
                )
            }
        }

        // Action + Next Appointment + Metrics
        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Featured CTA: Nueva cita
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = LightSurface,
                    border = BorderStroke(1.dp, RosaEmpolvado),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onNewAppointment)
                        .testTag("home_new_appointment_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(LightPrimaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EventAvailable,
                                contentDescription = null,
                                tint = LightPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Nueva cita",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Agendar horario para hoy",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BelfosaGradientPillButton(
                            text = "Agendar",
                            onClick = onNewAppointment,
                            leadingIcon = Icons.Filled.Add,
                            testTag = "home_new_appointment_pill_button"
                        )
                    }
                }

                // Próxima cita
                if (nextAppointment != null) {
                    NextAppointmentCard(
                        item = nextAppointment,
                        onClick = { onOpenAppointment(nextAppointment.appointment.id) },
                        onSendWhatsApp = {
                            launchWhatsAppReminder(
                                context = context,
                                businessName = uiState.settings.businessName,
                                item = nextAppointment,
                                onFeedback = onShowMessage
                            )
                        }
                    )
                }

                // 3 Metric Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DashboardMetricCard(
                        icon = Icons.Outlined.EventAvailable,
                        iconTint = Disponible,
                        value = freeSlots.toString(),
                        label = "Horarios libres",
                        modifier = Modifier.weight(1f)
                    )
                    DashboardMetricCard(
                        icon = Icons.Outlined.CheckCircle,
                        iconTint = LightPrimary,
                        value = confirmedCount.toString(),
                        label = "Confirmadas",
                        modifier = Modifier.weight(1f)
                    )
                    DashboardMetricCard(
                        icon = Icons.Outlined.Payments,
                        iconTint = DoradoSuave,
                        value = formatRD(todayIncome),
                        label = "Ingresos hoy",
                        compactValue = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Agenda de hoy section header
        item {
            Row(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Agenda de hoy",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Ver calendario",
                    style = MaterialTheme.typography.labelMedium,
                    color = LightPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenAgenda)
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                        .testTag("home_view_calendar_link")
                )
            }
        }

        if (todayAppointments.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.EventAvailable,
                    title = "No tienes citas programadas",
                    subtitle = "Tu agenda real para hoy está libre. Agenda tu primera cita cuando estés lista.",
                    actionLabel = "Agendar cita",
                    onAction = onNewAppointment,
                    actionTestTag = "home_empty_book_button",
                    modifier = Modifier.widthIn(max = 760.dp)
                )
            }
        } else {
            items(todayAppointments, key = { it.appointment.id }) { item ->
                DashboardAppointmentRow(
                    item = item,
                    onClick = { onOpenAppointment(item.appointment.id) },
                    onSendWhatsApp = {
                        launchWhatsAppReminder(
                            context = context,
                            businessName = uiState.settings.businessName,
                            item = item,
                            onFeedback = onShowMessage
                        )
                    },
                    modifier = Modifier.widthIn(max = 760.dp)
                )
            }
        }

        if (todayDemoAppointments.isNotEmpty()) {
            item {
                Text(
                    text = "Ejemplo de demostración",
                    style = MaterialTheme.typography.labelMedium,
                    color = OnPendienteContainer,
                    modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
                )
            }
            items(todayDemoAppointments, key = { "demo_${it.appointment.id}" }) { item ->
                DashboardAppointmentRow(
                    item = item,
                    onClick = { onOpenAppointment(item.appointment.id) },
                    onSendWhatsApp = {
                        launchWhatsAppReminder(
                            context = context,
                            businessName = uiState.settings.businessName,
                            item = item,
                            onFeedback = onShowMessage
                        )
                    },
                    modifier = Modifier.widthIn(max = 760.dp)
                )
            }
        }
    }
}

@Composable
private fun NextAppointmentCard(
    item: AppointmentDetailItem,
    onClick: () -> Unit,
    onSendWhatsApp: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = LightSurfaceContainerLow,
        border = BorderStroke(1.dp, LightOutlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("home_next_appointment_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PRÓXIMA CITA",
                    style = MaterialTheme.typography.labelMedium,
                    color = OnPendienteContainer
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AppointmentStatusBadge(statusName = item.appointment.status)
                    WhatsAppReminderIconButton(
                        onClick = onSendWhatsApp,
                        testTag = "home_next_whatsapp_${item.appointment.id}"
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = item.client?.name ?: "Clienta",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.service?.name ?: "Servicio"} · ${item.appointment.durationMinutes} min",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatTime12h(item.appointment.startHour, item.appointment.startMinute),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Ver detalles",
                        style = MaterialTheme.typography.labelMedium.copy(textDecoration = TextDecoration.Underline),
                        color = LightPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardMetricCard(
    icon: ImageVector,
    iconTint: Color,
    value: String,
    label: String,
    compactValue: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = LightSurface,
        border = BorderStroke(1.dp, LightOutlineVariant),
        modifier = modifier.height(104.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = value,
                    style = if (compactValue) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DashboardAppointmentRow(
    item: AppointmentDetailItem,
    onClick: () -> Unit,
    onSendWhatsApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (timeNum, suffix) = formatTimeNumberOnly(item.appointment.startHour, item.appointment.startMinute)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = LightSurface,
        border = BorderStroke(1.dp, LightOutlineVariant),
        shadowElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("home_appointment_${item.appointment.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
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
                        .clip(RoundedCornerShape(10.dp))
                        .background(LightSurfaceContainerLow)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = timeNum,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = suffix,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.client?.name ?: "Clienta",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.appointment.isDemo) {
                            DemoBadge(label = "DEMO")
                        }
                    }
                    Text(
                        text = item.service?.name ?: "Servicio",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                WhatsAppReminderIconButton(
                    onClick = onSendWhatsApp,
                    testTag = "home_whatsapp_${item.appointment.id}"
                )
                AppointmentStatusBadge(statusName = item.appointment.status)
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
