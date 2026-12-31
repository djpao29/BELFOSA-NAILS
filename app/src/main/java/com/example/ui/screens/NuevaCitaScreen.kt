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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.AppointmentStatus
import com.example.ui.components.ContextualHeader
import com.example.ui.theme.Disponible
import com.example.ui.theme.DisponibleContainer
import com.example.ui.theme.DoradoSuave
import com.example.ui.theme.FueraHorario
import com.example.ui.theme.LightOutlineVariant
import com.example.ui.theme.LightPrimary
import com.example.ui.theme.LightPrimaryContainer
import com.example.ui.theme.LightSurface
import com.example.ui.theme.LightSurfaceContainerLow
import com.example.ui.theme.Ocupado
import com.example.ui.theme.OcupadoContainer
import com.example.ui.theme.OnDisponibleContainer
import com.example.ui.theme.OnFueraHorario
import com.example.ui.theme.OnOcupadoContainer
import com.example.ui.theme.OnPendienteContainer
import com.example.ui.theme.Pendiente
import com.example.ui.theme.PendienteContainer
import com.example.util.formatRD
import com.example.util.formatShortDateEs
import com.example.util.formatTime12h
import com.example.util.formatTimeRange12h
import com.example.util.parseIsoDate
import com.example.util.toIsoDate
import com.example.viewmodel.SalonUiState
import com.example.viewmodel.SlotConflictType
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NuevaCitaScreen(
    uiState: SalonUiState,
    initialClientId: Long,
    initialDateIso: String,
    initialHour: Int,
    initialMinute: Int,
    editAppointmentId: Long,
    onAddQuickClient: (name: String, phone: String, notes: String, onCreated: (Long) -> Unit) -> Unit,
    onConfirmBooking: (
        existingId: Long?,
        clientId: Long,
        serviceId: Long,
        dateIso: String,
        hour: Int,
        minute: Int,
        durationMinutes: Int,
        price: Int,
        notes: String,
        status: AppointmentStatus,
        allowOutsideHoursOverride: Boolean
    ) -> Unit,
    onBack: () -> Unit
) {
    val existingAppt = remember(editAppointmentId, uiState.appointments) {
        if (editAppointmentId > 0L) uiState.appointments.firstOrNull { it.id == editAppointmentId } else null
    }
    val activeServices = remember(uiState.services, existingAppt) {
        val realActive = uiState.services.filter { !it.isDemo && (it.isActive || it.id == existingAppt?.serviceId) }
        when {
            existingAppt != null -> uiState.services.filter { it.isActive || it.id == existingAppt.serviceId }
            realActive.isNotEmpty() -> realActive
            else -> uiState.services.filter { it.isActive }.ifEmpty { uiState.services }
        }
    }

    val selectableClients = remember(uiState.clients, existingAppt) {
        val realActive = uiState.clients.filter { !it.isDemo && !it.isArchived }
        when {
            existingAppt != null -> uiState.clients.filter { !it.isArchived || it.id == existingAppt.clientId }
            realActive.isNotEmpty() -> realActive
            else -> uiState.clients.filter { !it.isArchived }
        }
    }

    val onlyDemoClients = remember(uiState.clients, existingAppt) {
        existingAppt == null && uiState.realActiveClients.isEmpty() && selectableClients.any { it.isDemo }
    }
    val onlyDemoServices = remember(uiState.services, existingAppt) {
        existingAppt == null && uiState.realServices.none { it.isActive } && activeServices.any { it.isDemo }
    }

    var selectedClientId by rememberSaveable {
        mutableLongStateOf(
            existingAppt?.clientId
                ?: initialClientId.takeIf { it > 0L }
                ?: selectableClients.firstOrNull()?.id ?: 0L
        )
    }
    var selectedServiceId by rememberSaveable {
        mutableLongStateOf(existingAppt?.serviceId ?: activeServices.firstOrNull()?.id ?: 0L)
    }
    var dateIso by rememberSaveable {
        mutableStateOf(
            existingAppt?.dateIso
                ?: initialDateIso.takeIf { it.isNotBlank() }
                ?: uiState.selectedDateIso
        )
    }
    var selectedHour by rememberSaveable {
        mutableIntStateOf(existingAppt?.startHour ?: if (initialHour >= 0) initialHour else 15)
    }
    var selectedMinute by rememberSaveable {
        mutableIntStateOf(existingAppt?.startMinute ?: if (initialMinute >= 0) initialMinute else 0)
    }
    var notes by rememberSaveable { mutableStateOf(existingAppt?.notes ?: "") }
    var selectedStatusName by rememberSaveable {
        mutableStateOf(existingAppt?.status ?: AppointmentStatus.CONFIRMADA.name)
    }
    val selectedStatus = remember(selectedStatusName) {
        runCatching { AppointmentStatus.valueOf(selectedStatusName) }.getOrDefault(AppointmentStatus.CONFIRMADA)
    }
    val isCancelledStatus = selectedStatus == AppointmentStatus.CANCELADA
    val suggestedCandidates = remember {
        setOf(9 to 0, 10 to 0, 11 to 30, 14 to 0, 15 to 0, 16 to 30, 17 to 30, 18 to 30)
    }
    var useManualTime by rememberSaveable {
        mutableStateOf(
            existingAppt != null && (existingAppt.startHour to existingAppt.startMinute) !in suggestedCandidates
        )
    }
    var adminOverrideEnabled by rememberSaveable { mutableStateOf(false) }
    var showTimePickerDialog by remember { mutableStateOf(false) }
    var showOutsideHoursConfirmDialog by remember { mutableStateOf(false) }

    // 12-hour editable draft fields synced with selectedHour / selectedMinute
    var manualHourText by rememberSaveable {
        mutableStateOf(to12HourValue(selectedHour).toString())
    }
    var manualMinuteText by rememberSaveable {
        mutableStateOf(selectedMinute.toString().padStart(2, '0'))
    }
    var manualIsPm by rememberSaveable { mutableStateOf(selectedHour >= 12) }

    fun apply24HourTime(hour24: Int, minute: Int) {
        selectedHour = hour24.coerceIn(0, 23)
        selectedMinute = minute.coerceIn(0, 59)
        manualHourText = to12HourValue(selectedHour).toString()
        manualMinuteText = selectedMinute.toString().padStart(2, '0')
        manualIsPm = selectedHour >= 12
    }

    fun tryCommitManualFields(hText: String, mText: String, isPm: Boolean) {
        val h12 = hText.toIntOrNull()
        val m = mText.toIntOrNull()
        if (h12 != null && h12 in 1..12 && m != null && m in 0..59) {
            selectedHour = to24HourValue(h12, isPm)
            selectedMinute = m
        }
    }

    val manualFieldsValid = remember(useManualTime, manualHourText, manualMinuteText) {
        if (!useManualTime) true
        else {
            val h12 = manualHourText.toIntOrNull()
            val m = manualMinuteText.toIntOrNull()
            h12 != null && h12 in 1..12 && m != null && m in 0..59
        }
    }

    // Keep defaults synced once Room loads
    LaunchedEffect(selectableClients, uiState.services) {
        if (selectedClientId == 0L && selectableClients.isNotEmpty()) {
            selectedClientId = selectableClients.first().id
        }
        if (selectedServiceId == 0L && activeServices.isNotEmpty()) {
            selectedServiceId = activeServices.first().id
        }
    }

    val selectedClient = uiState.clients.firstOrNull { it.id == selectedClientId }
    val selectedService = uiState.services.firstOrNull { it.id == selectedServiceId } ?: activeServices.firstOrNull()
    val durationMinutes = selectedService?.durationMinutes ?: 60
    val price = selectedService?.price ?: 0

    val slotOptions = remember(dateIso, durationMinutes, uiState.appointments, uiState.timeBlocks, uiState.settings, editAppointmentId) {
        uiState.bookingSlotsForDate(dateIso, durationMinutes, existingAppt?.id)
    }

    // Auto-select first available slot ONLY in suggested-slots mode
    LaunchedEffect(slotOptions, useManualTime) {
        if (!useManualTime) {
            val currentOk = slotOptions.any { it.hour == selectedHour && it.minute == selectedMinute && it.isAvailable }
            if (!currentOk) {
                slotOptions.firstOrNull { it.isAvailable }?.let {
                    apply24HourTime(it.hour, it.minute)
                }
            }
        }
    }

    // Unified single-source-of-truth validation
    val validation = remember(
        dateIso, selectedHour, selectedMinute, durationMinutes,
        uiState.appointments, uiState.timeBlocks, uiState.settings,
        existingAppt?.id, adminOverrideEnabled, useManualTime, manualFieldsValid
    ) {
        if (useManualTime && !manualFieldsValid) {
            com.example.viewmodel.SlotValidationResult(
                isValid = false,
                conflictType = SlotConflictType.INVALID_TIME,
                message = "Ingresa una hora válida (1–12) y minutos (00–59) en formato AM/PM."
            )
        } else {
            uiState.validateSlotForDate(
                dateIso = dateIso,
                hour = selectedHour,
                minute = selectedMinute,
                serviceDurationMinutes = durationMinutes,
                excludeAppointmentId = existingAppt?.id,
                allowOutsideHoursOverride = useManualTime && adminOverrideEnabled
            )
        }
    }

    // Reset admin override automatically if no longer needed (e.g., user picked an in-hours slot)
    LaunchedEffect(validation.requiresAdminOverride) {
        if (!validation.requiresAdminOverride && adminOverrideEnabled) {
            adminOverrideEnabled = false
        }
    }

    var clientMenuExpanded by remember { mutableStateOf(false) }
    var serviceMenuExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showQuickAddClient by remember { mutableStateOf(false) }

    val canSubmit = selectedClient != null &&
        selectedService != null &&
        manualFieldsValid &&
        (isCancelledStatus || validation.isValid)

    fun submitBooking() {
        if (canSubmit && selectedClient != null && selectedService != null) {
            onConfirmBooking(
                existingAppt?.id,
                selectedClient.id,
                selectedService.id,
                dateIso,
                selectedHour,
                selectedMinute,
                durationMinutes,
                price,
                notes,
                selectedStatus,
                !isCancelledStatus && useManualTime && adminOverrideEnabled && validation.requiresAdminOverride
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LightSurface)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        ContextualHeader(
            title = if (existingAppt != null) "Editar cita" else "Nueva cita",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Client selector
            item {
                Column(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Clienta", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showQuickAddClient = true }
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                                .testTag("booking_add_client_button")
                        ) {
                            Icon(Icons.Outlined.PersonAdd, contentDescription = null, tint = LightPrimary, modifier = Modifier.size(16.dp))
                            Text("Agregar nueva clienta", style = MaterialTheme.typography.labelMedium, color = LightPrimary)
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = clientMenuExpanded,
                        onExpandedChange = { clientMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedClient?.let {
                                val phoneSuffix = if (it.phone.isNotBlank()) " · ${it.phone}" else ""
                                val demoSuffix = if (it.isDemo) " (DEMO)" else ""
                                "${it.name}$phoneSuffix$demoSuffix"
                            } ?: "Selecciona una clienta",
                            onValueChange = {},
                            readOnly = true,
                            supportingText = if (onlyDemoClients) {
                                {
                                    Text(
                                        text = "Aún no tienes clientas reales. Toca \"Agregar nueva clienta\" para registrar una.",
                                        color = OnPendienteContainer
                                    )
                                }
                            } else null,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = clientMenuExpanded) },
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = LightSurface,
                                unfocusedContainerColor = LightSurface,
                                focusedBorderColor = LightPrimary,
                                unfocusedBorderColor = LightOutlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                                .testTag("booking_client_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = clientMenuExpanded,
                            onDismissRequest = { clientMenuExpanded = false }
                        ) {
                            selectableClients.forEach { client ->
                                val phoneSuffix = if (client.phone.isNotBlank()) " · ${client.phone}" else ""
                                val demoSuffix = if (client.isDemo) " (DEMO)" else ""
                                DropdownMenuItem(
                                    text = { Text("${client.name}$phoneSuffix$demoSuffix") },
                                    onClick = {
                                        selectedClientId = client.id
                                        clientMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Service selector + Auto duration & price
            item {
                Column(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Servicio", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    ExposedDropdownMenuBox(
                        expanded = serviceMenuExpanded,
                        onExpandedChange = { serviceMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedService?.let { if (it.isDemo) "${it.name} (DEMO)" else it.name } ?: "Selecciona un servicio",
                            onValueChange = {},
                            readOnly = true,
                            supportingText = if (onlyDemoServices) {
                                {
                                    Text(
                                        text = "Aún no tienes servicios reales. Crea tus servicios en la pestaña Servicios.",
                                        color = OnPendienteContainer
                                    )
                                }
                            } else null,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = serviceMenuExpanded) },
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = LightSurface,
                                unfocusedContainerColor = LightSurface,
                                focusedBorderColor = LightPrimary,
                                unfocusedBorderColor = LightOutlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                                .testTag("booking_service_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = serviceMenuExpanded,
                            onDismissRequest = { serviceMenuExpanded = false }
                        ) {
                            activeServices.forEach { service ->
                                val demoSuffix = if (service.isDemo) " (DEMO)" else ""
                                DropdownMenuItem(
                                    text = { Text("${service.name}$demoSuffix · ${service.durationMinutes} min · ${formatRD(service.price)}") },
                                    onClick = {
                                        selectedServiceId = service.id
                                        serviceMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = LightSurfaceContainerLow,
                            border = BorderStroke(1.dp, LightOutlineVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = LightPrimary, modifier = Modifier.size(20.dp))
                                Column {
                                    Text("Duración", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("$durationMinutes min", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = LightSurfaceContainerLow,
                            border = BorderStroke(1.dp, LightOutlineVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Outlined.Payments, contentDescription = null, tint = DoradoSuave, modifier = Modifier.size(20.dp))
                                Column {
                                    Text("Precio", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formatRD(price), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
            }

            // Date selector
            item {
                Column(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Fecha", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = LightSurface,
                        border = BorderStroke(1.dp, LightOutlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showDatePicker = true }
                            .testTag("booking_date_picker")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatShortDateEs(dateIso),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(Icons.Outlined.CalendarToday, contentDescription = "Elegir fecha", tint = LightPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Two-mode time selector: suggested slots vs manual 12h AM/PM
            item {
                Column(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Horario de la cita", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)

                    // Mode toggle pills
                    Surface(
                        shape = CircleShape,
                        color = LightSurfaceContainerLow,
                        border = BorderStroke(1.dp, LightOutlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (!useManualTime) LightPrimary else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        useManualTime = false
                                        adminOverrideEnabled = false
                                    }
                                    .testTag("time_mode_suggested")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Horarios disponibles",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (!useManualTime) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (useManualTime) LightPrimary else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        useManualTime = true
                                        manualHourText = to12HourValue(selectedHour).toString()
                                        manualMinuteText = selectedMinute.toString().padStart(2, '0')
                                        manualIsPm = selectedHour >= 12
                                    }
                                    .testTag("time_mode_manual")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Hora manual",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (useManualTime) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (!useManualTime) {
                        // Option A: Suggested available time slots grid (3 columns)
                        val rows = slotOptions.chunked(3)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            rows.forEach { rowSlots ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowSlots.forEach { slot ->
                                        val isSelected = slot.isAvailable && slot.hour == selectedHour && slot.minute == selectedMinute
                                        val bgColor = when {
                                            isSelected -> LightPrimary
                                            !slot.isAvailable -> FueraHorario
                                            else -> LightSurface
                                        }
                                        val fgColor = when {
                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                            !slot.isAvailable -> OnFueraHorario
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = bgColor,
                                            border = if (!isSelected && slot.isAvailable) BorderStroke(1.dp, LightOutlineVariant) else null,
                                            shadowElevation = if (isSelected) 2.dp else 0.dp,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .alpha(if (slot.isAvailable) 1f else 0.6f)
                                                .clip(CircleShape)
                                                .clickable(enabled = slot.isAvailable) {
                                                    apply24HourTime(slot.hour, slot.minute)
                                                }
                                                .testTag("slot_${slot.hour}_${slot.minute}")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = slot.label,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        textDecoration = if (!slot.isAvailable) TextDecoration.LineThrough else TextDecoration.None
                                                    ),
                                                    color = fgColor,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                    repeat(3 - rowSlots.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {
                        // Option B: Manual 12-hour AM/PM editor + Material TimePicker dialog
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = LightSurfaceContainerLow,
                            border = BorderStroke(1.dp, LightOutlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Hora seleccionada (12 h)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = if (manualFieldsValid) {
                                                formatTimeRange12h(selectedHour, selectedMinute, durationMinutes)
                                            } else {
                                                "Hora incompleta"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    TextButton(
                                        onClick = { showTimePickerDialog = true },
                                        modifier = Modifier.testTag("manual_time_picker_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AccessTime,
                                            contentDescription = "Abrir selector de reloj",
                                            tint = LightPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.size(4.dp))
                                        Text("Usar reloj", style = MaterialTheme.typography.labelMedium, color = LightPrimary)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = manualHourText,
                                        onValueChange = { raw ->
                                            val digits = raw.filter { it.isDigit() }.take(2)
                                            manualHourText = digits
                                            tryCommitManualFields(digits, manualMinuteText, manualIsPm)
                                        },
                                        label = { Text("Hora") },
                                        placeholder = { Text("1–12") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(10.dp),
                                        isError = manualHourText.toIntOrNull()?.let { it !in 1..12 } ?: true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("manual_hour_input")
                                    )
                                    Text(":", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    OutlinedTextField(
                                        value = manualMinuteText,
                                        onValueChange = { raw ->
                                            val digits = raw.filter { it.isDigit() }.take(2)
                                            manualMinuteText = digits
                                            tryCommitManualFields(manualHourText, digits, manualIsPm)
                                        },
                                        label = { Text("Min") },
                                        placeholder = { Text("00–59") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(10.dp),
                                        isError = manualMinuteText.toIntOrNull()?.let { it !in 0..59 } ?: true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("manual_minute_input")
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (!manualIsPm) LightPrimary else LightSurface,
                                            border = BorderStroke(1.dp, if (!manualIsPm) LightPrimary else LightOutlineVariant),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    manualIsPm = false
                                                    tryCommitManualFields(manualHourText, manualMinuteText, false)
                                                }
                                                .testTag("manual_am_button")
                                        ) {
                                            Text(
                                                text = "a. m.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (!manualIsPm) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (manualIsPm) LightPrimary else LightSurface,
                                            border = BorderStroke(1.dp, if (manualIsPm) LightPrimary else LightOutlineVariant),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    manualIsPm = true
                                                    tryCommitManualFields(manualHourText, manualMinuteText, true)
                                                }
                                                .testTag("manual_pm_button")
                                        ) {
                                            Text(
                                                text = "p. m.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (manualIsPm) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "Horario habitual: ${formatTime12h(uiState.settings.openHour, uiState.settings.openMinute)} – ${formatTime12h(uiState.settings.closeHour, uiState.settings.closeMinute)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Unified live validation feedback banner
                    val bannerBg = when {
                        isCancelledStatus -> OcupadoContainer
                        validation.isValid && !validation.requiresAdminOverride -> DisponibleContainer
                        validation.requiresAdminOverride -> PendienteContainer
                        else -> OcupadoContainer
                    }
                    val bannerFg = when {
                        isCancelledStatus -> OnOcupadoContainer
                        validation.isValid && !validation.requiresAdminOverride -> OnDisponibleContainer
                        validation.requiresAdminOverride -> OnPendienteContainer
                        else -> OnOcupadoContainer
                    }
                    val bannerIcon = when {
                        isCancelledStatus -> Icons.Outlined.Cancel
                        validation.isValid && !validation.requiresAdminOverride -> Icons.Outlined.CheckCircle
                        validation.requiresAdminOverride -> Icons.Outlined.WarningAmber
                        else -> Icons.Outlined.ErrorOutline
                    }
                    val bannerText = when {
                        isCancelledStatus ->
                            "La cita se guardará como cancelada y no bloqueará el horario (${formatTimeRange12h(selectedHour, selectedMinute, durationMinutes)})."
                        validation.isValid && !validation.requiresAdminOverride ->
                            "Horario disponible: ${formatTimeRange12h(selectedHour, selectedMinute, durationMinutes)} ($durationMinutes min)"
                        else -> validation.message ?: "Este horario no está disponible."
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = bannerBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("slot_validation_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = bannerIcon,
                                    contentDescription = null,
                                    tint = bannerFg,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = bannerText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = bannerFg
                                )
                            }

                            // Admin override ONLY in manual mode and ONLY for outside hours / non-working day / full-day block
                            // NEVER shown for overlapping appointments or breaks!
                            if (!isCancelledStatus && useManualTime && validation.requiresAdminOverride) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Autorización de administradora (horario especial)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = bannerFg,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Switch(
                                        checked = adminOverrideEnabled,
                                        onCheckedChange = { adminOverrideEnabled = it },
                                        colors = SwitchDefaults.colors(checkedTrackColor = LightPrimary),
                                        modifier = Modifier.testTag("admin_override_switch")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Appointment status selector
            item {
                Column(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Estado de la cita",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val statusRows = listOf(
                        listOf(AppointmentStatus.CONFIRMADA, AppointmentStatus.PENDIENTE),
                        listOf(AppointmentStatus.COMPLETADA, AppointmentStatus.CANCELADA)
                    )
                    statusRows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { statusOption ->
                                val isSelected = selectedStatus == statusOption
                                val (accentColor, containerColor, onContainerColor, icon, helperText) = when (statusOption) {
                                    AppointmentStatus.CONFIRMADA -> StatusOptionStyle(
                                        accent = Disponible,
                                        container = DisponibleContainer,
                                        onContainer = OnDisponibleContainer,
                                        icon = Icons.Outlined.CheckCircle,
                                        subtitle = "Reserva confirmada"
                                    )
                                    AppointmentStatus.PENDIENTE -> StatusOptionStyle(
                                        accent = Pendiente,
                                        container = PendienteContainer,
                                        onContainer = OnPendienteContainer,
                                        icon = Icons.Outlined.Schedule,
                                        subtitle = "Por confirmar"
                                    )
                                    AppointmentStatus.COMPLETADA -> StatusOptionStyle(
                                        accent = LightPrimary,
                                        container = LightPrimaryContainer,
                                        onContainer = MaterialTheme.colorScheme.onPrimaryContainer,
                                        icon = Icons.Outlined.TaskAlt,
                                        subtitle = "Atendida"
                                    )
                                    AppointmentStatus.CANCELADA -> StatusOptionStyle(
                                        accent = Ocupado,
                                        container = OcupadoContainer,
                                        onContainer = OnOcupadoContainer,
                                        icon = Icons.Outlined.Cancel,
                                        subtitle = "Libera el horario"
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) containerColor else LightSurface,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) accentColor else LightOutlineVariant
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { selectedStatusName = statusOption.name }
                                        .semantics { selected = isSelected }
                                        .testTag("booking_status_${statusOption.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = statusOption.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isSelected) onContainerColor else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = helperText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isSelected) onContainerColor.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Observations
            item {
                Column(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Observaciones", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        placeholder = { Text("Ej. Prefiere tono rosa nude, traer diseño de referencia...") },
                        minLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = LightSurface,
                            unfocusedContainerColor = LightSurface,
                            focusedBorderColor = LightPrimary,
                            unfocusedBorderColor = LightOutlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("booking_notes_input")
                    )
                }
            }
        }

        // Sticky confirm footer
        Surface(color = LightSurface, modifier = Modifier.fillMaxWidth()) {
            Column {
                HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = {
                            if (!isCancelledStatus && useManualTime && adminOverrideEnabled && validation.requiresAdminOverride) {
                                showOutsideHoursConfirmDialog = true
                            } else {
                                submitBooking()
                            }
                        },
                        enabled = canSubmit,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("booking_confirm_button")
                    ) {
                        Icon(
                            imageVector = when (selectedStatus) {
                                AppointmentStatus.CANCELADA -> Icons.Outlined.Cancel
                                AppointmentStatus.PENDIENTE -> Icons.Outlined.Schedule
                                AppointmentStatus.COMPLETADA -> Icons.Outlined.TaskAlt
                                AppointmentStatus.CONFIRMADA -> Icons.Outlined.CheckCircle
                            },
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = when {
                                existingAppt != null -> "Guardar cambios"
                                selectedStatus == AppointmentStatus.CONFIRMADA -> "Confirmar cita"
                                else -> "Guardar cita"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val currentMillis = remember(dateIso) {
            val c = parseIsoDate(dateIso)
            val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            utc.set(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH), 12, 0, 0)
            utc.timeInMillis
        }
        val state = rememberDatePickerState(initialSelectedDateMillis = currentMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }
                        dateIso = utc.toIsoDate()
                    }
                    showDatePicker = false
                }) {
                    Text("Aceptar", color = LightPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showTimePickerDialog) {
        val pickerState = rememberTimePickerState(
            initialHour = selectedHour,
            initialMinute = selectedMinute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            containerColor = LightSurface,
            title = { Text("Elegir hora", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = pickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        apply24HourTime(pickerState.hour, pickerState.minute)
                        showTimePickerDialog = false
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                    modifier = Modifier.testTag("time_picker_confirm_button")
                ) {
                    Text("Aplicar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerDialog = false }) {
                    Text("Cancelar", color = LightPrimary)
                }
            }
        )
    }

    if (showOutsideHoursConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showOutsideHoursConfirmDialog = false },
            containerColor = LightSurface,
            title = { Text("Horario fuera de lo habitual", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Text(
                    text = "Vas a registrar esta cita en un horario especial (${formatTimeRange12h(selectedHour, selectedMinute, durationMinutes)}) fuera del horario laboral habitual.\n\nNo se superpone con otras citas existentes. ¿Deseas confirmar con autorización de administradora?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showOutsideHoursConfirmDialog = false
                        submitBooking()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                    modifier = Modifier.testTag("confirm_outside_hours_button")
                ) {
                    Text("Sí, confirmar cita")
                }
            },
            dismissButton = {
                TextButton(onClick = { showOutsideHoursConfirmDialog = false }) {
                    Text("Revisar hora", color = LightPrimary)
                }
            }
        )
    }

    if (showQuickAddClient) {
        ClientFormDialog(
            title = "Nueva clienta",
            initialName = "",
            initialPhone = "",
            initialNotes = "",
            onDismiss = { showQuickAddClient = false },
            onSave = { name, phone, clientNotes ->
                showQuickAddClient = false
                onAddQuickClient(name, phone, clientNotes) { newId ->
                    selectedClientId = newId
                }
            }
        )
    }
}

private fun to12HourValue(hour24: Int): Int = when {
    hour24 == 0 -> 12
    hour24 > 12 -> hour24 - 12
    else -> hour24
}

private fun to24HourValue(hour12: Int, isPm: Boolean): Int = when {
    !isPm && hour12 == 12 -> 0
    !isPm -> hour12
    isPm && hour12 == 12 -> 12
    else -> hour12 + 12
}

@Composable
fun ClientFormDialog(
    title: String,
    initialName: String,
    initialPhone: String,
    initialNotes: String,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, notes: String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var phone by rememberSaveable { mutableStateOf(initialPhone) }
    var notes by rememberSaveable { mutableStateOf(initialNotes) }
    var showNameError by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LightSurface,
        title = { Text(title, style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (showNameError && it.isNotBlank()) showNameError = false
                    },
                    label = { Text("Nombre completo *") },
                    singleLine = true,
                    isError = showNameError,
                    supportingText = if (showNameError) {
                        { Text("El nombre completo es obligatorio") }
                    } else null,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("client_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Teléfono") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("client_phone_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observaciones / notas") },
                    minLines = 2,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("client_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        showNameError = true
                    } else {
                        onSave(name.trim(), phone.trim(), notes.trim())
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                modifier = Modifier.testTag("client_save_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = LightPrimary)
            }
        }
    )
}

private data class StatusOptionStyle(
    val accent: Color,
    val container: Color,
    val onContainer: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val subtitle: String
)
