package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppointmentEntity
import com.example.data.AppointmentStatus
import com.example.data.BackupManager
import com.example.data.BelfosaRepository
import com.example.data.ClientEntity
import com.example.data.FirestoreSyncRepository
import com.example.data.NetworkMonitor
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.SalonSettingsEntity
import com.example.data.ServiceEntity
import com.example.data.SyncState
import com.example.data.TimeBlockEntity
import com.example.util.DEFAULT_SALON_DATE_ISO
import com.example.util.formatShortDateEs
import com.example.util.formatTime12h
import com.example.util.isoDayOfWeek
import com.google.firebase.firestore.FirebaseFirestoreException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppointmentDetailItem(
    val appointment: AppointmentEntity,
    val client: ClientEntity?,
    val service: ServiceEntity?
)

data class ClientWithStats(
    val client: ClientEntity,
    val totalVisits: Int,
    val totalSpent: Int,
    val lastVisitLabel: String,
    val frequentServices: List<String>,
    val history: List<AppointmentDetailItem>
)

sealed class TimelineSlot {
    data class OffHours(val startHour: Int, val startMinute: Int, val endHour: Int, val endMinute: Int, val reason: String) : TimelineSlot()
    data class Available(val startHour: Int, val startMinute: Int, val endHour: Int, val endMinute: Int) : TimelineSlot()
    data class Booked(val item: AppointmentDetailItem) : TimelineSlot()
}

data class SlotAvailability(
    val hour: Int,
    val minute: Int,
    val label: String,
    val isAvailable: Boolean
)

data class SalonUiState(
    val isReady: Boolean = false,
    val isUnlocked: Boolean = false,
    val selectedDateIso: String = DEFAULT_SALON_DATE_ISO,
    val clients: List<ClientEntity> = emptyList(),
    val services: List<ServiceEntity> = emptyList(),
    val appointments: List<AppointmentEntity> = emptyList(),
    val timeBlocks: List<TimeBlockEntity> = emptyList(),
    val settings: SalonSettingsEntity = SalonSettingsEntity(),
    val lastConfirmedId: Long? = null,
    val snackbarMessage: String? = null,
    val isOnline: Boolean = true,
    val syncState: SyncState = SyncState.SYNCED,
    val pendingChangesCount: Int = 0,
    val userEmail: String = "",
    val cloudErrorMessage: String? = null
) {
    val clientMap: Map<Long, ClientEntity> get() = clients.associateBy { it.id }
    val serviceMap: Map<Long, ServiceEntity> get() = services.associateBy { it.id }

    fun detailedAppointments(): List<AppointmentDetailItem> =
        appointments.map { AppointmentDetailItem(it, clientMap[it.clientId], serviceMap[it.serviceId]) }

    fun appointmentsForDate(dateIso: String): List<AppointmentDetailItem> =
        appointments
            .filter { it.dateIso == dateIso && it.status != AppointmentStatus.CANCELADA.name }
            .sortedWith(compareBy({ it.startHour }, { it.startMinute }))
            .map { AppointmentDetailItem(it, clientMap[it.clientId], serviceMap[it.serviceId]) }

    fun clientsWithStats(): List<ClientWithStats> {
        val grouped = appointments.groupBy { it.clientId }
        return clients.map { c ->
            val appts = grouped[c.id].orEmpty()
                .sortedWith(compareByDescending<AppointmentEntity> { it.dateIso }.thenByDescending { it.startHour })
                .map { AppointmentDetailItem(it, c, serviceMap[it.serviceId]) }
            val completedAppts = appts.filter {
                it.appointment.status == AppointmentStatus.COMPLETADA.name ||
                    it.appointment.paymentStatus == PaymentStatus.PAGADO.name
            }
            val totalVisits = c.baseVisitsCount + appts.count { it.appointment.status == AppointmentStatus.COMPLETADA.name }
            val totalSpent = c.baseTotalSpent + completedAppts.sumOf { it.appointment.price }
            val lastDateIso = appts
                .filter { it.appointment.status != AppointmentStatus.CANCELADA.name }
                .maxByOrNull { it.appointment.dateIso }
                ?.appointment?.dateIso
            val lastLabel = if (lastDateIso != null) {
                formatShortDateEs(lastDateIso).substringAfter(" ").substringBeforeLast(" ")
            } else {
                "Sin visitas"
            }
            val freqServices = appts
                .mapNotNull { it.service?.name }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .map { it.key }
                .take(4)
            ClientWithStats(
                client = c,
                totalVisits = totalVisits,
                totalSpent = totalSpent,
                lastVisitLabel = lastLabel,
                frequentServices = freqServices,
                history = appts
            )
        }
    }

    fun isWorkingDay(dateIso: String): Boolean {
        val allowed = settings.workingDaysCsv
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
        return allowed.contains(isoDayOfWeek(dateIso))
    }

    fun isFullDayBlocked(dateIso: String): TimeBlockEntity? =
        timeBlocks.firstOrNull { it.dateIso == dateIso && it.isFullDay }

    fun timelineForDate(dateIso: String): List<TimelineSlot> {
        val fullBlock = isFullDayBlocked(dateIso)
        if (fullBlock != null) {
            return listOf(TimelineSlot.OffHours(settings.openHour, 0, settings.closeHour, 0, fullBlock.reason))
        }
        if (!isWorkingDay(dateIso)) {
            return listOf(TimelineSlot.OffHours(settings.openHour, 0, settings.closeHour, 0, "Día no laboral"))
        }

        val slots = mutableListOf<TimelineSlot>()
        // Morning off-hours preview (08:00 - openHour) if openHour >= 9
        if (settings.openHour > 8) {
            slots.add(TimelineSlot.OffHours(8, 0, settings.openHour, settings.openMinute, "Fuera de horario laboral"))
        }

        val dayAppointments = appointmentsForDate(dateIso)
        val dayBlocks = timeBlocks.filter { it.dateIso == dateIso && !it.isFullDay }
            .sortedWith(compareBy({ it.startHour }, { it.startMinute }))

        val startMin = settings.openHour * 60 + settings.openMinute
        val endMin = settings.closeHour * 60 + settings.closeMinute
        val bookedIntervals = mutableListOf<Pair<Int, Int>>()

        val events = mutableListOf<Triple<Int, Int, TimelineSlot>>()
        dayAppointments.forEach { item ->
            val s = item.appointment.startHour * 60 + item.appointment.startMinute
            val e = s + item.appointment.durationMinutes
            bookedIntervals.add(s to e)
            events.add(Triple(s, e, TimelineSlot.Booked(item)))
        }
        dayBlocks.forEach { block ->
            val s = block.startHour * 60 + block.startMinute
            val e = block.endHour * 60 + block.endMinute
            bookedIntervals.add(s to e)
            events.add(Triple(s, e, TimelineSlot.OffHours(block.startHour, block.startMinute, block.endHour, block.endMinute, block.reason)))
        }
        events.sortBy { it.first }

        var cursor = startMin
        for (ev in events) {
            val evStart = ev.first
            val evEnd = ev.second
            if (evStart - cursor >= 45) {
                var freeStart = cursor
                while (evStart - freeStart >= 45) {
                    val freeEnd = (freeStart + 60).coerceAtMost(evStart)
                    if (freeEnd - freeStart >= 45) {
                        slots.add(TimelineSlot.Available(freeStart / 60, freeStart % 60, freeEnd / 60, freeEnd % 60))
                    }
                    freeStart = freeEnd
                }
            }
            slots.add(ev.third)
            if (evEnd > cursor) cursor = evEnd
        }
        while (endMin - cursor >= 45) {
            val freeEnd = (cursor + 60).coerceAtMost(endMin)
            slots.add(TimelineSlot.Available(cursor / 60, cursor % 60, freeEnd / 60, freeEnd % 60))
            cursor = freeEnd
        }

        return slots
    }

    fun availableSlotsCount(dateIso: String): Int =
        timelineForDate(dateIso).count { it is TimelineSlot.Available }

    fun bookingSlotsForDate(dateIso: String, serviceDurationMinutes: Int, excludeAppointmentId: Long? = null): List<SlotAvailability> {
        val candidateStarts = listOf(
            9 to 0, 10 to 0, 11 to 30, 14 to 0, 15 to 0, 16 to 30, 17 to 30, 18 to 30
        )
        val openMin = settings.openHour * 60 + settings.openMinute
        val closeMin = settings.closeHour * 60 + settings.closeMinute
        val fullBlock = isFullDayBlocked(dateIso) != null
        val isWork = isWorkingDay(dateIso)

        val dayAppts = appointments.filter {
            it.dateIso == dateIso &&
                it.status != AppointmentStatus.CANCELADA.name &&
                it.id != excludeAppointmentId
        }
        val dayBlocks = timeBlocks.filter { it.dateIso == dateIso && !it.isFullDay }

        return candidateStarts.map { (h, m) ->
            val s = h * 60 + m
            val e = s + serviceDurationMinutes
            val overlapsAppt = dayAppts.any { a ->
                val aS = a.startHour * 60 + a.startMinute
                val aE = aS + a.durationMinutes
                s < aE && e > aS
            }
            val overlapsBlock = dayBlocks.any { b ->
                val bS = b.startHour * 60 + b.startMinute
                val bE = b.endHour * 60 + b.endMinute
                s < bE && e > bS
            }
            val inHours = s >= openMin && s < closeMin
            SlotAvailability(
                hour = h,
                minute = m,
                label = formatTime12h(h, m),
                isAvailable = isWork && !fullBlock && inHours && !overlapsAppt && !overlapsBlock
            )
        }
    }

    fun todayIncome(dateIso: String): Int =
        appointmentsForDate(dateIso).sumOf { it.appointment.price }

    fun collectedIncomeForDate(dateIso: String): Int =
        appointments
            .filter {
                it.dateIso == dateIso &&
                    it.status != AppointmentStatus.CANCELADA.name &&
                    it.paymentStatus == PaymentStatus.PAGADO.name
            }
            .sumOf { it.price }
}

private data class DbSnapshot(
    val clients: List<ClientEntity>,
    val services: List<ServiceEntity>,
    val appointments: List<AppointmentEntity>,
    val blocks: List<TimeBlockEntity>,
    val settings: SalonSettingsEntity?
)

private data class SyncSnapshot(
    val isOnline: Boolean,
    val isSyncing: Boolean,
    val pendingCount: Int,
    val cloudError: String?
)

class BelfosaViewModel(
    private val repository: BelfosaRepository,
    networkMonitor: NetworkMonitor? = null,
    private val firestoreSync: FirestoreSyncRepository? = null,
    private val currentUserId: String? = null,
    private val currentUserEmail: String = ""
) : ViewModel() {

    private val isUnlockedFlow = MutableStateFlow(false)
    private val selectedDateFlow = MutableStateFlow(DEFAULT_SALON_DATE_ISO)
    private val lastConfirmedFlow = MutableStateFlow<Long?>(null)
    private val snackbarFlow = MutableStateFlow<String?>(null)
    private val isReadyFlow = MutableStateFlow(false)
    private val isSyncingFlow = MutableStateFlow(false)
    private val pendingChangesFlow = MutableStateFlow(0)
    private val cloudErrorFlow = MutableStateFlow<String?>(null)
    private val isOnlineFlow: StateFlow<Boolean> = (networkMonitor?.isOnline ?: flowOf(true))
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = networkMonitor?.isCurrentlyOnline() ?: true
        )

    private val listenerJobs = mutableListOf<Job>()

    init {
        viewModelScope.launch {
            // 1. Always initialize local Room storage first so app works immediately offline
            repository.ensureSeeded()
            isReadyFlow.value = true

            // 2. If signed in with Google + Firestore configured, restore from cloud or bootstrap cloud
            val uid = currentUserId
            if (firestoreSync != null && !uid.isNullOrBlank()) {
                bootstrapCloudSync(uid)
                startCloudListeners(uid)
            }
        }
        // Automatically flush local pending changes when connection returns
        viewModelScope.launch {
            isOnlineFlow.collect { online ->
                if (online && pendingChangesFlow.value > 0 && !isSyncingFlow.value) {
                    syncNow(silent = true)
                }
            }
        }
    }

    private suspend fun bootstrapCloudSync(uid: String) {
        val sync = firestoreSync ?: return
        if (!isOnlineFlow.value) return
        isSyncingFlow.value = true
        val remote = sync.fetchAll(uid)
        remote.onSuccess { snap ->
            cloudErrorFlow.value = null
            if (snap.totalRecords > 0) {
                repository.upsertClients(snap.clients)
                repository.upsertServices(snap.services)
                repository.upsertAppointments(snap.appointments)
                repository.upsertTimeBlocks(snap.timeBlocks, replaceAll = true)
                snap.settings?.let { repository.saveSettings(it) }
                pendingChangesFlow.value = 0
            } else {
                // First sign-in on this account: upload existing local Room records to Firestore
                pushLocalSnapshotToCloud(silent = true)
            }
        }.onFailure { err ->
            cloudErrorFlow.value = err.message ?: "No se pudo conectar con la nube."
            pendingChangesFlow.value = (pendingChangesFlow.value).coerceAtLeast(1)
        }
        isSyncingFlow.value = false
    }

    private fun startCloudListeners(uid: String) {
        val sync = firestoreSync ?: return
        stopCloudListeners()

        fun <T> launchListener(tag: String, flow: kotlinx.coroutines.flow.Flow<T>, onData: suspend (T) -> Unit) {
            val job = viewModelScope.launch {
                flow.catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val root = fsErr ?: error
                    Log.w("BelfosaVM", "Cloud listener $tag error", root)
                    cloudErrorFlow.value = root.message ?: "Error al sincronizar $tag"
                }.collect { data ->
                    cloudErrorFlow.value = null
                    onData(data)
                }
            }
            listenerJobs.add(job)
        }

        launchListener("clients", sync.observeClients(uid)) { list ->
            if (list.isNotEmpty()) repository.upsertClients(list)
        }
        launchListener("services", sync.observeServices(uid)) { list ->
            if (list.isNotEmpty()) repository.upsertServices(list)
        }
        launchListener("appointments", sync.observeAppointments(uid)) { list ->
            if (list.isNotEmpty()) repository.upsertAppointments(list)
        }
        launchListener("timeBlocks", sync.observeTimeBlocks(uid)) { list ->
            repository.upsertTimeBlocks(list, replaceAll = true)
        }
        launchListener("settings", sync.observeSettings(uid)) { remoteSettings ->
            if (remoteSettings != null) repository.saveSettings(remoteSettings)
        }
    }

    private fun stopCloudListeners() {
        listenerJobs.forEach { it.cancel() }
        listenerJobs.clear()
    }

    override fun onCleared() {
        stopCloudListeners()
        super.onCleared()
    }

    private val dbSnapshot = combine(
        repository.clients,
        repository.services,
        repository.appointments,
        repository.timeBlocks,
        repository.settings
    ) { clients, services, appointments, blocks, settings ->
        DbSnapshot(clients, services, appointments, blocks, settings)
    }

    private val syncSnapshot = combine(
        isOnlineFlow,
        isSyncingFlow,
        pendingChangesFlow,
        cloudErrorFlow
    ) { online, syncing, pending, err ->
        SyncSnapshot(online, syncing, pending, err)
    }

    private val metaSnapshot = combine(
        isUnlockedFlow,
        selectedDateFlow,
        lastConfirmedFlow,
        snackbarFlow,
        isReadyFlow
    ) { unlocked, dateIso, lastId, snack, ready ->
        MetaSnapshot(unlocked, dateIso, lastId, snack, ready)
    }

    val uiState: StateFlow<SalonUiState> = combine(
        dbSnapshot,
        metaSnapshot,
        syncSnapshot
    ) { db, meta, sync ->
        val effectiveSyncState = when {
            sync.isSyncing -> SyncState.SYNCING
            !sync.isOnline -> SyncState.OFFLINE
            sync.pendingCount > 0 -> SyncState.PENDING
            else -> SyncState.SYNCED
        }
        SalonUiState(
            isReady = meta.ready,
            isUnlocked = meta.unlocked,
            selectedDateIso = meta.dateIso,
            clients = db.clients,
            services = db.services,
            appointments = db.appointments,
            timeBlocks = db.blocks,
            settings = db.settings ?: SalonSettingsEntity(),
            lastConfirmedId = meta.lastId,
            snackbarMessage = meta.snack,
            isOnline = sync.isOnline,
            syncState = effectiveSyncState,
            pendingChangesCount = sync.pendingCount,
            userEmail = currentUserEmail,
            cloudErrorMessage = sync.cloudError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SalonUiState(userEmail = currentUserEmail)
    )

    private fun markPendingChange() {
        pendingChangesFlow.value = pendingChangesFlow.value + 1
    }

    private suspend fun pushLocalSnapshotToCloud(silent: Boolean): Boolean {
        val sync = firestoreSync ?: return false
        val clients = repository.getAllClients()
        val services = repository.getAllServices()
        val appointments = repository.getAllAppointments()
        val blocks = repository.getAllTimeBlocks()
        val settings = repository.getSettings() ?: SalonSettingsEntity()
        val timeStr = SimpleDateFormat("hh:mm a", Locale.US).format(Date())
        val updatedSettings = settings.copy(lastBackupLabel = "Hoy, $timeStr")
        val result = sync.pushAll(clients, services, appointments, blocks, updatedSettings)
        return result.fold(
            onSuccess = { total ->
                repository.saveSettings(updatedSettings)
                pendingChangesFlow.value = 0
                cloudErrorFlow.value = null
                if (!silent) {
                    snackbarFlow.value = "Sincronizado en la nube ($total registros protegidos)"
                }
                true
            },
            onFailure = { err ->
                cloudErrorFlow.value = err.message ?: "Error al sincronizar"
                if (!silent) {
                    snackbarFlow.value = "Guardado en el teléfono; se sincronizará al volver la conexión."
                }
                false
            }
        )
    }

    fun syncNow(silent: Boolean = false) {
        if (isSyncingFlow.value) return
        if (!isOnlineFlow.value) {
            if (!silent) {
                snackbarFlow.value = "Sin conexión. Tus datos siguen guardados en este teléfono."
            }
            return
        }
        viewModelScope.launch {
            isSyncingFlow.value = true
            if (firestoreSync != null && !currentUserId.isNullOrBlank()) {
                pushLocalSnapshotToCloud(silent)
            } else {
                val timeStr = SimpleDateFormat("hh:mm a", Locale.US).format(Date())
                repository.saveSettings(uiState.value.settings.copy(lastBackupLabel = "Hoy, $timeStr"))
                pendingChangesFlow.value = 0
                if (!silent) snackbarFlow.value = "Respaldo local verificado."
            }
            isSyncingFlow.value = false
        }
    }

    suspend fun flushBeforeSignOut() {
        stopCloudListeners()
        if (firestoreSync != null && !currentUserId.isNullOrBlank() && isOnlineFlow.value) {
            isSyncingFlow.value = true
            pushLocalSnapshotToCloud(silent = true)
            isSyncingFlow.value = false
        }
    }

    fun exportBackupJson(): String {
        val current = uiState.value
        return BackupManager.exportToJson(
            clients = current.clients,
            services = current.services,
            appointments = current.appointments,
            timeBlocks = current.timeBlocks,
            settings = current.settings
        )
    }

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            val parsed = BackupManager.importFromJson(rawJson)
            parsed.onSuccess { payload ->
                repository.upsertClients(payload.clients)
                repository.upsertServices(payload.services)
                repository.upsertAppointments(payload.appointments)
                repository.upsertTimeBlocks(payload.timeBlocks, replaceAll = true)
                payload.settings?.let { repository.saveSettings(it) }
                if (firestoreSync != null && !currentUserId.isNullOrBlank() && isOnlineFlow.value) {
                    isSyncingFlow.value = true
                    pushLocalSnapshotToCloud(silent = true)
                    isSyncingFlow.value = false
                } else {
                    markPendingChange()
                }
                snackbarFlow.value = "Copia restaurada (${payload.totalRecords} registros)"
            }.onFailure {
                snackbarFlow.value = "El archivo seleccionado no es un respaldo válido de BELFOSA NAILS."
            }
        }
    }

    private fun syncEntityAsync(block: suspend (FirestoreSyncRepository) -> Result<Unit>) {
        val sync = firestoreSync ?: return
        if (currentUserId.isNullOrBlank() || !isOnlineFlow.value) {
            markPendingChange()
            return
        }
        viewModelScope.launch {
            val result = block(sync)
            if (result.isFailure) {
                markPendingChange()
            }
        }
    }

    fun unlockWithPin(pin: String): Boolean {
        val currentPin = uiState.value.settings.pinCode
        return if (pin.trim() == currentPin || pin.isBlank() && currentPin.isBlank()) {
            isUnlockedFlow.value = true
            true
        } else {
            false
        }
    }

    fun lockSalon() {
        isUnlockedFlow.value = false
    }

    fun selectDate(dateIso: String) {
        selectedDateFlow.value = dateIso
    }

    fun clearSnackbar() {
        snackbarFlow.value = null
    }

    fun showMessage(msg: String) {
        snackbarFlow.value = msg
    }

    fun saveAppointment(
        existingId: Long?,
        clientId: Long,
        serviceId: Long,
        dateIso: String,
        hour: Int,
        minute: Int,
        durationMinutes: Int,
        price: Int,
        notes: String,
        onSaved: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val savedEntity: AppointmentEntity
            val id = if (existingId != null && existingId > 0L) {
                val existing = uiState.value.appointments.firstOrNull { it.id == existingId }
                val updated = (existing ?: AppointmentEntity(id = existingId, clientId = clientId, serviceId = serviceId, dateIso = dateIso, startHour = hour, startMinute = minute, durationMinutes = durationMinutes, price = price))
                    .copy(
                        clientId = clientId,
                        serviceId = serviceId,
                        dateIso = dateIso,
                        startHour = hour,
                        startMinute = minute,
                        durationMinutes = durationMinutes,
                        price = price,
                        notes = notes.trim()
                    )
                repository.updateAppointment(updated)
                savedEntity = updated
                existingId
            } else {
                val toInsert = AppointmentEntity(
                    clientId = clientId,
                    serviceId = serviceId,
                    dateIso = dateIso,
                    startHour = hour,
                    startMinute = minute,
                    durationMinutes = durationMinutes,
                    price = price,
                    status = AppointmentStatus.CONFIRMADA.name,
                    paymentStatus = PaymentStatus.PENDIENTE.name,
                    notes = notes.trim()
                )
                val newId = repository.addAppointment(toInsert)
                savedEntity = toInsert.copy(id = newId)
                newId
            }
            lastConfirmedFlow.value = id
            selectedDateFlow.value = dateIso
            syncEntityAsync { it.upsertAppointment(savedEntity) }
            onSaved(id)
        }
    }

    fun updateAppointmentStatus(appointment: AppointmentEntity, status: AppointmentStatus) {
        viewModelScope.launch {
            val updated = appointment.copy(status = status.name)
            repository.updateAppointment(updated)
            syncEntityAsync { it.upsertAppointment(updated) }
            snackbarFlow.value = "Cita marcada como ${status.label.lowercase()}"
        }
    }

    fun registerPayment(appointment: AppointmentEntity, method: PaymentMethod) {
        viewModelScope.launch {
            val updated = appointment.copy(
                paymentStatus = PaymentStatus.PAGADO.name,
                paymentMethod = method.name,
                status = if (appointment.status == AppointmentStatus.PENDIENTE.name) {
                    AppointmentStatus.COMPLETADA.name
                } else {
                    appointment.status
                }
            )
            repository.updateAppointment(updated)
            syncEntityAsync { it.upsertAppointment(updated) }
            snackbarFlow.value = "Pago registrado (${method.label})"
        }
    }

    fun addClient(name: String, phone: String, notes: String, onCreated: ((Long) -> Unit)? = null) {
        viewModelScope.launch {
            val entity = ClientEntity(
                name = name.trim(),
                phone = phone.trim(),
                notes = notes.trim(),
                memberSince = "dic 2026"
            )
            val id = repository.addClient(entity)
            syncEntityAsync { it.upsertClient(entity.copy(id = id)) }
            snackbarFlow.value = "Clienta agregada correctamente"
            onCreated?.invoke(id)
        }
    }

    fun updateClient(client: ClientEntity) {
        viewModelScope.launch {
            repository.updateClient(client)
            syncEntityAsync { it.upsertClient(client) }
            snackbarFlow.value = "Perfil actualizado"
        }
    }

    fun saveService(service: ServiceEntity) {
        viewModelScope.launch {
            val synced = if (service.id == 0L) {
                val newId = repository.addService(service)
                snackbarFlow.value = "Servicio agregado"
                service.copy(id = newId)
            } else {
                repository.updateService(service)
                snackbarFlow.value = "Servicio actualizado"
                service
            }
            syncEntityAsync { it.upsertService(synced) }
        }
    }

    fun addTimeBlock(dateIso: String, startHour: Int, startMinute: Int, endHour: Int, endMinute: Int, reason: String, isFullDay: Boolean) {
        viewModelScope.launch {
            val entity = TimeBlockEntity(
                dateIso = dateIso,
                startHour = if (isFullDay) 0 else startHour,
                startMinute = if (isFullDay) 0 else startMinute,
                endHour = if (isFullDay) 23 else endHour,
                endMinute = if (isFullDay) 59 else endMinute,
                reason = reason.trim().ifEmpty { "Horario bloqueado" },
                isFullDay = isFullDay
            )
            val id = repository.addTimeBlock(entity)
            syncEntityAsync { it.upsertTimeBlock(entity.copy(id = id)) }
            snackbarFlow.value = "Bloqueo guardado"
        }
    }

    fun deleteTimeBlock(block: TimeBlockEntity) {
        viewModelScope.launch {
            repository.deleteTimeBlock(block)
            syncEntityAsync { it.deleteTimeBlock(block.id) }
            snackbarFlow.value = "Bloqueo eliminado"
        }
    }

    fun saveSettings(settings: SalonSettingsEntity, message: String = "Configuración guardada") {
        viewModelScope.launch {
            repository.saveSettings(settings)
            syncEntityAsync { it.upsertSettings(settings) }
            snackbarFlow.value = message
        }
    }
}

private data class MetaSnapshot(
    val unlocked: Boolean,
    val dateIso: String,
    val lastId: Long?,
    val snack: String?,
    val ready: Boolean
)

class BelfosaViewModelFactory(
    private val repository: BelfosaRepository,
    private val networkMonitor: NetworkMonitor? = null,
    private val firestoreSync: FirestoreSyncRepository? = null,
    private val currentUserId: String? = null,
    private val currentUserEmail: String = ""
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BelfosaViewModel::class.java)) {
            return BelfosaViewModel(
                repository = repository,
                networkMonitor = networkMonitor,
                firestoreSync = firestoreSync,
                currentUserId = currentUserId,
                currentUserEmail = currentUserEmail
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
