package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppointmentEntity
import com.example.data.AppointmentStatus
import com.example.data.BelfosaRepository
import com.example.data.ClientEntity
import com.example.data.LocalFirstSyncGateway
import com.example.data.NetworkMonitor
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.SalonSettingsEntity
import com.example.data.ServiceEntity
import com.example.data.SyncGateway
import com.example.data.SyncState
import com.example.data.TimeBlockEntity
import com.example.util.DEFAULT_SALON_DATE_ISO
import com.example.util.formatShortDateEs
import com.example.util.formatTime12h
import com.example.util.isoDayOfWeek
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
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
    val pendingChangesCount: Int = 0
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
    val pendingCount: Int
)

class BelfosaViewModel(
    private val repository: BelfosaRepository,
    networkMonitor: NetworkMonitor? = null,
    private val syncGateway: SyncGateway = LocalFirstSyncGateway()
) : ViewModel() {

    private val isUnlockedFlow = MutableStateFlow(false)
    private val selectedDateFlow = MutableStateFlow(DEFAULT_SALON_DATE_ISO)
    private val lastConfirmedFlow = MutableStateFlow<Long?>(null)
    private val snackbarFlow = MutableStateFlow<String?>(null)
    private val isReadyFlow = MutableStateFlow(false)
    private val isSyncingFlow = MutableStateFlow(false)
    private val pendingChangesFlow = MutableStateFlow(0)
    private val isOnlineFlow: StateFlow<Boolean> = (networkMonitor?.isOnline ?: flowOf(true))
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = networkMonitor?.isCurrentlyOnline() ?: true
        )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            isReadyFlow.value = true
        }
        // Automatically flush local pending marker when connection returns
        viewModelScope.launch {
            isOnlineFlow.collect { online ->
                if (online && pendingChangesFlow.value > 0 && !isSyncingFlow.value) {
                    syncNow(silent = true)
                }
            }
        }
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
        pendingChangesFlow
    ) { online, syncing, pending ->
        SyncSnapshot(online, syncing, pending)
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
            pendingChangesCount = sync.pendingCount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SalonUiState()
    )

    private fun markLocalChange() {
        if (!isOnlineFlow.value) {
            pendingChangesFlow.value = pendingChangesFlow.value + 1
        }
    }

    fun syncNow(silent: Boolean = false) {
        if (isSyncingFlow.value) return
        if (!isOnlineFlow.value) {
            if (!silent) {
                snackbarFlow.value = "Sin conexión. Tus datos siguen seguros en este dispositivo."
            }
            return
        }
        viewModelScope.launch {
            isSyncingFlow.value = true
            val current = uiState.value
            val result = syncGateway.pushPendingChanges(
                clientsCount = current.clients.size,
                servicesCount = current.services.size,
                appointmentsCount = current.appointments.size,
                blocksCount = current.timeBlocks.size
            )
            if (result.success) {
                pendingChangesFlow.value = 0
                val timeStr = SimpleDateFormat("hh:mm a", Locale.US).format(Date())
                repository.saveSettings(current.settings.copy(lastBackupLabel = "Hoy, $timeStr"))
                if (!silent) snackbarFlow.value = result.message
            } else if (!silent) {
                snackbarFlow.value = result.message
            }
            isSyncingFlow.value = false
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
                existingId
            } else {
                repository.addAppointment(
                    AppointmentEntity(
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
                )
            }
            lastConfirmedFlow.value = id
            selectedDateFlow.value = dateIso
            markLocalChange()
            onSaved(id)
        }
    }

    fun updateAppointmentStatus(appointment: AppointmentEntity, status: AppointmentStatus) {
        viewModelScope.launch {
            repository.updateAppointment(appointment.copy(status = status.name))
            markLocalChange()
            snackbarFlow.value = "Cita marcada como ${status.label.lowercase()}"
        }
    }

    fun registerPayment(appointment: AppointmentEntity, method: PaymentMethod) {
        viewModelScope.launch {
            repository.updateAppointment(
                appointment.copy(
                    paymentStatus = PaymentStatus.PAGADO.name,
                    paymentMethod = method.name,
                    status = if (appointment.status == AppointmentStatus.PENDIENTE.name) {
                        AppointmentStatus.COMPLETADA.name
                    } else {
                        appointment.status
                    }
                )
            )
            markLocalChange()
            snackbarFlow.value = "Pago registrado (${method.label})"
        }
    }

    fun addClient(name: String, phone: String, notes: String, onCreated: ((Long) -> Unit)? = null) {
        viewModelScope.launch {
            val id = repository.addClient(
                ClientEntity(
                    name = name.trim(),
                    phone = phone.trim(),
                    notes = notes.trim(),
                    memberSince = "dic 2026"
                )
            )
            markLocalChange()
            snackbarFlow.value = "Clienta agregada correctamente"
            onCreated?.invoke(id)
        }
    }

    fun updateClient(client: ClientEntity) {
        viewModelScope.launch {
            repository.updateClient(client)
            markLocalChange()
            snackbarFlow.value = "Perfil actualizado"
        }
    }

    fun saveService(service: ServiceEntity) {
        viewModelScope.launch {
            if (service.id == 0L) {
                repository.addService(service)
                snackbarFlow.value = "Servicio agregado"
            } else {
                repository.updateService(service)
                snackbarFlow.value = "Servicio actualizado"
            }
            markLocalChange()
        }
    }

    fun addTimeBlock(dateIso: String, startHour: Int, startMinute: Int, endHour: Int, endMinute: Int, reason: String, isFullDay: Boolean) {
        viewModelScope.launch {
            repository.addTimeBlock(
                TimeBlockEntity(
                    dateIso = dateIso,
                    startHour = if (isFullDay) 0 else startHour,
                    startMinute = if (isFullDay) 0 else startMinute,
                    endHour = if (isFullDay) 23 else endHour,
                    endMinute = if (isFullDay) 59 else endMinute,
                    reason = reason.trim().ifEmpty { "Horario bloqueado" },
                    isFullDay = isFullDay
                )
            )
            markLocalChange()
            snackbarFlow.value = "Bloqueo guardado"
        }
    }

    fun deleteTimeBlock(block: TimeBlockEntity) {
        viewModelScope.launch {
            repository.deleteTimeBlock(block)
            markLocalChange()
            snackbarFlow.value = "Bloqueo eliminado"
        }
    }

    fun saveSettings(settings: SalonSettingsEntity, message: String = "Configuración guardada") {
        viewModelScope.launch {
            repository.saveSettings(settings)
            markLocalChange()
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
    private val syncGateway: SyncGateway = LocalFirstSyncGateway()
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BelfosaViewModel::class.java)) {
            return BelfosaViewModel(repository, networkMonitor, syncGateway) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
