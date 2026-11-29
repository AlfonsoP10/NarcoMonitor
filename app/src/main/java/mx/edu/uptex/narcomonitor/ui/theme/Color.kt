package mx.edu.uptex.narcomonitor.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color

val FondoNarco: Color @Composable get() = MaterialTheme.colorScheme.background
val SuperficieNarco: Color @Composable get() = MaterialTheme.colorScheme.surface
val IdentidadNarco: Color @Composable get() = MaterialTheme.colorScheme.primary
val PanelNarco: Color @Composable get() = MaterialTheme.colorScheme.surfaceVariant
val TextoNarco: Color @Composable get() = MaterialTheme.colorScheme.onSurface
val SecundarioNarco: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val AlertaFondoNarco: Color @Composable get() = MaterialTheme.colorScheme.errorContainer
val ErrorTextoNarco: Color @Composable get() = MaterialTheme.colorScheme.onErrorContainer
val ExitoNarco: Color @Composable get() = if (MaterialTheme.colorScheme.background == Color(0xFF081C29)) Color(0xFF86EFAC) else Color(0xFF166534)
val AvisoNarco: Color @Composable get() = if (MaterialTheme.colorScheme.background == Color(0xFF081C29)) Color(0xFFFBBF24) else Color(0xFF92400E)
