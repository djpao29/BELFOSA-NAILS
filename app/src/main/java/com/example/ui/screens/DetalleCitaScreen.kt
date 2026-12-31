package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AppointmentEntity
import com.example.data.AppointmentStatus
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.ui.components.AppointmentStatusBadge
import com.example.ui.components.ClientAvatar
import com.example.ui.components.ContextualHeader
import com.example.ui.components.DemoBadge
import com.example.ui.components.WhatsAppReminderButton
import com.example.ui.theme.Disponible
import com.example.ui.theme.DisponibleContainer
import com.example.ui.theme.LightOutlineVariant
import com.example.ui.theme.LightPrimary
import com.example.ui.theme.LightPrimaryContainer
import com.example.ui.theme.LightSurface
import com.example.ui.theme.LightSurfaceContainerLow
import com.example.ui.theme.OcupadoContainer
import com.example.ui.theme.OnDisponibleContainer
import com.example.ui.theme.OnOcupadoContainer
import com.example.ui.theme.OnPendienteContainer
import com.example.ui.theme.PendienteContainer
import com.example.util.formatRD
import com.example.util.formatReceiptText
import com.example.util.formatShortDateEs
import com.example.util.formatTimeRange12h
import com.example.util.launchWhatsAppReminder
import com.example.viewmodel.AppointmentDetailItem

@Composable
fun DetalleCitaScreen(
    businessName: String,
    item: AppointmentDetailItem?,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onOpenClient: (Long) -> Unit,
    onUpdateStatus: (AppointmentEntity, AppointmentStatus) -> Unit,
    onRegisterPayment: (AppointmentEntity, PaymentMethod) -> Unit,
    onDeleteDemoAppointment: (AppointmentEntity, onDeleted: () -> Unit) -> Unit = { _, _ -> },
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var showPaymentDialog by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }
    var showReceiptDialog by remember { mutableStateOf(false) }
    var showDeleteDemoDialog by remember { mutableStateOf(false) }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.EFECTIVO) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LightSurface)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ContextualHeader(
            title = "Detalles de cita",
            onBack = onBack,
            trailingIcon = if (item != null) Icons.Outlined.Edit else null,
            trailingContentDescription = "Editar cita",
            trailingTestTag = "detail_edit_appt_button",
            onTrailingClick = item?.let { { onEdit(it.appointment.id) } }
        )

        if (item == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Cita no encontrada", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Column
        }

        val appt = item.appointment
        val isPaid = appt.paymentStatus == PaymentStatus.PAGADO.name
        val methodLabel = runCatching { PaymentMethod.valueOf(appt.paymentMethod).label }.getOrDefault("Efectivo")

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Demo notice banner
            if (appt.isDemo) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = PendienteContainer,
                        border = BorderStroke(1.dp, OnPendienteContainer.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .testTag("detail_demo_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Science,
                                contentDescription = null,
                                tint = OnPendienteContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Registro de demostración. No suma en ingresos reales ni bloquea horarios.",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnPendienteContainer
                            )
                        }
                    }
                }
            }

            // Client + status card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = LightSurfaceContainerLow,
                    border = BorderStroke(1.dp, LightOutlineVariant),
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { item.client?.id?.let(onOpenClient) }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            ClientAvatar(
                                name = item.client?.name ?: "Clienta",
                                avatarUrl = item.client?.avatarUrl ?: "",
                                size = 50.dp
                            )
                            Column {
                                Text(item.client?.name ?: "Clienta", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                                Text(item.client?.phone.orEmpty().ifBlank { if (appt.isDemo) "Sin teléfono · Ejemplo" else "Sin teléfono" }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (appt.isDemo) {
                                DemoBadge("DEMO")
                            }
                            AppointmentStatusBadge(statusName = appt.status)
                        }
                    }
                }
            }

            // Service summary card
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
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Servicio reservado", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(item.service?.name ?: "Servicio", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Text(formatRD(appt.price), style = MaterialTheme.typography.headlineMedium, color = LightPrimary)
                        }

                        HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            DetailGridItem("Fecha", formatShortDateEs(appt.dateIso), modifier = Modifier.weight(1f))
                            DetailGridItem("Hora", formatTimeRange12h(appt.startHour, appt.startMinute, appt.durationMinutes), modifier = Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            DetailGridItem("Duración", "${appt.durationMinutes} minutos", modifier = Modifier.weight(1f))
                            DetailGridItem(
                                label = "Pago",
                                value = if (isPaid) "Pagado ($methodLabel)" else "Pendiente de cobro",
                                valueColor = if (isPaid) Disponible else OnPendienteContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Observations
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = LightSurface,
                    border = BorderStroke(1.dp, LightOutlineVariant),
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Observaciones", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            text = appt.notes.ifBlank { "Sin observaciones adicionales registradas para esta cita." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Action buttons
            item {
                Column(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showPaymentDialog = true },
                        enabled = !isPaid,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("detail_register_payment_button")
                    ) {
                        Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (isPaid) "Pago registrado" else "Registrar pago",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    WhatsAppReminderButton(
                        onClick = {
                            launchWhatsAppReminder(
                                context = context,
                                businessName = businessName,
                                item = item,
                                onFeedback = onShowMessage
                            )
                        },
                        label = "Enviar recordatorio por WhatsApp",
                        testTag = "detail_whatsapp_button"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onUpdateStatus(appt, AppointmentStatus.COMPLETADA) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DisponibleContainer,
                                contentColor = OnDisponibleContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_complete_button")
                        ) {
                            Icon(Icons.Outlined.TaskAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Completar", style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = { onUpdateStatus(appt, AppointmentStatus.CONFIRMADA) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LightPrimaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_confirm_button")
                        ) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Confirmar", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onEdit(appt.id) },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, LightOutlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_edit_button")
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Editar cita", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Button(
                            onClick = { showCancelDialog = true },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OcupadoContainer,
                                contentColor = OnOcupadoContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_cancel_button")
                        ) {
                            Icon(Icons.Outlined.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Cancelar", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    OutlinedButton(
                        onClick = { showReceiptDialog = true },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, LightOutlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("detail_receipt_button")
                    ) {
                        Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = LightPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Ver comprobante", style = MaterialTheme.typography.labelLarge, color = LightPrimary)
                    }

                    if (appt.isDemo) {
                        Button(
                            onClick = { showDeleteDemoDialog = true },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OcupadoContainer,
                                contentColor = OnOcupadoContainer
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("detail_delete_demo_button")
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Eliminar cita de ejemplo", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }

    if (showPaymentDialog && item != null) {
        AlertDialog(
            onDismissRequest = { showPaymentDialog = false },
            containerColor = LightSurface,
            title = { Text("Registrar pago", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Monto total: ${formatRD(item.appointment.price)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = LightPrimary
                    )
                    PaymentMethod.entries.forEach { method ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedMethod = method }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedMethod == method,
                                onClick = { selectedMethod = method },
                                colors = RadioButtonDefaults.colors(selectedColor = LightPrimary)
                            )
                            Text(method.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPaymentDialog = false
                        onRegisterPayment(item.appointment, selectedMethod)
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = LightPrimary)
                ) {
                    Text("Confirmar cobro")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPaymentDialog = false }) { Text("Cancelar", color = LightPrimary) }
            }
        )
    }

    if (showCancelDialog && item != null) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            containerColor = LightSurface,
            title = { Text("Cancelar cita", style = MaterialTheme.typography.headlineMedium) },
            text = { Text("¿Segura que deseas cancelar la cita de ${item.client?.name ?: "esta clienta"}?", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(
                    onClick = {
                        showCancelDialog = false
                        onUpdateStatus(item.appointment, AppointmentStatus.CANCELADA)
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = OcupadoContainer, contentColor = OnOcupadoContainer)
                ) {
                    Text("Sí, cancelar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) { Text("Mantener", color = LightPrimary) }
            }
        )
    }

    if (showReceiptDialog && item != null) {
        val statusLabel = runCatching { AppointmentStatus.valueOf(item.appointment.status).label }
            .getOrDefault("Confirmada")
        val payStatusLabel = runCatching { PaymentStatus.valueOf(item.appointment.paymentStatus).label }
            .getOrDefault("Pendiente de cobro")
        val payMethod = if (item.appointment.paymentStatus == PaymentStatus.PAGADO.name) {
            runCatching { PaymentMethod.valueOf(item.appointment.paymentMethod).label }.getOrNull()
        } else null
        val receiptText = formatReceiptText(
            businessName = businessName,
            clientName = item.client?.name ?: "Clienta",
            clientPhone = item.client?.phone.orEmpty(),
            serviceName = item.service?.name ?: "Servicio",
            dateIso = item.appointment.dateIso,
            startHour = item.appointment.startHour,
            startMinute = item.appointment.startMinute,
            durationMinutes = item.appointment.durationMinutes,
            price = item.appointment.price,
            statusLabel = statusLabel,
            paymentStatusLabel = payStatusLabel,
            paymentMethodLabel = payMethod
        )
        AlertDialog(
            onDismissRequest = { showReceiptDialog = false },
            containerColor = LightSurface,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(businessName, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text("Comprobante de cita", style = MaterialTheme.typography.labelSmall, color = OnPendienteContainer)
                }
            },
            text = {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = LightSurfaceContainerLow,
                    border = BorderStroke(1.dp, LightOutlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = receiptText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Comprobante — $businessName")
                            putExtra(Intent.EXTRA_TEXT, receiptText)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Compartir comprobante"))
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                    modifier = Modifier.testTag("detail_share_receipt_button")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Compartir")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReceiptDialog = false }) {
                    Text("Cerrar", color = LightPrimary)
                }
            }
        )
    }

    if (showDeleteDemoDialog && item != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDemoDialog = false },
            containerColor = LightSurface,
            title = { Text("Eliminar cita de ejemplo", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Text(
                    text = "¿Deseas eliminar esta cita de demostración? Tus citas, clientas y pagos reales no se verán afectados.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDemoDialog = false
                        onDeleteDemoAppointment(item.appointment) {
                            onBack()
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OcupadoContainer,
                        contentColor = OnOcupadoContainer
                    ),
                    modifier = Modifier.testTag("detail_confirm_delete_demo_button")
                ) {
                    Text("Eliminar ejemplo")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDemoDialog = false }) {
                    Text("Cancelar", color = LightPrimary)
                }
            }
        )
    }
}

@Composable
private fun DetailGridItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = valueColor)
    }
}
