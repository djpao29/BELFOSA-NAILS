package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

// Static Brand Palette — BELFOSA NAILS Light Mode
val RosaEmpolvadoLight = Color(0xFFE8BFC7)
val RosaClaroLight = Color(0xFFF8EDEF)
val NudeLight = Color(0xFFE8D8CC)
val BlancoCalidoLight = Color(0xFFFFFCFA)
val DoradoSuaveLight = Color(0xFFC5A46D)
val TextoPrincipalLight = Color(0xFF332A2C)
val GrisSecundarioLight = Color(0xFF675B5D)
val VerdeDisponibilidadLight = Color(0xFF65A88A)
val RojoOcupadoLight = Color(0xFFD97985)

val PaletteLightPrimary = Color(0xFF76565D)
val PaletteLightOnPrimary = Color(0xFFFFFCFA)
val PaletteLightPrimaryContainer = Color(0xFFE8BFC7)
val PaletteLightOnPrimaryContainer = Color(0xFF332A2C)
val PaletteLightSecondary = Color(0xFF8F7340)
val PaletteLightOnSecondary = Color(0xFF070707)
val PaletteLightSecondaryContainer = Color(0xFFE8D8CC)
val PaletteLightOnSecondaryContainer = Color(0xFF332A2C)
val PaletteLightSurface = Color(0xFFFFFCFA)
val PaletteLightSurfaceContainerLow = Color(0xFFF8EDEF)
val PaletteLightSurfaceContainer = Color(0xFFF3EAE6)
val PaletteLightSurfaceContainerHigh = Color(0xFFE8D8CC)
val PaletteLightOnSurface = Color(0xFF332A2C)
val PaletteLightOnSurfaceVariant = Color(0xFF675B5D)
val PaletteLightOutline = Color(0xFF9B8D8F)
val PaletteLightOutlineVariant = Color(0xFFE6D8DA)

// Static Brand Palette — BELFOSA NAILS OLED Black Mode
val PaletteDarkPrimary = Color(0xFFE8BFC7)
val PaletteDarkOnPrimary = Color(0xFF1E1215)
val PaletteDarkPrimaryContainer = Color(0xFF3A272C)
val PaletteDarkOnPrimaryContainer = Color(0xFFF8E7EB)
val PaletteDarkSecondary = Color(0xFFD6B47B)
val PaletteDarkOnSecondary = Color(0xFF1D1405)
val PaletteDarkSecondaryContainer = Color(0xFF332816)
val PaletteDarkOnSecondaryContainer = Color(0xFFF4E4C4)
val PaletteDarkSurface = Color(0xFF000000)
val PaletteDarkSurfaceContainerLow = Color(0xFF121011)
val PaletteDarkSurfaceContainer = Color(0xFF1A1617)
val PaletteDarkSurfaceContainerHigh = Color(0xFF241E20)
val PaletteDarkSurfaceContainerHighest = Color(0xFF2E2629)
val PaletteDarkOnSurface = Color(0xFFF6EEF0)
val PaletteDarkOnSurfaceVariant = Color(0xFFBDB0B3)
val PaletteDarkOutline = Color(0xFF706266)
val PaletteDarkOutlineVariant = Color(0xFF2B2326)

// Semantic Status Colors — Light
val PaletteLightDisponible = Color(0xFF3B7A5E)
val PaletteLightOnDisponible = Color(0xFFFFFCFA)
val PaletteLightDisponibleContainer = Color(0xFFEBF5F0)
val PaletteLightOnDisponibleContainer = Color(0xFF1E4D38)

val PaletteLightOcupado = Color(0xFFA84250)
val PaletteLightOnOcupado = Color(0xFFFFFCFA)
val PaletteLightOcupadoContainer = Color(0xFFFCEBEE)
val PaletteLightOnOcupadoContainer = Color(0xFF5E1F28)

val PaletteLightPendiente = Color(0xFF8F7340)
val PaletteLightOnPendiente = Color(0xFF070707)
val PaletteLightPendienteContainer = Color(0xFFFDF5E4)
val PaletteLightOnPendienteContainer = Color(0xFF5B4315)

val PaletteLightFueraHorario = Color(0xFFF3F0EE)
val PaletteLightOnFueraHorario = Color(0xFF5F5E5D)

// Semantic Status Colors — OLED Black
val PaletteDarkDisponible = Color(0xFF6FD1A6)
val PaletteDarkOnDisponible = Color(0xFF072316)
val PaletteDarkDisponibleContainer = Color(0xFF102A1F)
val PaletteDarkOnDisponibleContainer = Color(0xFFA8EBCC)

val PaletteDarkOcupado = Color(0xFFF08A98)
val PaletteDarkOnOcupado = Color(0xFF2C0D12)
val PaletteDarkOcupadoContainer = Color(0xFF33161B)
val PaletteDarkOnOcupadoContainer = Color(0xFFF9BDC6)

val PaletteDarkPendiente = Color(0xFFE2BF7D)
val PaletteDarkOnPendiente = Color(0xFF1F1506)
val PaletteDarkPendienteContainer = Color(0xFF2F230F)
val PaletteDarkOnPendienteContainer = Color(0xFFF7E0B2)

val PaletteDarkFueraHorario = Color(0xFF171415)
val PaletteDarkOnFueraHorario = Color(0xFF9C9395)

// Theme-aware dynamic getters so every screen switches instantaneously between Light and OLED Black
val LightPrimary: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primary

val LightPrimaryContainer: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primaryContainer

val LightSecondary: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.secondary

val LightSecondaryContainer: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.secondaryContainer

val LightSurface: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surface

val LightSurfaceContainerLow: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainerLow

val LightOutline: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.outline

val LightOutlineVariant: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.outlineVariant

val Disponible: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.disponible

val OnDisponible: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.onDisponible

val DisponibleContainer: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.disponibleContainer

val OnDisponibleContainer: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.onDisponibleContainer

val Ocupado: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.ocupado

val OnOcupado: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.onOcupado

val OcupadoContainer: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.ocupadoContainer

val OnOcupadoContainer: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.onOcupadoContainer

val Pendiente: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.pendiente

val OnPendiente: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.onPendiente

val PendienteContainer: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.pendienteContainer

val OnPendienteContainer: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.onPendienteContainer

val FueraHorario: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.fueraHorario

val OnFueraHorario: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.onFueraHorario

val DoradoSuave: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.doradoSuave

val RosaEmpolvado: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.rosaEmpolvado

val VerdeDisponibilidad: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.verdeDisponibilidad

val RojoOcupado: Color
    @Composable @ReadOnlyComposable get() = LocalBelfosaColors.current.rojoOcupado
