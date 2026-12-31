package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppointmentStatus
import com.example.ui.components.AppointmentStatusBadge
import com.example.ui.components.DemoBadge
import com.example.ui.components.WhatsAppReminderIconButton
import com.example.ui.theme.Disponible
import com.example.ui.theme.DisponibleContainer
import com.example.ui.theme.DoradoSuave
import com.example.ui.theme.FueraHorario
import com.example.ui.theme.LightOutline
import com.example.ui.theme.LightOutlineVariant
import com.example.ui.theme.LightPrimary
import com.example.ui.theme.LightSurface
import com.example.ui.theme.LightSurfaceContainerLow
import com.example.ui.theme.OcupadoContainer
import com.example.ui.theme.OnDisponible
import com.example.ui.theme.OnDisponibleContainer
import com.example.ui.theme.OnFueraHorario
import com.example.ui.theme.OnOcupadoContainer
import com.example.ui.theme.OnPendienteContainer
import com.example.ui.theme.PendienteContainer
import com.example.ui.theme.RojoOcupado
import com.example.ui.theme.VerdeDisponibilidad
import com.example.util.formatMonthYearEs
import com.example.util.formatShortDateEs
import com.example.util.formatTime12h
import com.example.util.formatTime24h
import com.example.util.formatTimeRange12h
import com.example.util.launchWhatsAppReminder
import com.example.util.parseIsoDate
import com.example.util.shiftIsoDate
import com.example.util.weekDatesContaining
import com.example.viewmodel.SalonUiState
import com.example.viewmodel.TimelineSlot
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgendaScreen(
    uiState: SalonUiState,
    onSelectDate: (String) -> Unit,
    onOpenCalendarBlocks: () -> Unit,
    onReserveSlot: (dateIso: String, hour: Int, minute: Int) -> Unit,
    onOpenAppointment: (Long) -> Unit,
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // 0 = Día, 1 = Semana
    var viewMode by rememberSaveable { mutableIntStateOf(0) }
    val selectedDate = uiState.selectedDateIso
    val weekCells = remember(selectedDate) { weekDatesContaining(selectedDate) }
    val selectedCal = remember(selectedDate) { parseIsoDate(selectedDate) }
    val monthHeader = formatMonthYearEs(
        selectedCal.get(Calendar.YEAR),
        selectedCal.get(Calendar.MONTH)
    )
    val timeline = remember(uiState.appointments, uiState.timeBlocks, uiState.settings, uiState.clients, uiState.services, selectedDate) {
        uiState.timelineForDate(selectedDate)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(LightSurface),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = uiState.settings.businessName.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = OnPendienteContainer
                    )
                    Text(
                        text = "Agenda",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Control de horarios y citas",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onOpenCalendarBlocks,
                        modifier = Modifier.testTag("agenda_block_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(LightSurfaceContainerLow),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EventBusy,
                                contentDescription = "Bloquear horarios",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { onReserveSlot(selectedDate, -1, -1) },
                        modifier = Modifier.testTag("agenda_add_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(LightPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Nueva cita",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Segmented control: Día / Semana / Mes
        item {
            Surface(
                shape = CircleShape,
                color = LightSurfaceContainerLow,
                border = BorderStroke(1.dp, LightOutlineVariant),
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SegmentedTab("Día", selected = viewMode == 0, modifier = Modifier.weight(1f).testTag("agenda_tab_dia")) {
                        viewMode = 0
                    }
                    SegmentedTab("Semana", selected = viewMode == 1, modifier = Modifier.weight(1f).testTag("agenda_tab_semana")) {
                        viewMode = 1
                    }
                    SegmentedTab("Mes", selected = false, modifier = Modifier.weight(1f).testTag("agenda_tab_mes")) {
                        onOpenCalendarBlocks()
                    }
                }
            }
        }

        // Date selector strip
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = LightSurfaceContainerLow,
                border = BorderStroke(1.dp, LightOutlineVariant),
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onSelectDate(shiftIsoDate(selectedDate, -7)) },
                            modifier = Modifier.testTag("agenda_prev_week")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(LightSurface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ChevronLeft,
                                    contentDescription = "Semana anterior",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = monthHeader,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(
                            onClick = { onSelectDate(shiftIsoDate(selectedDate, 7)) },
                            modifier = Modifier.testTag("agenda_next_week")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(LightSurface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = "Semana siguiente",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        weekCells.forEach { cell ->
                            val isSelected = cell.dateIso == selectedDate
                            val isWorking = uiState.isWorkingDay(cell.dateIso) && uiState.isFullDayBlocked(cell.dateIso) == null
                            val hasAppointments = uiState.appointmentsForDate(cell.dateIso).isNotEmpty()
                            val bgColor = when {
                                isSelected -> LightPrimary
                                !isWorking -> FueraHorario
                                else -> Color.Transparent
                            }
                            val fgColor = when {
                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                !isWorking -> OnFueraHorario
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bgColor)
                                    .clickable { onSelectDate(cell.dateIso) }
                                    .padding(vertical = 8.dp)
                                    .testTag("agenda_day_${cell.dateIso}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = cell.letter,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) fgColor else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = cell.dayNumber.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = fgColor
                                )
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isSelected && hasAppointments -> MaterialTheme.colorScheme.onPrimary
                                                hasAppointments -> LightPrimary
                                                else -> Color.Transparent
                                            }
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }

        if (viewMode == 0) {
            // Legend
            item {
                FlowRow(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LegendDot("Disponible", VerdeDisponibilidad)
                    LegendDot("Ocupado", RojoOcupado)
                    LegendDot("Pendiente", DoradoSuave)
                    LegendDot("No laboral", LightOutline)
                }
            }

            // Empty real appointments note on working days
            val realDayAppts = uiState.realAppointmentsForDate(selectedDate)
            val isWorkDay = uiState.isWorkingDay(selectedDate) && uiState.isFullDayBlocked(selectedDate) == null
            if (isWorkDay && realDayAppts.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = LightSurfaceContainerLow,
                        border = BorderStroke(1.dp, LightOutlineVariant),
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .testTag("agenda_empty_real_day_note")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EventAvailable,
                                contentDescription = null,
                                tint = Disponible,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "No tienes citas programadas para este día. Elige un horario libre para agendar.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Timeline items
            items(timeline) { slot ->
                TimelineRow(
                    slot = slot,
                    onReserve = { h, m -> onReserveSlot(selectedDate, h, m) },
                    onOpenAppointment = onOpenAppointment,
                    onSendWhatsApp = { item ->
                        launchWhatsAppReminder(
                            context = context,
                            businessName = uiState.settings.businessName,
                            item = item,
                            onFeedback = onShowMessage
                        )
                    },
                    modifier = Modifier.widthIn(max = 600.dp)
                )
            }
        } else {
            // Week overview mode
            items(weekCells, key = { it.dateIso }) { cell ->
                val dayAppts = uiState.appointmentsForDate(cell.dateIso)
                val fullBlock = uiState.isFullDayBlocked(cell.dateIso)
                val isWork = uiState.isWorkingDay(cell.dateIso)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (!isWork || fullBlock != null) FueraHorario else LightSurface,
                    border = BorderStroke(1.dp, if (cell.dateIso == selectedDate) LightPrimary else LightOutlineVariant),
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            onSelectDate(cell.dateIso)
                            viewMode = 0
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatShortDateEs(cell.dateIso),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val realCount = dayAppts.count { !it.appointment.isDemo }
                            val demoCount = dayAppts.count { it.appointment.isDemo }
                            Text(
                                text = when {
                                    fullBlock != null -> fullBlock.reason
                                    !isWork -> "No laboral"
                                    realCount == 0 && demoCount > 0 -> "Libre · ejemplo"
                                    realCount == 0 -> "Libre"
                                    else -> "$realCount cita${if (realCount == 1) "" else "s"}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    fullBlock != null || !isWork -> OnFueraHorario
                                    realCount == 0 -> Disponible
                                    else -> LightPrimary
                                }
                            )
                        }
                        dayAppts.forEach { appt ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(LightSurfaceContainerLow)
                                    .clickable { onOpenAppointment(appt.appointment.id) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${formatTime12h(appt.appointment.startHour, appt.appointment.startMinute)} · ${appt.client?.name ?: "Clienta"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (appt.appointment.isDemo) {
                                    DemoBadge("DEMO")
                                }
                                AppointmentStatusBadge(statusName = appt.appointment.status)
                                WhatsAppReminderIconButton(
                                    onClick = {
                                        launchWhatsAppReminder(
                                            context = context,
                                            businessName = uiState.settings.businessName,
                                            item = appt,
                                            onFeedback = onShowMessage
                                        )
                                    },
                                    testTag = "agenda_week_whatsapp_${appt.appointment.id}"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(CircleShape)
            .background(if (selected) LightPrimary else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TimelineRow(
    slot: TimelineSlot,
    onReserve: (hour: Int, minute: Int) -> Unit,
    onOpenAppointment: (Long) -> Unit,
    onSendWhatsApp: (com.example.viewmodel.AppointmentDetailItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val labelHour = when (slot) {
        is TimelineSlot.OffHours -> formatTime24h(slot.startHour, slot.startMinute)
        is TimelineSlot.Available -> formatTime24h(slot.startHour, slot.startMinute)
        is TimelineSlot.Booked -> formatTime24h(slot.item.appointment.startHour, slot.item.appointment.startMinute)
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = labelHour,
            style = MaterialTheme.typography.labelMedium,
            color = if (slot is TimelineSlot.OffHours) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .width(50.dp)
                .padding(top = 12.dp)
        )
        when (slot) {
            is TimelineSlot.OffHours -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = FueraHorario,
                    border = BorderStroke(1.dp, LightOutlineVariant),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = slot.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnFueraHorario,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${formatTime24h(slot.startHour, slot.startMinute)} – ${formatTime24h(slot.endHour, slot.endMinute)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnFueraHorario
                        )
                    }
                }
            }
            is TimelineSlot.Available -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = DisponibleContainer,
                    border = BorderStroke(1.dp, VerdeDisponibilidad),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Horario disponible",
                                style = MaterialTheme.typography.titleMedium,
                                color = OnDisponibleContainer
                            )
                            Text(
                                text = "${formatTime12h(slot.startHour, slot.startMinute)} – ${formatTime12h(slot.endHour, slot.endMinute)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnDisponibleContainer
                            )
                        }
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .shadow(elevation = 3.dp, shape = CircleShape)
                                .clip(CircleShape)
                                .background(Disponible)
                                .clickable { onReserve(slot.startHour, slot.startMinute) }
                                .padding(horizontal = 20.dp, vertical = 10.dp)
                                .testTag("reserve_slot_${slot.startHour}_${slot.startMinute}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Reservar",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = OnDisponible,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
            is TimelineSlot.Booked -> {
                val appt = slot.item.appointment
                val isPending = appt.status == AppointmentStatus.PENDIENTE.name
                val bgColor = if (isPending) PendienteContainer else OcupadoContainer
                val borderColor = if (isPending) DoradoSuave else RojoOcupado
                val fgColor = if (isPending) OnPendienteContainer else OnOcupadoContainer

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = bgColor,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenAppointment(appt.id) }
                        .testTag("timeline_appt_${appt.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = slot.item.client?.name ?: "Clienta",
                                style = MaterialTheme.typography.titleMedium,
                                color = fgColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 6.dp)
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (appt.isDemo) {
                                    DemoBadge("DEMO")
                                }
                                AppointmentStatusBadge(
                                    statusName = appt.status,
                                    useOccupiedStyle = true
                                )
                                WhatsAppReminderIconButton(
                                    onClick = { onSendWhatsApp(slot.item) },
                                    testTag = "agenda_whatsapp_${appt.id}"
                                )
                            }
                        }
                        Text(
                            text = slot.item.service?.name ?: "Servicio",
                            style = MaterialTheme.typography.bodyMedium,
                            color = fgColor
                        )
                        Text(
                            text = formatTimeRange12h(appt.startHour, appt.startMinute, appt.durationMinutes),
                            style = MaterialTheme.typography.labelSmall,
                            color = fgColor
                        )
                    }
                }
            }
        }
    }
}
