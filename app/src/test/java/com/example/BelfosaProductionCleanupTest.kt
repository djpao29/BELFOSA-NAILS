package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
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
import com.example.data.SeedData
import com.example.data.ServiceEntity
import com.example.data.TimeBlockEntity
import com.example.util.currentIsoDate
import com.example.viewmodel.SalonUiState
import com.example.viewmodel.SlotConflictType
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BelfosaProductionCleanupTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var db: BelfosaDatabase
    private lateinit var repo: BelfosaRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbFile = File(context.cacheDir, "test_prod_cleanup_${System.nanoTime()}.db")
        openDatabase()
    }

    private fun openDatabase() {
        db = Room.databaseBuilder(context, BelfosaDatabase::class.java, dbFile.absolutePath)
            .addMigrations(BelfosaDatabase.MIGRATION_1_2, BelfosaDatabase.MIGRATION_2_3, BelfosaDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()
        repo = BelfosaRepository(db.dao())
    }

    private suspend fun snapshotState(): SalonUiState = SalonUiState(
        clients = repo.clients.first(),
        services = repo.services.first(),
        appointments = repo.appointments.first(),
        timeBlocks = repo.timeBlocks.first(),
        settings = repo.getSettings() ?: SalonSettingsEntity()
    )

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
    fun `fresh seed keeps at most one demo record per module and zero time blocks`() = runBlocking {
        SeedData.seedIfEmpty(db.dao())

        val state = snapshotState()
        assertEquals(1, state.clients.size)
        assertTrue(state.clients.first().isDemo)
        assertEquals("", state.clients.first().phone)
        assertEquals(0, state.clients.first().baseVisitsCount)
        assertEquals(0, state.clients.first().baseTotalSpent)

        assertEquals(1, state.services.size)
        assertTrue(state.services.first().isDemo)

        assertEquals(1, state.appointments.size)
        assertTrue(state.appointments.first().isDemo)
        assertEquals(PaymentStatus.PAGADO.name, state.appointments.first().paymentStatus)

        assertEquals(0, state.timeBlocks.size)
        assertEquals("Sin respaldos aún", state.settings.lastBackupLabel)
        assertTrue(state.hasDemoData)
        assertEquals(0, state.realSummary.totalCount)
        assertEquals(3, state.demoSummary.totalCount)
    }

    @Test
    fun `demo records are excluded from income, stats, and real booking conflict validation`() = runBlocking {
        SeedData.seedIfEmpty(db.dao())

        val state = snapshotState()
        val demoAppt = state.appointments.first()
        val dateIso = demoAppt.dateIso

        // Demo paid appointment must NOT inflate income or real appointments
        assertEquals(0, state.todayIncome(dateIso))
        assertEquals(0, state.collectedIncomeForDate(dateIso))
        assertTrue(state.realAppointmentsForDate(dateIso).isEmpty())

        // Demo client stats must stay zero
        val demoClientStats = state.clientsWithStats().first { it.client.isDemo }
        assertEquals(0, demoClientStats.totalVisits)
        assertEquals(0, demoClientStats.totalSpent)

        // Demo appointment must NOT block real booking at the exact same slot (on a working day)
        val workingDate = "2026-12-23" // Wednesday
        val demoOnWorkDay = demoAppt.copy(id = 0L, dateIso = workingDate, startHour = 10, startMinute = 0, durationMinutes = 60, isDemo = true)
        repo.addAppointment(demoOnWorkDay)
        repo.addTimeBlock(
            TimeBlockEntity(
                dateIso = workingDate,
                startHour = 15,
                startMinute = 0,
                endHour = 16,
                endMinute = 0,
                reason = "Bloqueo de ejemplo",
                isFullDay = false,
                isDemo = true
            )
        )

        val updated = snapshotState()
        val slotAtDemoAppt = updated.validateSlotForDate(workingDate, 10, 0, 60)
        assertTrue(slotAtDemoAppt.isValid)
        assertEquals(SlotConflictType.NONE, slotAtDemoAppt.conflictType)

        val slotAtDemoBlock = updated.validateSlotForDate(workingDate, 15, 0, 45)
        assertTrue(slotAtDemoBlock.isValid)
        assertEquals(SlotConflictType.NONE, slotAtDemoBlock.conflictType)
    }

    @Test
    fun `bulk demo cleanup removes only demo records, keeps real data and settings, and never re-seeds`() = runBlocking {
        SeedData.seedIfEmpty(db.dao())
        val customSettings = (repo.getSettings() ?: SalonSettingsEntity()).copy(
            businessName = "Estudio Real RD",
            pinCode = "9876",
            workingDaysCsv = "1,2,3,4,5"
        )
        repo.saveSettings(customSettings)

        val realClientId = repo.addClient(
            ClientEntity(name = "Clienta de ejemplo", phone = "809-555-8888", isDemo = false) // same name on purpose!
        )
        val realServiceId = repo.addService(
            ServiceEntity(name = "Servicio Real Gel", durationMinutes = 60, price = 1500, isDemo = false)
        )
        val today = currentIsoDate()
        repo.addAppointment(
            AppointmentEntity(
                clientId = realClientId,
                serviceId = realServiceId,
                dateIso = today,
                startHour = 11,
                startMinute = 0,
                durationMinutes = 60,
                price = 1500,
                status = AppointmentStatus.COMPLETADA.name,
                paymentStatus = PaymentStatus.PAGADO.name,
                paymentMethod = PaymentMethod.EFECTIVO.name,
                isDemo = false
            )
        )

        val before = snapshotState()
        assertEquals(1500, before.todayIncome(today))
        assertEquals(3, before.demoSummary.totalCount)
        assertEquals(3, before.realSummary.totalCount)

        val result = repo.deleteAllDemoRecords()
        assertEquals(3, result.totalDeleted)

        // Simulate restart / re-seed call -> must NOT re-insert demo data
        SeedData.seedIfEmpty(db.dao())

        val after = snapshotState()
        assertFalse(after.hasDemoData)
        assertEquals(1, after.clients.size)
        assertEquals(realClientId, after.clients.first().id)
        assertEquals(1, after.services.size)
        assertEquals(realServiceId, after.services.first().id)
        assertEquals(1, after.appointments.size)
        assertEquals(1500, after.todayIncome(today))
        assertEquals("Estudio Real RD", after.settings.businessName)
        assertEquals("9876", after.settings.pinCode)
        assertEquals("1,2,3,4,5", after.settings.workingDaysCsv)
    }

    @Test
    fun `demo client and service referenced by a real appointment stay protected during cleanup`() = runBlocking {
        SeedData.seedIfEmpty(db.dao())
        val demoClient = repo.getAllClients().first { it.isDemo }
        val demoService = repo.getAllServices().first { it.isDemo }

        // Real appointment referencing demo client and demo service
        repo.addAppointment(
            AppointmentEntity(
                clientId = demoClient.id,
                serviceId = demoService.id,
                dateIso = "2026-12-23",
                startHour = 14,
                startMinute = 0,
                durationMinutes = 60,
                price = 1200,
                status = AppointmentStatus.CONFIRMADA.name,
                isDemo = false
            )
        )

        val result = repo.deleteAllDemoRecords()
        // Only the demo appointment should be deleted; referenced demo client/service must be kept
        assertEquals(1, result.deletedAppointmentIds.size)
        assertEquals(0, result.deletedClientIds.size)
        assertEquals(0, result.deletedServiceIds.size)

        val after = snapshotState()
        assertNotNull(after.clients.firstOrNull { it.id == demoClient.id })
        assertNotNull(after.services.firstOrNull { it.id == demoService.id })
        assertEquals(1, after.realAppointments.size)
    }

    @Test
    fun `backup json preserves isDemo flag and legacy backups default to false`() {
        val clients = listOf(
            ClientEntity(id = 1, name = "Ejemplo", phone = "", isDemo = true),
            ClientEntity(id = 2, name = "Real", phone = "809-555-0001", isDemo = false)
        )
        val services = listOf(
            ServiceEntity(id = 1, name = "Srv Demo", durationMinutes = 60, price = 1000, isDemo = true),
            ServiceEntity(id = 2, name = "Srv Real", durationMinutes = 45, price = 900, isDemo = false)
        )
        val appointments = listOf(
            AppointmentEntity(id = 1, clientId = 1, serviceId = 1, dateIso = "2026-12-22", startHour = 10, startMinute = 0, durationMinutes = 60, price = 1000, isDemo = true),
            AppointmentEntity(id = 2, clientId = 2, serviceId = 2, dateIso = "2026-12-22", startHour = 12, startMinute = 0, durationMinutes = 45, price = 900, isDemo = false)
        )
        val blocks = listOf(
            TimeBlockEntity(id = 1, dateIso = "2026-12-25", startHour = 0, startMinute = 0, endHour = 23, endMinute = 59, reason = "Demo", isFullDay = true, isDemo = true)
        )

        val json = BackupManager.exportToJson(clients, services, appointments, blocks, SalonSettingsEntity())
        val restored = BackupManager.importFromJson(json).getOrThrow()

        assertTrue(restored.clients.first { it.id == 1L }.isDemo)
        assertFalse(restored.clients.first { it.id == 2L }.isDemo)
        assertTrue(restored.services.first { it.id == 1L }.isDemo)
        assertFalse(restored.services.first { it.id == 2L }.isDemo)
        assertTrue(restored.appointments.first { it.id == 1L }.isDemo)
        assertFalse(restored.appointments.first { it.id == 2L }.isDemo)
        assertTrue(restored.timeBlocks.first { it.id == 1L }.isDemo)

        // Legacy backup without isDemo key must default safely to false
        val legacyJson = """{"version":1,"clients":[{"id":9,"name":"Legacy","phone":"809-000-0000"}]}"""
        val legacyRestored = BackupManager.importFromJson(legacyJson).getOrThrow()
        assertFalse(legacyRestored.clients.first().isDemo)
    }

    @Test
    fun `migration 2 to 3 adds is_demo defaulting to false without deleting existing records`() = runBlocking {
        val migFile = File(context.cacheDir, "test_mig23_${System.nanoTime()}.db")
        val callback = object : SupportSQLiteOpenHelper.Callback(2) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS clients (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, phone TEXT NOT NULL, notes TEXT NOT NULL, memberSince TEXT NOT NULL, avatarUrl TEXT NOT NULL, baseVisitsCount INTEGER NOT NULL, baseTotalSpent INTEGER NOT NULL, isArchived INTEGER NOT NULL DEFAULT 0)")
                db.execSQL("CREATE TABLE IF NOT EXISTS services (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, durationMinutes INTEGER NOT NULL, price INTEGER NOT NULL, isActive INTEGER NOT NULL, imageKey TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS appointments (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, clientId INTEGER NOT NULL, serviceId INTEGER NOT NULL, dateIso TEXT NOT NULL, startHour INTEGER NOT NULL, startMinute INTEGER NOT NULL, durationMinutes INTEGER NOT NULL, price INTEGER NOT NULL, status TEXT NOT NULL, paymentStatus TEXT NOT NULL, paymentMethod TEXT NOT NULL, notes TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS time_blocks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, dateIso TEXT NOT NULL, startHour INTEGER NOT NULL, startMinute INTEGER NOT NULL, endHour INTEGER NOT NULL, endMinute INTEGER NOT NULL, reason TEXT NOT NULL, isFullDay INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS salon_settings (id INTEGER NOT NULL PRIMARY KEY, businessName TEXT NOT NULL, currencyLabel TEXT NOT NULL, pinCode TEXT NOT NULL, openHour INTEGER NOT NULL, openMinute INTEGER NOT NULL, closeHour INTEGER NOT NULL, closeMinute INTEGER NOT NULL, lunchStartHour INTEGER NOT NULL, lunchStartMinute INTEGER NOT NULL, lunchEndHour INTEGER NOT NULL, lunchEndMinute INTEGER NOT NULL, bufferMinutes INTEGER NOT NULL, workingDaysCsv TEXT NOT NULL, notificationsEnabled INTEGER NOT NULL, lastBackupLabel TEXT NOT NULL)")
                db.execSQL("INSERT INTO clients (name, phone, notes, memberSince, avatarUrl, baseVisitsCount, baseTotalSpent, isArchived) VALUES ('Clienta de ejemplo', '', 'Preexistente', 'ene 2026', '', 0, 0, 0)")
                db.execSQL("INSERT INTO services (name, durationMinutes, price, isActive, imageKey) VALUES ('Servicio Preexistente', 60, 1200, 1, '')")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(migFile.absolutePath)
                .callback(callback)
                .build()
        )
        helper.writableDatabase.close()
        helper.close()

        val migratedDb = Room.databaseBuilder(context, BelfosaDatabase::class.java, migFile.absolutePath)
            .addMigrations(BelfosaDatabase.MIGRATION_2_3, BelfosaDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()
        try {
            val clients = migratedDb.dao().getAllClients()
            val services = migratedDb.dao().getAllServices()
            assertEquals(1, clients.size)
            assertFalse(clients.first().isDemo)
            assertEquals("Clienta de ejemplo", clients.first().name)
            assertEquals(1, services.size)
            assertFalse(services.first().isDemo)
        } finally {
            migratedDb.close()
            migFile.delete()
            File(migFile.absolutePath + "-wal").delete()
            File(migFile.absolutePath + "-shm").delete()
        }
    }
}
