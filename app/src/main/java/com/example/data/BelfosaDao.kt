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
    @Query("SELECT * FROM clients ORDER BY name ASC")
    fun observeClients(): Flow<List<ClientEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClient(client: ClientEntity): Long

    @Update
    suspend fun updateClient(client: ClientEntity)

    @Delete
    suspend fun deleteClient(client: ClientEntity)

    // Services
    @Query("SELECT * FROM services ORDER BY isActive DESC, id ASC")
    fun observeServices(): Flow<List<ServiceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertService(service: ServiceEntity): Long

    @Update
    suspend fun updateService(service: ServiceEntity)

    @Delete
    suspend fun deleteService(service: ServiceEntity)

    // Appointments
    @Query("SELECT * FROM appointments ORDER BY dateIso DESC, startHour ASC, startMinute ASC")
    fun observeAppointments(): Flow<List<AppointmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppointment(appointment: AppointmentEntity): Long

    @Update
    suspend fun updateAppointment(appointment: AppointmentEntity)

    @Delete
    suspend fun deleteAppointment(appointment: AppointmentEntity)

    // Time Blocks
    @Query("SELECT * FROM time_blocks ORDER BY dateIso ASC, startHour ASC, startMinute ASC")
    fun observeTimeBlocks(): Flow<List<TimeBlockEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimeBlock(block: TimeBlockEntity): Long

    @Delete
    suspend fun deleteTimeBlock(block: TimeBlockEntity)

    // Salon Settings
    @Query("SELECT * FROM salon_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<SalonSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: SalonSettingsEntity)

    @Query("SELECT COUNT(*) FROM services")
    suspend fun countServices(): Int
}
