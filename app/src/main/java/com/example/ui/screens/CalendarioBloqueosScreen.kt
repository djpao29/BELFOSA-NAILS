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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.AppointmentStatus
import com.example.data.TimeBlockEntity
import com.example.ui.components.ContextualHeader
import com.example.ui.theme.DisponibleContainer
import com.example.ui.theme.FueraHorario
import com.example.ui.theme.LightOutlineVariant
import com.example.ui.theme.LightPrimary
import com.example.ui.theme.LightSurface
import com.example.ui.theme.LightSurfaceContainerLow
import com.example.ui.theme.Ocupado
import com.example.ui.theme.OnDisponibleContainer
import com.example.ui.theme.OnFueraHorario
import com.example.ui.theme.OnPendienteContainer
import com.example.ui.theme.PendienteContainer
import com.example.util.formatMonthYearEs
import com.example.util.formatShortDateEs
import com.example.util.formatTime24h
import com.example.util.monthGridCells
import com.example.util.parseIsoDate
import com.example.viewmodel.SalonUiState
import java.util.Calendar

@Composable
fun CalendarioBloqueosScreen(
    uiState: SalonUiState,
    onSelectDate: (String) -> Unit,
    onSaveBlock: (dateIso: String, startH: Int, startM: Int, endH: Int, endM: Int, reason: String, isFullDay: Boolean) -> Unit,
    onDeleteBlock: (TimeBlockEntity) -> Unit,
    onBack: () -> Unit
) {
    val initialCal = remember(uiState.selectedDateIso) { parseIsoDate(uiState.selectedDateIso) }
    var displayYear by rememberSaveable { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var displayMonth by rememberSaveable { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }

    var startTimeText by rememberSaveable { mutableStateOf("13:00") }
    var endTimeText by rememberSaveable { mutableStateOf("14:00") }
    var reason by rememberSaveable { mutableStateOf("") }
    var isFullDay by rememberSaveable { mutableStateOf(false) }

    val cells = remember(displayYear, displayMonth) { monthGridCells(displayYear, displayMonth) }
    val selectedDate = uiState.selectedDateIso

    val blocksForSelected = remember(uiState.timeBlocks, selectedDate) {
        uiState.timeBlocks.filter { it.dateIso == selectedDate }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LightSurface)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        ContextualHeader(title = "Calendario mensual", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Monthly calendar card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = LightSurface,
                    border = BorderStroke(1.dp, LightOutlineVariant),
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (displayMonth == 0) {
                                        displayMonth = 11
                                        displayYear -= 1
                                    } else {
                                        displayMonth -= 1
                                    }
                                },
                                modifier = Modifier.testTag("calendar_prev_month")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(LightSurfaceContainerLow),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.ChevronLeft, contentDescription = "Mes anterior", modifier = Modifier.size(18.dp))
                                }
                            }
                            Text(
                                text = formatMonthYearEs(displayYear, displayMonth),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(
                                onClick = {
                                    if (displayMonth == 11) {
                                        displayMonth = 0
                                        displayYear += 1
                                    } else {
                                        displayMonth += 1
                                    }
                                },
                                modifier = Modifier.testTag("calendar_next_month")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(LightSurfaceContainerLow),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.ChevronRight, contentDescription = "Mes siguiente", modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        // Weekday headers
                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("L", "M", "X", "J", "V", "S", "D").forEach { letter ->
                                Text(
                                    text = letter,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Grid rows
                        val rows = cells.chunked(7)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            rows.forEach { week ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    week.forEach { cell ->
                                        val isSelected = cell.dateIso == selectedDate
                                        val fullBlock = uiState.isFullDayBlocked(cell.dateIso) != null
                                        val isWork = uiState.isWorkingDay(cell.dateIso)
                                        val dayAppts = uiState.appointmentsForDate(cell.dateIso)
                                        val hasPending = dayAppts.any { it.appointment.status == AppointmentStatus.PENDIENTE.name }
                                        val hasConfirmed = dayAppts.any { it.appointment.status == AppointmentStatus.CONFIRMADA.name }

                                        val bgColor = when {
                                            isSelected -> LightPrimary
                                            !cell.isCurrentMonth -> FueraHorario.copy(alpha = 0.5f)
                                            fullBlock || !isWork -> FueraHorario
                                            hasPending -> PendienteContainer
                                            hasConfirmed -> DisponibleContainer
                                            else -> Color.Transparent
                                        }
                                        val fgColor = when {
                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                            !cell.isCurrentMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                            fullBlock || !isWork -> OnFueraHorario
                                            hasPending -> OnPendienteContainer
                                            hasConfirmed -> OnDisponibleContainer
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .clip(CircleShape)
                                                .background(bgColor)
                                                .clickable(enabled = cell.isCurrentMonth) {
                                                    onSelectDate(cell.dateIso)
                                                }
                                                .testTag("cal_day_${cell.dateIso}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = cell.dayNumber.toString(),
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    textDecoration = if (fullBlock && !isSelected) TextDecoration.LineThrough else TextDecoration.None
                                                ),
                                                color = fgColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Block time form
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
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EventBusy,
                                contentDescription = null,
                                tint = LightPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Bloquear horario · ${formatShortDateEs(selectedDate)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Todo el día (feriado / cerrado)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Switch(
                                checked = isFullDay,
                                onCheckedChange = { isFullDay = it },
                                colors = SwitchDefaults.colors(checkedTrackColor = LightPrimary),
                                modifier = Modifier.testTag("block_full_day_switch")
                            )
                        }

                        if (!isFullDay) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Desde (HH:mm)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    OutlinedTextField(
                                        value = startTimeText,
                                        onValueChange = { startTimeText = it },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = LightSurface,
                                            unfocusedContainerColor = LightSurface,
                                            focusedBorderColor = LightPrimary,
                                            unfocusedBorderColor = LightOutlineVariant
                                        ),
                                        modifier = Modifier.fillMaxWidth().testTag("block_start_input")
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Hasta (HH:mm)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    OutlinedTextField(
                                        value = endTimeText,
                                        onValueChange = { endTimeText = it },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = LightSurface,
                                            unfocusedContainerColor = LightSurface,
                                            focusedBorderColor = LightPrimary,
                                            unfocusedBorderColor = LightOutlineVariant
                                        ),
                                        modifier = Modifier.fillMaxWidth().testTag("block_end_input")
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Motivo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedTextField(
                                value = reason,
                                onValueChange = { reason = it },
                                placeholder = { Text("Ej. Almuerzo, capacitación o feriado") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = LightSurface,
                                    unfocusedContainerColor = LightSurface,
                                    focusedBorderColor = LightPrimary,
                                    unfocusedBorderColor = LightOutlineVariant
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("block_reason_input")
                            )
                        }

                        Button(
                            onClick = {
                                val (sh, sm) = parseHourMinute(startTimeText, 13, 0)
                                val (eh, em) = parseHourMinute(endTimeText, 14, 0)
                                onSaveBlock(selectedDate, sh, sm, eh, em, reason, isFullDay)
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_block_button")
                        ) {
                            Text("Guardar bloqueo", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Active blocks for selected date
            if (blocksForSelected.isNotEmpty()) {
                item {
                    Text(
                        text = "Bloqueos activos este día",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()
                    )
                }
                items(blocksForSelected, key = { it.id }) { block ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = FueraHorario,
                        border = BorderStroke(1.dp, LightOutlineVariant),
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(block.reason, style = MaterialTheme.typography.titleMedium, color = OnFueraHorario)
                                Text(
                                    text = if (block.isFullDay) "Todo el día"
                                    else "${formatTime24h(block.startHour, block.startMinute)} – ${formatTime24h(block.endHour, block.endMinute)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnFueraHorario
                                )
                            }
                            IconButton(
                                onClick = { onDeleteBlock(block) },
                                modifier = Modifier.testTag("delete_block_${block.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Eliminar bloqueo",
                                    tint = Ocupado
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

private fun parseHourMinute(text: String, defaultH: Int, defaultM: Int): Pair<Int, Int> {
    val parts = text.trim().split(":")
    val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: defaultH
    val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: defaultM
    return h to m
}
