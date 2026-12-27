package com.example

import com.example.data.AppointmentEntity
import com.example.data.AppointmentStatus
import com.example.data.PaymentStatus
import com.example.data.ServiceEntity
import com.example.util.computeMonthlyRevenue
import com.example.util.computePopularServices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BelfosaStatsChartsTest {

    @Test
    fun `computeMonthlyRevenue excludes demo and cancelled and separates paid from total`() {
        val appts = listOf(
            AppointmentEntity(id = 1, clientId = 1, serviceId = 1, dateIso = "2026-10-12", startHour = 10, startMinute = 0, durationMinutes = 60, price = 1500, status = AppointmentStatus.COMPLETADA.name, paymentStatus = PaymentStatus.PAGADO.name),
            AppointmentEntity(id = 2, clientId = 1, serviceId = 2, dateIso = "2026-12-03", startHour = 11, startMinute = 0, durationMinutes = 60, price = 2000, status = AppointmentStatus.CONFIRMADA.name, paymentStatus = PaymentStatus.PENDIENTE.name),
            AppointmentEntity(id = 3, clientId = 2, serviceId = 1, dateIso = "2026-12-10", startHour = 15, startMinute = 0, durationMinutes = 60, price = 1200, status = AppointmentStatus.COMPLETADA.name, paymentStatus = PaymentStatus.PAGADO.name),
            // Must be ignored (cancelled)
            AppointmentEntity(id = 4, clientId = 2, serviceId = 1, dateIso = "2026-12-11", startHour = 9, startMinute = 0, durationMinutes = 60, price = 9999, status = AppointmentStatus.CANCELADA.name, paymentStatus = PaymentStatus.PAGADO.name),
            // Must be ignored (demo)
            AppointmentEntity(id = 5, clientId = 3, serviceId = 1, dateIso = "2026-12-12", startHour = 14, startMinute = 0, durationMinutes = 60, price = 5000, status = AppointmentStatus.COMPLETADA.name, paymentStatus = PaymentStatus.PAGADO.name, isDemo = true)
        )

        val points = computeMonthlyRevenue(appts, anchorDateIso = "2026-12-27", monthsCount = 6)
        assertEquals(6, points.size)
        assertEquals("2026-07", points.first().yearMonth)
        assertEquals("2026-12", points.last().yearMonth)

        val oct = points.first { it.yearMonth == "2026-10" }
        assertEquals(1500, oct.paidRevenue)
        assertEquals(1500, oct.projectedRevenue)
        assertEquals(1, oct.appointmentCount)

        val dec = points.first { it.yearMonth == "2026-12" }
        assertEquals(1200, dec.paidRevenue)
        assertEquals(3200, dec.projectedRevenue)
        assertEquals(2, dec.appointmentCount)
    }

    @Test
    fun `computeMonthlyRevenue shifts window forward if future real appointment exists`() {
        val appts = listOf(
            AppointmentEntity(id = 1, clientId = 1, serviceId = 1, dateIso = "2027-02-14", startHour = 10, startMinute = 0, durationMinutes = 60, price = 1800, paymentStatus = PaymentStatus.PENDIENTE.name)
        )
        val points = computeMonthlyRevenue(appts, anchorDateIso = "2026-12-27", monthsCount = 6)
        assertEquals("2027-02", points.last().yearMonth)
        assertEquals(1800, points.last().projectedRevenue)
    }

    @Test
    fun `computePopularServices ranks real active bookings and excludes demo and cancelled`() {
        val services = listOf(
            ServiceEntity(id = 1, name = "Manicura Gel", durationMinutes = 60, price = 1200),
            ServiceEntity(id = 2, name = "Acrílicas Esculpidas", durationMinutes = 90, price = 2200),
            ServiceEntity(id = 3, name = "Pedicura Spa", durationMinutes = 60, price = 1500)
        )
        val appts = listOf(
            AppointmentEntity(id = 1, clientId = 1, serviceId = 2, dateIso = "2026-12-01", startHour = 10, startMinute = 0, durationMinutes = 90, price = 2200),
            AppointmentEntity(id = 2, clientId = 2, serviceId = 1, dateIso = "2026-12-02", startHour = 10, startMinute = 0, durationMinutes = 60, price = 1200),
            AppointmentEntity(id = 3, clientId = 1, serviceId = 1, dateIso = "2026-12-03", startHour = 10, startMinute = 0, durationMinutes = 60, price = 1200),
            // Cancelled + demo should not count
            AppointmentEntity(id = 4, clientId = 1, serviceId = 3, dateIso = "2026-12-04", startHour = 10, startMinute = 0, durationMinutes = 60, price = 1500, status = AppointmentStatus.CANCELADA.name),
            AppointmentEntity(id = 5, clientId = 1, serviceId = 3, dateIso = "2026-12-05", startHour = 10, startMinute = 0, durationMinutes = 60, price = 1500, isDemo = true)
        )

        val ranking = computePopularServices(appts, services)
        assertEquals(2, ranking.size)
        assertEquals("Manicura Gel", ranking[0].name)
        assertEquals(2, ranking[0].bookingsCount)
        assertEquals(2400, ranking[0].revenue)
        assertEquals(1f, ranking[0].shareRatio, 0.001f)

        assertEquals("Acrílicas Esculpidas", ranking[1].name)
        assertEquals(1, ranking[1].bookingsCount)
        assertEquals(0.5f, ranking[1].shareRatio, 0.001f)

        assertTrue(computePopularServices(emptyList(), services).isEmpty())
    }
}
