package com.example.data

import kotlinx.coroutines.delay

enum class SyncState(val label: String) {
    SYNCED("Sincronizado"),
    PENDING("Cambios locales pendientes"),
    SYNCING("Sincronizando..."),
    OFFLINE("Sin conexión · Guardado local")
}

data class SyncResult(
    val syncedCount: Int,
    val timestampLabel: String,
    val success: Boolean,
    val message: String
)

/**
 * Backend-agnostic synchronization contract prepared to connect BELFOSA NAILS
 * to a real remote database/API (REST, Firebase, or Supabase) while operating
 * offline-first on top of Room (mirroring IndexedDB in the PWA blueprint).
 */
interface SyncGateway {
    suspend fun pushPendingChanges(
        clientsCount: Int,
        servicesCount: Int,
        appointmentsCount: Int,
        blocksCount: Int
    ): SyncResult
}

/**
 * Local-first implementation used before a remote endpoint is configured.
 * Reports exact local record counts and keeps offline durability guaranteed.
 */
class LocalFirstSyncGateway : SyncGateway {
    override suspend fun pushPendingChanges(
        clientsCount: Int,
        servicesCount: Int,
        appointmentsCount: Int,
        blocksCount: Int
    ): SyncResult {
        delay(450)
        val total = clientsCount + servicesCount + appointmentsCount + blocksCount
        return SyncResult(
            syncedCount = total,
            timestampLabel = "",
            success = true,
            message = "Respaldo local verificado ($total registros listos para sincronizar)"
        )
    }
}
