package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ServiceEntity
import com.example.ui.components.ActiveBadge
import com.example.ui.components.DemoBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ServiceThumbnail
import com.example.ui.theme.LightOutlineVariant
import com.example.ui.theme.LightPrimary
import com.example.ui.theme.LightSurface
import com.example.ui.theme.LightSurfaceContainerLow
import com.example.ui.theme.Ocupado
import com.example.ui.theme.OcupadoContainer
import com.example.ui.theme.OnOcupadoContainer
import com.example.ui.theme.OnPendienteContainer
import com.example.util.formatRD
import com.example.viewmodel.SalonUiState

@Composable
fun ServiciosScreen(
    uiState: SalonUiState,
    onSaveService: (ServiceEntity) -> Unit,
    onDeleteService: (ServiceEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var editingService by remember { mutableStateOf<ServiceEntity?>(null) }
    var pendingDeleteService by remember { mutableStateOf<ServiceEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val realCount = remember(uiState.services) { uiState.services.count { !it.isDemo } }
    val featured = remember(uiState.services) { uiState.services.filter { it.imageKey.isNotBlank() } }
    val compact = remember(uiState.services) { uiState.services.filter { it.imageKey.isBlank() } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(LightSurface),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.settings.businessName.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = OnPendienteContainer
                    )
                    Text("Servicios", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text("Catálogo y tarifas del salón", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                    onClick = { showAddDialog = true },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("services_add_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Agregar", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (realCount == 0) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Spa,
                    title = "Todavía no has registrado servicios",
                    subtitle = if (uiState.services.any { it.isDemo }) {
                        "Agrega tus servicios y tarifas reales. El elemento de ejemplo es solo de demostración."
                    } else {
                        "Crea tu catálogo de servicios para empezar a agendar citas reales."
                    },
                    actionLabel = "Agregar primer servicio",
                    onAction = { showAddDialog = true },
                    actionTestTag = "services_empty_add_button",
                    modifier = Modifier.widthIn(max = 600.dp)
                )
            }
        }

        items(featured, key = { it.id }) { service ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = LightSurface,
                border = BorderStroke(1.dp, LightOutlineVariant),
                shadowElevation = 1.dp,
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { editingService = service }
                    .testTag("service_card_${service.id}")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ServiceThumbnail(
                        imageKey = service.imageKey,
                        contentDescription = service.name,
                        size = 80.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f).padding(end = 6.dp)
                            ) {
                                Text(
                                    text = service.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (service.isDemo) DemoBadge(label = "DEMO")
                            }
                            ActiveBadge(isActive = service.isActive)
                        }
                        Text(
                            text = "${service.durationMinutes} min · ${formatRD(service.price)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { editingService = service }
                                    .padding(top = 2.dp, end = 8.dp, bottom = 2.dp)
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, tint = LightPrimary, modifier = Modifier.size(15.dp))
                                Text("Editar", style = MaterialTheme.typography.labelSmall, color = LightPrimary)
                            }
                            IconButton(
                                onClick = { pendingDeleteService = service },
                                modifier = Modifier.testTag("service_delete_button_${service.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Eliminar ${service.name}",
                                    tint = Ocupado,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        items(compact, key = { it.id }) { service ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = LightSurfaceContainerLow,
                border = BorderStroke(1.dp, LightOutlineVariant),
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { editingService = service }
                    .testTag("service_compact_${service.id}")
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(service.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            if (service.isDemo) DemoBadge(label = "DEMO")
                        }
                        Text(
                            text = "${service.durationMinutes} min · ${formatRD(service.price)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ActiveBadge(isActive = service.isActive)
                        IconButton(
                            onClick = { pendingDeleteService = service },
                            modifier = Modifier.testTag("service_delete_button_${service.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Eliminar ${service.name}",
                                tint = Ocupado,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        ServiceFormDialog(
            title = "Nuevo servicio",
            service = null,
            onDismiss = { showAddDialog = false },
            onSave = {
                showAddDialog = false
                onSaveService(it)
            }
        )
    }

    editingService?.let { current ->
        ServiceFormDialog(
            title = "Editar servicio",
            service = current,
            onDismiss = { editingService = null },
            onSave = {
                editingService = null
                onSaveService(it)
            }
        )
    }

    pendingDeleteService?.let { target ->
        val realRefCount = uiState.realAppointmentCountForService(target.id)
        AlertDialog(
            onDismissRequest = { pendingDeleteService = null },
            containerColor = LightSurface,
            title = {
                Text(
                    text = when {
                        target.isDemo && realRefCount == 0 -> "Eliminar servicio de ejemplo"
                        realRefCount > 0 -> "Desactivar servicio"
                        else -> "Eliminar servicio"
                    },
                    style = MaterialTheme.typography.headlineMedium
                )
            },
            text = {
                val msg = when {
                    target.isDemo && realRefCount == 0 ->
                        "¿Deseas eliminar \"${target.name}\" (registro de DEMOSTRACIÓN) y cualquier cita de ejemplo asociada?\n\nTus datos reales no se verán afectados."
                    realRefCount > 0 ->
                        "Este servicio está vinculado a $realRefCount cita(s) real(es). Para proteger tu historial, se marcará como Inactivo en lugar de eliminarse."
                    else ->
                        "¿Segura que deseas eliminar permanentemente \"${target.name}\"? Esta acción no se puede deshacer."
                }
                Text(msg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteService = null
                        onDeleteService(target)
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = OcupadoContainer, contentColor = OnOcupadoContainer),
                    modifier = Modifier.testTag("service_confirm_delete_button")
                ) {
                    Text(if (realRefCount > 0) "Desactivar" else "Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteService = null }) {
                    Text("Cancelar", color = LightPrimary)
                }
            }
        )
    }
}

@Composable
private fun ServiceFormDialog(
    title: String,
    service: ServiceEntity?,
    onDismiss: () -> Unit,
    onSave: (ServiceEntity) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(service?.name ?: "") }
    var duration by rememberSaveable { mutableStateOf((service?.durationMinutes ?: 60).toString()) }
    var price by rememberSaveable { mutableStateOf((service?.price ?: 1200).toString()) }
    var isActive by rememberSaveable { mutableStateOf(service?.isActive ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LightSurface,
        title = { Text(title, style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre del servicio") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("service_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = duration,
                        onValueChange = { if (it.all { ch -> ch.isDigit() }) duration = it },
                        label = { Text("Duración (min)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).testTag("service_duration_input")
                    )
                    OutlinedTextField(
                        value = price,
                        onValueChange = { if (it.all { ch -> ch.isDigit() }) price = it },
                        label = { Text("Precio (RD$)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).testTag("service_price_input")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Disponible para reservar", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = isActive,
                        onCheckedChange = { isActive = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = LightPrimary)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val entity = (service ?: ServiceEntity(name = "", durationMinutes = 60, price = 1200)).copy(
                        name = name.trim(),
                        durationMinutes = duration.toIntOrNull()?.coerceAtLeast(15) ?: 60,
                        price = price.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                        isActive = isActive
                    )
                    onSave(entity)
                },
                enabled = name.isNotBlank(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                modifier = Modifier.testTag("service_save_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = LightPrimary) }
        }
    )
}
