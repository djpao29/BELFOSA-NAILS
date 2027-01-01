package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class CloudSalonSnapshot(
    val clients: List<ClientEntity>,
    val services: List<ServiceEntity>,
    val appointments: List<AppointmentEntity>,
    val timeBlocks: List<TimeBlockEntity>,
    val settings: SalonSettingsEntity?
) {
    val totalRecords: Int
        get() = clients.size + services.size + appointments.size + timeBlocks.size + if (settings != null) 1 else 0
}

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Debes iniciar sesión con Google para sincronizar en la nube.")
    }

    private fun userRoot(uid: String): DocumentReference =
        db.collection("users").document(uid)

    fun observeClients(uid: String): Flow<List<ClientEntity>> = flow {
        val path = "users/$uid/clients"
        emitAll(
            userRoot(uid).collection("clients")
                .snapshots(MetadataChanges.INCLUDE)
                // The phone cache can be incomplete: only the server knows what was deleted.
                .filter { !it.metadata.isFromCache }
                .map { snap ->
                    snap.toObjects(FirestoreClient::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.toEntity() }
                }
                .catch { error ->
                    val fsErr = error.findFirestoreError()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeServices(uid: String): Flow<List<ServiceEntity>> = flow {
        val path = "users/$uid/services"
        emitAll(
            userRoot(uid).collection("services")
                .snapshots(MetadataChanges.INCLUDE)
                // The phone cache can be incomplete: only the server knows what was deleted.
                .filter { !it.metadata.isFromCache }
                .map { snap ->
                    snap.toObjects(FirestoreService::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.toEntity() }
                }
                .catch { error ->
                    val fsErr = error.findFirestoreError()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAppointments(uid: String): Flow<List<AppointmentEntity>> = flow {
        val path = "users/$uid/appointments"
        emitAll(
            userRoot(uid).collection("appointments")
                .snapshots(MetadataChanges.INCLUDE)
                // The phone cache can be incomplete: only the server knows what was deleted.
                .filter { !it.metadata.isFromCache }
                .map { snap ->
                    snap.toObjects(FirestoreAppointment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.toEntity() }
                }
                .catch { error ->
                    val fsErr = error.findFirestoreError()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTimeBlocks(uid: String): Flow<List<TimeBlockEntity>> = flow {
        val path = "users/$uid/timeBlocks"
        emitAll(
            userRoot(uid).collection("timeBlocks")
                .snapshots(MetadataChanges.INCLUDE)
                // The phone cache can be incomplete: only the server knows what was deleted.
                .filter { !it.metadata.isFromCache }
                .map { snap ->
                    snap.toObjects(FirestoreTimeBlock::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.toEntity() }
                }
                .catch { error ->
                    val fsErr = error.findFirestoreError()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSettings(uid: String): Flow<SalonSettingsEntity?> = flow {
        val path = "users/$uid/settings/salon"
        emitAll(
            userRoot(uid).collection("settings").document("salon")
                .snapshots(MetadataChanges.INCLUDE)
                // The phone cache can be incomplete: only the server knows what was deleted.
                .filter { !it.metadata.isFromCache }
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(FirestoreSalonSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.toEntity()
                }
                .catch { error ->
                    val fsErr = error.findFirestoreError()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Uploads one pending change; a null [record] deletes the document. It runs in a transaction
     * because Firestore fails it when offline, instead of keeping the write to send an old copy later.
     */
    suspend fun push(change: PendingChangeEntity, record: Any?): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = if (change.kind == SyncKind.SETTINGS) "salon" else change.recordId.toString()
        val ref = userRoot(uid).collection(change.kind).document(docId)
        return try {
            db.runTransaction { tx ->
                if (record == null) {
                    tx.delete(ref)
                } else if (tx.get(ref).exists()) {
                    tx.update(ref, record.toFirestoreMap(null))
                } else {
                    tx.set(ref, record.toFirestoreMap(uid))
                }
                true
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (record == null) OperationType.DELETE else OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    /** With [createFor] returns the full new document; without it, only the editable fields. */
    private fun Any.toFirestoreMap(createFor: String?): Map<String, Any> = when (this) {
        is ClientEntity -> createFor?.let { toFirestoreCreateMap(it) } ?: toFirestoreUpdateMap()
        is ServiceEntity -> createFor?.let { toFirestoreCreateMap(it) } ?: toFirestoreUpdateMap()
        is AppointmentEntity -> createFor?.let { toFirestoreCreateMap(it) } ?: toFirestoreUpdateMap()
        is TimeBlockEntity -> createFor?.let { toFirestoreCreateMap(it) } ?: toFirestoreUpdateMap()
        is SalonSettingsEntity -> createFor?.let { toFirestoreCreateMap(it) } ?: toFirestoreUpdateMap()
        else -> error("Tipo sin sincronización: ${this::class.java.simpleName}")
    }

    suspend fun fetchAll(uid: String): Result<CloudSalonSnapshot> {
        return try {
            val root = userRoot(uid)
            val clients = root.collection("clients").get(Source.SERVER).await()
                .toObjects(FirestoreClient::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .map { it.toEntity() }
            val services = root.collection("services").get(Source.SERVER).await()
                .toObjects(FirestoreService::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .map { it.toEntity() }
            val appointments = root.collection("appointments").get(Source.SERVER).await()
                .toObjects(FirestoreAppointment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .map { it.toEntity() }
            val blocks = root.collection("timeBlocks").get(Source.SERVER).await()
                .toObjects(FirestoreTimeBlock::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .map { it.toEntity() }
            val settingsSnap = root.collection("settings").document("salon").get(Source.SERVER).await()
            val settings = if (settingsSnap.exists()) {
                settingsSnap.toObject(FirestoreSalonSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.toEntity()
            } else null

            Result.success(CloudSalonSnapshot(clients, services, appointments, blocks, settings))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$uid")
            Result.failure(e)
        }
    }

    /**
     * Deletes every cloud record of [uid]. Transactions fail when offline, so success means the
     * server really deleted them; if it stops halfway, calling it again deletes the rest.
     */
    suspend fun deleteAll(uid: String): Result<Unit> {
        return try {
            listOf(SyncKind.CLIENTS, SyncKind.SERVICES, SyncKind.APPOINTMENTS, SyncKind.TIME_BLOCKS, SyncKind.SETTINGS)
                .flatMap { kind -> userRoot(uid).collection(kind).get(Source.SERVER).await().documents }
                .chunked(400) // Firestore accepts up to 500 writes per transaction.
                .forEach { docs ->
                    db.runTransaction { tx ->
                        docs.forEach { tx.delete(it.reference) }
                        true
                    }.await()
                }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }

    /** Removes the copy Firestore keeps on this phone. The repository cannot be used afterwards. */
    suspend fun clearPhoneCache() {
        db.terminate().await()
        db.clearPersistence().await()
    }

    private fun Throwable.findFirestoreError(): FirebaseFirestoreException? =
        generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
