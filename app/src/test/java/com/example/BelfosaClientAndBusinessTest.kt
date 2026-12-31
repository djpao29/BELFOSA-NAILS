package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppointmentEntity
import com.example.data.AppointmentStatus
import com.example.data.BackupManager
import com.example.data.BelfosaDatabase
import com.example.data.BelfosaRepository
import com.example.data.ClientEntity
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.SalonSettingsEntity
import com.example.data.ServiceEntity
import com.example.util.formatReceiptText
import com.example.viewmodel.SalonUiState
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BelfosaClientAndBusinessTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var db: BelfosaDatabase
    private lateinit var repo: BelfosaRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbFile = File(context.cacheDir, "test_belfosa_${System.nanoTime()}.db")
        openDatabase()
    }

    private fun openDatabase() {
        db = Room.databaseBuilder(context, BelfosaDatabase::class.java, dbFile.absolutePath)
            .addMigrations(BelfosaDatabase.MIGRATION_1_2, BelfosaDatabase.MIGRATION_3_4)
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
    fun `mandatory scenarios 1 to 5 - create, edit, persist, archive with history, and keep appointments and payments intact`() = runBlocking {
        // 1. Create client
        val clientId = repo.addClient(
            ClientEntity(
                name = "Laura Núñez",
                phone = "809-555-1122",
                notes = "Prefiere tono nude mate."
            )
        )
        assertTrue(clientId > 0L)

        // Add service + historical appointment with payment
        val serviceId = repo.addService(
            ServiceEntity(name = "Manicura Gel", durationMinutes = 60, price = 1400)
        )
        val apptId = repo.addAppointment(
            AppointmentEntity(
                clientId = clientId,
                serviceId = serviceId,
                dateIso = "2026-12-20",
                startHour = 11,
                startMinute = 0,
                durationMinutes = 60,
                price = 1400,
                status = AppointmentStatus.COMPLETADA.name,
                paymentStatus = PaymentStatus.PAGADO.name,
                paymentMethod = PaymentMethod.TRANSFERENCIA.name
            )
        )

        // 2. Edit client name, phone, and notes
        val original = repo.getAllClients().first { it.id == clientId }
        repo.updateClient(
            original.copy(
                name = "Laura Núñez de Pérez",
                phone = "829-555-7788",
                notes = "Prefiere uñas cortas y aceite de cutícula."
            )
        )

        // 3. Reload database to verify persistence
        reloadDatabase()
        val persisted = repo.getAllClients().firstOrNull { it.id == clientId }
        assertNotNull(persisted)
        assertEquals("Laura Núñez de Pérez", persisted!!.name)
        assertEquals("829-555-7788", persisted.phone)
        assertEquals("Prefiere uñas cortas y aceite de cutícula.", persisted.notes)

        // 4. Client has appointment/payment history -> archive instead of delete
        val count = repo.countAppointmentsForClient(clientId)
        assertEquals(1, count)
        repo.updateClient(persisted.copy(isArchived = true))

        // 5. Reload and verify archived client still preserves appointment & payment history
        reloadDatabase()
        val state = SalonUiState(
            clients = repo.clients.first(),
            services = repo.services.first(),
            appointments = repo.appointments.first(),
            settings = repo.getSettings() ?: SalonSettingsEntity()
        )
        assertFalse(state.activeClients.any { it.id == clientId })
        assertTrue(state.archivedClients.any { it.id == clientId })

        val preservedAppt = state.detailedAppointments().firstOrNull { it.appointment.id == apptId }
        assertNotNull(preservedAppt)
        assertEquals("Laura Núñez de Pérez", preservedAppt!!.client?.name)
        assertEquals(PaymentStatus.PAGADO.name, preservedAppt.appointment.paymentStatus)
        assertEquals(PaymentMethod.TRANSFERENCIA.name, preservedAppt.appointment.paymentMethod)

        val stats = state.clientsWithStats(includeArchived = true).first { it.client.id == clientId }
        assertEquals(1, stats.history.size)
        assertEquals(1400, stats.totalSpent)

        // Reactivate client and confirm back in active list
        repo.updateClient(persisted.copy(isArchived = false))
        assertTrue(repo.clients.first().first { it.id == clientId }.isArchived.not())
    }

    @Test
    fun `client without history can be permanently deleted`() = runBlocking {
        val tempId = repo.addClient(
            ClientEntity(name = "Cliente Temporal", phone = "849-555-0000")
        )
        assertEquals(0, repo.countAppointmentsForClient(tempId))
        val target = repo.getAllClients().first { it.id == tempId }
        repo.deleteClient(target)

        reloadDatabase()
        assertNull(repo.getAllClients().firstOrNull { it.id == tempId })
    }

    @Test
    fun `mandatory scenarios 6 to 8 - update business name, reload app, verify across state and receipts`() = runBlocking {
        // Seed initial settings
        repo.saveSettings(SalonSettingsEntity(businessName = "BELFOSA NAILS"))

        // 6. Change business name
        val newName = "Estudio Rosa Dorado RD"
        val current = repo.getSettings()!!
        repo.saveSettings(current.copy(businessName = newName))

        // 7. Reload database (simulating app restart)
        reloadDatabase()

        // 8. Verify new name persists in settings and generated receipts
        val reloadedSettings = repo.getSettings()
        assertNotNull(reloadedSettings)
        assertEquals(newName, reloadedSettings!!.businessName)

        val receipt = formatReceiptText(
            businessName = reloadedSettings.businessName,
            clientName = "Camila Mendoza",
            clientPhone = "809-555-0142",
            serviceName = "Manicura Semipermanente",
            dateIso = "2026-12-22",
            startHour = 10,
            startMinute = 0,
            durationMinutes = 60,
            price = 1200,
            statusLabel = "Confirmada",
            paymentStatusLabel = "Pagado",
            paymentMethodLabel = "Efectivo"
        )
        assertTrue(receipt.contains(newName))
        assertTrue(receipt.contains("Gracias por tu preferencia en $newName."))
        assertFalse(receipt.contains("BELFOSA NAILS"))
    }

    @Test
    fun `backup json export and import preserve isArchived and businessName`() {
        val clients = listOf(
            ClientEntity(id = 1, name = "Ana", phone = "809-111-2222", isArchived = true),
            ClientEntity(id = 2, name = "Sofía", phone = "809-333-4444", isArchived = false)
        )
        val settings = SalonSettingsEntity(businessName = "Aura Nails Studio")
        val json = BackupManager.exportToJson(
            clients = clients,
            services = emptyList(),
            appointments = emptyList(),
            timeBlocks = emptyList(),
            settings = settings
        )
        val restored = BackupManager.importFromJson(json).getOrThrow()
        assertEquals("Aura Nails Studio", restored.settings?.businessName)
        assertEquals(true, restored.clients.first { it.id == 1L }.isArchived)
        assertEquals(false, restored.clients.first { it.id == 2L }.isArchived)
    }
}
