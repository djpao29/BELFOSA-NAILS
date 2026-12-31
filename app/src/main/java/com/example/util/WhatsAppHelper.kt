package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.AppointmentStatus
import com.example.viewmodel.AppointmentDetailItem
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Normalizes a client phone number for WhatsApp `https://wa.me/<digits>` links.
 *
 * - Strips non-digit characters and leading `00` international prefix.
 * - Prepends NANP/Dominican Republic country code `1` for 10-digit numbers (e.g., 809/829/849).
 * - Returns `null` when the input has fewer than 7 digits.
 */
fun normalizeWhatsAppPhone(rawPhone: String): String? {
    var digits = rawPhone.filter { it.isDigit() }
    if (digits.startsWith("00")) {
        digits = digits.drop(2)
    }
    if (digits.length < 7) return null
    if (digits.length == 10) {
        digits = "1$digits"
    }
    return digits
}

/**
 * Builds a Spanish WhatsApp reminder message with all details of the reserved service.
 */
fun buildWhatsAppReminderMessage(
    businessName: String,
    clientName: String,
    serviceName: String,
    dateIso: String,
    startHour: Int,
    startMinute: Int,
    durationMinutes: Int,
    price: Int,
    statusLabel: String,
    notes: String = ""
): String {
    val cleanBrand = businessName.trim().ifEmpty { "BELFOSA NAILS" }
    val cleanClient = clientName.trim().ifEmpty { "clienta" }
    val cleanService = serviceName.trim().ifEmpty { "Servicio reservado" }
    val cleanNotes = notes.trim()
    return buildString {
        appendLine("Hola $cleanClient ✨")
        appendLine()
        appendLine("Te recordamos tu cita en *$cleanBrand*:")
        appendLine()
        appendLine("• *Servicio:* $cleanService")
        appendLine("• *Fecha:* ${formatLongDateEs(dateIso)}")
        appendLine("• *Hora:* ${formatTimeRange12h(startHour, startMinute, durationMinutes)}")
        appendLine("• *Duración:* $durationMinutes min")
        appendLine("• *Estado:* $statusLabel")
        appendLine("• *Total:* ${formatRD(price)}")
        if (cleanNotes.isNotEmpty()) {
            appendLine("• *Notas:* $cleanNotes")
        }
        appendLine()
        append("Por favor avísanos si necesitas confirmar o reprogramar. ¡Te esperamos!")
    }
}

/**
 * Builds the `https://wa.me/...` URL using RFC 3986 `%20` space encoding.
 * Returns `null` when [rawPhone] is not a valid phone number.
 */
fun buildWhatsAppReminderUrl(rawPhone: String, message: String): String? {
    val normalized = normalizeWhatsAppPhone(rawPhone) ?: return null
    val encoded = URLEncoder.encode(message, StandardCharsets.UTF_8.name())
        .replace("+", "%20")
    return "https://wa.me/$normalized?text=$encoded"
}

/**
 * Launches WhatsApp (or WhatsApp Web fallback) with a pre-filled reminder for [item].
 */
fun launchWhatsAppReminder(
    context: Context,
    businessName: String,
    item: AppointmentDetailItem,
    onFeedback: (String) -> Unit
): Boolean {
    val phone = item.client?.phone.orEmpty()
    val statusLabel = runCatching { AppointmentStatus.valueOf(item.appointment.status).label }
        .getOrDefault("Confirmada")
    val message = buildWhatsAppReminderMessage(
        businessName = businessName,
        clientName = item.client?.name.orEmpty(),
        serviceName = item.service?.name.orEmpty(),
        dateIso = item.appointment.dateIso,
        startHour = item.appointment.startHour,
        startMinute = item.appointment.startMinute,
        durationMinutes = item.appointment.durationMinutes,
        price = item.appointment.price,
        statusLabel = statusLabel,
        notes = item.appointment.notes
    )
    val url = buildWhatsAppReminderUrl(phone, message)
    if (url == null) {
        onFeedback("Agrega un número de teléfono válido a la clienta para enviar el recordatorio por WhatsApp.")
        return false
    }
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        onFeedback("No se encontró WhatsApp ni un navegador para abrir el recordatorio.")
        false
    }
}
