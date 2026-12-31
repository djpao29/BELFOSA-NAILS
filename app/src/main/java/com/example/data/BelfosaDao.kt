package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface BelfosaDao {

    // Clients
    @Query("SELECT * FROM clients ORDER BY isArchived ASC, name ASC")
    fun observeClients(): Flow<List<ClientEntity>>

    @Query("SELECT * FROM clients ORDER BY id ASC")
    suspend fun getAllClients(): List<ClientEntity>

    @Query("SELECT COUNT(*) FROM appointments WHERE clientId = :clientId")
    suspend fun countAppointmentsForClient(clientId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClient(client: ClientEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClients(clients: List<ClientEntity>)

    // Services
    @Query("SELECT * FROM services ORDER BY isActive DESC, id ASC")
    fun observeServices(): Flow<List<ServiceEntity>>

    @Query("SELECT * FROM services ORDER BY id ASC")
    suspend fun getAllServices(): List<ServiceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertService(service: ServiceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertServices(services: List<ServiceEntity>)

    // Appointments
    @Query("SELECT * FROM appointments ORDER BY dateIso DESC, startHour ASC, startMinute ASC")
    fun observeAppointments(): Flow<List<AppointmentEntity>>

    @Query("SELECT * FROM appointments ORDER BY id ASC")
    suspend fun getAllAppointments(): List<AppointmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppointment(appointment: AppointmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppointments(appointments: List<AppointmentEntity>)

    // Time Blocks
    @Query("SELECT * FROM time_blocks ORDER BY dateIso ASC, startHour ASC, startMinute ASC")
    fun observeTimeBlocks(): Flow<List<TimeBlockEntity>>

    @Query("SELECT * FROM time_blocks ORDER BY id ASC")
    suspend fun getAllTimeBlocks(): List<TimeBlockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimeBlock(block: TimeBlockEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTimeBlocks(blocks: List<TimeBlockEntity>)

    // Salon Settings
    @Query("SELECT * FROM salon_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<SalonSettingsEntity?>

    @Query("SELECT * FROM salon_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): SalonSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: SalonSettingsEntity)

    @Query("SELECT COUNT(*) FROM appointments WHERE serviceId = :serviceId")
    suspend fun countAppointmentsForService(serviceId: Long): Int

    @Query("SELECT COUNT(*) FROM appointments WHERE clientId = :clientId AND is_demo = 0")
    suspend fun countRealAppointmentsForClient(clientId: Long): Int

    @Query("SELECT COUNT(*) FROM appointments WHERE serviceId = :serviceId AND is_demo = 0")
    suspend fun countRealAppointmentsForService(serviceId: Long): Int

    @Query("DELETE FROM appointments WHERE is_demo = 1")
    suspend fun deleteAllDemoAppointments()

    @Query("DELETE FROM time_blocks WHERE is_demo = 1")
    suspend fun deleteAllDemoTimeBlocks()

    @Query("DELETE FROM clients WHERE is_demo = 1 AND id NOT IN (SELECT clientId FROM appointments)")
    suspend fun deleteUnreferencedDemoClients()

    @Query("DELETE FROM services WHERE is_demo = 1 AND id NOT IN (SELECT serviceId FROM appointments)")
    suspend fun deleteUnreferencedDemoServices()

    @Query("SELECT COUNT(*) FROM clients")
    suspend fun countClients(): Int

    @Query("SELECT COUNT(*) FROM services")
    suspend fun countServices(): Int

    @Query("SELECT COUNT(*) FROM appointments")
    suspend fun countAppointments(): Int

    @Query("SELECT COUNT(*) FROM time_blocks")
    suspend fun countTimeBlocks(): Int

    // Pending changes (outbox)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun queueChange(change: PendingChangeEntity)

    @Query("SELECT * FROM pending_changes WHERE onlyIfMissing = 0")
    suspend fun getPendingChanges(): List<PendingChangeEntity>

    @Query("SELECT COUNT(*) FROM pending_changes WHERE onlyIfMissing = 0")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT recordId FROM pending_changes WHERE kind = :kind")
    suspend fun getPendingIds(kind: String): List<Long>

    @Query("DELETE FROM pending_changes WHERE kind = :kind AND recordId = :recordId AND version = :version")
    suspend fun clearPendingChange(kind: String, recordId: Long, version: Long)

    @Query("DELETE FROM pending_changes WHERE kind = :kind AND recordId = :recordId AND onlyIfMissing = 1")
    suspend fun clearIfCloudHasIt(kind: String, recordId: Long)

    @Query("UPDATE pending_changes SET onlyIfMissing = 0 WHERE onlyIfMissing = 1")
    suspend fun confirmMissingInCloud()

    @Query("SELECT * FROM clients WHERE id = :id")
    suspend fun getClient(id: Long): ClientEntity?

    @Query("SELECT * FROM services WHERE id = :id")
    suspend fun getService(id: Long): ServiceEntity?

    @Query("SELECT * FROM appointments WHERE id = :id")
    suspend fun getAppointment(id: Long): AppointmentEntity?

    @Query("SELECT * FROM time_blocks WHERE id = :id")
    suspend fun getTimeBlock(id: Long): TimeBlockEntity?

    @Query("DELETE FROM clients WHERE id = :id")
    suspend fun deleteClientById(id: Long)

    @Query("DELETE FROM services WHERE id = :id")
    suspend fun deleteServiceById(id: Long)

    @Query("DELETE FROM appointments WHERE id = :id")
    suspend fun deleteAppointmentById(id: Long)

    @Query("DELETE FROM time_blocks WHERE id = :id")
    suspend fun deleteTimeBlockById(id: Long)

    @Query("UPDATE salon_settings SET lastBackupLabel = :label WHERE id = 1")
    suspend fun setBackupLabel(label: String)

    // Every local edit is stored together with its pending mark, so closing the app cannot lose it.
    @Transaction
    suspend fun saveClient(client: ClientEntity): Long =
        insertClient(client).also { queueChange(PendingChangeEntity(SyncKind.CLIENTS, it)) }

    @Transaction
    suspend fun saveService(service: ServiceEntity): Long =
        insertService(service).also { queueChange(PendingChangeEntity(SyncKind.SERVICES, it)) }

    @Transaction
    suspend fun saveAppointment(appointment: AppointmentEntity): Long =
        insertAppointment(appointment).also { queueChange(PendingChangeEntity(SyncKind.APPOINTMENTS, it)) }

    @Transaction
    suspend fun saveTimeBlock(block: TimeBlockEntity): Long =
        insertTimeBlock(block).also { queueChange(PendingChangeEntity(SyncKind.TIME_BLOCKS, it)) }

    @Transaction
    suspend fun saveSettings(settings: SalonSettingsEntity) {
        upsertSettings(settings)
        queueChange(PendingChangeEntity(SyncKind.SETTINGS, 1))
    }

    @Transaction
    suspend fun removeClient(id: Long) {
        deleteClientById(id)
        queueChange(PendingChangeEntity(SyncKind.CLIENTS, id))
    }

    @Transaction
    suspend fun removeService(id: Long) {
        deleteServiceById(id)
        queueChange(PendingChangeEntity(SyncKind.SERVICES, id))
    }

    @Transaction
    suspend fun removeAppointment(id: Long) {
        deleteAppointmentById(id)
        queueChange(PendingChangeEntity(SyncKind.APPOINTMENTS, id))
    }

    @Transaction
    suspend fun removeTimeBlock(id: Long) {
        deleteTimeBlockById(id)
        queueChange(PendingChangeEntity(SyncKind.TIME_BLOCKS, id))
    }

    @Transaction
    suspend fun restoreBackup(backup: BackupPayload) {
        backup.clients.forEach { saveClient(it) }
        backup.services.forEach { saveService(it) }
        backup.appointments.forEach { saveAppointment(it) }
        getAllTimeBlocks().forEach { removeTimeBlock(it.id) }
        backup.timeBlocks.forEach { saveTimeBlock(it) }
        backup.settings?.let { saveSettings(it) }
    }

    /** First sign-in with an empty cloud: everything on this phone has to be uploaded. */
    @Transaction
    suspend fun queueEverything() {
        getAllClients().forEach { queueChange(PendingChangeEntity(SyncKind.CLIENTS, it.id)) }
        getAllServices().forEach { queueChange(PendingChangeEntity(SyncKind.SERVICES, it.id)) }
        getAllAppointments().forEach { queueChange(PendingChangeEntity(SyncKind.APPOINTMENTS, it.id)) }
        getAllTimeBlocks().forEach { queueChange(PendingChangeEntity(SyncKind.TIME_BLOCKS, it.id)) }
        if (getSettings() != null) queueChange(PendingChangeEntity(SyncKind.SETTINGS, 1))
    }

    // The cloud wins except for records with a pending change. The lists must be complete server
    // copies: whatever they lack was deleted from another device.
    @Transaction
    suspend fun applyCloudClients(remote: List<ClientEntity>) {
        val ids = remote.map { it.id }.toSet()
        ids.forEach { clearIfCloudHasIt(SyncKind.CLIENTS, it) }
        val pending = getPendingIds(SyncKind.CLIENTS).toSet()
        getAllClients().filter { it.id !in ids && it.id !in pending }.forEach { deleteClientById(it.id) }
        upsertClients(remote.filter { it.id !in pending })
    }

    @Transaction
    suspend fun applyCloudServices(remote: List<ServiceEntity>) {
        val ids = remote.map { it.id }.toSet()
        ids.forEach { clearIfCloudHasIt(SyncKind.SERVICES, it) }
        val pending = getPendingIds(SyncKind.SERVICES).toSet()
        getAllServices().filter { it.id !in ids && it.id !in pending }.forEach { deleteServiceById(it.id) }
        upsertServices(remote.filter { it.id !in pending })
    }

    @Transaction
    suspend fun applyCloudAppointments(remote: List<AppointmentEntity>) {
        val ids = remote.map { it.id }.toSet()
        ids.forEach { clearIfCloudHasIt(SyncKind.APPOINTMENTS, it) }
        val pending = getPendingIds(SyncKind.APPOINTMENTS).toSet()
        getAllAppointments().filter { it.id !in ids && it.id !in pending }.forEach { deleteAppointmentById(it.id) }
        upsertAppointments(remote.filter { it.id !in pending })
    }

    @Transaction
    suspend fun applyCloudTimeBlocks(remote: List<TimeBlockEntity>) {
        val ids = remote.map { it.id }.toSet()
        ids.forEach { clearIfCloudHasIt(SyncKind.TIME_BLOCKS, it) }
        val pending = getPendingIds(SyncKind.TIME_BLOCKS).toSet()
        getAllTimeBlocks().filter { it.id !in ids && it.id !in pending }.forEach { deleteTimeBlockById(it.id) }
        upsertTimeBlocks(remote.filter { it.id !in pending })
    }

    @Transaction
    suspend fun applyCloudSettings(remote: SalonSettingsEntity) {
        clearIfCloudHasIt(SyncKind.SETTINGS, 1)
        if (getPendingIds(SyncKind.SETTINGS).isNotEmpty()) return
        // The "last backup" label is about this phone, not about the cloud.
        upsertSettings(remote.copy(lastBackupLabel = getSettings()?.lastBackupLabel ?: remote.lastBackupLabel))
    }
}
