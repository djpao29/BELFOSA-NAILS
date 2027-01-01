package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.text.style.TextAlign
import com.example.data.SyncState
import com.example.viewmodel.DemoDataSummary
import com.example.viewmodel.RealDataSummary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.AppointmentStatus
import com.example.ui.theme.Disponible
import com.example.ui.theme.DisponibleContainer
import com.example.ui.theme.FueraHorario
import com.example.ui.theme.LightOutlineVariant
import com.example.ui.theme.LightPrimary
import com.example.ui.theme.LightPrimaryContainer
import com.example.ui.theme.LightSurface
import com.example.ui.theme.LightSurfaceContainerLow
import com.example.ui.theme.Ocupado
import com.example.ui.theme.OcupadoContainer
import com.example.ui.theme.OnDisponible
import com.example.ui.theme.OnDisponibleContainer
import com.example.ui.theme.OnFueraHorario
import com.example.ui.theme.OnOcupado
import com.example.ui.theme.OnOcupadoContainer
import com.example.ui.theme.OnPendiente
import com.example.ui.theme.OnPendienteContainer
import com.example.ui.theme.Pendiente
import com.example.ui.theme.PendienteContainer
import com.example.ui.theme.RosaEmpolvado

object Routes {
    const val BIENVENIDA = "bienvenida"
    const val INICIO = "inicio"
    const val AGENDA = "agenda"
    const val CALENDARIO = "calendario"
    const val CLIENTAS = "clientas"
    const val DETALLE_CLIENTA = "detalle_clienta/{clientId}"
    const val DETALLE_CITA = "detalle_cita/{appointmentId}"
    const val NUEVA_CITA = "nueva_cita?clientId={clientId}&date={date}&hour={hour}&minute={minute}&editId={editId}"
    const val SERVICIOS = "servicios"
    const val CONFIRMACION = "confirmacion/{appointmentId}"
    const val MAS = "mas"
    const val CONFIGURACION = "configuracion"
    const val PRIVACIDAD = "privacidad"

    fun detalleClienta(clientId: Long) = "detalle_clienta/$clientId"
    fun detalleCita(appointmentId: Long) = "detalle_cita/$appointmentId"
    fun confirmacion(appointmentId: Long) = "confirmacion/$appointmentId"
    fun nuevaCita(
        clientId: Long = -1L,
        date: String = "",
        hour: Int = -1,
        minute: Int = -1,
        editId: Long = -1L
    ) = "nueva_cita?clientId=$clientId&date=$date&hour=$hour&minute=$minute&editId=$editId"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
    val testTag: String,
    val isCreateAction: Boolean = false
)

private val mainTabs = listOf(
    BottomNavTab(Routes.INICIO, "Inicio", Icons.Filled.Home, Icons.Outlined.Home, "nav_inicio"),
    BottomNavTab(Routes.AGENDA, "Agenda", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_agenda"),
    BottomNavTab("nueva_cita_action", "Cita", Icons.Filled.Add, Icons.Filled.Add, "nav_nueva_cita", isCreateAction = true),
    BottomNavTab(Routes.CLIENTAS, "Clientas", Icons.Filled.Group, Icons.Outlined.Group, "nav_clientas"),
    BottomNavTab(Routes.SERVICIOS, "Servicios", Icons.Filled.Spa, Icons.Outlined.Spa, "nav_servicios"),
    BottomNavTab(Routes.MAS, "Más", Icons.Filled.GridView, Icons.Outlined.GridView, "nav_mas")
)

@Composable
fun BelfosaBottomNav(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    onNewAppointment: () -> Unit = {},
    todayAppointmentsCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val accentStart = MaterialTheme.colorScheme.primary
    val accentEnd = MaterialTheme.colorScheme.secondary
    val createBrush = Brush.linearGradient(listOf(accentStart, accentEnd))

    Surface(
        color = LightSurface,
        shadowElevation = 10.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            HorizontalDivider(thickness = 0.8.dp, color = LightOutlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                mainTabs.forEach { tab ->
                    if (tab.isCreateAction) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onNewAppointment() }
                                .testTag(tab.testTag)
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .shadow(elevation = 4.dp, shape = RoundedCornerShape(10.dp))
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(createBrush),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Nueva cita",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    letterSpacing = 0.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = accentStart,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        val isSelected = currentRoute == tab.route
                        val tint by animateColorAsState(
                            targetValue = if (isSelected) accentStart else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(180),
                            label = "nav_tint_${tab.label}"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.08f else 1f,
                            animationSpec = spring(stiffness = 500f),
                            label = "nav_scale_${tab.label}"
                        )
                        val showBadge = tab.route == Routes.AGENDA && todayAppointmentsCount > 0

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { if (!isSelected) onNavigate(tab.route) }
                                .semantics { selected = isSelected }
                                .testTag(tab.testTag)
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(20.dp)
                                    .height(2.5.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) accentStart else Color.Transparent)
                            )
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = if (isSelected) tab.activeIcon else tab.inactiveIcon,
                                    contentDescription = tab.label,
                                    tint = tint,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .scale(iconScale)
                                )
                                if (showBadge) {
                                    Box(
                                        modifier = Modifier
                                            .offset(x = 6.dp, y = (-3).dp)
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(Ocupado)
                                            .border(1.dp, LightSurface, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (todayAppointmentsCount > 9) "9+" else todayAppointmentsCount.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                lineHeight = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = OnOcupado,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    letterSpacing = 0.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = tint,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BelfosaNavigationRail(
    currentRoute: String,
    businessName: String,
    onNavigate: (String) -> Unit,
    onNewAppointment: () -> Unit = {},
    todayAppointmentsCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val accentStart = MaterialTheme.colorScheme.primary
    val accentEnd = MaterialTheme.colorScheme.secondary
    val createBrush = Brush.linearGradient(listOf(accentStart, accentEnd))

    Surface(
        color = LightSurface,
        shadowElevation = 4.dp,
        modifier = modifier
            .fillMaxHeight()
            .width(88.dp)
    ) {
        Row(modifier = Modifier.fillMaxHeight()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(vertical = 16.dp, horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_belfosa_emblem),
                    contentDescription = businessName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .border(1.dp, RosaEmpolvado, CircleShape)
                )
                Spacer(modifier = Modifier.height(8.dp))

                mainTabs.forEach { tab ->
                    if (tab.isCreateAction) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onNewAppointment() }
                                .testTag("rail_${tab.testTag}")
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .shadow(elevation = 4.dp, shape = RoundedCornerShape(12.dp))
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(createBrush),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Nueva cita",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = accentStart,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        val isSelected = currentRoute == tab.route
                        val tint = if (isSelected) accentStart else MaterialTheme.colorScheme.onSurfaceVariant
                        val showBadge = tab.route == Routes.AGENDA && todayAppointmentsCount > 0
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSelected) LightPrimaryContainer.copy(alpha = 0.45f) else Color.Transparent)
                                .clickable { if (!isSelected) onNavigate(tab.route) }
                                .semantics { selected = isSelected }
                                .testTag("rail_${tab.testTag}")
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = if (isSelected) tab.activeIcon else tab.inactiveIcon,
                                    contentDescription = tab.label,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp)
                                )
                                if (showBadge) {
                                    Box(
                                        modifier = Modifier
                                            .offset(x = 6.dp, y = (-3).dp)
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(Ocupado)
                                            .border(1.dp, LightSurface, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (todayAppointmentsCount > 9) "9+" else todayAppointmentsCount.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                lineHeight = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = OnOcupado,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            VerticalDivider(thickness = 0.8.dp, color = LightOutlineVariant)
        }
    }
}

@Composable
fun BelfosaGradientPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val brush = Brush.horizontalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary
        )
    )
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .shadow(elevation = if (enabled) 4.dp else 0.dp, shape = CircleShape)
            .clip(CircleShape)
            .then(
                if (enabled) Modifier.background(brush)
                else Modifier.background(LightOutlineVariant)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SyncStatusPill(
    syncState: SyncState,
    pendingChangesCount: Int,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val (bg, fg, icon, text) = when (syncState) {
        SyncState.SYNCED -> Quad(
            DisponibleContainer,
            OnDisponibleContainer,
            Icons.Outlined.CloudDone,
            "En línea"
        )
        SyncState.SYNCING -> Quad(
            PendienteContainer,
            OnPendienteContainer,
            Icons.Outlined.Sync,
            "Sincronizando"
        )
        SyncState.PENDING -> Quad(
            PendienteContainer,
            OnPendienteContainer,
            Icons.Outlined.Sync,
            "$pendingChangesCount pend."
        )
        SyncState.OFFLINE -> Quad(
            FueraHorario,
            OnFueraHorario,
            Icons.Outlined.CloudOff,
            "Sin conexión"
        )
    }

    val clickableMod = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else Modifier

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .then(clickableMod)
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .testTag("sync_status_pill"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = text,
            tint = fg,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun ContextualHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null,
    trailingContentDescription: String? = null,
    trailingTestTag: String? = null,
    onTrailingClick: (() -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth().background(LightSurface)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("header_back_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(LightSurfaceContainerLow),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Volver",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (trailingIcon != null && onTrailingClick != null) {
                IconButton(
                    onClick = onTrailingClick,
                    modifier = Modifier.testTag(trailingTestTag ?: "header_trailing_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(LightSurfaceContainerLow),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = trailingIcon,
                            contentDescription = trailingContentDescription,
                            tint = LightPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.width(48.dp))
            }
        }
        HorizontalDivider(thickness = 1.dp, color = LightOutlineVariant)
    }
}

@Composable
fun StatusPill(
    text: String,
    backgroundColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(backgroundColor)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
fun AppointmentStatusBadge(
    statusName: String,
    modifier: Modifier = Modifier,
    useOccupiedStyle: Boolean = false
) {
    val status = runCatching { AppointmentStatus.valueOf(statusName) }.getOrDefault(AppointmentStatus.CONFIRMADA)
    when {
        useOccupiedStyle && status == AppointmentStatus.CONFIRMADA -> StatusPill("Ocupado", Ocupado, OnOcupado, modifier)
        status == AppointmentStatus.CONFIRMADA -> StatusPill("Confirmada", DisponibleContainer, OnDisponibleContainer, modifier)
        status == AppointmentStatus.PENDIENTE && useOccupiedStyle -> StatusPill("Pendiente", Pendiente, OnPendiente, modifier)
        status == AppointmentStatus.PENDIENTE -> StatusPill("Pendiente", PendienteContainer, OnPendienteContainer, modifier)
        status == AppointmentStatus.COMPLETADA -> StatusPill("Completada", DisponibleContainer, Disponible, modifier)
        status == AppointmentStatus.CANCELADA -> StatusPill("Cancelada", OcupadoContainer, OnOcupadoContainer, modifier)
    }
}

@Composable
fun WhatsAppReminderIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "whatsapp_reminder_icon_button",
    contentDescription: String = "Enviar recordatorio por WhatsApp"
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(DisponibleContainer)
                .border(1.dp, Disponible.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Chat,
                contentDescription = contentDescription,
                tint = Disponible,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun WhatsAppReminderButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Recordatorio por WhatsApp",
    testTag: String = "whatsapp_reminder_button"
) {
    Button(
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Disponible,
            contentColor = OnDisponible
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.Chat,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ActiveBadge(isActive: Boolean, modifier: Modifier = Modifier) {
    if (isActive) {
        StatusPill("Activo", DisponibleContainer, OnDisponibleContainer, modifier)
    } else {
        StatusPill("Inactivo", FueraHorario, OnFueraHorario, modifier)
    }
}

@Composable
fun ClientAvatar(
    name: String,
    avatarUrl: String,
    size: Dp = 48.dp,
    borderWidth: Dp = 1.dp,
    modifier: Modifier = Modifier
) {
    val initials = name.trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifEmpty { "BN" }

    val fallbackContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(LightPrimaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(borderWidth, RosaEmpolvado, CircleShape)
            .background(LightPrimaryContainer),
        contentAlignment = Alignment.Center
    ) {
        if (avatarUrl.isNotBlank()) {
            SubcomposeAsyncImage(
                model = avatarUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape),
                loading = { fallbackContent() },
                error = { fallbackContent() }
            )
        } else {
            fallbackContent()
        }
    }
}

@Composable
fun ServiceThumbnail(
    imageKey: String,
    contentDescription: String,
    size: Dp = 76.dp,
    modifier: Modifier = Modifier
) {
    val resId = when (imageKey) {
        "manicura" -> R.drawable.img_service_manicura
        "pedicura" -> R.drawable.img_service_pedicura
        "acrilicas", "polygel" -> R.drawable.img_service_acrilicas
        else -> null
    }
    if (resId != null) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .border(BorderStroke(1.dp, LightOutlineVariant), RoundedCornerShape(10.dp))
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .background(LightSurfaceContainerLow)
                .border(BorderStroke(1.dp, LightOutlineVariant), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Spa,
                contentDescription = contentDescription,
                tint = LightPrimary,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
fun DemoBadge(
    label: String = "DEMOSTRACIÓN",
    modifier: Modifier = Modifier
) {
    StatusPill(
        text = label,
        backgroundColor = PendienteContainer,
        contentColor = OnPendienteContainer,
        modifier = modifier.testTag("demo_badge")
    )
}

@Composable
fun DemoDataBanner(
    demoSummary: DemoDataSummary,
    onCleanupClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!demoSummary.hasDemoData) return
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PendienteContainer,
        border = BorderStroke(1.dp, OnPendienteContainer.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth().testTag("demo_data_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Science,
                    contentDescription = null,
                    tint = OnPendienteContainer,
                    modifier = Modifier.size(20.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "Ejemplo de demostración activo",
                        style = MaterialTheme.typography.labelMedium,
                        color = OnPendienteContainer
                    )
                    Text(
                        text = "No se incluye en ingresos ni estadísticas reales.",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnPendienteContainer.copy(alpha = 0.85f)
                    )
                }
            }
            TextButton(
                onClick = onCleanupClick,
                modifier = Modifier.testTag("demo_banner_cleanup_button")
            ) {
                Text(
                    text = "Eliminar",
                    style = MaterialTheme.typography.labelMedium,
                    color = OnPendienteContainer
                )
            }
        }
    }
}

@Composable
fun DemoDataCleanupDialog(
    demoSummary: DemoDataSummary,
    realSummary: RealDataSummary,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LightSurface,
        title = {
            Text(
                text = "Eliminar datos de demostración",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Antes de borrar se guardará automáticamente una copia de seguridad local.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = OcupadoContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Se eliminarán (${demoSummary.totalCount} ejemplo${if (demoSummary.totalCount == 1) "" else "s"}):",
                            style = MaterialTheme.typography.labelMedium,
                            color = OnOcupadoContainer
                        )
                        if (demoSummary.clientsCount > 0) {
                            Text("• ${demoSummary.clientsCount} clienta(s) de demostración", style = MaterialTheme.typography.bodySmall, color = OnOcupadoContainer)
                        }
                        if (demoSummary.servicesCount > 0) {
                            Text("• ${demoSummary.servicesCount} servicio(s) de demostración", style = MaterialTheme.typography.bodySmall, color = OnOcupadoContainer)
                        }
                        if (demoSummary.appointmentsCount > 0) {
                            Text("• ${demoSummary.appointmentsCount} cita(s) / pago(s) de demostración", style = MaterialTheme.typography.bodySmall, color = OnOcupadoContainer)
                        }
                        if (demoSummary.timeBlocksCount > 0) {
                            Text("• ${demoSummary.timeBlocksCount} bloqueo(s) de demostración", style = MaterialTheme.typography.bodySmall, color = OnOcupadoContainer)
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DisponibleContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Tus datos reales están protegidos",
                            style = MaterialTheme.typography.labelMedium,
                            color = OnDisponibleContainer
                        )
                        Text(
                            text = "${realSummary.clientsCount} clienta(s), ${realSummary.servicesCount} servicio(s), ${realSummary.appointmentsCount} cita(s) y tu configuración permanecerán intactos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnDisponibleContainer
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = OcupadoContainer,
                    contentColor = OnOcupadoContainer
                ),
                modifier = Modifier.testTag("confirm_delete_demo_data_button")
            ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Sí, eliminar ejemplos")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = LightPrimary)
            }
        }
    )
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionTestTag: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = LightSurfaceContainerLow,
        border = BorderStroke(1.dp, LightOutlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(LightPrimaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = LightPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onAction,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                    modifier = if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
