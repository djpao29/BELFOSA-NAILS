package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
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
                .snapshots()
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
                .snapshots()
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
                .snapshots()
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
                .snapshots()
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
                .snapshots()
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

    private suspend fun upsertDoc(
        docRef: DocumentReference,
        createPayload: Map<String, Any>,
        updatePayload: Map<String, Any>
    ): Result<Unit> {
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(updatePayload).await()
            } else {
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun upsertClient(client: ClientEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val ref = userRoot(uid).collection("clients").document(client.id.toString())
        return upsertDoc(ref, client.toFirestoreCreateMap(uid), client.toFirestoreUpdateMap())
    }

    suspend fun deleteClient(clientId: Long): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val ref = userRoot(uid).collection("clients").document(clientId.toString())
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun upsertService(service: ServiceEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val ref = userRoot(uid).collection("services").document(service.id.toString())
        return upsertDoc(ref, service.toFirestoreCreateMap(uid), service.toFirestoreUpdateMap())
    }

    suspend fun deleteService(serviceId: Long): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val ref = userRoot(uid).collection("services").document(serviceId.toString())
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun upsertAppointment(appointment: AppointmentEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val ref = userRoot(uid).collection("appointments").document(appointment.id.toString())
        return upsertDoc(ref, appointment.toFirestoreCreateMap(uid), appointment.toFirestoreUpdateMap())
    }

    suspend fun deleteAppointment(appointmentId: Long): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val ref = userRoot(uid).collection("appointments").document(appointmentId.toString())
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun upsertTimeBlock(block: TimeBlockEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val ref = userRoot(uid).collection("timeBlocks").document(block.id.toString())
        return upsertDoc(ref, block.toFirestoreCreateMap(uid), block.toFirestoreUpdateMap())
    }

    suspend fun deleteTimeBlock(blockId: Long): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val ref = userRoot(uid).collection("timeBlocks").document(blockId.toString())
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun upsertSettings(settings: SalonSettingsEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val ref = userRoot(uid).collection("settings").document("salon")
        return upsertDoc(ref, settings.toFirestoreCreateMap(uid), settings.toFirestoreUpdateMap())
    }

    suspend fun fetchAll(uid: String): Result<CloudSalonSnapshot> {
        return try {
            val root = userRoot(uid)
            val clients = root.collection("clients").get().await()
                .toObjects(FirestoreClient::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .map { it.toEntity() }
            val services = root.collection("services").get().await()
                .toObjects(FirestoreService::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .map { it.toEntity() }
            val appointments = root.collection("appointments").get().await()
                .toObjects(FirestoreAppointment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .map { it.toEntity() }
            val blocks = root.collection("timeBlocks").get().await()
                .toObjects(FirestoreTimeBlock::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .map { it.toEntity() }
            val settingsSnap = root.collection("settings").document("salon").get().await()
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

    suspend fun pushAll(
        clients: List<ClientEntity>,
        services: List<ServiceEntity>,
        appointments: List<AppointmentEntity>,
        blocks: List<TimeBlockEntity>,
        settings: SalonSettingsEntity
    ): Result<Int> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        return try {
            var count = 0
            clients.filter { it.id > 0L }.forEach {
                upsertClient(it).getOrThrow()
                count++
            }
            services.filter { it.id > 0L }.forEach {
                upsertService(it).getOrThrow()
                count++
            }
            appointments.filter { it.id > 0L }.forEach {
                upsertAppointment(it).getOrThrow()
                count++
            }
            blocks.filter { it.id > 0L }.forEach {
                upsertTimeBlock(it).getOrThrow()
                count++
            }
            upsertSettings(settings).getOrThrow()
            count++
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    private fun Throwable.findFirestoreError(): FirebaseFirestoreException? =
        generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
