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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AppointmentStatus
import com.example.data.ClientEntity
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.ui.components.ClientAvatar
import com.example.ui.components.ContextualHeader
import com.example.ui.components.DemoBadge
import com.example.ui.components.EmptyStateCard
import androidx.compose.ui.platform.LocalContext
import com.example.ui.components.StatusPill
import com.example.ui.components.WhatsAppReminderIconButton
import com.example.ui.theme.Disponible
import com.example.ui.theme.FueraHorario
import com.example.ui.theme.LightOutlineVariant
import com.example.ui.theme.LightPrimary
import com.example.ui.theme.LightPrimaryContainer
import com.example.ui.theme.LightSecondaryContainer
import com.example.ui.theme.LightSurface
import com.example.ui.theme.LightSurfaceContainerLow
import com.example.ui.theme.Ocupado
import com.example.ui.theme.OnFueraHorario
import com.example.ui.theme.OnPendienteContainer
import com.example.util.formatRD
import com.example.util.formatShortDateEs
import com.example.util.formatTime12h
import com.example.util.launchWhatsAppReminder
import com.example.viewmodel.ClientWithStats

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetalleClientaScreen(
    clientInfo: ClientWithStats?,
    onBack: () -> Unit,
    onUpdateClient: (ClientEntity) -> Unit,
    onDeleteOrArchiveClient: (ClientEntity, onDeletedPermanently: () -> Unit) -> Unit,
    onRestoreClient: (ClientEntity) -> Unit,
    onOpenAppointment: (Long) -> Unit,
    onBookNewAppointment: (Long) -> Unit,
    businessName: String = "BELFOSA NAILS",
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteOrArchiveDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LightSurface)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ContextualHeader(
            title = "Perfil de clienta",
            onBack = onBack,
            trailingIcon = if (clientInfo != null) Icons.Outlined.Edit else null,
            trailingContentDescription = "Editar clienta",
            trailingTestTag = "client_detail_edit_button",
            onTrailingClick = clientInfo?.let { { showEditDialog = true } }
        )

        if (clientInfo == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Clienta no encontrada", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Column
        }

        val client = clientInfo.client
        val apptCount = clientInfo.history.count { !it.appointment.isDemo }
        val paidCount = clientInfo.history.count {
            !it.appointment.isDemo && it.appointment.paymentStatus == PaymentStatus.PAGADO.name
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Personal info header card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = LightSurfaceContainerLow,
                    border = BorderStroke(1.dp, LightOutlineVariant),
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ClientAvatar(
                            name = client.name,
                            avatarUrl = client.avatarUrl,
                            size = 64.dp,
                            borderWidth = 2.dp
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = client.name,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (client.isDemo) {
                                    DemoBadge("DEMO")
                                }
                                if (client.isArchived) {
                                    StatusPill(
                                        text = "Archivada",
                                        backgroundColor = FueraHorario,
                                        contentColor = OnFueraHorario
                                    )
                                }
                            }
                            Text(
                                text = client.phone.ifBlank { "Sin teléfono registrado" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = when {
                                    client.isDemo -> "Registro de demostración · No cuenta en estadísticas"
                                    client.isArchived -> "Registro archivado · Historial conservado"
                                    else -> "Clienta frecuente · Desde ${client.memberSince}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    client.isDemo -> OnPendienteContainer
                                    client.isArchived -> OnFueraHorario
                                    else -> OnPendienteContainer
                                }
                            )
                        }
                    }
                }
            }

            // Metrics
            item {
                Row(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = LightSurface,
                        border = BorderStroke(1.dp, LightOutlineVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Total gastado", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatRD(clientInfo.totalSpent), style = MaterialTheme.typography.headlineMedium, color = LightPrimary)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = LightSurface,
                        border = BorderStroke(1.dp, LightOutlineVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Citas realizadas", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${clientInfo.totalVisits} visitas", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }

            // Notes if present
            if (client.notes.isNotBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = LightSurface,
                        border = BorderStroke(1.dp, LightOutlineVariant),
                        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Observaciones y preferencias", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(client.notes, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Frequent services chips
            if (clientInfo.frequentServices.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Servicios realizados", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            clientInfo.frequentServices.forEachIndexed { idx, sName ->
                                val bg = when (idx % 3) {
                                    0 -> LightPrimaryContainer
                                    1 -> LightSecondaryContainer
                                    else -> LightSurfaceContainerLow
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = bg,
                                    border = if (idx % 3 == 2) BorderStroke(1.dp, LightOutlineVariant) else null
                                ) {
                                    Text(
                                        text = sName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // History
            item {
                Text(
                    text = "Historial de citas y pagos",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()
                )
            }

            if (clientInfo.history.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.History,
                        title = "Sin historial aún",
                        subtitle = "Agenda la primera visita de ${client.name}.",
                        modifier = Modifier.widthIn(max = 600.dp)
                    )
                }
            } else {
                items(clientInfo.history, key = { it.appointment.id }) { item ->
                    val status = runCatching { AppointmentStatus.valueOf(item.appointment.status) }
                        .getOrDefault(AppointmentStatus.CONFIRMADA)
                    val isPaid = item.appointment.paymentStatus == PaymentStatus.PAGADO.name
                    val methodLabel = runCatching { PaymentMethod.valueOf(item.appointment.paymentMethod).label }
                        .getOrDefault("Efectivo")
                    val statusColor = when (status) {
                        AppointmentStatus.COMPLETADA, AppointmentStatus.CONFIRMADA -> Disponible
                        AppointmentStatus.PENDIENTE -> OnPendienteContainer
                        AppointmentStatus.CANCELADA -> Ocupado
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = LightSurface,
                        border = BorderStroke(1.dp, LightOutlineVariant),
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenAppointment(item.appointment.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(item.service?.name ?: "Servicio", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                    if (item.appointment.isDemo) {
                                        DemoBadge("DEMO")
                                    }
                                }
                                Text(
                                    text = "${formatShortDateEs(item.appointment.dateIso)} · ${formatTime12h(item.appointment.startHour, item.appointment.startMinute)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (isPaid) "Pagado · $methodLabel" else "Pendiente de cobro",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isPaid) Disponible else OnPendienteContainer
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(formatRD(item.appointment.price), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                                    Text(status.label, style = MaterialTheme.typography.labelSmall, color = statusColor)
                                }
                                WhatsAppReminderIconButton(
                                    onClick = {
                                        launchWhatsAppReminder(
                                            context = context,
                                            businessName = businessName,
                                            item = item,
                                            onFeedback = onShowMessage
                                        )
                                    },
                                    testTag = "client_history_whatsapp_${item.appointment.id}"
                                )
                            }
                        }
                    }
                }
            }

            // Manage client action (Archive / Delete)
            if (!client.isArchived) {
                item {
                    OutlinedButton(
                        onClick = { showDeleteOrArchiveDialog = true },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, if (apptCount > 0) LightOutlineVariant else Ocupado),
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("client_detail_delete_or_archive_button")
                    ) {
                        Icon(
                            imageVector = if (apptCount > 0) Icons.Outlined.Archive else Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = if (apptCount > 0) OnPendienteContainer else Ocupado,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (apptCount > 0) "Archivar clienta" else "Eliminar clienta",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (apptCount > 0) OnPendienteContainer else Ocupado
                        )
                    }
                }
            }
        }

        // Sticky bottom CTA
        Surface(color = LightSurface, modifier = Modifier.fillMaxWidth()) {
            Column {
                HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (client.isArchived) {
                        Button(
                            onClick = { onRestoreClient(client) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("client_detail_restore_button")
                        ) {
                            Icon(Icons.Outlined.Unarchive, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Reactivar clienta", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Button(
                            onClick = { onBookNewAppointment(client.id) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("client_detail_book_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Reservar nueva cita", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog && clientInfo != null) {
        val c = clientInfo.client
        ClientFormDialog(
            title = "Editar clienta",
            initialName = c.name,
            initialPhone = c.phone,
            initialNotes = c.notes,
            onDismiss = { showEditDialog = false },
            onSave = { name, phone, notes ->
                showEditDialog = false
                onUpdateClient(c.copy(name = name.trim(), phone = phone.trim(), notes = notes.trim()))
            }
        )
    }

    if (showDeleteOrArchiveDialog && clientInfo != null) {
        val dialogApptCount = clientInfo.history.count { !it.appointment.isDemo }
        val dialogPaidCount = clientInfo.history.count {
            !it.appointment.isDemo && it.appointment.paymentStatus == PaymentStatus.PAGADO.name
        }
        DeleteOrArchiveClientDialog(
            client = clientInfo.client,
            appointmentCount = dialogApptCount,
            paidCount = dialogPaidCount,
            onDismiss = { showDeleteOrArchiveDialog = false },
            onConfirm = {
                showDeleteOrArchiveDialog = false
                onDeleteOrArchiveClient(clientInfo.client) {
                    onBack()
                }
            }
        )
    }
}
