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
internal fun SensoresScreen() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Sensores", style = MaterialTheme.typography.headlineMedium)
        SectionHeader("Fuentes de información", "Estado de disponibilidad de las fuentes de datos.")
        SensorCard("Cámara del dispositivo", "Consultar en monitoreo", "El permiso y la captura se administran desde Inicio > Monitoreo.")
        IotPanel("dispositivos")
    }
}
