package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppointmentEntity
import com.example.data.BackupPayload
import com.example.data.BelfosaDatabase
import com.example.data.BelfosaRepository
import com.example.data.ClientEntity
import com.example.data.CloudSalonSnapshot
import com.example.data.PaymentStatus
import com.example.data.PendingChangeEntity
import com.example.data.SalonSettingsEntity
import com.example.data.SeedData
import com.example.data.ServiceEntity
import com.example.data.SyncKind
import com.example.data.TimeBlockEntity
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** One phone and a fake cloud; writing to [cloud] directly plays the part of the PWA. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BelfosaSyncTest {
    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var db: BelfosaDatabase
    private lateinit var repo: BelfosaRepository
    private val cloud = mutableMapOf<Pair<String, Long>, Any>()
    private val uploads = mutableListOf<Pair<String, Long>>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbFile = File(context.cacheDir, "test_sync_${System.nanoTime()}.db")
        open()
    }

    @After
    fun tearDown() {
        db.close()
        listOf("", "-wal", "-shm").forEach { File(dbFile.absolutePath + it).delete() }
    }

    private fun open() {
        db = Room.databaseBuilder(context, BelfosaDatabase::class.java, dbFile.absolutePath)
            .addMigrations(BelfosaDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()
        repo = BelfosaRepository(db.dao())
    }

    private fun snapshot() = CloudSalonSnapshot(
        clients = cloud.values.filterIsInstance<ClientEntity>(),
        services = cloud.values.filterIsInstance<ServiceEntity>(),
        appointments = cloud.values.filterIsInstance<AppointmentEntity>(),
        timeBlocks = cloud.values.filterIsInstance<TimeBlockEntity>(),
        settings = cloud.values.filterIsInstance<SalonSettingsEntity>().firstOrNull()
    )

    private suspend fun push(): Throwable? = repo.pushPending { change, record -> send(change, record) }

    private fun send(change: PendingChangeEntity, record: Any?): Result<Unit> {
        val key = change.kind to change.recordId
        uploads += key
        if (record == null) cloud.remove(key) else cloud[key] = record
        return Result.success(Unit)
    }

    private suspend fun sync() {
        repo.applyCloudSnapshot(snapshot())
        assertNull(push())
    }

    private val ana = ClientEntity(id = 10, name = "Ana", phone = "809-555-0101")
    private val cita = AppointmentEntity(
        id = 20, clientId = 10, serviceId = 30, dateIso = "2027-03-01",
        startHour = 10, startMinute = 0, durationMinutes = 60, price = 1500
    )

    private suspend fun startInSync() {
        cloud[SyncKind.CLIENTS to 10L] = ana
        cloud[SyncKind.APPOINTMENTS to 20L] = cita
        cloud[SyncKind.SETTINGS to 1L] = SalonSettingsEntity(businessName = "Salón")
        sync()
        uploads.clear()
    }

    @Test
    fun `an offline edit does not overwrite what the PWA changed meanwhile`() = runBlocking {
        startInSync()
        repo.updateClient(ana.copy(phone = "809-555-0202"))
        cloud[SyncKind.APPOINTMENTS to 20L] = cita.copy(paymentStatus = PaymentStatus.PAGADO.name)
        cloud[SyncKind.SETTINGS to 1L] = SalonSettingsEntity(businessName = "Nuevo nombre", pinCode = "4321")

        sync()

        assertEquals(listOf(SyncKind.CLIENTS to 10L), uploads)
        assertEquals("809-555-0202", (cloud[SyncKind.CLIENTS to 10L] as ClientEntity).phone)
        assertEquals(PaymentStatus.PAGADO.name, repo.getAllAppointments().single().paymentStatus)
        assertEquals("Nuevo nombre", repo.getSettings()?.businessName)
        assertEquals("4321", repo.getSettings()?.pinCode)
    }

    @Test
    fun `syncing without edits uploads nothing`() = runBlocking {
        startInSync()
        sync()
        assertTrue(uploads.isEmpty())
    }

    @Test
    fun `a record deleted in the PWA disappears and does not come back`() = runBlocking {
        startInSync()
        cloud.remove(SyncKind.APPOINTMENTS to 20L)
        sync()
        assertTrue(repo.getAllAppointments().isEmpty())
        assertNull(cloud[SyncKind.APPOINTMENTS to 20L])
    }

    @Test
    fun `an offline deletion reaches the cloud and is not undone by the download`() = runBlocking {
        startInSync()
        repo.deleteAppointment(cita)
        repo.applyCloudAppointments(listOf(cita))
        assertTrue(repo.getAllAppointments().isEmpty())
        sync()
        assertNull(cloud[SyncKind.APPOINTMENTS to 20L])
    }

    @Test
    fun `pending edits survive closing the app`() = runBlocking {
        startInSync()
        val id = repo.addClient(ClientEntity(name = "Luisa", phone = ""))
        db.close()
        open()
        assertEquals(1, repo.pendingCount.first())
        sync()
        assertEquals("Luisa", (cloud[SyncKind.CLIENTS to id] as ClientEntity).name)
        assertEquals(0, repo.pendingCount.first())
    }

    @Test
    fun `a failed upload stays pending and does not block the others`() = runBlocking {
        startInSync()
        repo.updateClient(ana.copy(notes = "x"))
        repo.updateAppointment(cita.copy(notes = "y"))
        val error = repo.pushPending { change, record ->
            if (change.kind == SyncKind.CLIENTS) Result.failure(IllegalStateException("rechazado")) else send(change, record)
        }
        assertNotNull(error)
        assertEquals("y", (cloud[SyncKind.APPOINTMENTS to 20L] as AppointmentEntity).notes)
        assertEquals(1, repo.pendingCount.first())
    }

    @Test
    fun `an edit made during the upload is uploaded next time`() = runBlocking {
        startInSync()
        repo.updateClient(ana.copy(notes = "uno"))
        repo.pushPending { change, record ->
            repo.updateClient(ana.copy(notes = "dos"))
            send(change, record)
        }
        assertEquals(1, repo.pendingCount.first())
        push()
        assertEquals("dos", (cloud[SyncKind.CLIENTS to 10L] as ClientEntity).notes)
    }

    @Test
    fun `new phone takes the cloud data and drops the untouched demo`() = runBlocking {
        SeedData.seedIfEmpty(db.dao())
        startInSync()
        assertEquals(listOf("Ana"), repo.getAllClients().map { it.name })
        assertEquals("Salón", repo.getSettings()?.businessName)
    }

    @Test
    fun `first sign-in with an empty cloud uploads everything`() = runBlocking {
        SeedData.seedIfEmpty(db.dao())
        sync()
        assertEquals(4, cloud.size)
    }

    @Test
    fun `restoring a backup uploads it and removes the previous blocks`() = runBlocking {
        startInSync()
        repo.addTimeBlock(block(40))
        sync()
        repo.restoreBackup(BackupPayload(listOf(ana.copy(name = "Ana B.")), emptyList(), emptyList(), listOf(block(41)), null))
        sync()
        assertEquals("Ana B.", (cloud[SyncKind.CLIENTS to 10L] as ClientEntity).name)
        assertNull(cloud[SyncKind.TIME_BLOCKS to 40L])
        assertNotNull(cloud[SyncKind.TIME_BLOCKS to 41L])
        assertNotNull(cloud[SyncKind.APPOINTMENTS to 20L])
    }

    @Test
    fun `updating from version 3 keeps records never uploaded and the cloud wins on the rest`() = runBlocking {
        db.dao().insertClient(ana.copy(name = "Ana vieja"))
        db.dao().insertClient(ClientEntity(id = 11, name = "Nunca subida", phone = ""))
        db.openHelper.writableDatabase.apply {
            execSQL("DROP TABLE pending_changes")
            version = 3
        }
        db.close()
        open()
        cloud[SyncKind.CLIENTS to 10L] = ana

        sync()

        assertEquals(listOf("Ana", "Nunca subida"), repo.getAllClients().map { it.name })
        assertEquals(listOf(SyncKind.CLIENTS to 11L), uploads)
    }

    private fun block(id: Long) = TimeBlockEntity(
        id = id, dateIso = "2027-03-02", startHour = 13, startMinute = 0, endHour = 14, endMinute = 0, reason = "Almuerzo"
    )
}
