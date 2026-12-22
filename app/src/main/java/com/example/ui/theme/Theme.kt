package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val BelfosaColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = DoradoSuave,
    onTertiary = TextoPrincipal,
    tertiaryContainer = PendienteContainer,
    onTertiaryContainer = OnPendienteContainer,
    background = LightSurface,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainerLow,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = Nude,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = Ocupado,
    onError = OnOcupado,
    errorContainer = OcupadoContainer,
    onErrorContainer = OnOcupadoContainer
)

val BelfosaShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun BelfosaNailsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BelfosaColorScheme,
        typography = BelfosaTypography,
        shapes = BelfosaShapes,
        content = content
    )
}
