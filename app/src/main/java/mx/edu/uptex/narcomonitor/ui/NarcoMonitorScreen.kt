package mx.edu.uptex.narcomonitor.ui

import mx.edu.uptex.narcomonitor.ui.theme.*

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import android.os.SystemClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import com.google.gson.JsonObject
import com.google.gson.JsonNull
import mx.edu.uptex.narcomonitor.data.remote.ApiClient
import mx.edu.uptex.narcomonitor.data.session.SessionManager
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
    viewModel: NarcoMonitorViewModel,
    nombre: String,
    sincronizacion: EstadoSync,
    onSalir: () -> Unit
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
    var abrirCalibracion by remember { mutableStateOf(false) }
    BackHandler(enabled = (tab != 0 || abrirMonitor)) { tab = 0; abrirMonitor = false }
    val monitoreando = viewModel.monitoreando

    var interrupcion by rememberSaveable { mutableStateOf<String?>(null) }
    var ultimoResultado by remember { mutableStateOf(0L) }
    val muestrasEAR = remember(monitoreando, viewModel) { mutableStateListOf<MuestraEAR>() }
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

    var inicioSesion by remember { mutableStateOf(0L) }
    var segundos by remember { mutableStateOf(0L) }
    LaunchedEffect(monitoreando) {
        if (monitoreando) {
            inicioSesion = SystemClock.elapsedRealtime()
            while (viewModel.monitoreando) {
                segundos = (SystemClock.elapsedRealtime() - inicioSesion) / 1000L
                delay(250)
            }
        } else { segundos = 0L }
    }
    val sessionManager = remember(context) { SessionManager(context.applicationContext) }
    LaunchedEffect(viewModel, monitoreando, permisoConcedido) {
        val session = withContext(Dispatchers.IO) { sessionManager.obtenerSesionGuardada() } ?: return@LaunchedEffect
        do {
            try {
                if (!withContext(Dispatchers.IO) { sessionManager.esTokenActual(session.token) }) break
                val active = viewModel.monitoreando && permisoConcedido
                val ocular = viewModel.estadoOcular
                val detector = viewModel.estadoSomnolencia
                val fresh = active && ultimoResultado != 0L && SystemClock.elapsedRealtime() - ultimoResultado <= 1500L
                val valid = fresh && ocular.medicionValida && ocular.rostroDetectado && ocular.earPromedio.isFinite() && ocular.earPromedio >= 0f
                val body = JsonObject().apply {
                    addProperty("activo", active)
                    addProperty("captura", fresh)
                    if (valid) addProperty("ear", ocular.earPromedio) else add("ear", JsonNull.INSTANCE)
                    if (active && detector.calibrado && detector.umbralEAR.isFinite()) addProperty("umbral", detector.umbralEAR) else add("umbral", JsonNull.INSTANCE)
                    addProperty("segundos", if (active) segundos else 0L)
                    if (valid) addProperty("cierre_ms", detector.duracionCierreMs) else add("cierre_ms", JsonNull.INSTANCE)
                    addProperty("contador", detector.eventosRegistrados)
                    addProperty("alarma", active && detector.alertaActiva)
                    addProperty("cerrados", valid && detector.ojosCerrados)
                }
                withTimeout(2500L) { ApiClient.iotApi.post("api/monitoreo/vivo", "Bearer ${session.token}", body) }
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) { /* Remote failure does not stop capture. */ }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { /* Local detection remains independent. */ }
            if (!monitoreando || !permisoConcedido) break
            delay(1000L)
        } while (viewModel.monitoreando)
    }
    val scrollMonitor = rememberScrollState()
    // Keep capture and alarms outside the animated destination content.
    val movimientoPermitido = android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    val animarDestino = movimientoPermitido && !monitoreando && tab != 2 && tab != 3
    val entrada = remember(tab, animarDestino) { Animatable(if (animarDestino) 0.88f else 1f) }
    LaunchedEffect(entrada) { entrada.animateTo(1f, tween(durationMillis = 180)) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        Column(Modifier.weight(1f).fillMaxWidth().then(if (tab == 2) Modifier.verticalScroll(scrollMonitor) else Modifier)) {
            if (!monitoreando) interrupcion?.let { AlertBanner(it, true) }
            if (tab == 2) MonitorHeader({ tab = 0 }, sincronizacion, { tab = 3 }, { tab = 4 })
            if (tab == 2 || (monitoreando && permisoConcedido)) {
                MonitorCapture(viewModel, permisoConcedido, ultimoResultado != 0L, tab == 2, muestrasEAR,
                    onEstado = { estado ->
                        if (viewModel.monitoreando) {
                            ultimoResultado = SystemClock.elapsedRealtime()
                            val valor = estado.earPromedio.takeIf { estado.medicionValida && estado.rostroDetectado && it.isFinite() && it >= 0f }
                            val anterior = muestrasEAR.lastOrNull()
                            if (anterior == null || ultimoResultado - anterior.tiempo >= 200L || (anterior.valor == null) != (valor == null)) {
                                muestrasEAR.add(MuestraEAR(ultimoResultado, valor))
                                while (muestrasEAR.isNotEmpty() && (ultimoResultado - muestrasEAR.first().tiempo > 12000L || muestrasEAR.size > 240)) muestrasEAR.removeAt(0)
                            }
                            viewModel.procesarEstadoOcular(estado)
                        }
                    }, onError = {
                        interrupcion = "Monitoreo interrumpido: no se pudo iniciar la cámara."
                        viewModel.detenerMonitoreo()
                    }, onOpen = { tab = 2 })
            }
            if (tab == 2) {
                MonitoreoScreen(viewModel, permisoConcedido, segundos, { solicitarPermiso.launch(Manifest.permission.CAMERA) }, { tab = 1 }, abrirCalibracion, { abrirCalibracion = false })
            } else Box(Modifier.weight(1f).fillMaxWidth().graphicsLayer {
                alpha = if (animarDestino) entrada.value else 1f
            }) {
                when (tab) {
                    1 -> ActividadScreen(viewModel, sincronizacion, { tab = 0 }, { tab = 3 }, { tab = 4 }) { tab = 2 }
                    3 -> AlertasScreen(viewModel, sincronizacion, { tab = 0 }, { tab = 4 }, vibradorDisponible)
                    4 -> ConfiguracionScreen(viewModel, vibradorDisponible, nombre, sincronizacion,
                        onBack = { tab = 0 }, onAlerts = { tab = 3 }, onMonitor = { abrirCalibracion = true; tab = 2 }, onSalir = onSalir)
                    else -> InicioScreen(viewModel, nombre, { tab = 2 }, { tab = 1 }, { tab = 3 }, { tab = 4 }, sincronizacion)
                }
            }
        }
        InicioNavigation(tab) { tab = it; abrirMonitor = false }
    }
}
