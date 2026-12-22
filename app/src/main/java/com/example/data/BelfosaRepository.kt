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
    suspend fun countAppointmentsForClient(clientId: Long): Int = dao.countAppointmentsForClient(clientId)
    suspend fun countRealAppointmentsForClient(clientId: Long): Int = dao.countRealAppointmentsForClient(clientId)
    suspend fun deleteDemoAppointmentsForClient(clientId: Long) = dao.deleteDemoAppointmentsForClient(clientId)

    suspend fun addService(service: ServiceEntity): Long = dao.insertService(service)
    suspend fun updateService(service: ServiceEntity) = dao.updateService(service)
    suspend fun deleteService(service: ServiceEntity) = dao.deleteService(service)
    suspend fun countAppointmentsForService(serviceId: Long): Int = dao.countAppointmentsForService(serviceId)
    suspend fun countRealAppointmentsForService(serviceId: Long): Int = dao.countRealAppointmentsForService(serviceId)
    suspend fun deleteDemoAppointmentsForService(serviceId: Long) = dao.deleteDemoAppointmentsForService(serviceId)

    suspend fun addAppointment(appointment: AppointmentEntity): Long = dao.insertAppointment(appointment)
    suspend fun updateAppointment(appointment: AppointmentEntity) = dao.updateAppointment(appointment)
    suspend fun deleteAppointment(appointment: AppointmentEntity) = dao.deleteAppointment(appointment)

    suspend fun addTimeBlock(block: TimeBlockEntity): Long = dao.insertTimeBlock(block)
    suspend fun deleteTimeBlock(block: TimeBlockEntity) = dao.deleteTimeBlock(block)

    /**
     * Deletes ONLY records flagged with isDemo = true in dependency-safe order.
     * Never removes any real record or any demo client/service still referenced by a real appointment.
     */
    suspend fun deleteAllDemoRecords(): DemoCleanupResult {
        val allAppts = dao.getAllAppointments()
        val demoApptIds = allAppts.filter { it.isDemo }.map { it.id }
        val realAppts = allAppts.filter { !it.isDemo }
        val protectedClientIds = realAppts.map { it.clientId }.toSet()
        val protectedServiceIds = realAppts.map { it.serviceId }.toSet()

        val demoBlockIds = dao.getAllTimeBlocks().filter { it.isDemo }.map { it.id }
        val deletableDemoClientIds = dao.getAllClients()
            .filter { it.isDemo && it.id !in protectedClientIds }
            .map { it.id }
        val deletableDemoServiceIds = dao.getAllServices()
            .filter { it.isDemo && it.id !in protectedServiceIds }
            .map { it.id }

        dao.deleteAllDemoAppointments()
        dao.deleteAllDemoTimeBlocks()
        dao.deleteUnreferencedDemoClients()
        dao.deleteUnreferencedDemoServices()

        return DemoCleanupResult(
            deletedClientIds = deletableDemoClientIds,
            deletedServiceIds = deletableDemoServiceIds,
            deletedAppointmentIds = demoApptIds,
            deletedTimeBlockIds = demoBlockIds
        )
    }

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

data class DemoCleanupResult(
    val deletedClientIds: List<Long>,
    val deletedServiceIds: List<Long>,
    val deletedAppointmentIds: List<Long>,
    val deletedTimeBlockIds: List<Long>
) {
    val totalDeleted: Int
        get() = deletedClientIds.size + deletedServiceIds.size + deletedAppointmentIds.size + deletedTimeBlockIds.size
}
