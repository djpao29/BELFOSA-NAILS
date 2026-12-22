package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class FirestoreClient(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val name: String = "",
    val phone: String = "",
    val notes: String = "",
    val memberSince: String = "dic 2026",
    val avatarUrl: String = "",
    val baseVisitsCount: Long = 0L,
    val baseTotalSpent: Long = 0L,
    val archived: Boolean = false,
    val isDemo: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toEntity(): ClientEntity = ClientEntity(
        id = localId,
        name = name,
        phone = phone,
        notes = notes,
        memberSince = memberSince,
        avatarUrl = avatarUrl,
        baseVisitsCount = baseVisitsCount.toInt(),
        baseTotalSpent = baseTotalSpent.toInt(),
        isArchived = archived,
        isDemo = isDemo
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreService(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val name: String = "",
    val durationMinutes: Long = 60L,
    val price: Long = 0L,
    val active: Boolean = true,
    val imageKey: String = "",
    val isDemo: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toEntity(): ServiceEntity = ServiceEntity(
        id = localId,
        name = name,
        durationMinutes = durationMinutes.toInt(),
        price = price.toInt(),
        isActive = active,
        imageKey = imageKey,
        isDemo = isDemo
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreAppointment(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val clientId: Long = 0L,
    val serviceId: Long = 0L,
    val dateIso: String = "",
    val startHour: Long = 9L,
    val startMinute: Long = 0L,
    val durationMinutes: Long = 60L,
    val price: Long = 0L,
    val status: String = AppointmentStatus.CONFIRMADA.name,
    val paymentStatus: String = PaymentStatus.PENDIENTE.name,
    val paymentMethod: String = PaymentMethod.EFECTIVO.name,
    val notes: String = "",
    val isDemo: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toEntity(): AppointmentEntity {
        val safeStatus = enumValues<AppointmentStatus>().firstOrNull { it.name == status }?.name
            ?: AppointmentStatus.CONFIRMADA.name
        val safePayStatus = enumValues<PaymentStatus>().firstOrNull { it.name == paymentStatus }?.name
            ?: PaymentStatus.PENDIENTE.name
        val safePayMethod = enumValues<PaymentMethod>().firstOrNull { it.name == paymentMethod }?.name
            ?: PaymentMethod.EFECTIVO.name
        return AppointmentEntity(
            id = localId,
            clientId = clientId,
            serviceId = serviceId,
            dateIso = dateIso,
            startHour = startHour.toInt(),
            startMinute = startMinute.toInt(),
            durationMinutes = durationMinutes.toInt(),
            price = price.toInt(),
            status = safeStatus,
            paymentStatus = safePayStatus,
            paymentMethod = safePayMethod,
            notes = notes,
            isDemo = isDemo
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreTimeBlock(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val dateIso: String = "",
    val startHour: Long = 0L,
    val startMinute: Long = 0L,
    val endHour: Long = 23L,
    val endMinute: Long = 59L,
    val reason: String = "Horario bloqueado",
    val fullDay: Boolean = false,
    val isDemo: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toEntity(): TimeBlockEntity = TimeBlockEntity(
        id = localId,
        dateIso = dateIso,
        startHour = startHour.toInt(),
        startMinute = startMinute.toInt(),
        endHour = endHour.toInt(),
        endMinute = endMinute.toInt(),
        reason = reason,
        isFullDay = fullDay,
        isDemo = isDemo
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreSalonSettings(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val businessName: String = "BELFOSA NAILS",
    val currencyLabel: String = "Pesos (RD$)",
    val pinCode: String = "2026",
    val openHour: Long = 9L,
    val openMinute: Long = 0L,
    val closeHour: Long = 19L,
    val closeMinute: Long = 0L,
    val lunchStartHour: Long = 13L,
    val lunchStartMinute: Long = 0L,
    val lunchEndHour: Long = 14L,
    val lunchEndMinute: Long = 0L,
    val bufferMinutes: Long = 15L,
    val workingDaysCsv: String = "1,2,3,4,5,6",
    val notificationsEnabled: Boolean = true,
    val lastBackupLabel: String = "Sin respaldos aún",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toEntity(): SalonSettingsEntity = SalonSettingsEntity(
        id = 1,
        businessName = businessName,
        currencyLabel = currencyLabel,
        pinCode = pinCode,
        openHour = openHour.toInt(),
        openMinute = openMinute.toInt(),
        closeHour = closeHour.toInt(),
        closeMinute = closeMinute.toInt(),
        lunchStartHour = lunchStartHour.toInt(),
        lunchStartMinute = lunchStartMinute.toInt(),
        lunchEndHour = lunchEndHour.toInt(),
        lunchEndMinute = lunchEndMinute.toInt(),
        bufferMinutes = bufferMinutes.toInt(),
        workingDaysCsv = workingDaysCsv,
        notificationsEnabled = notificationsEnabled,
        lastBackupLabel = lastBackupLabel
    )
}

internal fun ClientEntity.toFirestoreCreateMap(userId: String): Map<String, Any> = mapOf(
    "userId" to userId,
    "localId" to id,
    "name" to name.trim().ifEmpty { "Clienta" }.take(120),
    "phone" to phone.trim().take(40),
    "notes" to notes.trim().take(1000),
    "memberSince" to memberSince.trim().take(40),
    "avatarUrl" to avatarUrl.trim().take(1024),
    "baseVisitsCount" to baseVisitsCount.coerceIn(0, 100000),
    "baseTotalSpent" to baseTotalSpent.coerceIn(0, 100000000),
    "archived" to isArchived,
    "isDemo" to isDemo,
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
)

internal fun ClientEntity.toFirestoreUpdateMap(): Map<String, Any> = mapOf(
    "name" to name.trim().ifEmpty { "Clienta" }.take(120),
    "phone" to phone.trim().take(40),
    "notes" to notes.trim().take(1000),
    "memberSince" to memberSince.trim().take(40),
    "avatarUrl" to avatarUrl.trim().take(1024),
    "baseVisitsCount" to baseVisitsCount.coerceIn(0, 100000),
    "baseTotalSpent" to baseTotalSpent.coerceIn(0, 100000000),
    "archived" to isArchived,
    "isDemo" to isDemo,
    "updatedAt" to FieldValue.serverTimestamp()
)

internal fun ServiceEntity.toFirestoreCreateMap(userId: String): Map<String, Any> = mapOf(
    "userId" to userId,
    "localId" to id,
    "name" to name.trim().ifEmpty { "Servicio" }.take(120),
    "durationMinutes" to durationMinutes.coerceIn(5, 600),
    "price" to price.coerceIn(0, 10000000),
    "active" to isActive,
    "imageKey" to imageKey.trim().take(60),
    "isDemo" to isDemo,
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
)

internal fun ServiceEntity.toFirestoreUpdateMap(): Map<String, Any> = mapOf(
    "name" to name.trim().ifEmpty { "Servicio" }.take(120),
    "durationMinutes" to durationMinutes.coerceIn(5, 600),
    "price" to price.coerceIn(0, 10000000),
    "active" to isActive,
    "imageKey" to imageKey.trim().take(60),
    "isDemo" to isDemo,
    "updatedAt" to FieldValue.serverTimestamp()
)

internal fun AppointmentEntity.toFirestoreCreateMap(userId: String): Map<String, Any> = mapOf(
    "userId" to userId,
    "localId" to id,
    "clientId" to clientId.coerceAtLeast(1L),
    "serviceId" to serviceId.coerceAtLeast(1L),
    "dateIso" to dateIso,
    "startHour" to startHour.coerceIn(0, 23),
    "startMinute" to startMinute.coerceIn(0, 59),
    "durationMinutes" to durationMinutes.coerceIn(5, 600),
    "price" to price.coerceIn(0, 10000000),
    "status" to (enumValues<AppointmentStatus>().firstOrNull { it.name == status }?.name ?: AppointmentStatus.CONFIRMADA.name),
    "paymentStatus" to (enumValues<PaymentStatus>().firstOrNull { it.name == paymentStatus }?.name ?: PaymentStatus.PENDIENTE.name),
    "paymentMethod" to (enumValues<PaymentMethod>().firstOrNull { it.name == paymentMethod }?.name ?: PaymentMethod.EFECTIVO.name),
    "notes" to notes.trim().take(1000),
    "isDemo" to isDemo,
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
)

internal fun AppointmentEntity.toFirestoreUpdateMap(): Map<String, Any> = mapOf(
    "clientId" to clientId.coerceAtLeast(1L),
    "serviceId" to serviceId.coerceAtLeast(1L),
    "dateIso" to dateIso,
    "startHour" to startHour.coerceIn(0, 23),
    "startMinute" to startMinute.coerceIn(0, 59),
    "durationMinutes" to durationMinutes.coerceIn(5, 600),
    "price" to price.coerceIn(0, 10000000),
    "status" to (enumValues<AppointmentStatus>().firstOrNull { it.name == status }?.name ?: AppointmentStatus.CONFIRMADA.name),
    "paymentStatus" to (enumValues<PaymentStatus>().firstOrNull { it.name == paymentStatus }?.name ?: PaymentStatus.PENDIENTE.name),
    "paymentMethod" to (enumValues<PaymentMethod>().firstOrNull { it.name == paymentMethod }?.name ?: PaymentMethod.EFECTIVO.name),
    "notes" to notes.trim().take(1000),
    "isDemo" to isDemo,
    "updatedAt" to FieldValue.serverTimestamp()
)

internal fun TimeBlockEntity.toFirestoreCreateMap(userId: String): Map<String, Any> = mapOf(
    "userId" to userId,
    "localId" to id,
    "dateIso" to dateIso,
    "startHour" to startHour.coerceIn(0, 23),
    "startMinute" to startMinute.coerceIn(0, 59),
    "endHour" to endHour.coerceIn(0, 23),
    "endMinute" to endMinute.coerceIn(0, 59),
    "reason" to reason.trim().ifEmpty { "Horario bloqueado" }.take(200),
    "fullDay" to isFullDay,
    "isDemo" to isDemo,
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
)

internal fun TimeBlockEntity.toFirestoreUpdateMap(): Map<String, Any> = mapOf(
    "dateIso" to dateIso,
    "startHour" to startHour.coerceIn(0, 23),
    "startMinute" to startMinute.coerceIn(0, 59),
    "endHour" to endHour.coerceIn(0, 23),
    "endMinute" to endMinute.coerceIn(0, 59),
    "reason" to reason.trim().ifEmpty { "Horario bloqueado" }.take(200),
    "fullDay" to isFullDay,
    "isDemo" to isDemo,
    "updatedAt" to FieldValue.serverTimestamp()
)

internal fun SalonSettingsEntity.toFirestoreCreateMap(userId: String): Map<String, Any> {
    val safePin = pinCode.filter { it.isDigit() }.let {
        if (it.length in 4..6) it else "2026"
    }
    return mapOf(
        "userId" to userId,
        "businessName" to businessName.trim().ifEmpty { "BELFOSA NAILS" }.take(100),
        "currencyLabel" to currencyLabel.trim().ifEmpty { "Pesos (RD$)" }.take(40),
        "pinCode" to safePin,
        "openHour" to openHour.coerceIn(0, 23),
        "openMinute" to openMinute.coerceIn(0, 59),
        "closeHour" to closeHour.coerceIn(0, 23),
        "closeMinute" to closeMinute.coerceIn(0, 59),
        "lunchStartHour" to lunchStartHour.coerceIn(0, 23),
        "lunchStartMinute" to lunchStartMinute.coerceIn(0, 59),
        "lunchEndHour" to lunchEndHour.coerceIn(0, 23),
        "lunchEndMinute" to lunchEndMinute.coerceIn(0, 59),
        "bufferMinutes" to bufferMinutes.coerceIn(0, 180),
        "workingDaysCsv" to workingDaysCsv.ifBlank { "1,2,3,4,5,6" }.take(30),
        "notificationsEnabled" to notificationsEnabled,
        "lastBackupLabel" to lastBackupLabel.take(80),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

internal fun SalonSettingsEntity.toFirestoreUpdateMap(): Map<String, Any> {
    val safePin = pinCode.filter { it.isDigit() }.let {
        if (it.length in 4..6) it else "2026"
    }
    return mapOf(
        "businessName" to businessName.trim().ifEmpty { "BELFOSA NAILS" }.take(100),
        "currencyLabel" to currencyLabel.trim().ifEmpty { "Pesos (RD$)" }.take(40),
        "pinCode" to safePin,
        "openHour" to openHour.coerceIn(0, 23),
        "openMinute" to openMinute.coerceIn(0, 59),
        "closeHour" to closeHour.coerceIn(0, 23),
        "closeMinute" to closeMinute.coerceIn(0, 59),
        "lunchStartHour" to lunchStartHour.coerceIn(0, 23),
        "lunchStartMinute" to lunchStartMinute.coerceIn(0, 59),
        "lunchEndHour" to lunchEndHour.coerceIn(0, 23),
        "lunchEndMinute" to lunchEndMinute.coerceIn(0, 59),
        "bufferMinutes" to bufferMinutes.coerceIn(0, 180),
        "workingDaysCsv" to workingDaysCsv.ifBlank { "1,2,3,4,5,6" }.take(30),
        "notificationsEnabled" to notificationsEnabled,
        "lastBackupLabel" to lastBackupLabel.take(80),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
