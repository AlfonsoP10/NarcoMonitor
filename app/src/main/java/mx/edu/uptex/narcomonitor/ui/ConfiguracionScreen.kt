package mx.edu.uptex.narcomonitor.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import mx.edu.uptex.narcomonitor.ui.components.*
import mx.edu.uptex.narcomonitor.ui.theme.*
import mx.edu.uptex.narcomonitor.viewmodel.NarcoMonitorViewModel

@Composable
internal fun ConfiguracionScreen(viewModel: NarcoMonitorViewModel, vibradorDisponible: Boolean) {
    val (dark, setDark) = LocalThemeSettings.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Configuración", style = MaterialTheme.typography.headlineMedium)
        NarcoPanel(Modifier.fillMaxWidth()) {
            SectionHeader("Apariencia", "Preferencia local del dispositivo.")
            AjusteInterruptor("Tema oscuro", dark, setDark)
            IotPanel("preferencias")
        }
        NarcoPanel(Modifier.fillMaxWidth()) {
            SectionHeader("Avisos del detector", "Configura los canales de aviso disponibles.")
            AjusteInterruptor("Alerta sonora", viewModel.sonidoHabilitado, viewModel::establecerSonidoHabilitado)
            HorizontalDivider()
            AjusteInterruptor(if (vibradorDisponible) "Vibración" else "Vibración no disponible", viewModel.vibracionHabilitada && vibradorDisponible, viewModel::establecerVibracionHabilitada, vibradorDisponible)
            Text("Desactivar avisos puede impedir que percibas una alerta.", style = MaterialTheme.typography.bodySmall)
        }
        NarcoPanel(Modifier.fillMaxWidth()) {
            SectionHeader("Acerca del sistema", "NarcoAlert IoT · Prototipo universitario")
            Text("Sistema de apoyo basado en el análisis ocular. No es un diagnóstico médico.")
        }
    }
}

@Composable
private fun AjusteInterruptor(label: String, checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled, modifier = Modifier.semantics { contentDescription = label })
    }
}
