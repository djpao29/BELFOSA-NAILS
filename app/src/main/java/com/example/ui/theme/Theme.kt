package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class BelfosaExtendedColors(
    val isDark: Boolean,
    val disponible: Color,
    val onDisponible: Color,
    val disponibleContainer: Color,
    val onDisponibleContainer: Color,
    val ocupado: Color,
    val onOcupado: Color,
    val ocupadoContainer: Color,
    val onOcupadoContainer: Color,
    val pendiente: Color,
    val onPendiente: Color,
    val pendienteContainer: Color,
    val onPendienteContainer: Color,
    val fueraHorario: Color,
    val onFueraHorario: Color,
    val doradoSuave: Color,
    val rosaEmpolvado: Color,
    val verdeDisponibilidad: Color,
    val rojoOcupado: Color
)

private val LightExtendedColors = BelfosaExtendedColors(
    isDark = false,
    disponible = PaletteLightDisponible,
    onDisponible = PaletteLightOnDisponible,
    disponibleContainer = PaletteLightDisponibleContainer,
    onDisponibleContainer = PaletteLightOnDisponibleContainer,
    ocupado = PaletteLightOcupado,
    onOcupado = PaletteLightOnOcupado,
    ocupadoContainer = PaletteLightOcupadoContainer,
    onOcupadoContainer = PaletteLightOnOcupadoContainer,
    pendiente = PaletteLightPendiente,
    onPendiente = PaletteLightOnPendiente,
    pendienteContainer = PaletteLightPendienteContainer,
    onPendienteContainer = PaletteLightOnPendienteContainer,
    fueraHorario = PaletteLightFueraHorario,
    onFueraHorario = PaletteLightOnFueraHorario,
    doradoSuave = DoradoSuaveLight,
    rosaEmpolvado = RosaEmpolvadoLight,
    verdeDisponibilidad = VerdeDisponibilidadLight,
    rojoOcupado = RojoOcupadoLight
)

private val DarkExtendedColors = BelfosaExtendedColors(
    isDark = true,
    disponible = PaletteDarkDisponible,
    onDisponible = PaletteDarkOnDisponible,
    disponibleContainer = PaletteDarkDisponibleContainer,
    onDisponibleContainer = PaletteDarkOnDisponibleContainer,
    ocupado = PaletteDarkOcupado,
    onOcupado = PaletteDarkOnOcupado,
    ocupadoContainer = PaletteDarkOcupadoContainer,
    onOcupadoContainer = PaletteDarkOnOcupadoContainer,
    pendiente = PaletteDarkPendiente,
    onPendiente = PaletteDarkOnPendiente,
    pendienteContainer = PaletteDarkPendienteContainer,
    onPendienteContainer = PaletteDarkOnPendienteContainer,
    fueraHorario = PaletteDarkFueraHorario,
    onFueraHorario = PaletteDarkOnFueraHorario,
    doradoSuave = PaletteDarkSecondary,
    rosaEmpolvado = Color(0xFFB3828E),
    verdeDisponibilidad = PaletteDarkDisponible,
    rojoOcupado = PaletteDarkOcupado
)

val LocalBelfosaColors = staticCompositionLocalOf { LightExtendedColors }

object BelfosaTheme {
    val colors: BelfosaExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalBelfosaColors.current
}

private val BelfosaLightColorScheme = lightColorScheme(
    primary = PaletteLightPrimary,
    onPrimary = PaletteLightOnPrimary,
    primaryContainer = PaletteLightPrimaryContainer,
    onPrimaryContainer = PaletteLightOnPrimaryContainer,
    secondary = PaletteLightSecondary,
    onSecondary = PaletteLightOnSecondary,
    secondaryContainer = PaletteLightSecondaryContainer,
    onSecondaryContainer = PaletteLightOnSecondaryContainer,
    tertiary = DoradoSuaveLight,
    onTertiary = TextoPrincipalLight,
    tertiaryContainer = PaletteLightPendienteContainer,
    onTertiaryContainer = PaletteLightOnPendienteContainer,
    background = PaletteLightSurface,
    onBackground = PaletteLightOnSurface,
    surface = PaletteLightSurface,
    onSurface = PaletteLightOnSurface,
    surfaceVariant = PaletteLightSurfaceContainerLow,
    onSurfaceVariant = PaletteLightOnSurfaceVariant,
    surfaceContainerLowest = PaletteLightSurface,
    surfaceContainerLow = PaletteLightSurfaceContainerLow,
    surfaceContainer = PaletteLightSurfaceContainer,
    surfaceContainerHigh = PaletteLightSurfaceContainerHigh,
    surfaceContainerHighest = NudeLight,
    outline = PaletteLightOutline,
    outlineVariant = PaletteLightOutlineVariant,
    error = PaletteLightOcupado,
    onError = PaletteLightOnOcupado,
    errorContainer = PaletteLightOcupadoContainer,
    onErrorContainer = PaletteLightOnOcupadoContainer
)

private val BelfosaDarkColorScheme = darkColorScheme(
    primary = PaletteDarkPrimary,
    onPrimary = PaletteDarkOnPrimary,
    primaryContainer = PaletteDarkPrimaryContainer,
    onPrimaryContainer = PaletteDarkOnPrimaryContainer,
    secondary = PaletteDarkSecondary,
    onSecondary = PaletteDarkOnSecondary,
    secondaryContainer = PaletteDarkSecondaryContainer,
    onSecondaryContainer = PaletteDarkOnSecondaryContainer,
    tertiary = PaletteDarkSecondary,
    onTertiary = PaletteDarkOnSecondary,
    tertiaryContainer = PaletteDarkPendienteContainer,
    onTertiaryContainer = PaletteDarkOnPendienteContainer,
    background = PaletteDarkSurface,
    onBackground = PaletteDarkOnSurface,
    surface = PaletteDarkSurface,
    onSurface = PaletteDarkOnSurface,
    surfaceVariant = PaletteDarkSurfaceContainerLow,
    onSurfaceVariant = PaletteDarkOnSurfaceVariant,
    surfaceContainerLowest = PaletteDarkSurface,
    surfaceContainerLow = PaletteDarkSurfaceContainerLow,
    surfaceContainer = PaletteDarkSurfaceContainer,
    surfaceContainerHigh = PaletteDarkSurfaceContainerHigh,
    surfaceContainerHighest = PaletteDarkSurfaceContainerHighest,
    outline = PaletteDarkOutline,
    outlineVariant = PaletteDarkOutlineVariant,
    error = PaletteDarkOcupado,
    onError = PaletteDarkOnOcupado,
    errorContainer = PaletteDarkOcupadoContainer,
    onErrorContainer = PaletteDarkOnOcupadoContainer
)

val BelfosaShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun BelfosaNailsTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) BelfosaDarkColorScheme else BelfosaLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalBelfosaColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BelfosaTypography,
            shapes = BelfosaShapes,
            content = content
        )
    }
}
