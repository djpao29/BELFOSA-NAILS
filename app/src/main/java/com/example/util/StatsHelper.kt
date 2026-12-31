package com.example.util

import com.example.data.AppointmentEntity
import com.example.data.AppointmentStatus
import com.example.data.PaymentStatus
import com.example.data.ServiceEntity
import java.util.Calendar
import java.util.Locale

data class MonthlyRevenuePoint(
    val yearMonth: String,
    val label: String,
    val paidRevenue: Int,
    val projectedRevenue: Int,
    val appointmentCount: Int
)

data class PopularServiceStat(
    val serviceId: Long,
    val name: String,
    val bookingsCount: Int,
    val revenue: Int,
    val shareRatio: Float
)

private val monthChartLabelsEs = listOf(
    "Ene", "Feb", "Mar", "Abr", "May", "Jun",
    "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
)

private fun toYearMonth(year: Int, monthZeroIndexed: Int): String =
    String.format(Locale.US, "%04d-%02d", year, monthZeroIndexed + 1)

private fun extractYearMonth(dateIso: String): Pair<Int, Int>? {
    val parts = dateIso.split("-")
    if (parts.size < 2) return null
    val y = parts[0].toIntOrNull() ?: return null
    val m = (parts[1].toIntOrNull() ?: return null) - 1
    if (m !in 0..11) return null
    return y to m
}

/**
 * Computes trailing [monthsCount] monthly revenue totals strictly excluding demo
 * and cancelled appointments.
 */
fun computeMonthlyRevenue(
    appointments: List<AppointmentEntity>,
    anchorDateIso: String,
    monthsCount: Int = 6
): List<MonthlyRevenuePoint> {
    val validCount = monthsCount.coerceAtLeast(1)
    val realActive = appointments.filter {
        !it.isDemo && it.status != AppointmentStatus.CANCELADA.name
    }

    val anchorParts = extractYearMonth(anchorDateIso) ?: run {
        val now = Calendar.getInstance()
        now.get(Calendar.YEAR) to now.get(Calendar.MONTH)
    }

    val latestApptParts = realActive
        .mapNotNull { extractYearMonth(it.dateIso) }
        .maxByOrNull { (y, m) -> y * 12 + m }

    val (endYear, endMonth) = if (
        latestApptParts != null &&
        (latestApptParts.first * 12 + latestApptParts.second) > (anchorParts.first * 12 + anchorParts.second)
    ) {
        latestApptParts
    } else {
        anchorParts
    }

    val grouped = realActive.groupBy { appt ->
        extractYearMonth(appt.dateIso)?.let { (y, m) -> toYearMonth(y, m) }
    }

    val cal = Calendar.getInstance().apply {
        set(endYear, endMonth, 1, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.MONTH, -(validCount - 1))
    }

    return (0 until validCount).map {
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH)
        val key = toYearMonth(y, m)
        val items = grouped[key].orEmpty()
        val paid = items.filter { it.paymentStatus == PaymentStatus.PAGADO.name }.sumOf { it.price }
        val projected = items.sumOf { it.price }
        cal.add(Calendar.MONTH, 1)
        MonthlyRevenuePoint(
            yearMonth = key,
            label = monthChartLabelsEs.getOrElse(m) { "Mes" },
            paidRevenue = paid,
            projectedRevenue = projected,
            appointmentCount = items.size
        )
    }
}

/**
 * Ranks services by real non-cancelled booking count (tie-broken by revenue).
 */
fun computePopularServices(
    appointments: List<AppointmentEntity>,
    services: List<ServiceEntity>,
    limit: Int = 5
): List<PopularServiceStat> {
    val realActive = appointments.filter {
        !it.isDemo && it.status != AppointmentStatus.CANCELADA.name
    }
    if (realActive.isEmpty()) return emptyList()

    val serviceMap = services.associateBy { it.id }
    val grouped = realActive.groupBy { it.serviceId }
    val sorted = grouped.entries
        .map { (serviceId, appts) ->
            Triple(
                serviceId,
                appts.size,
                appts.sumOf { it.price }
            )
        }
        .sortedWith(compareByDescending<Triple<Long, Int, Int>> { it.second }.thenByDescending { it.third })
        .take(limit.coerceAtLeast(1))

    val maxCount = sorted.firstOrNull()?.second?.coerceAtLeast(1) ?: 1
    return sorted.map { (serviceId, count, revenue) ->
        PopularServiceStat(
            serviceId = serviceId,
            name = serviceMap[serviceId]?.name ?: "Servicio",
            bookingsCount = count,
            revenue = revenue,
            shareRatio = count.toFloat() / maxCount.toFloat()
        )
    }
}
