package mx.edu.uptex.narcomonitor.ui

import mx.edu.uptex.narcomonitor.ui.theme.*

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import mx.edu.uptex.narcomonitor.alerts.AlarmaSonora
import mx.edu.uptex.narcomonitor.alerts.AlarmaVibracion
import mx.edu.uptex.narcomonitor.alerts.obtenerVibrador
import mx.edu.uptex.narcomonitor.ui.components.*
import mx.edu.uptex.narcomonitor.viewmodel.NarcoMonitorViewModel

@Composable
internal fun ActividadScreen(viewModel: NarcoMonitorViewModel, onVolver: () -> Unit) {
    var metricas by rememberSaveable { mutableStateOf(false) }
    var episodios by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Text("Actividad registrada", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.FilterChip(selected = !metricas && !episodios, onClick = { metricas = false; episodios = false }, label = { Text("Eventos") })
            androidx.compose.material3.FilterChip(selected = metricas && !episodios, onClick = { metricas = true; episodios = false }, label = { Text("Métricas") })
            androidx.compose.material3.FilterChip(selected = episodios, onClick = { episodios = true }, label = { Text("Episodios") })
        }
        Box(Modifier.weight(1f)) {
            if (episodios) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) { IotPanel("episodios") }
            else if (metricas) EstadisticasScreen(viewModel, onVolver = onVolver)
            else HistorialScreen(viewModel, onVolver = onVolver)
        }
    }
}
