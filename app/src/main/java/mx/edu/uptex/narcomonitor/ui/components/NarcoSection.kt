package mx.edu.uptex.narcomonitor.ui.components
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
@Composable
fun NarcoSection(title: String, detail: String) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionHeader(title)
        SensorCard("Dispositivos externos", "Sin integración disponible", detail)
    }
}
