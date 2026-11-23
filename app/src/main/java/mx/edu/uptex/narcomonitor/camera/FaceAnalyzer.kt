package mx.edu.uptex.narcomonitor.camera
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult
import mx.edu.uptex.narcomonitor.detection.EstadoOcular
import kotlin.math.hypot

class FaceAnalyzer(context: Context, private val onResultado: (EstadoOcular) -> Unit) : ImageAnalysis.Analyzer, AutoCloseable {
    private val landmarker = FaceLandmarker.createFromOptions(context.applicationContext,
        FaceLandmarker.FaceLandmarkerOptions.builder().setBaseOptions(BaseOptions.builder().setModelAssetPath("face_landmarker.task").build()).setRunningMode(RunningMode.IMAGE).setNumFaces(1).build())
    override fun analyze(image: ImageProxy) {
        try {
            val bitmap = image.toBitmap()
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(image.imageInfo.rotationDegrees.toFloat()) }, true)
            val mpImage = BitmapImageBuilder(rotated).build()
            try { onResultado(calcularEstado(landmarker.detect(mpImage), rotated.width, rotated.height)) }
            finally { mpImage.close() }
        } catch (e: Exception) {
            Log.e("NarcoMonitor", "Error al analizar rostro", e)
            onResultado(EstadoOcular())
        } finally { image.close() }
    }
    private fun calcularEstado(resultado: FaceLandmarkerResult, ancho: Int, alto: Int): EstadoOcular {
        val rostro = resultado.faceLandmarks().firstOrNull() ?: return EstadoOcular()
        fun ear(indices: IntArray): Float {
            if (indices.any { it >= rostro.size }) return Float.NaN
            fun distancia(a: Int, b: Int): Float {
                val p = rostro[indices[a]]; val q = rostro[indices[b]]
                return hypot((p.x()-q.x())*ancho, (p.y()-q.y())*alto)
            }
            val h = distancia(0,3)
            if (!h.isFinite() || h <= 0f) return Float.NaN
            return (distancia(1,5)+distancia(2,4))/(2f*h)
        }
        return EstadoOcular(true, ear(intArrayOf(33,160,158,133,153,144)), ear(intArrayOf(362,385,387,263,373,380)))
    }
    override fun close() { landmarker.close() }
}
