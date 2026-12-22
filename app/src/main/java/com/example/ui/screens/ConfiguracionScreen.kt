package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.SalonSettingsEntity
import com.example.data.SyncState
import com.example.ui.components.ContextualHeader
import com.example.ui.components.SyncStatusPill
import com.example.ui.theme.FueraHorario
import com.example.ui.theme.LightOutlineVariant
import com.example.ui.theme.LightPrimary
import com.example.ui.theme.LightPrimaryContainer
import com.example.ui.theme.LightSurface
import com.example.ui.theme.LightSurfaceContainerLow
import com.example.ui.theme.OnFueraHorario
import com.example.ui.theme.OnPendienteContainer
import com.example.util.formatTime12h

@Composable
fun ConfiguracionScreen(
    settings: SalonSettingsEntity,
    syncState: SyncState = SyncState.SYNCED,
    pendingChangesCount: Int = 0,
    userEmail: String = "",
    onSaveSettings: (SalonSettingsEntity, String) -> Unit,
    onSyncNow: () -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onBack: () -> Unit
) {
    var showPinDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val workingSet = remember(settings.workingDaysCsv) {
        settings.workingDaysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LightSurface)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ContextualHeader(title = "Configuración", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Negocio
            item {
                Column(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "NEGOCIO",
                        style = MaterialTheme.typography.labelMedium,
                        color = OnPendienteContainer
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = LightSurface,
                        border = BorderStroke(1.dp, LightOutlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingRow("Nombre del negocio") {
                                Text(settings.businessName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                            HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)
                            SettingRow("Moneda") {
                                Surface(shape = CircleShape, color = LightPrimaryContainer) {
                                    Text(
                                        text = settings.currencyLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Horarios de atención
            item {
                Column(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "HORARIOS DE ATENCIÓN",
                        style = MaterialTheme.typography.labelMedium,
                        color = OnPendienteContainer
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = LightSurface,
                        border = BorderStroke(1.dp, LightOutlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingRow("Apertura") {
                                Text(formatTime12h(settings.openHour, settings.openMinute), style = MaterialTheme.typography.labelMedium)
                            }
                            HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)
                            SettingRow("Cierre") {
                                Text(formatTime12h(settings.closeHour, settings.closeMinute), style = MaterialTheme.typography.labelMedium)
                            }
                            HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)
                            SettingRow("Horario de almuerzo") {
                                Text(
                                    "${formatTime12h(settings.lunchStartHour, settings.lunchStartMinute)} – ${formatTime12h(settings.lunchEndHour, settings.lunchEndMinute)}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)
                            SettingRow("Descanso entre citas") {
                                Text("${settings.bufferMinutes} minutos", style = MaterialTheme.typography.labelMedium)
                            }
                            HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Días laborables", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val days = listOf(1 to "L", 2 to "M", 3 to "X", 4 to "J", 5 to "V", 6 to "S", 7 to "D")
                                    days.forEach { (isoDay, letter) ->
                                        val active = workingSet.contains(isoDay)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(40.dp)
                                                .clip(CircleShape)
                                                .background(if (active) LightPrimary else FueraHorario)
                                                .clickable {
                                                    val updated = if (active && workingSet.size > 1) {
                                                        workingSet - isoDay
                                                    } else {
                                                        workingSet + isoDay
                                                    }
                                                    onSaveSettings(
                                                        settings.copy(workingDaysCsv = updated.sorted().joinToString(",")),
                                                        "Días laborables actualizados"
                                                    )
                                                }
                                                .testTag("workday_toggle_$isoDay"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = letter,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (active) MaterialTheme.colorScheme.onPrimary else OnFueraHorario
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Sistema y seguridad
            item {
                Column(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "SISTEMA Y SEGURIDAD",
                        style = MaterialTheme.typography.labelMedium,
                        color = OnPendienteContainer
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = LightSurface,
                        border = BorderStroke(1.dp, LightOutlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingRow(
                                label = "Notificaciones",
                                subtitle = "Recordatorios de citas"
                            ) {
                                Checkbox(
                                    checked = settings.notificationsEnabled,
                                    onCheckedChange = { checked ->
                                        onSaveSettings(
                                            settings.copy(notificationsEnabled = checked),
                                            if (checked) "Notificaciones activadas" else "Notificaciones desactivadas"
                                        )
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = LightPrimary),
                                    modifier = Modifier.testTag("settings_notifications_checkbox")
                                )
                            }
                            HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)
                            SettingRow(
                                label = "PIN de acceso",
                                subtitle = "Protege la agenda del salón"
                            ) {
                                OutlinedButton(
                                    onClick = { showPinDialog = true },
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, LightOutlineVariant),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("settings_pin_button")
                                ) {
                                    Text("Cambiar", style = MaterialTheme.typography.labelMedium, color = LightPrimary)
                                }
                            }
                            HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)
                            SettingRow(
                                label = "Sincronización y estado",
                                subtitle = if (pendingChangesCount > 0) "$pendingChangesCount cambio(s) locales por subir"
                                else "Datos persistentes offline-first"
                            ) {
                                SyncStatusPill(
                                    syncState = syncState,
                                    pendingChangesCount = pendingChangesCount,
                                    onClick = onSyncNow
                                )
                            }
                            HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)
                            SettingRow(
                                label = "Copia en la nube",
                                subtitle = "Última copia: ${settings.lastBackupLabel}"
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = LightSurfaceContainerLow,
                                    border = BorderStroke(1.dp, LightOutlineVariant),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { onSyncNow() }
                                        .testTag("settings_backup_button")
                                ) {
                                    Text(
                                        text = "Respaldar",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = LightPrimary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)
                            SettingRow(
                                label = "Respaldo portable (JSON)",
                                subtitle = "Compatible con Android y PWA en iPhone"
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = onExportBackup,
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, LightOutlineVariant),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("settings_export_json_button")
                                    ) {
                                        Text("Exportar", style = MaterialTheme.typography.labelMedium, color = LightPrimary)
                                    }
                                    OutlinedButton(
                                        onClick = onImportBackup,
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, LightOutlineVariant),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("settings_import_json_button")
                                    ) {
                                        Text("Restaurar", style = MaterialTheme.typography.labelMedium, color = LightPrimary)
                                    }
                                }
                            }
                            if (userEmail.isNotBlank()) {
                                HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)
                                SettingRow(
                                    label = "Cuenta conectada",
                                    subtitle = "$userEmail · Sesión persistente y datos aislados"
                                ) {
                                    TextButton(
                                        onClick = { showSignOutDialog = true },
                                        modifier = Modifier.testTag("settings_signout_button")
                                    ) {
                                        Text("Cerrar sesión", style = MaterialTheme.typography.labelMedium, color = LightPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        var newPin by rememberSaveable { mutableStateOf(settings.pinCode) }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            containerColor = LightSurface,
            title = { Text("Cambiar PIN", style = MaterialTheme.typography.headlineMedium) },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6 && it.all { ch -> ch.isDigit() }) newPin = it },
                    label = { Text("Nuevo PIN (4-6 dígitos)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPinDialog = false
                        onSaveSettings(settings.copy(pinCode = newPin), "PIN actualizado")
                    },
                    enabled = newPin.length in 4..6,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = LightPrimary)
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancelar", color = LightPrimary) }
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            containerColor = LightSurface,
            title = { Text("Cerrar sesión", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Text(
                    text = if (pendingChangesCount > 0) {
                        "Tienes $pendingChangesCount cambio(s) locales pendientes. Intentaremos sincronizarlos antes de salir; tus datos locales de esta cuenta permanecerán guardados en este teléfono."
                    } else {
                        "Tus datos están protegidos en la nube y en este dispositivo. Podrás recuperarlos al volver a iniciar sesión con tu cuenta de Google."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignOut()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = LightPrimary)
                ) {
                    Text("Salir de la cuenta")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) { Text("Cancelar", color = LightPrimary) }
            }
        )
    }
}

@Composable
private fun SettingRow(
    label: String,
    subtitle: String? = null,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(label, style = if (subtitle != null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, color = if (subtitle != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing()
    }
}
