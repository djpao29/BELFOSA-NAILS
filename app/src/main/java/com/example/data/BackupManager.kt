package com.example.data

import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val clients: List<ClientEntity>,
    val services: List<ServiceEntity>,
    val appointments: List<AppointmentEntity>,
    val timeBlocks: List<TimeBlockEntity>,
    val settings: SalonSettingsEntity?
) {
    val totalRecords: Int
        get() = clients.size + services.size + appointments.size + timeBlocks.size + if (settings != null) 1 else 0
}

object BackupManager {
    private const val BACKUP_FORMAT = "belfosa-nails-backup"
    private const val BACKUP_VERSION = 1

    fun exportToJson(
        clients: List<ClientEntity>,
        services: List<ServiceEntity>,
        appointments: List<AppointmentEntity>,
        timeBlocks: List<TimeBlockEntity>,
        settings: SalonSettingsEntity
    ): String {
        val root = JSONObject().apply {
            put("format", BACKUP_FORMAT)
            put("version", BACKUP_VERSION)
            put("exportedAtMillis", System.currentTimeMillis())
            put("clients", JSONArray().apply {
                clients.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("phone", c.phone)
                        put("notes", c.notes)
                        put("memberSince", c.memberSince)
                        put("avatarUrl", c.avatarUrl)
                        put("baseVisitsCount", c.baseVisitsCount)
                        put("baseTotalSpent", c.baseTotalSpent)
                        put("isArchived", c.isArchived)
                        put("isDemo", c.isDemo)
                    })
                }
            })
            put("services", JSONArray().apply {
                services.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("name", s.name)
                        put("durationMinutes", s.durationMinutes)
                        put("price", s.price)
                        put("isActive", s.isActive)
                        put("imageKey", s.imageKey)
                        put("isDemo", s.isDemo)
                    })
                }
            })
            put("appointments", JSONArray().apply {
                appointments.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("clientId", a.clientId)
                        put("serviceId", a.serviceId)
                        put("dateIso", a.dateIso)
                        put("startHour", a.startHour)
                        put("startMinute", a.startMinute)
                        put("durationMinutes", a.durationMinutes)
                        put("price", a.price)
                        put("status", a.status)
                        put("paymentStatus", a.paymentStatus)
                        put("paymentMethod", a.paymentMethod)
                        put("notes", a.notes)
                        put("isDemo", a.isDemo)
                    })
                }
            })
            put("timeBlocks", JSONArray().apply {
                timeBlocks.forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id)
                        put("dateIso", b.dateIso)
                        put("startHour", b.startHour)
                        put("startMinute", b.startMinute)
                        put("endHour", b.endHour)
                        put("endMinute", b.endMinute)
                        put("reason", b.reason)
                        put("isFullDay", b.isFullDay)
                        put("isDemo", b.isDemo)
                    })
                }
            })
            put("settings", JSONObject().apply {
                put("businessName", settings.businessName)
                put("currencyLabel", settings.currencyLabel)
                put("pinCode", settings.pinCode)
                put("openHour", settings.openHour)
                put("openMinute", settings.openMinute)
                put("closeHour", settings.closeHour)
                put("closeMinute", settings.closeMinute)
                put("lunchStartHour", settings.lunchStartHour)
                put("lunchStartMinute", settings.lunchStartMinute)
                put("lunchEndHour", settings.lunchEndHour)
                put("lunchEndMinute", settings.lunchEndMinute)
                put("bufferMinutes", settings.bufferMinutes)
                put("workingDaysCsv", settings.workingDaysCsv)
                put("notificationsEnabled", settings.notificationsEnabled)
                put("lastBackupLabel", settings.lastBackupLabel)
            })
        }
        return root.toString(2)
    }

    fun importFromJson(rawJson: String): Result<BackupPayload> = runCatching {
        val root = JSONObject(rawJson)
        val clientsArr = root.optJSONArray("clients") ?: JSONArray()
        val clients = (0 until clientsArr.length()).mapNotNull { i ->
            val obj = clientsArr.optJSONObject(i) ?: return@mapNotNull null
            ClientEntity(
                id = obj.optLong("id", (i + 1).toLong()),
                name = obj.optString("name", "Clienta"),
                phone = obj.optString("phone", ""),
                notes = obj.optString("notes", ""),
                memberSince = obj.optString("memberSince", "dic 2026"),
                avatarUrl = obj.optString("avatarUrl", ""),
                baseVisitsCount = obj.optInt("baseVisitsCount", 0),
                baseTotalSpent = obj.optInt("baseTotalSpent", 0),
                isArchived = obj.optBoolean("isArchived", obj.optBoolean("archived", false)),
                isDemo = obj.optBoolean("isDemo", obj.optBoolean("is_demo", false))
            )
        }

        val servicesArr = root.optJSONArray("services") ?: JSONArray()
        val services = (0 until servicesArr.length()).mapNotNull { i ->
            val obj = servicesArr.optJSONObject(i) ?: return@mapNotNull null
            ServiceEntity(
                id = obj.optLong("id", (i + 1).toLong()),
                name = obj.optString("name", "Servicio"),
                durationMinutes = obj.optInt("durationMinutes", 60),
                price = obj.optInt("price", 0),
                isActive = obj.optBoolean("isActive", obj.optBoolean("active", true)),
                imageKey = obj.optString("imageKey", ""),
                isDemo = obj.optBoolean("isDemo", obj.optBoolean("is_demo", false))
            )
        }

        val fallbackDateIso = com.example.util.currentIsoDate()
        val apptsArr = root.optJSONArray("appointments") ?: JSONArray()
        val appointments = (0 until apptsArr.length()).mapNotNull { i ->
            val obj = apptsArr.optJSONObject(i) ?: return@mapNotNull null
            val rawStatus = obj.optString("status", AppointmentStatus.CONFIRMADA.name)
            val rawPayStatus = obj.optString("paymentStatus", PaymentStatus.PENDIENTE.name)
            val rawPayMethod = obj.optString("paymentMethod", PaymentMethod.EFECTIVO.name)
            AppointmentEntity(
                id = obj.optLong("id", (i + 1).toLong()),
                clientId = obj.optLong("clientId", 1L),
                serviceId = obj.optLong("serviceId", 1L),
                dateIso = obj.optString("dateIso", fallbackDateIso),
                startHour = obj.optInt("startHour", 9),
                startMinute = obj.optInt("startMinute", 0),
                durationMinutes = obj.optInt("durationMinutes", 60),
                price = obj.optInt("price", 0),
                status = enumValues<AppointmentStatus>().firstOrNull { it.name == rawStatus }?.name
                    ?: AppointmentStatus.CONFIRMADA.name,
                paymentStatus = enumValues<PaymentStatus>().firstOrNull { it.name == rawPayStatus }?.name
                    ?: PaymentStatus.PENDIENTE.name,
                paymentMethod = enumValues<PaymentMethod>().firstOrNull { it.name == rawPayMethod }?.name
                    ?: PaymentMethod.EFECTIVO.name,
                notes = obj.optString("notes", ""),
                isDemo = obj.optBoolean("isDemo", obj.optBoolean("is_demo", false))
            )
        }

        val blocksArr = root.optJSONArray("timeBlocks") ?: JSONArray()
        val blocks = (0 until blocksArr.length()).mapNotNull { i ->
            val obj = blocksArr.optJSONObject(i) ?: return@mapNotNull null
            TimeBlockEntity(
                id = obj.optLong("id", (i + 1).toLong()),
                dateIso = obj.optString("dateIso", fallbackDateIso),
                startHour = obj.optInt("startHour", 0),
                startMinute = obj.optInt("startMinute", 0),
                endHour = obj.optInt("endHour", 23),
                endMinute = obj.optInt("endMinute", 59),
                reason = obj.optString("reason", "Horario bloqueado"),
                isFullDay = obj.optBoolean("isFullDay", obj.optBoolean("fullDay", false)),
                isDemo = obj.optBoolean("isDemo", obj.optBoolean("is_demo", false))
            )
        }

        val settingsObj = root.optJSONObject("settings")
        val settings = settingsObj?.let { s ->
            SalonSettingsEntity(
                id = 1,
                businessName = s.optString("businessName", "BELFOSA NAILS"),
                currencyLabel = s.optString("currencyLabel", "Pesos (RD$)"),
                pinCode = s.optString("pinCode", "2026").filter { it.isDigit() }.let {
                    if (it.length in 4..6) it else "2026"
                },
                openHour = s.optInt("openHour", 9),
                openMinute = s.optInt("openMinute", 0),
                closeHour = s.optInt("closeHour", 19),
                closeMinute = s.optInt("closeMinute", 0),
                lunchStartHour = s.optInt("lunchStartHour", 13),
                lunchStartMinute = s.optInt("lunchStartMinute", 0),
                lunchEndHour = s.optInt("lunchEndHour", 14),
                lunchEndMinute = s.optInt("lunchEndMinute", 0),
                bufferMinutes = s.optInt("bufferMinutes", 15),
                workingDaysCsv = s.optString("workingDaysCsv", "1,2,3,4,5,6"),
                notificationsEnabled = s.optBoolean("notificationsEnabled", true),
                lastBackupLabel = s.optString("lastBackupLabel", "Restaurado")
            )
        }

        BackupPayload(
            clients = clients,
            services = services,
            appointments = appointments,
            timeBlocks = blocks,
            settings = settings
        )
    }
}
