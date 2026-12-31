package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Database(
    entities = [
        ClientEntity::class,
        ServiceEntity::class,
        AppointmentEntity::class,
        TimeBlockEntity::class,
        SalonSettingsEntity::class,
        PendingChangeEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class BelfosaDatabase : RoomDatabase() {
    abstract fun dao(): BelfosaDao

    companion object {
        private val instances = mutableMapOf<String, BelfosaDatabase>()

        private fun sanitizeDbKey(accountKey: String): String {
            val cleaned = accountKey.replace(Regex("[^a-zA-Z0-9_-]"), "").take(48)
            return cleaned.ifBlank { "default" }
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE clients ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE clients ADD COLUMN is_demo INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE services ADD COLUMN is_demo INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE appointments ADD COLUMN is_demo INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE time_blocks ADD COLUMN is_demo INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `pending_changes` (`kind` TEXT NOT NULL, `recordId` INTEGER NOT NULL, `version` INTEGER NOT NULL, `onlyIfMissing` INTEGER NOT NULL, PRIMARY KEY(`kind`, `recordId`))")
                // Older versions did not remember what was left to upload, so no record may be dropped yet.
                mapOf(
                    SyncKind.CLIENTS to "clients",
                    SyncKind.SERVICES to "services",
                    SyncKind.APPOINTMENTS to "appointments",
                    SyncKind.TIME_BLOCKS to "time_blocks",
                    SyncKind.SETTINGS to "salon_settings"
                ).forEach { (kind, table) ->
                    db.execSQL("INSERT INTO pending_changes (kind, recordId, version, onlyIfMissing) SELECT '$kind', id, 0, 1 FROM $table")
                }
            }
        }

        fun getInstance(context: Context, accountKey: String = "default"): BelfosaDatabase {
            val safeKey = sanitizeDbKey(accountKey)
            val dbName = if (safeKey == "default") "belfosa_nails.db" else "belfosa_nails_$safeKey.db"
            return synchronized(this) {
                instances[dbName] ?: Room.databaseBuilder(
                    context.applicationContext,
                    BelfosaDatabase::class.java,
                    dbName
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { instances[dbName] = it }
            }
        }
    }
}

object SeedData {
    /**
     * Runs strictly on a brand-new, empty installation (no settings and no records yet).
     * Once the owner cleans up demo records, settings remain in place so demo data is never re-inserted.
     */
    suspend fun seedIfEmpty(dao: BelfosaDao) = withContext(Dispatchers.IO) {
        val hasSettings = dao.getSettings() != null
        val hasAnyData = dao.countClients() > 0 ||
            dao.countServices() > 0 ||
            dao.countAppointments() > 0 ||
            dao.countTimeBlocks() > 0
        if (hasSettings || hasAnyData) return@withContext

        dao.upsertSettings(SalonSettingsEntity(lastBackupLabel = "Sin respaldos aún"))

        val todayIso = com.example.util.currentIsoDate()
        val memberSince = com.example.util.currentMonthYearShortEs()

        // 1 demo client (clearly flagged with isDemo = true; zero fake historical totals/phones)
        val demoClientId = dao.insertClient(
            ClientEntity(
                id = newRecordId(),
                name = "Clienta de ejemplo",
                phone = "",
                notes = "Registro de DEMOSTRACIÓN para conocer la ficha de clientas. Puedes eliminarlo cuando desees.",
                memberSince = memberSince,
                avatarUrl = "",
                baseVisitsCount = 0,
                baseTotalSpent = 0,
                isArchived = false,
                isDemo = true
            )
        )

        // 1 demo service (clearly flagged with isDemo = true)
        val demoServiceId = dao.insertService(
            ServiceEntity(
                id = newRecordId(),
                name = "Servicio de ejemplo",
                durationMinutes = 60,
                price = 1200,
                isActive = true,
                imageKey = "manicura",
                isDemo = true
            )
        )

        // 1 demo appointment with sample payment status (excluded from real revenue & stats)
        dao.insertAppointment(
            AppointmentEntity(
                id = newRecordId(),
                clientId = demoClientId,
                serviceId = demoServiceId,
                dateIso = todayIso,
                startHour = 10,
                startMinute = 0,
                durationMinutes = 60,
                price = 1200,
                status = AppointmentStatus.CONFIRMADA.name,
                paymentStatus = PaymentStatus.PAGADO.name,
                paymentMethod = PaymentMethod.EFECTIVO.name,
                notes = "Cita y pago de DEMOSTRACIÓN. No se contabiliza en ingresos reales ni estadísticas.",
                isDemo = true
            )
        )
    }
}
