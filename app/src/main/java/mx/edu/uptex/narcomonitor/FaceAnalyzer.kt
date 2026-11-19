package mx.edu.uptex.narcomonitor

import android.content.Context
import android.graphics.Bitmap
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult
import kotlin.math.hypot

data class EstadoOcular(
    val rostroDetectado: Boolean = false,
    val earIzquierdo: Float = 0f,
    val earDerecho: Float = 0f
) {
    val earPromedio: Float
        get() = (earIzquierdo + earDerecho) / 2f
}

class FaceAnalyzer(
    context: Context,
    private val onResultado: (EstadoOcular) -> Unit
) : ImageAnalysis.Analyzer, AutoCloseable {

    private val landmarker: FaceLandmarker

    init {
        val baseOptions = BaseOptions.builder()
            .setModelAssetPath("face_landmarker.task")
            .build()

        val options = FaceLandmarker.FaceLandmarkerOptions
            .builder()
            .setBaseOptions(baseOptions)
            .setRunningMode(RunningMode.IMAGE)
            .setNumFaces(1)
            .build()

        landmarker = FaceLandmarker.createFromOptions(
            context.applicationContext,
            options
        )
    }

    override fun analyze(image: ImageProxy) {
        try {
            // CameraX entrega fotogramas RGBA.
            val bitmap = image.toBitmap()

            val matrix = android.graphics.Matrix().apply {
                postRotate(
                    image.imageInfo.rotationDegrees.toFloat()
                )
            }

            val rotated = Bitmap.createBitmap(
                bitmap,
                0,
                0,
                bitmap.width,
                bitmap.height,
                matrix,
                true
            )

            val mpImage = BitmapImageBuilder(rotated).build()
            val resultado = landmarker.detect(mpImage)

            onResultado(calcularEstado(resultado))

        } catch (e: Exception) {
            android.util.Log.e(
                "NarcoMonitor",
                "Error al analizar rostro",
                e
            )
            onResultado(EstadoOcular())
        } finally {
            image.close()
        }
    }

    private fun calcularEstado(
        resultado: FaceLandmarkerResult
    ): EstadoOcular {

        val rostro = resultado.faceLandmarks()
            .firstOrNull()
            ?: return EstadoOcular()

        fun ear(indices: IntArray): Float {
            fun distancia(a: Int, b: Int): Float {
                val p1 = rostro[indices[a]]
                val p2 = rostro[indices[b]]

                return hypot(
                    p1.x() - p2.x(),
                    p1.y() - p2.y()
                )
            }

            val vertical1 = distancia(1, 5)
            val vertical2 = distancia(2, 4)
            val horizontal = distancia(0, 3)

            if (horizontal <= 0f) return 0f

            return (vertical1 + vertical2) /
                    (2f * horizontal)
        }

        val izquierdo = intArrayOf(
            33, 160, 158, 133, 153, 144
        )

        val derecho = intArrayOf(
            362, 385, 387, 263, 373, 380
        )

        return EstadoOcular(
            rostroDetectado = true,
            earIzquierdo = ear(izquierdo),
            earDerecho = ear(derecho)
        )
    }

    override fun close() {
        landmarker.close()
    }
}