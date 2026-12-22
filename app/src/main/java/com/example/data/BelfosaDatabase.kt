package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Database(
    entities = [
        ClientEntity::class,
        ServiceEntity::class,
        AppointmentEntity::class,
        TimeBlockEntity::class,
        SalonSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class BelfosaDatabase : RoomDatabase() {
    abstract fun dao(): BelfosaDao

    companion object {
        private val instances = mutableMapOf<String, BelfosaDatabase>()

        private fun sanitizeDbKey(accountKey: String): String {
            val cleaned = accountKey.replace(Regex("[^a-zA-Z0-9_-]"), "").take(48)
            return cleaned.ifBlank { "default" }
        }

        fun getInstance(context: Context, accountKey: String = "default"): BelfosaDatabase {
            val safeKey = sanitizeDbKey(accountKey)
            val dbName = if (safeKey == "default") "belfosa_nails.db" else "belfosa_nails_$safeKey.db"
            return synchronized(this) {
                instances[dbName] ?: Room.databaseBuilder(
                    context.applicationContext,
                    BelfosaDatabase::class.java,
                    dbName
                ).build().also { instances[dbName] = it }
            }
        }
    }
}

object SeedData {
    suspend fun seedIfEmpty(dao: BelfosaDao) = withContext(Dispatchers.IO) {
        if (dao.countServices() > 0) return@withContext

        dao.upsertSettings(SalonSettingsEntity())

        // Clients matching Stitch HTML designs (with original avatar URLs + safe fallback initials)
        val camilaId = dao.insertClient(
            ClientEntity(
                name = "Camila Mendoza",
                phone = "809-555-0142",
                notes = "Clienta frecuente. Prefiere acabado brillante en tono rosa empolvado suave con refuerzo en base rubber.",
                memberSince = "feb 2025",
                avatarUrl = "https://lh3.googleusercontent.com/aida/ALJJyrC-3rRXVWYY50Vl5NUt5M3FcyTmGSY5gsoCTKrUBbG_q6dlYXuKcQ86GIgW2HEWceTfq2d0aYK4nAVkQOjFDsBL4Ydj4S6W_-zSXFlMnjVPOabwJDe7lA9nUuNMsnaKnAbmk2NfCpmYij9ZXBsiRlLbySGRA-3QMrl3hbYz8CYD1KKWfNqCcsbgxdrkDqtUAAI2vBah_iBME-G9NuEilu-cfisY87j99XLth58T7_H3J7xs_uO2oA",
                baseVisitsCount = 8,
                baseTotalSpent = 13500
            )
        )
        val sofiaId = dao.insertClient(
            ClientEntity(
                name = "Sofía Ramírez",
                phone = "809-555-0198",
                notes = "Le gustan los diseños minimalistas con detalles dorados y forma almendra.",
                memberSince = "abr 2025",
                avatarUrl = "https://lh3.googleusercontent.com/aida/ALJJyrBMWwU9sxqF-e1ehcMl_u9bKqiUv3-ZROgZ2vkyZMD5QcSe5kbIYU5wHM9heGvCTONl74qoO1Fd0b47difZ_I4uoCIf6Yo2TU7pR7MZsfV5SNWXCMufpvfnijDPJFKTpnsfutKAKrVOlp7RYJ1qAnALuyrwf6B0H__dc4zKFo4tAqS6-38FDtHOTjKUo3XjFyca9lQfMhURJynS_F5k0-nNumzMn6AHLgjhAFnBFANGCy4ouu-_",
                baseVisitsCount = 6,
                baseTotalSpent = 11400
            )
        )
        val valentinaId = dao.insertClient(
            ClientEntity(
                name = "Valentina Gómez",
                phone = "829-555-0214",
                notes = "Piel sensible en cutículas, usar exfoliante suave durante pedicura spa.",
                memberSince = "jul 2025",
                avatarUrl = "https://lh3.googleusercontent.com/aida/ALJJyrC2a9Yk3xOpFEGlhSAn5lvEUvXvUDcUeMhVqjoduQcvg287_KANPQElexuJZ5rSRNMLk8_YZPZuUC9DfeqL8txIF1sTcuJuRSwF-7ahMLjw-GMZNgaa2OAh6UqWf1XLzQ3u7hEFAzL5vJOS1KCkYHz6bbjKGhC-DBTHEREHoEsqzIipbZMFNTlNmw8FdeUNq1QGHgIYb0x6CqgtseScSCdpClxZwYOgbcrLrzBQw3SIOwrYL6zZWd1pKoY",
                baseVisitsCount = 3,
                baseTotalSpent = 4200
            )
        )
        val isabellaId = dao.insertClient(
            ClientEntity(
                name = "Isabella Torres",
                phone = "849-555-0307",
                notes = "Fiel al sistema polygel natural con mantenimiento cada 3 semanas.",
                memberSince = "ene 2025",
                avatarUrl = "https://lh3.googleusercontent.com/aida/ALJJyrB0Jdvn7djH2wI8KM96gm5LMYn1OTLb1OgqIWSHA937BYL8_n_W0jIdB_rVIIstN9pm9J4bvecoTxDpwDpCNMWabqWWFewNTZwIwSCF1KEo5vR5OKHNli7dvCadzO45Ux7EAS1_dD3liiMALcnQRYqaJp28ojWpYajBeyeqFLZO-zy_ttYXWhFzPSwELP3GtgaQvqHiSnsMSvEOB_DxG7-EFWGraZ9OrjuYWgPu7LaHRvxd3gZRHYYs",
                baseVisitsCount = 13,
                baseTotalSpent = 24800
            )
        )
        val luciaId = dao.insertClient(
            ClientEntity(
                name = "Lucía Herrera",
                phone = "809-555-0411",
                notes = "Prefiere tonos vino tinto y nude perlado.",
                memberSince = "sep 2025",
                avatarUrl = "",
                baseVisitsCount = 4,
                baseTotalSpent = 5600
            )
        )
        val marianaId = dao.insertClient(
            ClientEntity(
                name = "Mariana Castillo",
                phone = "829-555-0583",
                notes = "Primera visita recomendada por Camila.",
                memberSince = "nov 2026",
                avatarUrl = "",
                baseVisitsCount = 1,
                baseTotalSpent = 1200
            )
        )

        // Services matching Stitch Servicios___Cat_logo.html
        val manicuraId = dao.insertService(
            ServiceEntity(
                name = "Manicura Semipermanente",
                durationMinutes = 60,
                price = 1200,
                isActive = true,
                imageKey = "manicura"
            )
        )
        val pedicuraId = dao.insertService(
            ServiceEntity(
                name = "Pedicura Spa",
                durationMinutes = 60,
                price = 1500,
                isActive = true,
                imageKey = "pedicura"
            )
        )
        val acrilicasId = dao.insertService(
            ServiceEntity(
                name = "Uñas Acrílicas + Diseño",
                durationMinutes = 90,
                price = 2400,
                isActive = true,
                imageKey = "acrilicas"
            )
        )
        val polygelId = dao.insertService(
            ServiceEntity(
                name = "Sistema Polygel",
                durationMinutes = 90,
                price = 2600,
                isActive = true,
                imageKey = "polygel"
            )
        )
        val mantenimientoId = dao.insertService(
            ServiceEntity(
                name = "Mantenimiento Polygel",
                durationMinutes = 75,
                price = 1800,
                isActive = true,
                imageKey = ""
            )
        )
        dao.insertService(
            ServiceEntity(
                name = "Retiro de uñas",
                durationMinutes = 30,
                price = 600,
                isActive = false,
                imageKey = ""
            )
        )

        // Today: Martes 22 de diciembre 2026 (matches Stitch screenshots exactly)
        dao.insertAppointment(
            AppointmentEntity(
                clientId = camilaId,
                serviceId = manicuraId,
                dateIso = "2026-12-22",
                startHour = 10,
                startMinute = 0,
                durationMinutes = 60,
                price = 1200,
                status = AppointmentStatus.CONFIRMADA.name,
                paymentStatus = PaymentStatus.PENDIENTE.name,
                notes = "Clienta prefiere acabado brillante en tono rosa empolvado suave con refuerzo en base rubber."
            )
        )
        dao.insertAppointment(
            AppointmentEntity(
                clientId = sofiaId,
                serviceId = acrilicasId,
                dateIso = "2026-12-22",
                startHour = 11,
                startMinute = 30,
                durationMinutes = 90,
                price = 2400,
                status = AppointmentStatus.PENDIENTE.name,
                paymentStatus = PaymentStatus.PENDIENTE.name,
                notes = "Trae referencia de diseño francés con hoja de oro fina."
            )
        )
        dao.insertAppointment(
            AppointmentEntity(
                clientId = valentinaId,
                serviceId = pedicuraId,
                dateIso = "2026-12-22",
                startHour = 14,
                startMinute = 0,
                durationMinutes = 60,
                price = 1500,
                status = AppointmentStatus.CONFIRMADA.name,
                paymentStatus = PaymentStatus.PAGADO.name,
                paymentMethod = PaymentMethod.TRANSFERENCIA.name,
                notes = "Incluir mascarilla hidratante de rosas."
            )
        )
        dao.insertAppointment(
            AppointmentEntity(
                clientId = isabellaId,
                serviceId = mantenimientoId,
                dateIso = "2026-12-22",
                startHour = 16,
                startMinute = 0,
                durationMinutes = 75,
                price = 1800,
                status = AppointmentStatus.CONFIRMADA.name,
                paymentStatus = PaymentStatus.PENDIENTE.name,
                notes = "Relleno de crecimiento y cambio de tono a nude lechoso."
            )
        )
        dao.insertAppointment(
            AppointmentEntity(
                clientId = luciaId,
                serviceId = manicuraId,
                dateIso = "2026-12-22",
                startHour = 17,
                startMinute = 30,
                durationMinutes = 60,
                price = 1550,
                status = AppointmentStatus.CONFIRMADA.name,
                paymentStatus = PaymentStatus.PAGADO.name,
                paymentMethod = PaymentMethod.EFECTIVO.name,
                notes = "Manicura con diseño adicional (+RD$350)."
            )
        )

        // Upcoming appointments on Dec 23 & Dec 24
        dao.insertAppointment(
            AppointmentEntity(
                clientId = marianaId,
                serviceId = manicuraId,
                dateIso = "2026-12-23",
                startHour = 10,
                startMinute = 0,
                durationMinutes = 60,
                price = 1200,
                status = AppointmentStatus.CONFIRMADA.name,
                paymentStatus = PaymentStatus.PENDIENTE.name,
                notes = "Cita de cortesía navideña."
            )
        )
        dao.insertAppointment(
            AppointmentEntity(
                clientId = sofiaId,
                serviceId = pedicuraId,
                dateIso = "2026-12-24",
                startHour = 11,
                startMinute = 0,
                durationMinutes = 60,
                price = 1500,
                status = AppointmentStatus.PENDIENTE.name,
                paymentStatus = PaymentStatus.PENDIENTE.name,
                notes = "Confirmar horario de Nochebuena."
            )
        )

        // Historical completed appointments (matches Camila's Stitch profile)
        dao.insertAppointment(
            AppointmentEntity(
                clientId = camilaId,
                serviceId = manicuraId,
                dateIso = "2026-12-18",
                startHour = 10,
                startMinute = 0,
                durationMinutes = 60,
                price = 1200,
                status = AppointmentStatus.COMPLETADA.name,
                paymentStatus = PaymentStatus.PAGADO.name,
                paymentMethod = PaymentMethod.TARJETA.name
            )
        )
        dao.insertAppointment(
            AppointmentEntity(
                clientId = camilaId,
                serviceId = pedicuraId,
                dateIso = "2026-12-02",
                startHour = 14,
                startMinute = 30,
                durationMinutes = 60,
                price = 1500,
                status = AppointmentStatus.COMPLETADA.name,
                paymentStatus = PaymentStatus.PAGADO.name,
                paymentMethod = PaymentMethod.EFECTIVO.name
            )
        )
        dao.insertAppointment(
            AppointmentEntity(
                clientId = camilaId,
                serviceId = manicuraId,
                dateIso = "2026-11-15",
                startHour = 11,
                startMinute = 0,
                durationMinutes = 60,
                price = 1200,
                status = AppointmentStatus.COMPLETADA.name,
                paymentStatus = PaymentStatus.PAGADO.name,
                paymentMethod = PaymentMethod.TRANSFERENCIA.name
            )
        )
        dao.insertAppointment(
            AppointmentEntity(
                clientId = isabellaId,
                serviceId = polygelId,
                dateIso = "2026-12-05",
                startHour = 15,
                startMinute = 0,
                durationMinutes = 90,
                price = 2600,
                status = AppointmentStatus.COMPLETADA.name,
                paymentStatus = PaymentStatus.PAGADO.name,
                paymentMethod = PaymentMethod.TARJETA.name
            )
        )
        dao.insertAppointment(
            AppointmentEntity(
                clientId = valentinaId,
                serviceId = pedicuraId,
                dateIso = "2026-12-10",
                startHour = 16,
                startMinute = 0,
                durationMinutes = 60,
                price = 1500,
                status = AppointmentStatus.COMPLETADA.name,
                paymentStatus = PaymentStatus.PAGADO.name,
                paymentMethod = PaymentMethod.EFECTIVO.name
            )
        )
        dao.insertAppointment(
            AppointmentEntity(
                clientId = sofiaId,
                serviceId = acrilicasId,
                dateIso = "2026-12-14",
                startHour = 10,
                startMinute = 30,
                durationMinutes = 90,
                price = 2400,
                status = AppointmentStatus.COMPLETADA.name,
                paymentStatus = PaymentStatus.PAGADO.name,
                paymentMethod = PaymentMethod.TRANSFERENCIA.name
            )
        )

        // Default blocks matching Stitch calendar
        dao.insertTimeBlock(
            TimeBlockEntity(
                dateIso = "2026-12-22",
                startHour = 13,
                startMinute = 0,
                endHour = 14,
                endMinute = 0,
                reason = "Almuerzo del equipo"
            )
        )
        dao.insertTimeBlock(
            TimeBlockEntity(
                dateIso = "2026-12-25",
                startHour = 0,
                startMinute = 0,
                endHour = 23,
                endMinute = 59,
                reason = "Feriado de Navidad",
                isFullDay = true
            )
        )
    }
}
