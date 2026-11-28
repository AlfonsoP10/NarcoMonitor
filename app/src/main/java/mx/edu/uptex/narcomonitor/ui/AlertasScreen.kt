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
internal fun AlertasScreen(viewModel: NarcoMonitorViewModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Alertas", style = MaterialTheme.typography.headlineMedium)
        AlertaCard(viewModel.monitoreando, viewModel.tipoCalibracion, viewModel.estadoOcular, viewModel.estadoSomnolencia)
        NarcoPanel(Modifier.fillMaxWidth()) {
            SectionHeader("Canales de aviso")
            Text(if (viewModel.sonidoHabilitado) "Sonido habilitado" else "Sonido deshabilitado")
            Text(if (viewModel.vibracionHabilitada) "Vibración habilitada en preferencias" else "Vibración deshabilitada")
            Text("La disponibilidad física depende del dispositivo.", style = MaterialTheme.typography.bodySmall)
        }
        IotPanel("alertas")
        AlertBanner("La ausencia de alertas no garantiza ausencia de riesgo. Consulta los eventos guardados en Historial.", false)
    }
}
