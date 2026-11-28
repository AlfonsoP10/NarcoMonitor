package mx.edu.uptex.narcomonitor.ui

import mx.edu.uptex.narcomonitor.ui.theme.*

import android.os.SystemClock
import kotlinx.coroutines.delay
import androidx.compose.material3.MaterialTheme
import mx.edu.uptex.narcomonitor.camera.CameraPreview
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
fun NarcoMonitorScreen(
    viewModel: NarcoMonitorViewModel
) {

    val context = LocalContext.current

    var permisoConcedido by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var tab by rememberSaveable { mutableStateOf(0) }
    var abrirMonitor by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = (tab != 0 || abrirMonitor)) { tab = 0; abrirMonitor = false }
    val monitoreando = viewModel.monitoreando

    var interrupcion by rememberSaveable { mutableStateOf<String?>(null) }
    var ultimoResultado by remember { mutableStateOf(0L) }
    LaunchedEffect(monitoreando, permisoConcedido) {
        if (!monitoreando) return@LaunchedEffect
        interrupcion = null
        ultimoResultado = 0L
        val inicio = SystemClock.elapsedRealtime()
        while (viewModel.monitoreando) {
            val ahora = SystemClock.elapsedRealtime()
            val sinRespuesta = if (ultimoResultado == 0L) ahora - inicio > 5000L
                else ahora - ultimoResultado > 1500L
            if (!permisoConcedido || sinRespuesta) {
                interrupcion = "Monitoreo interrumpido: cámara sin respuesta o sin permiso. Reinicia manualmente."
                viewModel.detenerMonitoreo()
                break
            }
            delay(100)
        }
    }
    DisposableEffect(viewModel) {
        onDispose { if (viewModel.monitoreando) viewModel.detenerMonitoreo() }
    }

    val estadoOcular = viewModel.estadoOcular

    val estadoSomnolencia = viewModel.estadoSomnolencia

    val tipoCalibracion = viewModel.tipoCalibracion

    val sonidoHabilitado = viewModel.sonidoHabilitado

    val vibradorDisponible = remember(context) {
        obtenerVibrador(context)?.hasVibrator() == true
    }

    AlarmaVibracion(
        activa = monitoreando &&
                permisoConcedido &&
                estadoSomnolencia.alertaActiva,

        habilitada = viewModel.vibracionHabilitada &&
                vibradorDisponible
    )

    AlarmaSonora(
        activa = monitoreando &&
                permisoConcedido &&
                estadoSomnolencia.alertaActiva,

        habilitada = sonidoHabilitado
    )

    val solicitarPermiso =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { concedido ->

            permisoConcedido = concedido

            if (!concedido) {
                viewModel.detenerMonitoreo()
            }
        }

    Column(Modifier.fillMaxSize()) {
        if (!monitoreando) interrupcion?.let { AlertBanner(it, true) }
        if (monitoreando && permisoConcedido) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                val mensaje = when {
                    estadoSomnolencia.alertaActiva -> "ALERTA: CIERRE OCULAR PROLONGADO"
                    ultimoResultado == 0L -> "Iniciando cámara; aún sin lecturas"
                    !estadoOcular.medicionValida -> "Sin medición ocular válida"
                    else -> "Captura ocular en curso"
                }
                AlertBanner(mensaje, estadoSomnolencia.alertaActiva)
                Box(Modifier.fillMaxWidth().height(120.dp)) {
                    CameraPreview(onEstadoOcular = { estado ->
                        if (viewModel.monitoreando) {
                            ultimoResultado = SystemClock.elapsedRealtime()
                            viewModel.procesarEstadoOcular(estado)
                        }
                    }, onError = {
                        interrupcion = "Monitoreo interrumpido: no se pudo iniciar la cámara."
                        viewModel.detenerMonitoreo()
                    })
                }
                Button(onClick = { viewModel.detenerMonitoreo() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Detener monitoreo")
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                1 -> SensoresScreen()
                2 -> AlertasScreen(viewModel)
                3 -> ActividadScreen(viewModel) { tab = 0; abrirMonitor = false }
                4 -> ConfiguracionScreen(viewModel, vibradorDisponible)
                else -> if (abrirMonitor || monitoreando) MonitoreoScreen(viewModel, permisoConcedido) { solicitarPermiso.launch(Manifest.permission.CAMERA) }
                    else InicioScreen({ abrirMonitor = true }, { tab = 3 })
            }
        }
        androidx.compose.material3.NavigationBar {
            listOf("Inicio", "Sensores", "Alertas", "Historial", "Ajustes").forEachIndexed { i, label ->
                NavigationBarItem(selected = tab == i, onClick = { tab = i; if (!monitoreando) abrirMonitor = false }, enabled = true,
                    icon = { Text(listOf("⌂", "◉", "!", "≡", "⚙")[i]) }, label = { Text(label, fontSize = 10.sp) })
            }
        }
    }
}
