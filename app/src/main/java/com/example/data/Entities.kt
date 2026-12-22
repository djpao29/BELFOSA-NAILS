package com.example.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AppointmentStatus(val label: String) {
    CONFIRMADA("Confirmada"),
    PENDIENTE("Pendiente"),
    COMPLETADA("Completada"),
    CANCELADA("Cancelada")
}

enum class PaymentStatus(val label: String) {
    PENDIENTE("Pendiente de cobro"),
    PAGADO("Pagado")
}

enum class PaymentMethod(val label: String) {
    EFECTIVO("Efectivo"),
    TRANSFERENCIA("Transferencia"),
    TARJETA("Tarjeta")
}

@Entity(tableName = "clients")
data class ClientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String,
    val notes: String = "",
    val memberSince: String = "dic 2026",
    val avatarUrl: String = "",
    val baseVisitsCount: Int = 0,
    val baseTotalSpent: Int = 0,
    @ColumnInfo(defaultValue = "0") val isArchived: Boolean = false,
    @ColumnInfo(name = "is_demo", defaultValue = "0") val isDemo: Boolean = false
)

@Entity(tableName = "services")
data class ServiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val durationMinutes: Int,
    val price: Int,
    val isActive: Boolean = true,
    val imageKey: String = "",
    @ColumnInfo(name = "is_demo", defaultValue = "0") val isDemo: Boolean = false
)

@Entity(tableName = "appointments")
data class AppointmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val clientId: Long,
    val serviceId: Long,
    val dateIso: String,
    val startHour: Int,
    val startMinute: Int,
    val durationMinutes: Int,
    val price: Int,
    val status: String = AppointmentStatus.CONFIRMADA.name,
    val paymentStatus: String = PaymentStatus.PENDIENTE.name,
    val paymentMethod: String = PaymentMethod.EFECTIVO.name,
    val notes: String = "",
    @ColumnInfo(name = "is_demo", defaultValue = "0") val isDemo: Boolean = false
)

@Entity(tableName = "time_blocks")
data class TimeBlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateIso: String,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val reason: String,
    val isFullDay: Boolean = false,
    @ColumnInfo(name = "is_demo", defaultValue = "0") val isDemo: Boolean = false
)

@Entity(tableName = "salon_settings")
data class SalonSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val businessName: String = "BELFOSA NAILS",
    val currencyLabel: String = "Pesos (RD$)",
    val pinCode: String = "2026",
    val openHour: Int = 9,
    val openMinute: Int = 0,
    val closeHour: Int = 19,
    val closeMinute: Int = 0,
    val lunchStartHour: Int = 13,
    val lunchStartMinute: Int = 0,
    val lunchEndHour: Int = 14,
    val lunchEndMinute: Int = 0,
    val bufferMinutes: Int = 15,
    val workingDaysCsv: String = "1,2,3,4,5,6",
    val notificationsEnabled: Boolean = true,
    val lastBackupLabel: String = "Sin respaldos aún"
)
