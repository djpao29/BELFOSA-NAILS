package com.example.util

import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

const val DEFAULT_SALON_DATE_ISO = "2026-12-22"

fun currentIsoDate(): String {
    val cal = Calendar.getInstance()
    return String.format(Locale.US, "%04d-%02d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
}

fun currentMonthYearShortEs(): String {
    val cal = Calendar.getInstance()
    val month = monthShortEs.getOrElse(cal.get(Calendar.MONTH)) { "ene" }
    return "$month ${cal.get(Calendar.YEAR)}"
}

private val monthNamesEs = listOf(
    "enero", "febrero", "marzo", "abril", "mayo", "junio",
    "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"
)

private val monthShortEs = listOf(
    "ene", "feb", "mar", "abr", "may", "jun",
    "jul", "ago", "sep", "oct", "nov", "dic"
)

private val dayNamesEs = listOf(
    "", "Domingo", "Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado"
)

private val dayShortEs = listOf(
    "", "Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb"
)

fun formatRD(amount: Int): String {
    val nf = NumberFormat.getIntegerInstance(Locale.US)
    return "RD$ ${nf.format(amount)}"
}

fun formatTime12h(hour24: Int, minute: Int): String {
    val suffix = if (hour24 < 12) "a. m." else "p. m."
    val h12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return String.format(Locale.US, "%02d:%02d %s", h12, minute, suffix)
}

fun formatTimeNumberOnly(hour24: Int, minute: Int): Pair<String, String> {
    val suffix = if (hour24 < 12) "a. m." else "p. m."
    val h12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return String.format(Locale.US, "%02d:%02d", h12, minute) to suffix
}

fun formatTime24h(hour: Int, minute: Int): String =
    String.format(Locale.US, "%02d:%02d", hour, minute)

fun formatTimeRange12h(startHour: Int, startMinute: Int, durationMinutes: Int): String {
    val startTotal = startHour * 60 + startMinute
    val endTotal = (startTotal + durationMinutes).coerceAtMost(23 * 60 + 59)
    return "${formatTime12h(startHour, startMinute)} – ${formatTime12h(endTotal / 60, endTotal % 60)}"
}

fun parseIsoDate(dateIso: String): Calendar {
    val parts = dateIso.split("-")
    val cal = Calendar.getInstance()
    if (parts.size == 3) {
        val y = parts[0].toIntOrNull() ?: 2026
        val m = (parts[1].toIntOrNull() ?: 12) - 1
        val d = parts[2].toIntOrNull() ?: 22
        cal.set(y, m, d, 0, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
    }
    return cal
}

fun Calendar.toIsoDate(): String =
    String.format(Locale.US, "%04d-%02d-%02d", get(Calendar.YEAR), get(Calendar.MONTH) + 1, get(Calendar.DAY_OF_MONTH))

fun formatLongDateEs(dateIso: String): String {
    val cal = parseIsoDate(dateIso)
    val dow = dayNamesEs[cal.get(Calendar.DAY_OF_WEEK)]
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val month = monthNamesEs[cal.get(Calendar.MONTH)]
    return "$dow, $day de $month"
}

fun formatShortDateEs(dateIso: String): String {
    val cal = parseIsoDate(dateIso)
    val dow = dayShortEs[cal.get(Calendar.DAY_OF_WEEK)]
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val month = monthShortEs[cal.get(Calendar.MONTH)]
    val year = cal.get(Calendar.YEAR)
    return "$dow $day $month $year"
}

fun formatCompactDateEs(dateIso: String): String {
    val cal = parseIsoDate(dateIso)
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val month = monthShortEs[cal.get(Calendar.MONTH)]
    return "$day $month"
}

fun formatMonthYearEs(year: Int, monthZeroIndexed: Int): String {
    val month = monthNamesEs.getOrElse(monthZeroIndexed) { "diciembre" }
        .replaceFirstChar { it.uppercaseChar() }
    return "$month $year"
}

/**
 * Returns ISO weekday matching 1=Monday .. 7=Sunday
 */
fun isoDayOfWeek(dateIso: String): Int {
    val cal = parseIsoDate(dateIso)
    val dow = cal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2 .. Sat=7
    return if (dow == Calendar.SUNDAY) 7 else dow - 1
}

fun shiftIsoDate(dateIso: String, deltaDays: Int): String {
    val cal = parseIsoDate(dateIso)
    cal.add(Calendar.DAY_OF_MONTH, deltaDays)
    return cal.toIsoDate()
}

data class WeekDayCell(
    val dateIso: String,
    val letter: String,
    val dayNumber: Int,
    val isoDayOfWeek: Int
)

fun weekDatesContaining(dateIso: String): List<WeekDayCell> {
    val letters = listOf("L", "M", "X", "J", "V", "S", "D")
    val cal = parseIsoDate(dateIso)
    val dow = isoDayOfWeek(dateIso)
    cal.add(Calendar.DAY_OF_MONTH, -(dow - 1))
    return (0 until 7).map { i ->
        val cell = WeekDayCell(
            dateIso = cal.toIsoDate(),
            letter = letters[i],
            dayNumber = cal.get(Calendar.DAY_OF_MONTH),
            isoDayOfWeek = i + 1
        )
        cal.add(Calendar.DAY_OF_MONTH, 1)
        cell
    }
}

data class MonthDayCell(
    val dateIso: String,
    val dayNumber: Int,
    val isCurrentMonth: Boolean,
    val isoDayOfWeek: Int
)

fun monthGridCells(year: Int, monthZeroIndexed: Int): List<MonthDayCell> {
    val cal = Calendar.getInstance()
    cal.set(year, monthZeroIndexed, 1, 0, 0, 0)
    cal.set(Calendar.MILLISECOND, 0)
    val firstDow = if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) 7 else cal.get(Calendar.DAY_OF_WEEK) - 1
    val leading = firstDow - 1
    cal.add(Calendar.DAY_OF_MONTH, -leading)

    val daysInMonth = Calendar.getInstance().apply {
        set(year, monthZeroIndexed, 1)
    }.getActualMaximum(Calendar.DAY_OF_MONTH)
    val totalCells = if (leading + daysInMonth > 35) 42 else 35

    return (0 until totalCells).map {
        val m = cal.get(Calendar.MONTH)
        val dow = if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) 7 else cal.get(Calendar.DAY_OF_WEEK) - 1
        val cell = MonthDayCell(
            dateIso = cal.toIsoDate(),
            dayNumber = cal.get(Calendar.DAY_OF_MONTH),
            isCurrentMonth = (m == monthZeroIndexed),
            isoDayOfWeek = dow
        )
        cal.add(Calendar.DAY_OF_MONTH, 1)
        cell
    }
}

fun formatReceiptText(
    businessName: String,
    clientName: String,
    clientPhone: String,
    serviceName: String,
    dateIso: String,
    startHour: Int,
    startMinute: Int,
    durationMinutes: Int,
    price: Int,
    statusLabel: String,
    paymentStatusLabel: String,
    paymentMethodLabel: String? = null
): String {
    val cleanBrand = businessName.trim().ifEmpty { "Salón" }
    val paymentLine = if (!paymentMethodLabel.isNullOrBlank()) {
        "$paymentStatusLabel ($paymentMethodLabel)"
    } else {
        paymentStatusLabel
    }
    return buildString {
        appendLine(cleanBrand)
        appendLine("Comprobante de cita")
        appendLine("────────────────────────")
        appendLine("Clienta: $clientName")
        if (clientPhone.isNotBlank()) appendLine("Teléfono: $clientPhone")
        appendLine("Servicio: $serviceName")
        appendLine("Fecha: ${formatShortDateEs(dateIso)}")
        appendLine("Hora: ${formatTimeRange12h(startHour, startMinute, durationMinutes)}")
        appendLine("Estado: $statusLabel")
        appendLine("Pago: $paymentLine")
        appendLine("Total: ${formatRD(price)}")
        appendLine("────────────────────────")
        append("Gracias por tu preferencia en $cleanBrand.")
    }
}

fun slugifyBusinessName(businessName: String): String {
    val slug = businessName.trim()
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
    return slug.ifBlank { "salon" }
}

