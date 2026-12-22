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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ClientEntity
import com.example.ui.components.ClientAvatar
import com.example.ui.components.DemoBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.FueraHorario
import com.example.ui.theme.LightOutlineVariant
import com.example.ui.theme.LightPrimary
import com.example.ui.theme.LightPrimaryContainer
import com.example.ui.theme.LightSurface
import com.example.ui.theme.LightSurfaceContainerLow
import com.example.ui.theme.Ocupado
import com.example.ui.theme.OcupadoContainer
import com.example.ui.theme.OnFueraHorario
import com.example.ui.theme.OnOcupadoContainer
import com.example.ui.theme.OnPendienteContainer
import com.example.ui.theme.PendienteContainer
import com.example.viewmodel.ClientWithStats
import com.example.viewmodel.SalonUiState

@Composable
fun ClientasScreen(
    uiState: SalonUiState,
    onOpenClient: (Long) -> Unit,
    onAddClient: (name: String, phone: String, notes: String) -> Unit,
    onUpdateClient: (ClientEntity) -> Unit,
    onDeleteOrArchiveClient: (ClientEntity) -> Unit,
    onRestoreClient: (ClientEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by rememberSaveable { mutableStateOf("") }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingClient by remember { mutableStateOf<ClientEntity?>(null) }
    var pendingDeleteClient by remember { mutableStateOf<ClientEntity?>(null) }

    val allStats = remember(uiState.clients, uiState.appointments, uiState.services) {
        uiState.clientsWithStats(includeArchived = true)
    }
    val activeStats = remember(allStats) { allStats.filter { !it.client.isArchived } }
    val archivedStats = remember(allStats) { allStats.filter { it.client.isArchived } }

    val currentList = if (showArchived) archivedStats else activeStats

    val filtered = remember(currentList, query) {
        val q = query.trim().lowercase()
        val qDigits = q.filter { it.isDigit() }
        if (q.isEmpty()) currentList
        else currentList.filter { item ->
            val nameMatch = item.client.name.lowercase().contains(q)
            val phoneMatch = item.client.phone.lowercase().contains(q) ||
                (qDigits.isNotEmpty() && item.client.phone.filter { it.isDigit() }.contains(qDigits))
            nameMatch || phoneMatch
        }
    }

    Box(modifier = modifier.fillMaxSize().background(LightSurface)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Column(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = uiState.settings.businessName.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = OnPendienteContainer
                    )
                    Text(
                        text = "Clientas",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val realActiveCount = activeStats.count { !it.client.isDemo }
                    val demoCount = allStats.count { it.client.isDemo }
                    Text(
                        text = "$realActiveCount activa${if (realActiveCount == 1) "" else "s"}" +
                            (if (archivedStats.isNotEmpty()) " · ${archivedStats.size} archivada${if (archivedStats.size == 1) "" else "s"}" else "") +
                            (if (demoCount > 0) " · $demoCount de demostración" else ""),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.size(2.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar por nombre o teléfono...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Buscar clienta",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = LightSurfaceContainerLow,
                        unfocusedContainerColor = LightSurfaceContainerLow,
                        focusedBorderColor = LightPrimary,
                        unfocusedBorderColor = LightOutlineVariant
                    ),
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .testTag("clients_search_input")
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !showArchived,
                        onClick = { showArchived = false },
                        label = { Text("Activas (${activeStats.size})") },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LightPrimaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("clients_tab_active")
                    )
                    FilterChip(
                        selected = showArchived,
                        onClick = { showArchived = true },
                        label = { Text("Archivadas (${archivedStats.size})") },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PendienteContainer,
                            selectedLabelColor = OnPendienteContainer
                        ),
                        modifier = Modifier.testTag("clients_tab_archived")
                    )
                }
            }

            val hasOnlyDemoActive = !showArchived && query.isBlank() && activeStats.none { !it.client.isDemo }
            if (hasOnlyDemoActive) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Group,
                        title = "Todavía no tienes clientas registradas",
                        subtitle = if (activeStats.any { it.client.isDemo }) {
                            "Agrega tu primera clienta real para comenzar. El ejemplo inferior es solo de demostración."
                        } else {
                            "Registra tu primera clienta para guardar su contacto, preferencias e historial."
                        },
                        actionLabel = "Registrar primera clienta",
                        onAction = { showAddDialog = true },
                        actionTestTag = "clients_empty_add_button",
                        modifier = Modifier.widthIn(max = 600.dp)
                    )
                }
            }

            if (filtered.isEmpty() && !hasOnlyDemoActive) {
                item {
                    EmptyStateCard(
                        icon = if (showArchived) Icons.Outlined.Archive else Icons.Outlined.Group,
                        title = if (showArchived && query.isBlank()) "Sin clientas archivadas" else "Sin coincidencias",
                        subtitle = if (showArchived && query.isBlank()) {
                            "Las clientas con historial que archives aparecerán aquí sin perder sus citas ni pagos."
                        } else {
                            "No encontramos clientas con ese criterio de búsqueda."
                        },
                        modifier = Modifier.widthIn(max = 600.dp)
                    )
                }
            } else {
                items(filtered, key = { it.client.id }) { info ->
                    val historyCount = info.history.count { !it.appointment.isDemo }
                    ClientListCard(
                        info = info,
                        historyCount = historyCount,
                        onClick = { onOpenClient(info.client.id) },
                        onEdit = { editingClient = info.client },
                        onDeleteOrArchive = { pendingDeleteClient = info.client },
                        onRestore = { onRestoreClient(info.client) },
                        modifier = Modifier.widthIn(max = 600.dp)
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = LightPrimary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = CircleShape,
            icon = { Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(20.dp)) },
            text = { Text("Nueva clienta", style = MaterialTheme.typography.labelLarge) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("clients_fab_add")
        )
    }

    if (showAddDialog) {
        ClientFormDialog(
            title = "Nueva clienta",
            initialName = "",
            initialPhone = "",
            initialNotes = "",
            onDismiss = { showAddDialog = false },
            onSave = { name, phone, notes ->
                showAddDialog = false
                onAddClient(name, phone, notes)
            }
        )
    }

    editingClient?.let { current ->
        ClientFormDialog(
            title = "Editar clienta",
            initialName = current.name,
            initialPhone = current.phone,
            initialNotes = current.notes,
            onDismiss = { editingClient = null },
            onSave = { name, phone, notes ->
                editingClient = null
                onUpdateClient(
                    current.copy(
                        name = name.trim(),
                        phone = phone.trim(),
                        notes = notes.trim()
                    )
                )
            }
        )
    }

    pendingDeleteClient?.let { target ->
        val realApptCount = uiState.realAppointmentCountForClient(target.id)
        val paidCount = uiState.paidAppointmentCountForClient(target.id)
        DeleteOrArchiveClientDialog(
            client = target,
            appointmentCount = realApptCount,
            paidCount = paidCount,
            onDismiss = { pendingDeleteClient = null },
            onConfirm = {
                pendingDeleteClient = null
                onDeleteOrArchiveClient(target)
            }
        )
    }
}

@Composable
private fun ClientListCard(
    info: ClientWithStats,
    historyCount: Int,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDeleteOrArchive: () -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isArchived = info.client.isArchived
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isArchived) LightSurfaceContainerLow else LightSurface,
        border = BorderStroke(1.dp, LightOutlineVariant),
        shadowElevation = if (isArchived) 0.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("client_card_${info.client.id}")
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    ClientAvatar(
                        name = info.client.name,
                        avatarUrl = info.client.avatarUrl,
                        size = 48.dp
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = info.client.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (info.client.isDemo) {
                                DemoBadge(label = "DEMO")
                            }
                            if (isArchived) {
                                StatusPill(
                                    text = "Archivada",
                                    backgroundColor = FueraHorario,
                                    contentColor = OnFueraHorario
                                )
                            }
                        }
                        Text(
                            text = if (info.client.isDemo) {
                                info.client.phone.ifBlank { "Registro de demostración" }
                            } else {
                                info.client.phone.ifBlank { "Sin teléfono" }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (info.client.isDemo) {
                                "Ejemplo visual · No afecta estadísticas"
                            } else {
                                "Última visita: ${info.lastVisitLabel} · $historyCount cita${if (historyCount == 1) "" else "s"}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("client_edit_button_${info.client.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Editar ${info.client.name}",
                            tint = LightPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (isArchived) {
                        IconButton(
                            onClick = onRestore,
                            modifier = Modifier.testTag("client_restore_button_${info.client.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Unarchive,
                                contentDescription = "Reactivar ${info.client.name}",
                                tint = LightPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onDeleteOrArchive,
                            modifier = Modifier.testTag("client_delete_button_${info.client.id}")
                        ) {
                            Icon(
                                imageVector = if (historyCount > 0) Icons.Outlined.Archive else Icons.Outlined.DeleteOutline,
                                contentDescription = if (historyCount > 0) {
                                    "Archivar ${info.client.name}"
                                } else {
                                    "Eliminar ${info.client.name}"
                                },
                                tint = if (historyCount > 0) OnPendienteContainer else Ocupado,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
            if (info.client.notes.isNotBlank()) {
                Text(
                    text = info.client.notes,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp, start = 60.dp, end = 8.dp)
                )
            }
        }
    }
}

@Composable
fun DeleteOrArchiveClientDialog(
    client: ClientEntity,
    appointmentCount: Int,
    paidCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val hasHistory = appointmentCount > 0
    val isDemoDelete = client.isDemo && !hasHistory
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LightSurface,
        title = {
            Text(
                text = when {
                    isDemoDelete -> "Eliminar clienta de ejemplo"
                    hasHistory -> "Archivar clienta"
                    else -> "Eliminar clienta"
                },
                style = MaterialTheme.typography.headlineMedium
            )
        },
        text = {
            val message = when {
                isDemoDelete ->
                    "¿Deseas eliminar \"${client.name}\" (registro de DEMOSTRACIÓN) y cualquier cita de ejemplo asociada?\n\nTus clientas, citas y pagos reales permanecerán intactos."
                hasHistory -> {
                    val paymentInfo = if (paidCount > 0) " y $paidCount pago${if (paidCount == 1) "" else "s"}" else ""
                    "${client.name} tiene $appointmentCount cita${if (appointmentCount == 1) "" else "s"}$paymentInfo en su historial.\n\n" +
                        "Para proteger sus registros históricos y mantener la integridad de tus reportes, no se eliminará permanentemente. " +
                        "Se moverá a Archivadas y podrás consultar su historial o reactivarla cuando quieras."
                }
                else ->
                    "¿Segura que deseas eliminar permanentemente a ${client.name}?\n\nEsta clienta no tiene citas ni pagos asociados y esta acción no se puede deshacer."
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (hasHistory) PendienteContainer else OcupadoContainer,
                    contentColor = if (hasHistory) OnPendienteContainer else OnOcupadoContainer
                ),
                modifier = Modifier.testTag("client_confirm_delete_or_archive_button")
            ) {
                Text(
                    when {
                        isDemoDelete -> "Eliminar ejemplo"
                        hasHistory -> "Archivar clienta"
                        else -> "Eliminar"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = LightPrimary)
            }
        }
    )
}
