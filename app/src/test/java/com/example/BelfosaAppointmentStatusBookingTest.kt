package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppointmentEntity
import com.example.data.AppointmentStatus
import com.example.data.BelfosaDatabase
import com.example.data.BelfosaRepository
import com.example.data.ClientEntity
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.SalonSettingsEntity
import com.example.data.ServiceEntity
import com.example.viewmodel.SalonUiState
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BelfosaAppointmentStatusBookingTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var db: BelfosaDatabase
    private lateinit var repo: BelfosaRepository

    private val workingDate = "2026-12-23"
    private val defaultSettings = SalonSettingsEntity(
        businessName = "BELFOSA NAILS",
        openHour = 9,
        openMinute = 0,
        closeHour = 19,
        closeMinute = 0,
        workingDaysCsv = "1,2,3,4,5,6"
    )

    private var clientId: Long = 0L
    private var serviceId: Long = 0L

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        dbFile = File(context.cacheDir, "test_status_booking_${System.nanoTime()}.db")
        openDatabase()
        repo.saveSettings(defaultSettings)
        clientId = repo.addClient(ClientEntity(name = "Laura Díaz", phone = "809-555-0303"))
        serviceId = repo.addService(ServiceEntity(name = "Manicura Gel", durationMinutes = 60, price = 1200))
    }

    private fun openDatabase() {
        db = Room.databaseBuilder(context, BelfosaDatabase::class.java, dbFile.absolutePath)
            .addMigrations(BelfosaDatabase.MIGRATION_1_2, BelfosaDatabase.MIGRATION_2_3, BelfosaDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()
        repo = BelfosaRepository(db.dao())
    }

    private fun reloadDatabase() {
        db.close()
        openDatabase()
    }

    @After
    fun tearDown() {
        if (::db.isInitialized && db.isOpen) db.close()
        if (::dbFile.isInitialized) {
            dbFile.delete()
            File(dbFile.absolutePath + "-wal").delete()
            File(dbFile.absolutePath + "-shm").delete()
        }
    }

    @Test
    fun `persists every appointment status on creation across restart`() = runBlocking {
        val hours = listOf(9, 10, 11, 14)
        AppointmentStatus.entries.forEachIndexed { idx, status ->
            repo.addAppointment(
                AppointmentEntity(
                    clientId = clientId,
                    serviceId = serviceId,
                    dateIso = workingDate,
                    startHour = hours[idx],
                    startMinute = 0,
                    durationMinutes = 60,
                    price = 1200,
                    status = status.name,
                    paymentStatus = PaymentStatus.PENDIENTE.name,
                    isDemo = false
                )
            )
        }

        reloadDatabase()
        val stored = repo.appointments.first().sortedBy { it.startHour }
        assertEquals(AppointmentStatus.entries.size, stored.size)
        AppointmentStatus.entries.forEachIndexed { idx, expected ->
            assertEquals(expected.name, stored[idx].status)
        }
    }

    @Test
    fun `editing status preserves payment status and method`() = runBlocking {
        val id = repo.addAppointment(
            AppointmentEntity(
                clientId = clientId,
                serviceId = serviceId,
                dateIso = workingDate,
                startHour = 10,
                startMinute = 0,
                durationMinutes = 60,
                price = 1200,
                status = AppointmentStatus.PENDIENTE.name,
                paymentStatus = PaymentStatus.PAGADO.name,
                paymentMethod = PaymentMethod.TRANSFERENCIA.name,
                notes = "Diseño french"
            )
        )

        val existing = repo.appointments.first().first { it.id == id }
        repo.updateAppointment(existing.copy(status = AppointmentStatus.COMPLETADA.name))

        reloadDatabase()
        val updated = repo.appointments.first().first { it.id == id }
        assertEquals(AppointmentStatus.COMPLETADA.name, updated.status)
        assertEquals(PaymentStatus.PAGADO.name, updated.paymentStatus)
        assertEquals(PaymentMethod.TRANSFERENCIA.name, updated.paymentMethod)
        assertEquals("Diseño french", updated.notes)
    }

    @Test
    fun `cancelled appointment does not block time slot`() = runBlocking {
        repo.addAppointment(
            AppointmentEntity(
                clientId = clientId,
                serviceId = serviceId,
                dateIso = workingDate,
                startHour = 15,
                startMinute = 0,
                durationMinutes = 60,
                price = 1200,
                status = AppointmentStatus.CANCELADA.name
            )
        )

        val state = SalonUiState(
            clients = repo.clients.first(),
            services = repo.services.first(),
            appointments = repo.appointments.first(),
            timeBlocks = repo.timeBlocks.first(),
            settings = repo.getSettings() ?: defaultSettings
        )

        val validation = state.validateSlotForDate(
            dateIso = workingDate,
            hour = 15,
            minute = 0,
            serviceDurationMinutes = 60
        )
        assertTrue(validation.isValid)
    }
}
