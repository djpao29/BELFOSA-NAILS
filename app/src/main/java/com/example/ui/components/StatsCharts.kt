package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.Disponible
import com.example.ui.theme.DisponibleContainer
import com.example.ui.theme.DoradoSuave
import com.example.ui.theme.LightOutlineVariant
import com.example.ui.theme.LightPrimary
import com.example.ui.theme.LightPrimaryContainer
import com.example.ui.theme.LightSecondary
import com.example.ui.theme.LightSurface
import com.example.ui.theme.LightSurfaceContainerLow
import com.example.ui.theme.OnDisponibleContainer
import com.example.ui.theme.OnPendienteContainer
import com.example.ui.theme.PendienteContainer
import com.example.ui.theme.RosaEmpolvado
import com.example.util.MonthlyRevenuePoint
import com.example.util.PopularServiceStat
import com.example.util.formatRD

@Composable
fun MonthlyRevenueChartCard(
    points: List<MonthlyRevenuePoint>,
    modifier: Modifier = Modifier
) {
    // 0 = Cobrado, 1 = Proyectado (todas las citas activas)
    var seriesMode by rememberSaveable { mutableIntStateOf(0) }
    val showPaid = seriesMode == 0

    val values = remember(points, showPaid) {
        points.map { if (showPaid) it.paidRevenue else it.projectedRevenue }
    }
    val totalPeriod = remember(values) { values.sum() }
    val maxVal = remember(values) { values.maxOrNull()?.coerceAtLeast(1) ?: 1 }

    val defaultSelectedIndex = remember(points, showPaid) {
        val lastNonZero = points.indexOfLast { (if (showPaid) it.paidRevenue else it.projectedRevenue) > 0 }
        if (lastNonZero >= 0) lastNonZero else (points.lastIndex).coerceAtLeast(0)
    }
    var selectedIndex by rememberSaveable(points.size, showPaid) {
        mutableIntStateOf(defaultSelectedIndex)
    }
    val safeIndex = selectedIndex.coerceIn(0, (points.lastIndex).coerceAtLeast(0))
    val selectedPoint = points.getOrNull(safeIndex)
    val selectedValue = if (showPaid) selectedPoint?.paidRevenue ?: 0 else selectedPoint?.projectedRevenue ?: 0

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = LightSurface,
        border = BorderStroke(1.dp, LightOutlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("stats_monthly_revenue_chart")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(LightPrimaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BarChart,
                            contentDescription = null,
                            tint = LightPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Ingresos mensuales",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Últimos ${points.size} meses · ${formatRD(totalPeriod)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Segmented pill: Cobrado / Total citas
            Surface(
                shape = CircleShape,
                color = LightSurfaceContainerLow,
                border = BorderStroke(1.dp, LightOutlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ChartSeriesTab(
                        label = "Cobrado",
                        selected = showPaid,
                        testTag = "chart_mode_paid",
                        modifier = Modifier.weight(1f),
                        onClick = { seriesMode = 0 }
                    )
                    ChartSeriesTab(
                        label = "Total citas",
                        selected = !showPaid,
                        testTag = "chart_mode_projected",
                        modifier = Modifier.weight(1f),
                        onClick = { seriesMode = 1 }
                    )
                }
            }

            if (totalPeriod == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LightSurfaceContainerLow)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (showPaid) {
                            "Aún no hay pagos reales registrados en este período."
                        } else {
                            "Agenda citas reales para visualizar tus ingresos mensuales."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                // Selected month detail callout
                if (selectedPoint != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = LightSurfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chart_selected_month_summary")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${selectedPoint.label} (${selectedPoint.yearMonth})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${selectedPoint.appointmentCount} cita${if (selectedPoint.appointmentCount == 1) "" else "s"} real${if (selectedPoint.appointmentCount == 1) "" else "es"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = formatRD(selectedValue),
                                style = MaterialTheme.typography.titleMedium,
                                color = LightPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Native Compose Canvas bar chart
                val animatedRatios = points.mapIndexed { idx, pt ->
                    val raw = (if (showPaid) pt.paidRevenue else pt.projectedRevenue).toFloat() / maxVal.toFloat()
                    val animated by animateFloatAsState(
                        targetValue = raw.coerceIn(0f, 1f),
                        animationSpec = tween(durationMillis = 360),
                        label = "bar_ratio_$idx"
                    )
                    animated
                }

                val gridColor = LightOutlineVariant
                val primaryColor = LightPrimary
                val secondaryColor = if (showPaid) Disponible else DoradoSuave
                val mutedTop = RosaEmpolvado
                val mutedBottom = LightPrimaryContainer

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .padding(top = 8.dp)
                ) {
                    val chartHeight = size.height
                    val chartWidth = size.width
                    val count = points.size.coerceAtLeast(1)
                    val slotWidth = chartWidth / count
                    val barWidth = (slotWidth * 0.56f).coerceIn(14.dp.toPx(), 44.dp.toPx())
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                    // Horizontal guide lines (0%, 50%, 100%)
                    listOf(0f, 0.5f, 1f).forEach { frac ->
                        val y = chartHeight * (1f - frac)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(chartWidth, y),
                            strokeWidth = if (frac == 0f) 1.5.dp.toPx() else 1.dp.toPx(),
                            pathEffect = if (frac == 0f) null else dashEffect
                        )
                    }

                    // Bars
                    points.indices.forEach { idx ->
                        val ratio = animatedRatios[idx]
                        val barHeight = if (ratio > 0f) (chartHeight * ratio).coerceAtLeast(6.dp.toPx()) else 0f
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        val top = chartHeight - barHeight
                        val isSelected = idx == safeIndex
                        if (barHeight > 0f) {
                            val brush = if (isSelected) {
                                Brush.verticalGradient(colors = listOf(primaryColor, secondaryColor))
                            } else {
                                Brush.verticalGradient(colors = listOf(mutedTop, mutedBottom))
                            }
                            drawRoundRect(
                                brush = brush,
                                topLeft = Offset(left, top),
                                size = Size(barWidth, barHeight),
                                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                            )
                        } else {
                            // Subtle baseline dot for empty month
                            drawRoundRect(
                                color = gridColor,
                                topLeft = Offset(left, chartHeight - 3.dp.toPx()),
                                size = Size(barWidth, 3.dp.toPx()),
                                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                            )
                        }
                    }
                }

                // Tappable month labels row (accessible 48.dp touch target)
                Row(modifier = Modifier.fillMaxWidth()) {
                    points.forEachIndexed { idx, point ->
                        val isSelected = idx == safeIndex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedIndex = idx }
                                .semantics { selected = isSelected }
                                .testTag("chart_month_${point.yearMonth}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = point.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) LightPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) LightPrimary else androidx.compose.ui.graphics.Color.Transparent)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartSeriesTab(
    label: String,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(if (selected) LightPrimary else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .semantics { this.selected = selected }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun PopularServicesChartCard(
    services: List<PopularServiceStat>,
    modifier: Modifier = Modifier
) {
    val totalBookings = remember(services) { services.sumOf { it.bookingsCount }.coerceAtLeast(1) }
    var selectedServiceId by rememberSaveable { mutableStateOf<Long?>(null) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = LightSurface,
        border = BorderStroke(1.dp, LightOutlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("stats_popular_services_chart")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(DisponibleContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Spa,
                        contentDescription = null,
                        tint = Disponible,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = "Servicios más populares",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Ranking por citas reales reservadas",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (services.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LightSurfaceContainerLow)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cuando agendes citas reales verás aquí el gráfico de tus servicios más solicitados.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val palette = listOf(LightPrimary, Disponible, DoradoSuave, LightSecondary, RosaEmpolvado)
                val badgeBackgrounds = listOf(
                    LightPrimaryContainer,
                    DisponibleContainer,
                    PendienteContainer,
                    LightSurfaceContainerLow,
                    LightSurfaceContainerLow
                )
                val badgeColors = listOf(
                    LightPrimary,
                    OnDisponibleContainer,
                    OnPendienteContainer,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                    MaterialTheme.colorScheme.onSurfaceVariant
                )

                services.forEachIndexed { idx, stat ->
                    val barColor = palette.getOrElse(idx) { LightPrimary }
                    val isSelected = selectedServiceId == stat.serviceId
                    val pct = (stat.bookingsCount * 100) / totalBookings
                    val animatedWidth by animateFloatAsState(
                        targetValue = stat.shareRatio.coerceIn(0.06f, 1f),
                        animationSpec = tween(durationMillis = 400),
                        label = "service_bar_${stat.serviceId}"
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) LightSurfaceContainerLow else LightSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedServiceId = if (isSelected) null else stat.serviceId
                            }
                            .testTag("popular_service_row_${stat.serviceId}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(badgeBackgrounds.getOrElse(idx) { LightSurfaceContainerLow }),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = badgeColors.getOrElse(idx) { MaterialTheme.colorScheme.onSurfaceVariant },
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = stat.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${stat.bookingsCount} cita${if (stat.bookingsCount == 1) "" else "s"} · $pct%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val trackColor = LightSurfaceContainerLow
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                            ) {
                                val radius = CornerRadius(size.height / 2f, size.height / 2f)
                                drawRoundRect(
                                    color = trackColor,
                                    topLeft = Offset.Zero,
                                    size = size,
                                    cornerRadius = radius
                                )
                                drawRoundRect(
                                    color = barColor,
                                    topLeft = Offset.Zero,
                                    size = Size(size.width * animatedWidth, size.height),
                                    cornerRadius = radius
                                )
                            }
                            if (isSelected) {
                                Text(
                                    text = "Ingresos generados: ${formatRD(stat.revenue)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LightPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
