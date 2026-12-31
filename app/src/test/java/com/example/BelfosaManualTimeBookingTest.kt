package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppointmentEntity
import com.example.data.AppointmentStatus
import com.example.data.BelfosaDatabase
import com.example.data.BelfosaRepository
import com.example.data.ClientEntity
import com.example.data.SalonSettingsEntity
import com.example.data.ServiceEntity
import com.example.data.TimeBlockEntity
import com.example.viewmodel.SalonUiState
import com.example.viewmodel.SlotConflictType
import com.example.viewmodel.TimelineSlot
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
class BelfosaManualTimeBookingTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var db: BelfosaDatabase
    private lateinit var repo: BelfosaRepository

    // 2026-12-23 is a Wednesday (working day in default 1,2,3,4,5,6)
    private val workingDate = "2026-12-23"

    // 2026-12-27 is a Sunday (non-working day in default 1,2,3,4,5,6)
    private val sundayDate = "2026-12-27"

    private val defaultSettings = SalonSettingsEntity(
        businessName = "BELFOSA NAILS",
        openHour = 9,
        openMinute = 0,
        closeHour = 19,
        closeMinute = 0,
        workingDaysCsv = "1,2,3,4,5,6"
    )

    private var clientId: Long = 0L
    private var secondClientId: Long = 0L
    private var shortServiceId: Long = 0L
    private var longServiceId: Long = 0L

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        dbFile = File(context.cacheDir, "test_manual_time_${System.nanoTime()}.db")
        openDatabase()
        repo.saveSettings(defaultSettings)
        clientId = repo.addClient(ClientEntity(name = "Camila Mendoza", phone = "809-555-0101"))
        secondClientId = repo.addClient(ClientEntity(name = "Valeria Gómez", phone = "809-555-0202"))
        shortServiceId = repo.addService(ServiceEntity(name = "Esmaltado Gel", durationMinutes = 45, price = 900))
        longServiceId = repo.addService(ServiceEntity(name = "Acrílicas Esculpidas", durationMinutes = 90, price = 2200))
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

    private suspend fun snapshotState(): SalonUiState = SalonUiState(
        clients = repo.clients.first(),
        services = repo.services.first(),
        appointments = repo.appointments.first(),
        timeBlocks = repo.timeBlocks.first(),
        settings = repo.getSettings() ?: defaultSettings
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
    fun `1 - book using a suggested available slot`() = runBlocking {
        val state = snapshotState()
        val slots = state.bookingSlotsForDate(workingDate, serviceDurationMinutes = 60)
        val slot1500 = slots.firstOrNull { it.hour == 15 && it.minute == 0 }
        assertNotNull(slot1500)
        assertTrue(slot1500!!.isAvailable)

        val validation = state.validateSlotForDate(workingDate, 15, 0, serviceDurationMinutes = 60)
        assertTrue(validation.isValid)
        assertEquals(SlotConflictType.NONE, validation.conflictType)
        assertFalse(validation.requiresAdminOverride)

        val id = repo.addAppointment(
            AppointmentEntity(
                clientId = clientId,
                serviceId = shortServiceId,
                dateIso = workingDate,
                startHour = 15,
                startMinute = 0,
                durationMinutes = 60,
                price = 1200,
                status = AppointmentStatus.CONFIRMADA.name
            )
        )
        assertTrue(id > 0L)

        val updatedState = snapshotState()
        val afterSlot1500 = updatedState.bookingSlotsForDate(workingDate, 60)
            .first { it.hour == 15 && it.minute == 0 }
        assertFalse(afterSlot1500.isAvailable)
    }

    @Test
    fun `2 - book using a manual time outside suggested intervals`() = runBlocking {
        val state = snapshotState()
        // 10:15 a. m. is NOT in the default suggested slots (9:00, 10:00, 11:30, 14:00, ...)
        val isSuggested = state.bookingSlotsForDate(workingDate, 45)
            .any { it.hour == 10 && it.minute == 15 }
        assertFalse(isSuggested)

        val validation = state.validateSlotForDate(workingDate, 10, 15, serviceDurationMinutes = 45)
        assertTrue(validation.isValid)
        assertEquals(SlotConflictType.NONE, validation.conflictType)

        repo.addAppointment(
            AppointmentEntity(
                clientId = clientId,
                serviceId = shortServiceId,
                dateIso = workingDate,
                startHour = 10,
                startMinute = 15,
                durationMinutes = 45,
                price = 900,
                status = AppointmentStatus.CONFIRMADA.name,
                notes = "Hora manual especial"
            )
        )

        val updated = snapshotState()
        val bookedInTimeline = updated.timelineForDate(workingDate)
            .filterIsInstance<TimelineSlot.Booked>()
        assertEquals(1, bookedInTimeline.size)
        assertEquals(10, bookedInTimeline.first().item.appointment.startHour)
        assertEquals(15, bookedInTimeline.first().item.appointment.startMinute)
        assertEquals(45, bookedInTimeline.first().item.appointment.durationMinutes)
    }

    @Test
    fun `3 - booking during an occupied time is always rejected even with admin override`() = runBlocking {
        repo.addAppointment(
            AppointmentEntity(
                clientId = clientId,
                serviceId = shortServiceId,
                dateIso = workingDate,
                startHour = 11,
                startMinute = 0,
                durationMinutes = 60,
                price = 1200,
                status = AppointmentStatus.CONFIRMADA.name
            )
        )

        val state = snapshotState()
        val conflictWithoutOverride = state.validateSlotForDate(
            dateIso = workingDate,
            hour = 11,
            minute = 30,
            serviceDurationMinutes = 45,
            allowOutsideHoursOverride = false
        )
        assertFalse(conflictWithoutOverride.isValid)
        assertEquals(SlotConflictType.OVERLAP_APPOINTMENT, conflictWithoutOverride.conflictType)
        assertFalse(conflictWithoutOverride.requiresAdminOverride)
        assertTrue(conflictWithoutOverride.message.orEmpty().contains("Camila Mendoza"))

        // Even with admin override enabled, overlap is strictly forbidden
        val conflictWithOverride = state.validateSlotForDate(
            dateIso = workingDate,
            hour = 11,
            minute = 30,
            serviceDurationMinutes = 45,
            allowOutsideHoursOverride = true
        )
        assertFalse(conflictWithOverride.isValid)
        assertEquals(SlotConflictType.OVERLAP_APPOINTMENT, conflictWithOverride.conflictType)
        assertFalse(conflictWithOverride.requiresAdminOverride)
    }

    @Test
    fun `4 - booking during a break or partial time block is rejected even with admin override`() = runBlocking {
        repo.addTimeBlock(
            TimeBlockEntity(
                dateIso = workingDate,
                startHour = 13,
                startMinute = 0,
                endHour = 14,
                endMinute = 0,
                isFullDay = false,
                reason = "Almuerzo del equipo"
            )
        )

        val state = snapshotState()
        val conflict = state.validateSlotForDate(
            dateIso = workingDate,
            hour = 13,
            minute = 15,
            serviceDurationMinutes = 30,
            allowOutsideHoursOverride = false
        )
        assertFalse(conflict.isValid)
        assertEquals(SlotConflictType.BREAK_OR_BLOCK, conflict.conflictType)
        assertFalse(conflict.requiresAdminOverride)
        assertTrue(conflict.message.orEmpty().contains("Almuerzo del equipo"))

        val conflictWithOverride = state.validateSlotForDate(
            dateIso = workingDate,
            hour = 13,
            minute = 15,
            serviceDurationMinutes = 30,
            allowOutsideHoursOverride = true
        )
        assertFalse(conflictWithOverride.isValid)
        assertEquals(SlotConflictType.BREAK_OR_BLOCK, conflictWithOverride.conflictType)
    }

    @Test
    fun `5 - outside working hours requires explicit admin override`() = runBlocking {
        val state = snapshotState()

        // Before open (08:00 a. m. < 09:00 a. m.)
        val earlyDenied = state.validateSlotForDate(workingDate, 8, 0, 45, allowOutsideHoursOverride = false)
        assertFalse(earlyDenied.isValid)
        assertEquals(SlotConflictType.OUTSIDE_HOURS, earlyDenied.conflictType)
        assertTrue(earlyDenied.requiresAdminOverride)

        val earlyAllowed = state.validateSlotForDate(workingDate, 8, 0, 45, allowOutsideHoursOverride = true)
        assertTrue(earlyAllowed.isValid)
        assertEquals(SlotConflictType.OUTSIDE_HOURS, earlyAllowed.conflictType)
        assertTrue(earlyAllowed.requiresAdminOverride)

        // Starts inside hours (18:30) for 60 min -> finishes at 19:30 past 19:00 close
        val lateDenied = state.validateSlotForDate(workingDate, 18, 30, 60, allowOutsideHoursOverride = false)
        assertFalse(lateDenied.isValid)
        assertEquals(SlotConflictType.OUTSIDE_HOURS, lateDenied.conflictType)
        assertTrue(lateDenied.requiresAdminOverride)

        val lateAllowed = state.validateSlotForDate(workingDate, 18, 30, 60, allowOutsideHoursOverride = true)
        assertTrue(lateAllowed.isValid)
        assertTrue(lateAllowed.requiresAdminOverride)

        // Non-working day (Sunday)
        val sundayDenied = state.validateSlotForDate(sundayDate, 10, 0, 60, allowOutsideHoursOverride = false)
        assertFalse(sundayDenied.isValid)
        assertEquals(SlotConflictType.NON_WORKING_DAY, sundayDenied.conflictType)
        assertTrue(sundayDenied.requiresAdminOverride)

        val sundayAllowed = state.validateSlotForDate(sundayDate, 10, 0, 60, allowOutsideHoursOverride = true)
        assertTrue(sundayAllowed.isValid)
        assertTrue(sundayAllowed.requiresAdminOverride)

        // Full-day block
        val blockedDate = "2026-12-24"
        repo.addTimeBlock(
            TimeBlockEntity(
                dateIso = blockedDate,
                startHour = 0,
                startMinute = 0,
                endHour = 23,
                endMinute = 59,
                isFullDay = true,
                reason = "Mantenimiento"
            )
        )
        val blockedState = snapshotState()
        val fullDayDenied = blockedState.validateSlotForDate(blockedDate, 10, 0, 60, allowOutsideHoursOverride = false)
        assertFalse(fullDayDenied.isValid)
        assertEquals(SlotConflictType.FULL_DAY_BLOCK, fullDayDenied.conflictType)
        assertTrue(fullDayDenied.requiresAdminOverride)

        val fullDayAllowed = blockedState.validateSlotForDate(blockedDate, 10, 0, 60, allowOutsideHoursOverride = true)
        assertTrue(fullDayAllowed.isValid)
        assertTrue(fullDayAllowed.requiresAdminOverride)
    }

    @Test
    fun `6 - full service duration is blocked across the entire interval`() = runBlocking {
        // 90-minute service from 14:00 to 15:30
        repo.addAppointment(
            AppointmentEntity(
                clientId = secondClientId,
                serviceId = longServiceId,
                dateIso = workingDate,
                startHour = 14,
                startMinute = 0,
                durationMinutes = 90,
                price = 2200,
                status = AppointmentStatus.CONFIRMADA.name
            )
        )

        val state = snapshotState()
        // 13:30 for 60 min ends at 14:30 -> overlaps
        assertEquals(
            SlotConflictType.OVERLAP_APPOINTMENT,
            state.validateSlotForDate(workingDate, 13, 30, 60).conflictType
        )
        // 14:30 for 30 min -> inside interval
        assertEquals(
            SlotConflictType.OVERLAP_APPOINTMENT,
            state.validateSlotForDate(workingDate, 14, 30, 30).conflictType
        )
        // 15:00 for 30 min -> still inside 14:00-15:30
        assertEquals(
            SlotConflictType.OVERLAP_APPOINTMENT,
            state.validateSlotForDate(workingDate, 15, 0, 30).conflictType
        )
        // 15:30 for 60 min -> starts right when previous finishes -> valid
        val rightAfter = state.validateSlotForDate(workingDate, 15, 30, 60)
        assertTrue(rightAfter.isValid)
        assertEquals(SlotConflictType.NONE, rightAfter.conflictType)

        // Suggested 14:00 and 15:00 slots must be marked unavailable
        val slots = state.bookingSlotsForDate(workingDate, 60)
        assertFalse(slots.first { it.hour == 14 && it.minute == 0 }.isAvailable)
        assertFalse(slots.first { it.hour == 15 && it.minute == 0 }.isAvailable)
    }

    @Test
    fun `7 - manual time appointment persists across database reload`() = runBlocking {
        val insertedId = repo.addAppointment(
            AppointmentEntity(
                clientId = clientId,
                serviceId = longServiceId,
                dateIso = workingDate,
                startHour = 16,
                startMinute = 20,
                durationMinutes = 90,
                price = 2200,
                status = AppointmentStatus.CONFIRMADA.name,
                notes = "Cita manual 4:20 p. m."
            )
        )

        // Simulate closing and reopening the app database
        reloadDatabase()

        val reloaded = snapshotState()
        val persisted = reloaded.appointments.firstOrNull { it.id == insertedId }
        assertNotNull(persisted)
        assertEquals(workingDate, persisted!!.dateIso)
        assertEquals(16, persisted.startHour)
        assertEquals(20, persisted.startMinute)
        assertEquals(90, persisted.durationMinutes)
        assertEquals("Cita manual 4:20 p. m.", persisted.notes)

        // Validation after reload still blocks the persisted manual interval
        val conflictAfterReload = reloaded.validateSlotForDate(workingDate, 17, 0, 30)
        assertFalse(conflictAfterReload.isValid)
        assertEquals(SlotConflictType.OVERLAP_APPOINTMENT, conflictAfterReload.conflictType)
    }
}
