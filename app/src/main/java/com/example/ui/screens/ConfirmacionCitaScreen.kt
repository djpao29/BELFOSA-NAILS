package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AppointmentStatus
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.ui.components.AppointmentStatusBadge
import com.example.ui.components.DemoBadge
import com.example.ui.components.WhatsAppReminderButton
import com.example.ui.theme.Disponible
import com.example.ui.theme.DisponibleContainer
import com.example.ui.theme.LightOutlineVariant
import com.example.ui.theme.LightPrimary
import com.example.ui.theme.LightSurface
import com.example.ui.theme.LightSurfaceContainerLow
import com.example.ui.theme.OnPendienteContainer
import com.example.util.formatCompactDateEs
import com.example.util.formatRD
import com.example.util.formatReceiptText
import com.example.util.formatTime12h
import com.example.util.launchWhatsAppReminder
import com.example.viewmodel.AppointmentDetailItem

@Composable
fun ConfirmacionCitaScreen(
    businessName: String,
    item: AppointmentDetailItem?,
    onViewInAgenda: () -> Unit,
    onGoHome: () -> Unit,
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LightSurface)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .padding(top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(DisponibleContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Cita confirmada",
                    tint = Disponible,
                    modifier = Modifier.size(38.dp)
                )
            }
            Text(
                text = "¡Cita confirmada!",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "El horario quedó reservado en la agenda de $businessName.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LightSurfaceContainerLow,
            border = BorderStroke(1.dp, LightOutlineVariant),
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = businessName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = OnPendienteContainer
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Clienta", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(item?.client?.name ?: "Clienta", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (item?.appointment?.isDemo == true) {
                            DemoBadge("DEMOSTRACIÓN")
                        }
                        AppointmentStatusBadge(statusName = item?.appointment?.status ?: "CONFIRMADA")
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)

                SummaryRow("Servicio", item?.service?.name ?: "Servicio")
                if (item != null) {
                    SummaryRow(
                        "Fecha y hora",
                        "${formatCompactDateEs(item.appointment.dateIso)} · ${formatTime12h(item.appointment.startHour, item.appointment.startMinute)}"
                    )
                    SummaryRow("Total estimado", formatRD(item.appointment.price), highlight = true)
                }
            }
        }

        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (item != null) {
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
                    testTag = "confirm_whatsapp_button"
                )
                OutlinedButton(
                    onClick = {
                        val status = runCatching { AppointmentStatus.valueOf(item.appointment.status).label }
                            .getOrDefault("Confirmada")
                        val payStatus = runCatching { PaymentStatus.valueOf(item.appointment.paymentStatus).label }
                            .getOrDefault("Pendiente de cobro")
                        val method = if (item.appointment.paymentStatus == PaymentStatus.PAGADO.name) {
                            runCatching { PaymentMethod.valueOf(item.appointment.paymentMethod).label }.getOrNull()
                        } else null
                        val receipt = formatReceiptText(
                            businessName = businessName,
                            clientName = item.client?.name ?: "Clienta",
                            clientPhone = item.client?.phone.orEmpty(),
                            serviceName = item.service?.name ?: "Servicio",
                            dateIso = item.appointment.dateIso,
                            startHour = item.appointment.startHour,
                            startMinute = item.appointment.startMinute,
                            durationMinutes = item.appointment.durationMinutes,
                            price = item.appointment.price,
                            statusLabel = status,
                            paymentStatusLabel = payStatus,
                            paymentMethodLabel = method
                        )
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Comprobante — $businessName")
                            putExtra(Intent.EXTRA_TEXT, receipt)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Compartir comprobante"))
                    },
                    shape = CircleShape,
                    border = BorderStroke(1.dp, LightOutlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("confirm_share_receipt_button")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, tint = LightPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Compartir comprobante", style = MaterialTheme.typography.labelLarge, color = LightPrimary)
                }
            }
            Button(
                onClick = onViewInAgenda,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_view_agenda_button")
            ) {
                Text("Ver en la agenda", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = onGoHome,
                shape = CircleShape,
                border = BorderStroke(1.dp, LightOutlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_go_home_button")
            ) {
                Text("Volver al inicio", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = if (highlight) LightPrimary else MaterialTheme.colorScheme.onSurface
        )
    }
}
