package com.example.data

import kotlinx.coroutines.flow.Flow

class BelfosaRepository(private val dao: BelfosaDao) {
    val clients: Flow<List<ClientEntity>> = dao.observeClients()
    val services: Flow<List<ServiceEntity>> = dao.observeServices()
    val appointments: Flow<List<AppointmentEntity>> = dao.observeAppointments()
    val timeBlocks: Flow<List<TimeBlockEntity>> = dao.observeTimeBlocks()
    val settings: Flow<SalonSettingsEntity?> = dao.observeSettings()

    val pendingCount: Flow<Int> = dao.observePendingCount()

    suspend fun ensureSeeded() = SeedData.seedIfEmpty(dao)

    suspend fun addClient(client: ClientEntity): Long =
        dao.saveClient(if (client.id == 0L) client.copy(id = newRecordId()) else client)
    suspend fun updateClient(client: ClientEntity) { dao.saveClient(client) }
    suspend fun deleteClient(client: ClientEntity) = dao.removeClient(client.id)
    suspend fun countAppointmentsForClient(clientId: Long): Int = dao.countAppointmentsForClient(clientId)
    suspend fun countRealAppointmentsForClient(clientId: Long): Int = dao.countRealAppointmentsForClient(clientId)
    suspend fun deleteDemoAppointmentsForClient(clientId: Long) =
        dao.getAllAppointments().filter { it.clientId == clientId && it.isDemo }.forEach { dao.removeAppointment(it.id) }

    suspend fun addService(service: ServiceEntity): Long =
        dao.saveService(if (service.id == 0L) service.copy(id = newRecordId()) else service)
    suspend fun updateService(service: ServiceEntity) { dao.saveService(service) }
    suspend fun deleteService(service: ServiceEntity) = dao.removeService(service.id)
    suspend fun countAppointmentsForService(serviceId: Long): Int = dao.countAppointmentsForService(serviceId)
    suspend fun countRealAppointmentsForService(serviceId: Long): Int = dao.countRealAppointmentsForService(serviceId)
    suspend fun deleteDemoAppointmentsForService(serviceId: Long) =
        dao.getAllAppointments().filter { it.serviceId == serviceId && it.isDemo }.forEach { dao.removeAppointment(it.id) }

    suspend fun addAppointment(appointment: AppointmentEntity): Long =
        dao.saveAppointment(if (appointment.id == 0L) appointment.copy(id = newRecordId()) else appointment)
    suspend fun updateAppointment(appointment: AppointmentEntity) { dao.saveAppointment(appointment) }
    suspend fun deleteAppointment(appointment: AppointmentEntity) = dao.removeAppointment(appointment.id)

    suspend fun addTimeBlock(block: TimeBlockEntity): Long =
        dao.saveTimeBlock(if (block.id == 0L) block.copy(id = newRecordId()) else block)
    suspend fun deleteTimeBlock(block: TimeBlockEntity) = dao.removeTimeBlock(block.id)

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

        // Marked first: if the app closes halfway, nothing deleted here is left alive in the cloud.
        demoApptIds.forEach { dao.queueChange(PendingChangeEntity(SyncKind.APPOINTMENTS, it)) }
        demoBlockIds.forEach { dao.queueChange(PendingChangeEntity(SyncKind.TIME_BLOCKS, it)) }
        deletableDemoClientIds.forEach { dao.queueChange(PendingChangeEntity(SyncKind.CLIENTS, it)) }
        deletableDemoServiceIds.forEach { dao.queueChange(PendingChangeEntity(SyncKind.SERVICES, it)) }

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

    suspend fun saveSettings(settings: SalonSettingsEntity) = dao.saveSettings(settings)
    suspend fun setBackupLabel(label: String) = dao.setBackupLabel(label)

    suspend fun getAllClients(): List<ClientEntity> = dao.getAllClients()
    suspend fun getAllServices(): List<ServiceEntity> = dao.getAllServices()
    suspend fun getAllAppointments(): List<AppointmentEntity> = dao.getAllAppointments()
    suspend fun getAllTimeBlocks(): List<TimeBlockEntity> = dao.getAllTimeBlocks()
    suspend fun getSettings(): SalonSettingsEntity? = dao.getSettings()

    suspend fun restoreBackup(backup: BackupPayload) = dao.restoreBackup(backup)

    suspend fun applyCloudClients(remote: List<ClientEntity>) = dao.applyCloudClients(remote.filter { it.id > 0L })
    suspend fun applyCloudServices(remote: List<ServiceEntity>) = dao.applyCloudServices(remote.filter { it.id > 0L })
    suspend fun applyCloudAppointments(remote: List<AppointmentEntity>) = dao.applyCloudAppointments(remote.filter { it.id > 0L })
    suspend fun applyCloudTimeBlocks(remote: List<TimeBlockEntity>) = dao.applyCloudTimeBlocks(remote.filter { it.id > 0L })
    suspend fun applyCloudSettings(remote: SalonSettingsEntity) = dao.applyCloudSettings(remote)

    /** Brings a complete server copy to this phone and leaves queued only what the cloud lacks. */
    suspend fun applyCloudSnapshot(remote: CloudSalonSnapshot) {
        if (remote.totalRecords == 0) {
            dao.queueEverything()
            return
        }
        applyCloudClients(remote.clients)
        applyCloudServices(remote.services)
        applyCloudAppointments(remote.appointments)
        applyCloudTimeBlocks(remote.timeBlocks)
        remote.settings?.let { applyCloudSettings(it) }
        dao.confirmMissingInCloud()
    }

    /**
     * Uploads only the records changed on this phone. [send] receives the current record, or null
     * when it was deleted here. Whatever fails stays pending; returns the first error, if any.
     */
    suspend fun pushPending(send: suspend (change: PendingChangeEntity, record: Any?) -> Result<Unit>): Throwable? {
        var firstError: Throwable? = null
        dao.getPendingChanges().forEach { change ->
            val record: Any? = when (change.kind) {
                SyncKind.CLIENTS -> dao.getClient(change.recordId)
                SyncKind.SERVICES -> dao.getService(change.recordId)
                SyncKind.APPOINTMENTS -> dao.getAppointment(change.recordId)
                SyncKind.TIME_BLOCKS -> dao.getTimeBlock(change.recordId)
                else -> dao.getSettings()
            }
            send(change, record)
                .onSuccess { dao.clearPendingChange(change.kind, change.recordId, change.version) }
                .onFailure { if (firstError == null) firstError = it }
        }
        return firstError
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
