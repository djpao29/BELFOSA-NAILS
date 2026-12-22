package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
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

    @Update
    suspend fun updateClient(client: ClientEntity)

    @Delete
    suspend fun deleteClient(client: ClientEntity)

    // Services
    @Query("SELECT * FROM services ORDER BY isActive DESC, id ASC")
    fun observeServices(): Flow<List<ServiceEntity>>

    @Query("SELECT * FROM services ORDER BY id ASC")
    suspend fun getAllServices(): List<ServiceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertService(service: ServiceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertServices(services: List<ServiceEntity>)

    @Update
    suspend fun updateService(service: ServiceEntity)

    @Delete
    suspend fun deleteService(service: ServiceEntity)

    // Appointments
    @Query("SELECT * FROM appointments ORDER BY dateIso DESC, startHour ASC, startMinute ASC")
    fun observeAppointments(): Flow<List<AppointmentEntity>>

    @Query("SELECT * FROM appointments ORDER BY id ASC")
    suspend fun getAllAppointments(): List<AppointmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppointment(appointment: AppointmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppointments(appointments: List<AppointmentEntity>)

    @Update
    suspend fun updateAppointment(appointment: AppointmentEntity)

    @Delete
    suspend fun deleteAppointment(appointment: AppointmentEntity)

    // Time Blocks
    @Query("SELECT * FROM time_blocks ORDER BY dateIso ASC, startHour ASC, startMinute ASC")
    fun observeTimeBlocks(): Flow<List<TimeBlockEntity>>

    @Query("SELECT * FROM time_blocks ORDER BY id ASC")
    suspend fun getAllTimeBlocks(): List<TimeBlockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimeBlock(block: TimeBlockEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTimeBlocks(blocks: List<TimeBlockEntity>)

    @Delete
    suspend fun deleteTimeBlock(block: TimeBlockEntity)

    @Query("DELETE FROM time_blocks")
    suspend fun clearTimeBlocks()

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

    @Query("DELETE FROM appointments WHERE clientId = :clientId AND is_demo = 1")
    suspend fun deleteDemoAppointmentsForClient(clientId: Long)

    @Query("DELETE FROM appointments WHERE serviceId = :serviceId AND is_demo = 1")
    suspend fun deleteDemoAppointmentsForService(serviceId: Long)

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
}
