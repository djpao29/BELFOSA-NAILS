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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Schedule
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.ui.components.ContextualHeader
import com.example.ui.theme.DoradoSuave
import com.example.ui.theme.FueraHorario
import com.example.ui.theme.LightOutlineVariant
import com.example.ui.theme.LightPrimary
import com.example.ui.theme.LightSurface
import com.example.ui.theme.LightSurfaceContainerLow
import com.example.ui.theme.OnFueraHorario
import com.example.util.formatRD
import com.example.util.formatShortDateEs
import com.example.util.parseIsoDate
import com.example.util.toIsoDate
import com.example.viewmodel.SalonUiState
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
        notes: String
    ) -> Unit,
    onBack: () -> Unit
) {
    val existingAppt = remember(editAppointmentId, uiState.appointments) {
        if (editAppointmentId > 0L) uiState.appointments.firstOrNull { it.id == editAppointmentId } else null
    }
    val activeServices = remember(uiState.services) {
        uiState.services.filter { it.isActive }.ifEmpty { uiState.services }
    }

    var selectedClientId by rememberSaveable {
        mutableLongStateOf(
            existingAppt?.clientId
                ?: initialClientId.takeIf { it > 0L }
                ?: uiState.clients.firstOrNull()?.id ?: 0L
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

    // Keep defaults synced once Room loads
    LaunchedEffect(uiState.clients, uiState.services) {
        if (selectedClientId == 0L && uiState.clients.isNotEmpty()) {
            selectedClientId = uiState.clients.first().id
        }
        if (selectedServiceId == 0L && activeServices.isNotEmpty()) {
            selectedServiceId = activeServices.first().id
        }
    }

    val selectedClient = uiState.clients.firstOrNull { it.id == selectedClientId }
    val selectedService = uiState.services.firstOrNull { it.id == selectedServiceId } ?: activeServices.firstOrNull()
    val durationMinutes = selectedService?.durationMinutes ?: 60
    val price = selectedService?.price ?: 1200

    val slotOptions = remember(dateIso, durationMinutes, uiState.appointments, uiState.timeBlocks, uiState.settings, editAppointmentId) {
        uiState.bookingSlotsForDate(dateIso, durationMinutes, existingAppt?.id)
    }

    // If current selected slot is unavailable, pick the first available automatically
    LaunchedEffect(slotOptions) {
        val currentOk = slotOptions.any { it.hour == selectedHour && it.minute == selectedMinute && it.isAvailable }
        if (!currentOk) {
            slotOptions.firstOrNull { it.isAvailable }?.let {
                selectedHour = it.hour
                selectedMinute = it.minute
            }
        }
    }

    var clientMenuExpanded by remember { mutableStateOf(false) }
    var serviceMenuExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showQuickAddClient by remember { mutableStateOf(false) }

    val canSubmit = selectedClient != null && selectedService != null &&
        slotOptions.any { it.hour == selectedHour && it.minute == selectedMinute && it.isAvailable }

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
                            value = selectedClient?.let { "${it.name} · ${it.phone}" } ?: "Selecciona una clienta",
                            onValueChange = {},
                            readOnly = true,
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
                            uiState.clients.forEach { client ->
                                DropdownMenuItem(
                                    text = { Text("${client.name} · ${client.phone}") },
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
                            value = selectedService?.name ?: "Selecciona un servicio",
                            onValueChange = {},
                            readOnly = true,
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
                            uiState.services.forEach { service ->
                                DropdownMenuItem(
                                    text = { Text("${service.name} · ${service.durationMinutes} min · ${formatRD(service.price)}") },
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

            // Available time slots grid (3 columns)
            item {
                Column(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Horarios disponibles", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text("Toca para elegir", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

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
                                                selectedHour = slot.hour
                                                selectedMinute = slot.minute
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
                            if (selectedClient != null && selectedService != null) {
                                onConfirmBooking(
                                    existingAppt?.id,
                                    selectedClient.id,
                                    selectedService.id,
                                    dateIso,
                                    selectedHour,
                                    selectedMinute,
                                    durationMinutes,
                                    price,
                                    notes
                                )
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
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (existingAppt != null) "Guardar cambios" else "Confirmar cita",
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LightSurface,
        title = { Text(title, style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre completo") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("client_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Teléfono") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("client_phone_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Preferencias / notas") },
                    minLines = 2,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("client_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name, phone, notes) },
                enabled = name.isNotBlank(),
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
