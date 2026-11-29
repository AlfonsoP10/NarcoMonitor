package mx.edu.uptex.narcomonitor.camera

import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.ImageAnalysis
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors
import mx.edu.uptex.narcomonitor.detection.EstadoOcular

@Composable
fun CameraPreview(
    onEstadoOcular: (EstadoOcular) -> Unit,
    onError: () -> Unit = {}
) {

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val callbackActual by rememberUpdatedState(
        onEstadoOcular
    )

    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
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
                        "Error al iniciar CameraX"
                    )

                    errorCamara =
                        "No se pudo iniciar la cámara."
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

    val callbackError by rememberUpdatedState(onError)
    LaunchedEffect(errorCamara) {
        if (errorCamara != null) callbackError()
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
