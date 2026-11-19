
package mx.edu.uptex.narcomonitor

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.ImageAnalysis
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                NarcoMonitorScreen()
            }
        }
    }
}

@Composable
fun NarcoMonitorScreen() {

    val context = LocalContext.current

    var permisoConcedido by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var monitoreando by remember {
        mutableStateOf(false)
    }

    // Resultados del analizador facial
    var estadoOcular by remember {
        mutableStateOf(EstadoOcular())
    }

    // El generador se libera cuando esta pantalla sale de composicion.
    val generadorTono = remember { ToneGenerator(AudioManager.STREAM_ALARM, 85) }
    DisposableEffect(generadorTono) {
        onDispose { generadorTono.release() }
    }
    var sonidoHabilitado by remember { mutableStateOf(true) }

    val detector = remember { DetectorSomnolencia() }
    var estadoSomnolencia by remember { mutableStateOf(EstadoSomnolencia()) }
    var muestrasCalibracion by remember { mutableStateOf<List<Float>>(emptyList()) }
    var tipoCalibracion by remember { mutableStateOf<String?>(null) }

    // Un solo sonido al entrar en alerta; no se repite en cada fotograma.
    LaunchedEffect(estadoSomnolencia.alertaActiva, sonidoHabilitado, monitoreando) {
        if (monitoreando && sonidoHabilitado && estadoSomnolencia.alertaActiva) {
            generadorTono.startTone(ToneGenerator.TONE_PROP_BEEP2, 700)
        }
    }

    val solicitarPermiso = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido ->

        permisoConcedido = concedido

        if (!concedido) {
            monitoreando = false
            estadoOcular = EstadoOcular()
            tipoCalibracion = null
            muestrasCalibracion = emptyList()
            detector.detener()
            estadoSomnolencia = detector.estado
        }
    }

    val fondo = Color(0xFF101827)
    val tarjeta = Color(0xFF1E293B)
    val verde = Color(0xFF4ADE80)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(fondo)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Spacer(Modifier.height(20.dp))

        Text(
            text = "NarcoMonitor",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Sistema inteligente de monitoreo",
            color = Color.LightGray,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(24.dp))

        // TARJETA DE ESTADO
        Card(
            colors = CardDefaults.cardColors(
                containerColor = tarjeta
            ),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {

            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                Text(
                    text = "Estado del sistema",
                    color = Color.White,
                    fontSize = 20.sp
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = if (monitoreando && permisoConcedido)
                        "ANALISIS ACTIVADO"
                    else
                        "MONITOREO DETENIDO",
                    color = if (monitoreando && permisoConcedido)
                        verde
                    else
                        Color.LightGray,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Eventos registrados: ${estadoSomnolencia.eventosRegistrados}",
                    color = Color.White
                )

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = {

                        if (monitoreando) {
                            monitoreando = false
                            estadoOcular = EstadoOcular()
                            tipoCalibracion = null
                            muestrasCalibracion = emptyList()
                            detector.detener()
                            estadoSomnolencia = detector.estado

                        } else if (permisoConcedido) {
                            monitoreando = true

                        } else {
                            solicitarPermiso.launch(
                                Manifest.permission.CAMERA
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {

                    Text(
                        if (monitoreando)
                            "Detener monitoreo"
                        else if (!permisoConcedido)
                            "Permitir camara"
                        else
                            "Iniciar monitoreo"
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // VISTA DE CAMARA
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp),
            colors = CardDefaults.cardColors(
                containerColor = tarjeta
            ),
            shape = RoundedCornerShape(16.dp)
        ) {

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {

                if (monitoreando && permisoConcedido) {

                    CameraPreview(
                        onEstadoOcular = { nuevoEstado ->
                            estadoOcular = nuevoEstado
                            val tipo = tipoCalibracion
                            if (tipo != null) {
                                if (nuevoEstado.rostroDetectado &&
                                    nuevoEstado.earPromedio.isFinite() &&
                                    nuevoEstado.earPromedio > 0f
                                ) {
                                    val nuevasMuestras = muestrasCalibracion + nuevoEstado.earPromedio
                                    muestrasCalibracion = nuevasMuestras
                                    if (nuevasMuestras.size >= 30) {
                                        // Mediana para reducir el efecto de valores atipicos.
                                        val ordenadas = nuevasMuestras.sorted()
                                        val referencia = (ordenadas[14] + ordenadas[15]) / 2f
                                        if (tipo == "abiertos") {
                                            detector.calibrarAbierto(referencia)
                                        } else {
                                            detector.calibrarCerrado(referencia)
                                        }
                                        tipoCalibracion = null
                                        muestrasCalibracion = emptyList()
                                        estadoSomnolencia = detector.estado
                                    }
                                }
                            } else {
                                estadoSomnolencia = detector.procesar(nuevoEstado)
                            }
                        }
                    )

                } else {

                    Text(
                        text = "Camara frontal\nInicia para visualizar",
                        color = Color.LightGray,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // RESULTADOS DE MEDIAPIPE
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = tarjeta
            ),
            shape = RoundedCornerShape(16.dp)
        ) {

            Column(
                modifier = Modifier.padding(16.dp)
            ) {

                Text(
                    text = "Analisis ocular",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = if (
                        monitoreando &&
                        estadoOcular.rostroDetectado
                    ) {
                        "Rostro detectado: SI"
                    } else {
                        "Rostro detectado: NO"
                    },
                    color = if (
                        monitoreando &&
                        estadoOcular.rostroDetectado
                    ) verde else Color.LightGray
                )

                Spacer(Modifier.height(10.dp))

                if (
                    monitoreando &&
                    estadoOcular.rostroDetectado
                ) {

                    Text(
                        text = "EAR izquierdo: %.3f".format(
                            estadoOcular.earIzquierdo
                        ),
                        color = Color.White
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = "EAR derecho: %.3f".format(
                            estadoOcular.earDerecho
                        ),
                        color = Color.White
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = "EAR promedio: %.3f".format(
                            estadoOcular.earPromedio
                        ),
                        color = verde,
                        fontWeight = FontWeight.Bold
                    )

                } else {

                    Text(
                        text = "Esperando deteccion facial...",
                        color = Color.LightGray
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // CALIBRACION PERSONALIZADA
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = tarjeta),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Calibracion personalizada", color = Color.White,
                    fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Text(
                    if (estadoSomnolencia.calibrado) "Calibracion completada"
                    else "Calibracion pendiente: mide ojos abiertos y cerrados",
                    color = if (estadoSomnolencia.calibrado) verde else Color.LightGray
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        detector.detener()
                        estadoSomnolencia = detector.estado
                        muestrasCalibracion = emptyList()
                        tipoCalibracion = "abiertos"
                    },
                    enabled = monitoreando && permisoConcedido && tipoCalibracion == null,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Calibrar ojos abiertos") }
                Button(
                    onClick = {
                        detector.detener()
                        estadoSomnolencia = detector.estado
                        muestrasCalibracion = emptyList()
                        tipoCalibracion = "cerrados"
                    },
                    enabled = monitoreando && permisoConcedido && tipoCalibracion == null,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Calibrar ojos cerrados") }
                if (tipoCalibracion != null) {
                    Text(
                        "Calibrando $tipoCalibracion: ${muestrasCalibracion.size}/30 muestras",
                        color = Color.Yellow
                    )
                    TextButton(onClick = {
                        tipoCalibracion = null
                        muestrasCalibracion = emptyList()
                    }) { Text("Cancelar calibracion") }
                }
                if (estadoSomnolencia.calibrado) {
                    Text("Umbral EAR: %.3f".format(estadoSomnolencia.umbralEAR),
                        color = verde)
                }
                TextButton(onClick = {
                    detector.reiniciarTodo()
                    estadoSomnolencia = detector.estado
                    tipoCalibracion = null
                    muestrasCalibracion = emptyList()
                }) { Text("Reiniciar calibracion y contador") }
            }
        }

        Spacer(Modifier.height(16.dp))

        // CONTROL DE SONIDO
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Alerta sonora", color = Color.White)
            Switch(
                checked = sonidoHabilitado,
                onCheckedChange = { sonidoHabilitado = it }
            )
        }

        Spacer(Modifier.height(12.dp))

        // ALERTA DE CIERRE OCULAR
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (estadoSomnolencia.alertaActiva)
                    Color(0xFF7F1D1D) else tarjeta
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Detector de cierre ocular", color = Color.White,
                    fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                val mensaje = when {
                    !monitoreando -> "Monitoreo detenido"
                    tipoCalibracion != null -> "Calibracion en curso"
                    !estadoSomnolencia.calibrado -> "Esperando calibracion"
                    !estadoOcular.rostroDetectado -> "Rostro no detectado"
                    estadoSomnolencia.alertaActiva -> "ALERTA: CIERRE OCULAR PROLONGADO"
                    estadoSomnolencia.ojosCerrados -> "Ojos cerrados"
                    else -> "Sin cierre prolongado detectado"
                }
                Text(mensaje,
                    color = if (estadoSomnolencia.alertaActiva) Color.Yellow else Color.White,
                    fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Duracion del cierre: %.2f s".format(
                    estadoSomnolencia.duracionCierreMs / 1000f), color = Color.White)
                Text("Eventos detectados: ${estadoSomnolencia.eventosRegistrados}",
                    color = verde)
            }
        }

        Spacer(Modifier.height(20.dp))

        Text(
            text = "Prototipo universitario v0.5 (alertas sonoras)",
            color = Color.Gray,
            fontSize = 12.sp
        )
    }
}

@Composable
fun CameraPreview(
    onEstadoOcular: (EstadoOcular) -> Unit
) {

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val callbackActual by rememberUpdatedState(
        onEstadoOcular
    )

    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var errorCamara by remember {
        mutableStateOf<String?>(null)
    }

    DisposableEffect(
        context,
        lifecycleOwner,
        previewView
    ) {

        var activo = true

        var providerActual: ProcessCameraProvider? = null
        var imageAnalysisActual: ImageAnalysis? = null
        var analyzer: FaceAnalyzer? = null

        val executor = Executors.newSingleThreadExecutor()
        val mainExecutor = ContextCompat.getMainExecutor(context)

        val futuro = ProcessCameraProvider.getInstance(
            context
        )

        futuro.addListener({

            if (activo) {

                try {

                    val provider = futuro.get()
                    providerActual = provider

                    val selector =
                        CameraSelector.DEFAULT_FRONT_CAMERA

                    if (!provider.hasCamera(selector)) {

                        errorCamara =
                            "No hay camara frontal disponible"

                    } else {

                        val preview = Preview.Builder()
                            .build()
                            .also {
                                it.surfaceProvider =
                                    previewView.surfaceProvider
                            }

                        val imageAnalysis = ImageAnalysis.Builder()
                            .setOutputImageFormat(
                                ImageAnalysis
                                    .OUTPUT_IMAGE_FORMAT_RGBA_8888
                            )
                            .setBackpressureStrategy(
                                ImageAnalysis
                                    .STRATEGY_KEEP_ONLY_LATEST
                            )
                            .build()

                        imageAnalysisActual = imageAnalysis

                        val faceAnalyzer = FaceAnalyzer(context) {
                                estado ->

                            mainExecutor.execute {
                                if (activo) {
                                    callbackActual(estado)
                                }
                            }
                        }

                        analyzer = faceAnalyzer

                        imageAnalysis.setAnalyzer(
                            executor,
                            faceAnalyzer
                        )

                        provider.unbindAll()

                        provider.bindToLifecycle(
                            lifecycleOwner,
                            selector,
                            preview,
                            imageAnalysis
                        )

                        errorCamara = null
                    }

                } catch (e: Exception) {

                    android.util.Log.e(
                        "NarcoMonitor",
                        "Error al iniciar CameraX",
                        e
                    )

                    errorCamara =
                        "Error de camara: ${e.message}"
                }
            }

        }, mainExecutor)

        onDispose {

            activo = false

            imageAnalysisActual?.clearAnalyzer()
            providerActual?.unbindAll()

            // Cerrar MediaPipe en el hilo de análisis
            if (!executor.isShutdown) {
                executor.execute {
                    analyzer?.close()
                }
                executor.shutdown()
            }
        }
    }

    if (errorCamara != null) {

        Text(
            text = errorCamara ?: "",
            color = Color.Red,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(16.dp)
        )

    } else {

        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )
    }
}
