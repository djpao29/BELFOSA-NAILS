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
import com.example.util.currentIsoDate
import com.example.util.currentMonthYearShortEs
import com.example.util.formatShortDateEs
import com.example.util.formatTime12h
import com.example.util.isoDayOfWeek
import com.google.firebase.firestore.FirebaseFirestoreException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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

enum class SlotConflictType {
    NONE,
    INVALID_TIME,
    NON_WORKING_DAY,
    FULL_DAY_BLOCK,
    OUTSIDE_HOURS,
    BREAK_OR_BLOCK,
    OVERLAP_APPOINTMENT
}

data class SlotValidationResult(
    val isValid: Boolean,
    val conflictType: SlotConflictType = SlotConflictType.NONE,
    val message: String? = null,
    val requiresAdminOverride: Boolean = false
)

data class DemoDataSummary(
    val clientsCount: Int = 0,
    val servicesCount: Int = 0,
    val appointmentsCount: Int = 0,
    val timeBlocksCount: Int = 0
) {
    val totalCount: Int
        get() = clientsCount + servicesCount + appointmentsCount + timeBlocksCount
    val hasDemoData: Boolean
        get() = totalCount > 0
}

data class RealDataSummary(
    val clientsCount: Int = 0,
    val servicesCount: Int = 0,
    val appointmentsCount: Int = 0,
    val timeBlocksCount: Int = 0
) {
    val totalCount: Int
        get() = clientsCount + servicesCount + appointmentsCount + timeBlocksCount
}

data class SalonUiState(
    val isReady: Boolean = false,
    val isUnlocked: Boolean = false,
    val selectedDateIso: String = currentIsoDate(),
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
    val activeClients: List<ClientEntity> get() = clients.filter { !it.isArchived }
    val archivedClients: List<ClientEntity> get() = clients.filter { it.isArchived }
    val realClients: List<ClientEntity> get() = clients.filter { !it.isDemo }
    val realActiveClients: List<ClientEntity> get() = clients.filter { !it.isDemo && !it.isArchived }
    val realServices: List<ServiceEntity> get() = services.filter { !it.isDemo }
    val realAppointments: List<AppointmentEntity> get() = appointments.filter { !it.isDemo }

    val demoSummary: DemoDataSummary
        get() = DemoDataSummary(
            clientsCount = clients.count { it.isDemo },
            servicesCount = services.count { it.isDemo },
            appointmentsCount = appointments.count { it.isDemo },
            timeBlocksCount = timeBlocks.count { it.isDemo }
        )

    val realSummary: RealDataSummary
        get() = RealDataSummary(
            clientsCount = clients.count { !it.isDemo },
            servicesCount = services.count { !it.isDemo },
            appointmentsCount = appointments.count { !it.isDemo },
            timeBlocksCount = timeBlocks.count { !it.isDemo }
        )

    val hasDemoData: Boolean get() = demoSummary.hasDemoData

    fun appointmentCountForClient(clientId: Long): Int =
        appointments.count { it.clientId == clientId }

    fun realAppointmentCountForClient(clientId: Long): Int =
        appointments.count { it.clientId == clientId && !it.isDemo }

    fun paidAppointmentCountForClient(clientId: Long): Int =
        appointments.count {
            it.clientId == clientId && !it.isDemo && it.paymentStatus == PaymentStatus.PAGADO.name
        }

    fun appointmentCountForService(serviceId: Long): Int =
        appointments.count { it.serviceId == serviceId }

    fun realAppointmentCountForService(serviceId: Long): Int =
        appointments.count { it.serviceId == serviceId && !it.isDemo }

    fun detailedAppointments(): List<AppointmentDetailItem> =
        appointments.map { AppointmentDetailItem(it, clientMap[it.clientId], serviceMap[it.serviceId]) }

    fun appointmentsForDate(dateIso: String): List<AppointmentDetailItem> =
        appointments
            .filter { it.dateIso == dateIso && it.status != AppointmentStatus.CANCELADA.name }
            .sortedWith(compareBy({ it.startHour }, { it.startMinute }))
            .map { AppointmentDetailItem(it, clientMap[it.clientId], serviceMap[it.serviceId]) }

    fun realAppointmentsForDate(dateIso: String): List<AppointmentDetailItem> =
        appointmentsForDate(dateIso).filter { !it.appointment.isDemo }

    fun clientsWithStats(includeArchived: Boolean = true): List<ClientWithStats> {
        val grouped = appointments.groupBy { it.clientId }
        val source = if (includeArchived) clients else activeClients
        return source.map { c ->
            val rawAppts = grouped[c.id].orEmpty()
                .sortedWith(compareByDescending<AppointmentEntity> { it.dateIso }.thenByDescending { it.startHour })
            val appts = rawAppts.map { AppointmentDetailItem(it, c, serviceMap[it.serviceId]) }
            // Commercial metrics strictly exclude demo appointments
            val realAppts = rawAppts.filter { !it.isDemo }
            val completedRealAppts = realAppts.filter {
                it.status == AppointmentStatus.COMPLETADA.name ||
                    it.paymentStatus == PaymentStatus.PAGADO.name
            }
            val totalVisits = if (c.isDemo) 0 else c.baseVisitsCount + realAppts.count { it.status == AppointmentStatus.COMPLETADA.name }
            val totalSpent = if (c.isDemo) 0 else c.baseTotalSpent + completedRealAppts.sumOf { it.price }
            val lastDateIso = realAppts
                .filter { it.status != AppointmentStatus.CANCELADA.name }
                .maxByOrNull { it.dateIso }
                ?.dateIso
            val lastLabel = if (lastDateIso != null) {
                formatShortDateEs(lastDateIso).substringAfter(" ").substringBeforeLast(" ")
            } else if (c.isDemo) {
                "Ejemplo"
            } else {
                "Sin visitas"
            }
            val freqServices = (if (c.isDemo) appts else appts.filter { !it.appointment.isDemo })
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

    fun validateSlotForDate(
        dateIso: String,
        hour: Int,
        minute: Int,
        serviceDurationMinutes: Int,
        excludeAppointmentId: Long? = null,
        allowOutsideHoursOverride: Boolean = false
    ): SlotValidationResult {
        if (hour !in 0..23 || minute !in 0..59 || serviceDurationMinutes <= 0) {
            return SlotValidationResult(
                isValid = false,
                conflictType = SlotConflictType.INVALID_TIME,
                message = "Introduce una hora válida en formato de 12 horas (AM/PM)."
            )
        }
        val s = hour * 60 + minute
        val e = s + serviceDurationMinutes
        if (e > 24 * 60) {
            return SlotValidationResult(
                isValid = false,
                conflictType = SlotConflictType.INVALID_TIME,
                message = "La duración del servicio ($serviceDurationMinutes min) excede el final del día."
            )
        }

        // 1. Overlapping REAL appointment check (demo appointments never block real bookings; overlap is NEVER overridable)
        val overlappingAppt = appointments.firstOrNull { a ->
            if (a.isDemo || a.dateIso != dateIso || a.status == AppointmentStatus.CANCELADA.name || a.id == excludeAppointmentId) {
                false
            } else {
                val aS = a.startHour * 60 + a.startMinute
                val aE = aS + a.durationMinutes
                s < aE && e > aS
            }
        }
        if (overlappingAppt != null) {
            val clientName = clientMap[overlappingAppt.clientId]?.name ?: "otra clienta"
            val range = "${formatTime12h(overlappingAppt.startHour, overlappingAppt.startMinute)} – " +
                formatTime12h(
                    (overlappingAppt.startHour * 60 + overlappingAppt.startMinute + overlappingAppt.durationMinutes) / 60,
                    (overlappingAppt.startHour * 60 + overlappingAppt.startMinute + overlappingAppt.durationMinutes) % 60
                )
            return SlotValidationResult(
                isValid = false,
                conflictType = SlotConflictType.OVERLAP_APPOINTMENT,
                message = "Este horario no está disponible: se superpone con la cita de $clientName ($range).",
                requiresAdminOverride = false
            )
        }

        // 2. Break or partial-day time block check (demo blocks never block real bookings; real blocks are NOT overridable)
        val overlappingBlock = timeBlocks.firstOrNull { b ->
            if (b.isDemo || b.dateIso != dateIso || b.isFullDay) {
                false
            } else {
                val bS = b.startHour * 60 + b.startMinute
                val bE = b.endHour * 60 + b.endMinute
                s < bE && e > bS
            }
        }
        if (overlappingBlock != null) {
            val range = "${formatTime12h(overlappingBlock.startHour, overlappingBlock.startMinute)} – " +
                formatTime12h(overlappingBlock.endHour, overlappingBlock.endMinute)
            return SlotValidationResult(
                isValid = false,
                conflictType = SlotConflictType.BREAK_OR_BLOCK,
                message = "Este horario coincide con un descanso o bloqueo: ${overlappingBlock.reason} ($range).",
                requiresAdminOverride = false
            )
        }

        // 3. Full-day block check (requires admin override)
        val fullBlock = isFullDayBlocked(dateIso)
        if (fullBlock != null) {
            return SlotValidationResult(
                isValid = allowOutsideHoursOverride,
                conflictType = SlotConflictType.FULL_DAY_BLOCK,
                message = if (allowOutsideHoursOverride) {
                    "Autorización activa: esta fecha tiene un bloqueo (${fullBlock.reason})."
                } else {
                    "Este horario no está disponible: día bloqueado (${fullBlock.reason})."
                },
                requiresAdminOverride = true
            )
        }

        // 4. Working day check (requires admin override)
        if (!isWorkingDay(dateIso)) {
            return SlotValidationResult(
                isValid = allowOutsideHoursOverride,
                conflictType = SlotConflictType.NON_WORKING_DAY,
                message = if (allowOutsideHoursOverride) {
                    "Autorización activa: se registrará en un día no laboral."
                } else {
                    "Este horario no está disponible: la fecha seleccionada es un día no laboral."
                },
                requiresAdminOverride = true
            )
        }

        // 5. Working hours check covering full service duration (requires admin override)
        val openMin = settings.openHour * 60 + settings.openMinute
        val closeMin = settings.closeHour * 60 + settings.closeMinute
        if (s < openMin || e > closeMin) {
            val hoursLabel = "${formatTime12h(settings.openHour, settings.openMinute)} – ${formatTime12h(settings.closeHour, settings.closeMinute)}"
            val detail = if (s < openMin) {
                "La hora de inicio está antes de la apertura ($hoursLabel)."
            } else {
                "El servicio ($serviceDurationMinutes min) finaliza después del cierre ($hoursLabel)."
            }
            return SlotValidationResult(
                isValid = allowOutsideHoursOverride,
                conflictType = SlotConflictType.OUTSIDE_HOURS,
                message = if (allowOutsideHoursOverride) {
                    "Autorización activa: fuera del horario habitual ($hoursLabel)."
                } else {
                    "Fuera del horario laboral. $detail"
                },
                requiresAdminOverride = true
            )
        }

        return SlotValidationResult(isValid = true, conflictType = SlotConflictType.NONE)
    }

    fun bookingSlotsForDate(dateIso: String, serviceDurationMinutes: Int, excludeAppointmentId: Long? = null): List<SlotAvailability> {
        val candidateStarts = listOf(
            9 to 0, 10 to 0, 11 to 30, 14 to 0, 15 to 0, 16 to 30, 17 to 30, 18 to 30
        )
        return candidateStarts.map { (h, m) ->
            val validation = validateSlotForDate(
                dateIso = dateIso,
                hour = h,
                minute = m,
                serviceDurationMinutes = serviceDurationMinutes,
                excludeAppointmentId = excludeAppointmentId,
                allowOutsideHoursOverride = false
            )
            SlotAvailability(
                hour = h,
                minute = m,
                label = formatTime12h(h, m),
                isAvailable = validation.isValid
            )
        }
    }

    fun todayIncome(dateIso: String): Int =
        realAppointmentsForDate(dateIso).sumOf { it.appointment.price }

    fun collectedIncomeForDate(dateIso: String): Int =
        appointments
            .filter {
                !it.isDemo &&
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
    private val selectedDateFlow = MutableStateFlow(currentIsoDate())
    private val lastConfirmedFlow = MutableStateFlow<Long?>(null)
    private val snackbarFlow = MutableStateFlow<String?>(null)
    private val isReadyFlow = MutableStateFlow(false)
    private val isSyncingFlow = MutableStateFlow(false)
    private val cloudErrorFlow = MutableStateFlow<String?>(null)
    private val isOnlineFlow: StateFlow<Boolean> = (networkMonitor?.isOnline ?: flowOf(true))
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = networkMonitor?.isCurrentlyOnline() ?: true
        )

    private val listenerJobs = mutableListOf<Job>()
    private val syncMutex = Mutex()
    private var hasCloudCopy = false

    init {
        viewModelScope.launch {
            // 1. Always initialize local Room storage first so app works immediately offline
            repository.ensureSeeded()
            migrateLegacyBusinessNameIfNeeded()
            isReadyFlow.value = true

            // 2. Compare with the cloud now and every time the connection returns
            isOnlineFlow.collect { online ->
                if (online) syncWithCloud()
            }
        }
    }

    /** Downloads the cloud copy first and then uploads only what was changed on this phone. */
    private suspend fun syncWithCloud(): Boolean {
        val sync = firestoreSync ?: return false
        val uid = currentUserId?.takeIf { it.isNotBlank() } ?: return false
        return syncMutex.withLock {
            isSyncingFlow.value = true
            try {
                val snapshot = sync.fetchAll(uid).getOrElse { err ->
                    cloudErrorFlow.value = err.message ?: "No se pudo conectar con la nube."
                    return@withLock false
                }
                repository.applyCloudSnapshot(snapshot)
                hasCloudCopy = true
                migrateLegacyBusinessNameIfNeeded()
                if (listenerJobs.isEmpty() || listenerJobs.any { !it.isActive }) startCloudListeners(uid)
                uploadPending(sync)
            } finally {
                isSyncingFlow.value = false
            }
        }
    }

    /** Call it holding [syncMutex]. */
    private suspend fun uploadPending(sync: FirestoreSyncRepository): Boolean {
        val error = repository.pushPending { change, record ->
            if (isOnlineFlow.value) sync.push(change, record)
            else Result.failure(IllegalStateException("Sin conexión"))
        }
        cloudErrorFlow.value = error?.let { it.message ?: "Error al sincronizar" }
        if (error == null) repository.setBackupLabel(backupLabelNow())
        return error == null
    }

    private fun backupLabelNow(): String =
        "Hoy, ${SimpleDateFormat("hh:mm a", Locale.US).format(Date())}"

    /** The edit is already stored and marked as pending; offline, it goes up when the connection returns. */
    private fun uploadChanges() {
        val sync = firestoreSync ?: return
        if (currentUserId.isNullOrBlank() || !isOnlineFlow.value) return
        viewModelScope.launch {
            if (hasCloudCopy) syncMutex.withLock { uploadPending(sync) } else syncWithCloud()
        }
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
            repository.applyCloudClients(list)
        }
        launchListener("services", sync.observeServices(uid)) { list ->
            repository.applyCloudServices(list)
        }
        launchListener("appointments", sync.observeAppointments(uid)) { list ->
            repository.applyCloudAppointments(list)
        }
        launchListener("timeBlocks", sync.observeTimeBlocks(uid)) { list ->
            repository.applyCloudTimeBlocks(list)
        }
        launchListener("settings", sync.observeSettings(uid)) { remoteSettings ->
            if (remoteSettings != null) {
                repository.applyCloudSettings(remoteSettings)
                if (migrateLegacyBusinessNameIfNeeded()) uploadChanges()
            }
        }
    }

    /** Migrates the old default business name to "very NAILS" without touching custom names. */
    private suspend fun migrateLegacyBusinessNameIfNeeded(): Boolean {
        val current = repository.getSettings() ?: return false
        if (current.businessName.trim().equals("BELFOSA NAILS", ignoreCase = true)) {
            repository.saveSettings(current.copy(businessName = "very NAILS"))
            return true
        }
        return false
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
        repository.pendingCount,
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

    fun syncNow(silent: Boolean = false) {
        if (isSyncingFlow.value) return
        if (!isOnlineFlow.value) {
            if (!silent) {
                snackbarFlow.value = "Sin conexión. Tus datos siguen guardados en este teléfono."
            }
            return
        }
        viewModelScope.launch {
            if (firestoreSync != null && !currentUserId.isNullOrBlank()) {
                val synced = syncWithCloud()
                if (!silent) {
                    snackbarFlow.value = if (synced) "Sincronizado en la nube"
                    else "Guardado en el teléfono; se sincronizará al volver la conexión."
                }
            } else {
                repository.setBackupLabel(backupLabelNow())
                if (!silent) snackbarFlow.value = "Respaldo local verificado."
            }
        }
    }

    suspend fun flushBeforeSignOut() {
        stopCloudListeners()
        val sync = firestoreSync ?: return
        // Without a cloud copy to compare with, changes stay queued on this phone for the next sign-in.
        if (hasCloudCopy && isOnlineFlow.value) syncMutex.withLock { uploadPending(sync) }
        // Signing in again must compare with the cloud before uploading anything.
        hasCloudCopy = false
    }

    /**
     * Deletes the cloud data and then runs [deletePhoneDataAndLogin]. The login goes last because
     * without it the cloud rejects the deletion. Syncing stays blocked so nothing is uploaded again.
     */
    suspend fun deleteAccount(deletePhoneDataAndLogin: suspend () -> Unit): Result<Unit> {
        val sync = firestoreSync
        val uid = currentUserId
        if (sync == null || uid.isNullOrBlank()) {
            return Result.failure(IllegalStateException("No hay una cuenta conectada."))
        }
        stopCloudListeners()
        return syncMutex.withLock {
            sync.deleteAll(uid).mapCatching {
                hasCloudCopy = false
                deletePhoneDataAndLogin()
                // This model outlives the session; stop it so it never syncs the deleted account.
                viewModelScope.cancel()
                runCatching { sync.clearPhoneCache() }
                    .onFailure { Log.w("BelfosaVM", "Could not clear the Firestore cache", it) }
                Unit
            }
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
                repository.restoreBackup(payload)
                uploadChanges()
                snackbarFlow.value = "Copia restaurada (${payload.totalRecords} registros)"
            }.onFailure {
                val brand = uiState.value.settings.businessName.ifBlank { "este estudio" }
                snackbarFlow.value = "El archivo seleccionado no es un respaldo válido de $brand."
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
        status: AppointmentStatus = AppointmentStatus.CONFIRMADA,
        allowOutsideHoursOverride: Boolean = false,
        onError: ((String) -> Unit)? = null,
        onSaved: (Long) -> Unit
    ) {
        if (status != AppointmentStatus.CANCELADA) {
            val validation = uiState.value.validateSlotForDate(
                dateIso = dateIso,
                hour = hour,
                minute = minute,
                serviceDurationMinutes = durationMinutes,
                excludeAppointmentId = existingId?.takeIf { it > 0L },
                allowOutsideHoursOverride = allowOutsideHoursOverride
            )
            if (!validation.isValid) {
                val msg = validation.message ?: "El horario seleccionado no está disponible."
                snackbarFlow.value = msg
                onError?.invoke(msg)
                return
            }
        }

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
                        status = status.name,
                        notes = notes.trim()
                    )
                repository.updateAppointment(updated)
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
                    status = status.name,
                    paymentStatus = PaymentStatus.PENDIENTE.name,
                    notes = notes.trim()
                )
                repository.addAppointment(toInsert)
            }
            lastConfirmedFlow.value = id
            selectedDateFlow.value = dateIso
            uploadChanges()
            onSaved(id)
        }
    }

    fun updateAppointmentStatus(appointment: AppointmentEntity, status: AppointmentStatus) {
        viewModelScope.launch {
            val updated = appointment.copy(status = status.name)
            repository.updateAppointment(updated)
            uploadChanges()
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
            uploadChanges()
            snackbarFlow.value = "Pago registrado (${method.label})"
        }
    }

    fun addClient(
        name: String,
        phone: String,
        notes: String,
        onCreated: ((Long) -> Unit)? = null,
        onError: ((String) -> Unit)? = null
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            val msg = "El nombre completo de la clienta es obligatorio"
            snackbarFlow.value = msg
            onError?.invoke(msg)
            return
        }
        viewModelScope.launch {
            runCatching {
                val entity = ClientEntity(
                    name = cleanName,
                    phone = phone.trim(),
                    notes = notes.trim(),
                    memberSince = currentMonthYearShortEs(),
                    isArchived = false,
                    isDemo = false
                )
                val id = repository.addClient(entity)
                uploadChanges()
                snackbarFlow.value = "Clienta agregada correctamente"
                onCreated?.invoke(id)
            }.onFailure { err ->
                val msg = err.message ?: "No se pudo guardar la clienta"
                snackbarFlow.value = msg
                onError?.invoke(msg)
            }
        }
    }

    fun updateClient(
        client: ClientEntity,
        onError: ((String) -> Unit)? = null,
        onUpdated: (() -> Unit)? = null
    ) {
        val cleanName = client.name.trim()
        if (cleanName.isEmpty()) {
            val msg = "El nombre completo de la clienta no puede estar vacío"
            snackbarFlow.value = msg
            onError?.invoke(msg)
            return
        }
        val cleaned = client.copy(
            name = cleanName,
            phone = client.phone.trim(),
            notes = client.notes.trim()
        )
        viewModelScope.launch {
            runCatching {
                repository.updateClient(cleaned)
                uploadChanges()
                snackbarFlow.value = "Clienta actualizada correctamente"
                onUpdated?.invoke()
            }.onFailure { err ->
                val msg = err.message ?: "No se pudieron guardar los cambios de la clienta"
                snackbarFlow.value = msg
                onError?.invoke(msg)
            }
        }
    }

    fun deleteOrArchiveClient(
        client: ClientEntity,
        onCompleted: ((archived: Boolean) -> Unit)? = null
    ) {
        viewModelScope.launch {
            runCatching {
                val realCount = repository.countRealAppointmentsForClient(client.id)
                if (client.isDemo && realCount == 0) {
                    repository.deleteDemoAppointmentsForClient(client.id)
                    repository.deleteClient(client)
                    uploadChanges()
                    snackbarFlow.value = "Clienta de demostración eliminada sin afectar datos reales."
                    onCompleted?.invoke(false)
                } else if (realCount > 0) {
                    val archived = client.copy(isArchived = true)
                    repository.updateClient(archived)
                    uploadChanges()
                    snackbarFlow.value = "Clienta archivada. Se conservaron $realCount cita(s) e historial de pagos."
                    onCompleted?.invoke(true)
                } else {
                    repository.deleteClient(client)
                    uploadChanges()
                    snackbarFlow.value = "Clienta eliminada permanentemente"
                    onCompleted?.invoke(false)
                }
            }.onFailure { err ->
                snackbarFlow.value = err.message ?: "No se pudo completar la acción sobre la clienta"
            }
        }
    }

    fun restoreClient(client: ClientEntity, onRestored: (() -> Unit)? = null) {
        viewModelScope.launch {
            runCatching {
                val restored = client.copy(isArchived = false)
                repository.updateClient(restored)
                uploadChanges()
                snackbarFlow.value = "Clienta reactivada correctamente"
                onRestored?.invoke()
            }.onFailure { err ->
                snackbarFlow.value = err.message ?: "No se pudo reactivar la clienta"
            }
        }
    }

    fun saveService(service: ServiceEntity) {
        viewModelScope.launch {
            if (service.id == 0L) {
                repository.addService(service.copy(isDemo = false))
                snackbarFlow.value = "Servicio agregado"
            } else {
                repository.updateService(service)
                snackbarFlow.value = "Servicio actualizado"
            }
            uploadChanges()
        }
    }

    fun deleteOrDeactivateService(service: ServiceEntity) {
        viewModelScope.launch {
            runCatching {
                val realCount = repository.countRealAppointmentsForService(service.id)
                if (service.isDemo && realCount == 0) {
                    repository.deleteDemoAppointmentsForService(service.id)
                    repository.deleteService(service)
                    uploadChanges()
                    snackbarFlow.value = "Servicio de demostración eliminado sin afectar datos reales."
                } else if (realCount > 0) {
                    val deactivated = service.copy(isActive = false)
                    repository.updateService(deactivated)
                    uploadChanges()
                    snackbarFlow.value = "Servicio desactivado para proteger $realCount cita(s) reales."
                } else {
                    repository.deleteService(service)
                    uploadChanges()
                    snackbarFlow.value = "Servicio eliminado"
                }
            }.onFailure { err ->
                snackbarFlow.value = err.message ?: "No se pudo eliminar el servicio"
            }
        }
    }

    fun deleteDemoAppointment(appointment: AppointmentEntity, onDeleted: (() -> Unit)? = null) {
        if (!appointment.isDemo) {
            snackbarFlow.value = "Solo los registros de demostración pueden eliminarse con esta acción."
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.deleteAppointment(appointment)
                uploadChanges()
                snackbarFlow.value = "Cita de demostración eliminada."
                onDeleted?.invoke()
            }.onFailure { err ->
                snackbarFlow.value = err.message ?: "No se pudo eliminar el ejemplo"
            }
        }
    }

    fun clearAllDemoData(
        onBackupJson: ((String) -> String?)? = null,
        onCompleted: ((totalDeleted: Int, backupLocation: String?) -> Unit)? = null
    ) {
        viewModelScope.launch {
            runCatching {
                // 1. Always create a backup snapshot before mass cleanup
                val backupJson = exportBackupJson()
                val backupLocation = onBackupJson?.invoke(backupJson)

                // 2. Delete ONLY isDemo = true records in dependency-safe order
                val result = repository.deleteAllDemoRecords()

                // 3. Mirror deletions to Firestore if connected
                uploadChanges()

                snackbarFlow.value = if (result.totalDeleted > 0) {
                    val backupNote = if (!backupLocation.isNullOrBlank()) " (respaldo guardado)" else ""
                    "Se eliminaron ${result.totalDeleted} registro(s) de demostración$backupNote. Tus datos reales están intactos."
                } else {
                    "No hay registros de demostración para eliminar."
                }
                onCompleted?.invoke(result.totalDeleted, backupLocation)
            }.onFailure { err ->
                snackbarFlow.value = err.message ?: "No se pudieron eliminar los datos de demostración"
            }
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
                isFullDay = isFullDay,
                isDemo = false
            )
            repository.addTimeBlock(entity)
            uploadChanges()
            snackbarFlow.value = "Bloqueo guardado"
        }
    }

    fun deleteTimeBlock(block: TimeBlockEntity) {
        viewModelScope.launch {
            repository.deleteTimeBlock(block)
            uploadChanges()
            snackbarFlow.value = "Bloqueo eliminado"
        }
    }

    fun updateBusinessName(
        newName: String,
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        val cleanName = newName.trim().take(100)
        if (cleanName.isEmpty()) {
            val msg = "El nombre del negocio no puede estar vacío"
            snackbarFlow.value = msg
            onResult?.invoke(false, msg)
            return
        }
        viewModelScope.launch {
            runCatching {
                val current = repository.getSettings() ?: uiState.value.settings
                val updated = current.copy(businessName = cleanName)
                repository.saveSettings(updated)
                uploadChanges()
                val msg = "Nombre del negocio actualizado a \"$cleanName\""
                snackbarFlow.value = msg
                onResult?.invoke(true, msg)
            }.onFailure { err ->
                val msg = err.message ?: "No se pudo actualizar el nombre del negocio"
                snackbarFlow.value = msg
                onResult?.invoke(false, msg)
            }
        }
    }

    fun saveSettings(settings: SalonSettingsEntity, message: String = "Configuración guardada") {
        val cleanName = settings.businessName.trim().take(100)
        if (cleanName.isEmpty()) {
            snackbarFlow.value = "El nombre del negocio no puede estar vacío"
            return
        }
        val cleaned = settings.copy(businessName = cleanName)
        viewModelScope.launch {
            runCatching {
                repository.saveSettings(cleaned)
                uploadChanges()
                snackbarFlow.value = message
            }.onFailure { err ->
                snackbarFlow.value = err.message ?: "No se pudo guardar la configuración"
            }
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
