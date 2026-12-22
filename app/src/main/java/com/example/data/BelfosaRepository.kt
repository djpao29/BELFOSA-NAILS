package com.example.data

import kotlinx.coroutines.flow.Flow

class BelfosaRepository(private val dao: BelfosaDao) {
    val clients: Flow<List<ClientEntity>> = dao.observeClients()
    val services: Flow<List<ServiceEntity>> = dao.observeServices()
    val appointments: Flow<List<AppointmentEntity>> = dao.observeAppointments()
    val timeBlocks: Flow<List<TimeBlockEntity>> = dao.observeTimeBlocks()
    val settings: Flow<SalonSettingsEntity?> = dao.observeSettings()

    suspend fun ensureSeeded() = SeedData.seedIfEmpty(dao)

    suspend fun addClient(client: ClientEntity): Long = dao.insertClient(client)
    suspend fun updateClient(client: ClientEntity) = dao.updateClient(client)
    suspend fun deleteClient(client: ClientEntity) = dao.deleteClient(client)

    suspend fun addService(service: ServiceEntity): Long = dao.insertService(service)
    suspend fun updateService(service: ServiceEntity) = dao.updateService(service)
    suspend fun deleteService(service: ServiceEntity) = dao.deleteService(service)

    suspend fun addAppointment(appointment: AppointmentEntity): Long = dao.insertAppointment(appointment)
    suspend fun updateAppointment(appointment: AppointmentEntity) = dao.updateAppointment(appointment)
    suspend fun deleteAppointment(appointment: AppointmentEntity) = dao.deleteAppointment(appointment)

    suspend fun addTimeBlock(block: TimeBlockEntity): Long = dao.insertTimeBlock(block)
    suspend fun deleteTimeBlock(block: TimeBlockEntity) = dao.deleteTimeBlock(block)

    suspend fun saveSettings(settings: SalonSettingsEntity) = dao.upsertSettings(settings)

    suspend fun getAllClients(): List<ClientEntity> = dao.getAllClients()
    suspend fun getAllServices(): List<ServiceEntity> = dao.getAllServices()
    suspend fun getAllAppointments(): List<AppointmentEntity> = dao.getAllAppointments()
    suspend fun getAllTimeBlocks(): List<TimeBlockEntity> = dao.getAllTimeBlocks()
    suspend fun getSettings(): SalonSettingsEntity? = dao.getSettings()

    suspend fun upsertClients(clients: List<ClientEntity>) {
        if (clients.isNotEmpty()) dao.upsertClients(clients)
    }

    suspend fun upsertServices(services: List<ServiceEntity>) {
        if (services.isNotEmpty()) dao.upsertServices(services)
    }

    suspend fun upsertAppointments(appointments: List<AppointmentEntity>) {
        if (appointments.isNotEmpty()) dao.upsertAppointments(appointments)
    }

    suspend fun upsertTimeBlocks(blocks: List<TimeBlockEntity>, replaceAll: Boolean = false) {
        if (replaceAll) dao.clearTimeBlocks()
        if (blocks.isNotEmpty()) dao.upsertTimeBlocks(blocks)
    }
}
