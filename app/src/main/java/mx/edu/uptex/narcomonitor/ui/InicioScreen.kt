package mx.edu.uptex.narcomonitor.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import mx.edu.uptex.narcomonitor.ui.components.*
import mx.edu.uptex.narcomonitor.ui.theme.*
import mx.edu.uptex.narcomonitor.viewmodel.NarcoMonitorViewModel

@Composable
internal fun InicioScreen(onMonitoreo: () -> Unit, onHistorial: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("NarcoAlert IoT", style = MaterialTheme.typography.headlineMedium)
        SectionHeader("Panel de control", "Consulta el estado y la actividad de tu sistema.")
        StatusCard("Monitoreo ocular", "Monitoreo detenido", NarcoTone.Neutral) {
            Text("No se están evaluando lecturas oculares.")
            PrimaryActionButton("Abrir monitoreo", onMonitoreo)
        }
        SensorCard("Sensores externos", "Integración pendiente", "No hay lecturas externas verificadas.")
        NarcoPanel(Modifier.fillMaxWidth()) {
            SectionHeader("Actividad registrada", "Consulta eventos, exportación y métricas.")
            OutlinedButton(onClick = onHistorial, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Historial y métricas") }
        }
        Text("Prototipo de apoyo. No sustituye la evaluación médica ni garantiza la detección de episodios.", style = MaterialTheme.typography.bodySmall)
    }
}
