package mx.edu.uptex.narcomonitor.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import mx.edu.uptex.narcomonitor.alerts.AlarmaSonora
import mx.edu.uptex.narcomonitor.alerts.AlarmaVibracion
import mx.edu.uptex.narcomonitor.alerts.obtenerVibrador
import mx.edu.uptex.narcomonitor.ui.components.*
import mx.edu.uptex.narcomonitor.viewmodel.NarcoMonitorViewModel

@Composable
fun NarcoMonitorScreen() {
    val context = LocalContext.current
    var permisoConcedido by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val viewModel: NarcoMonitorViewModel = viewModel()
    var mostrarHistorial by rememberSaveable { mutableStateOf(false) }
    var mostrarEstadisticas by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = mostrarHistorial || mostrarEstadisticas) {
        mostrarHistorial = false
        mostrarEstadisticas = false
    }
    if (mostrarEstadisticas) {
        EstadisticasScreen(viewModel, onVolver = { mostrarEstadisticas = false })
        return
    }
    if (mostrarHistorial) {
        HistorialScreen(viewModel = viewModel, onVolver = { mostrarHistorial = false })
        return
    }
    val monitoreando = viewModel.monitoreando
    val estadoOcular = viewModel.estadoOcular
    val estadoSomnolencia = viewModel.estadoSomnolencia
    val tipoCalibracion = viewModel.tipoCalibracion
    val sonidoHabilitado = viewModel.sonidoHabilitado
    val vibradorDisponible = remember(context) { obtenerVibrador(context)?.hasVibrator() == true }
    AlarmaVibracion(
        activa = monitoreando && permisoConcedido && estadoSomnolencia.alertaActiva,
        habilitada = viewModel.vibracionHabilitada && vibradorDisponible
    )

    AlarmaSonora(
        activa = monitoreando && permisoConcedido && estadoSomnolencia.alertaActiva,
        habilitada = sonidoHabilitado
    )

    val solicitarPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        permisoConcedido = concedido
        if (!concedido) viewModel.detenerMonitoreo()
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF101827))
            .verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(20.dp))
        Text("NarcoMonitor", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Sistema inteligente de monitoreo", color = Color.LightGray,
            fontSize = 14.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))

        Button(onClick = {
            viewModel.detenerMonitoreo()
            mostrarHistorial = true
        }, modifier = Modifier.fillMaxWidth()) {
            Text("Ver historial")
        }
        Button(onClick = {
            viewModel.detenerMonitoreo()
            mostrarEstadisticas = true
        }, modifier = Modifier.fillMaxWidth()) {
            Text("Ver estadísticas")
        }
        viewModel.errorAlmacenamiento?.let {
            Text("Error de almacenamiento: $it", color = Color(0xFFFFB4AB))
        }
        Spacer(Modifier.height(16.dp))
        EstadoSistemaCard(
            monitoreando = monitoreando, permisoConcedido = permisoConcedido,
            eventos = estadoSomnolencia.eventosRegistrados,
            onAccion = {
                when {
                    monitoreando -> viewModel.detenerMonitoreo()
                    permisoConcedido -> viewModel.iniciarMonitoreo()
                    else -> solicitarPermiso.launch(Manifest.permission.CAMERA)
                }
            }
        )
        Spacer(Modifier.height(20.dp))
        CamaraCard(monitoreando, permisoConcedido, viewModel::procesarEstadoOcular)
        Spacer(Modifier.height(16.dp))
        AnalisisOcularCard(monitoreando, estadoOcular)
        Spacer(Modifier.height(16.dp))
        CalibracionCard(
            monitoreando = monitoreando,
            permisoConcedido = permisoConcedido,
            estado = estadoSomnolencia,
            tipoCalibracion = tipoCalibracion,
            cantidadMuestras = viewModel.muestrasCalibracion.size,
            onCalibrarAbiertos = viewModel::iniciarCalibracionAbiertos,
            onCalibrarCerrados = viewModel::iniciarCalibracionCerrados,
            onCancelar = viewModel::cancelarCalibracion,
            onReiniciar = viewModel::reiniciarCalibracionYContador
        )
        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Alerta sonora", color = Color.White)
            Switch(checked = sonidoHabilitado, onCheckedChange = viewModel::establecerSonidoHabilitado)
        }
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (vibradorDisponible) "Alerta por vibración" else "Vibración no disponible", color = Color.White, modifier = Modifier.weight(1f))
            Switch(checked = viewModel.vibracionHabilitada && vibradorDisponible,
                enabled = vibradorDisponible, onCheckedChange = viewModel::establecerVibracionHabilitada)
        }
        Spacer(Modifier.height(12.dp))
        AlertaCard(monitoreando, tipoCalibracion, estadoOcular, estadoSomnolencia)
        Spacer(Modifier.height(20.dp))
        Text("Prototipo universitario v0.14 (alertas por vibración)", color = Color.Gray, fontSize = 12.sp)
    }
}
