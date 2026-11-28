package mx.edu.uptex.narcomonitor.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import mx.edu.uptex.narcomonitor.ui.theme.*

enum class NarcoTone { Neutral, Success, Warning, Critical }

@Composable
fun NarcoPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    OutlinedCard(modifier = modifier, shape = MaterialTheme.shapes.large,
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun SectionHeader(title: String, detail: String? = null) {
    Text(title, style = MaterialTheme.typography.titleLarge)
    if (detail != null) Text(detail, color = SecundarioNarco, style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun ConnectionIndicator(label: String, tone: NarcoTone = NarcoTone.Neutral) {
    val color = when (tone) {
        NarcoTone.Neutral -> SecundarioNarco
        NarcoTone.Success -> ExitoNarco
        NarcoTone.Warning -> AvisoNarco
        NarcoTone.Critical -> MaterialTheme.colorScheme.error
    }
    Text(label, color = color, style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { liveRegion = if (tone == NarcoTone.Critical) LiveRegionMode.Assertive else LiveRegionMode.Polite })
}

@Composable
fun StatusCard(title: String, status: String, tone: NarcoTone, content: @Composable ColumnScope.() -> Unit = {}) {
    NarcoPanel(Modifier.fillMaxWidth()) { SectionHeader(title); ConnectionIndicator(status, tone); content() }
}

@Composable
fun SensorCard(title: String, status: String, detail: String, tone: NarcoTone = NarcoTone.Neutral) {
    StatusCard(title, status, tone) { Text(detail) }
}

@Composable
fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    NarcoPanel(modifier) {
        Text(label, color = SecundarioNarco, style = MaterialTheme.typography.bodyMedium)
        Text(value, color = IdentidadNarco, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
fun AlertBanner(message: String, critical: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = if (critical) scheme.errorContainer else scheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
        Text(message, Modifier.fillMaxWidth().padding(12.dp).semantics {
            liveRegion = if (critical) LiveRegionMode.Assertive else LiveRegionMode.Polite
        }, color = if (critical) scheme.onErrorContainer else scheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun EmptyState(title: String, detail: String) { NarcoPanel(Modifier.fillMaxWidth()) { SectionHeader(title, detail) } }

@Composable
fun LoadingState(label: String) { NarcoPanel(Modifier.fillMaxWidth()) { Text(label); LinearProgressIndicator(Modifier.fillMaxWidth()) } }

@Composable
fun ErrorState(message: String, onRetry: () -> Unit) {
    NarcoPanel(Modifier.fillMaxWidth()) { Text(message, color = MaterialTheme.colorScheme.error); OutlinedButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) { Text("Reintentar") } }
}

@Composable
fun PrimaryActionButton(label: String, onClick: () -> Unit, destructive: Boolean = false, enabled: Boolean = true) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        colors = if (destructive) ButtonDefaults.buttonColors(containerColor = Color(0xFF991B1B), contentColor = Color.White) else ButtonDefaults.buttonColors()) { Text(label) }
}
