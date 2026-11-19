package mx.edu.uptex.narcomonitor.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import mx.edu.uptex.narcomonitor.detection.DetectorSomnolencia
import mx.edu.uptex.narcomonitor.detection.EstadoOcular
import mx.edu.uptex.narcomonitor.detection.EstadoSomnolencia

/** Estado y reglas de monitoreo independientes de la interfaz Compose. */
class NarcoMonitorViewModel : ViewModel() {
    private val detector = DetectorSomnolencia()

    var monitoreando by mutableStateOf(false)
        private set
    var estadoOcular by mutableStateOf(EstadoOcular())
        private set
    var estadoSomnolencia by mutableStateOf(EstadoSomnolencia())
        private set
    var sonidoHabilitado by mutableStateOf(true)
        private set
    var muestrasCalibracion by mutableStateOf<List<Float>>(emptyList())
        private set
    var tipoCalibracion by mutableStateOf<String?>(null)
        private set

    fun iniciarMonitoreo() {
        monitoreando = true
    }

    fun detenerMonitoreo() {
        monitoreando = false
        estadoOcular = EstadoOcular()
        cancelarCalibracion()
        detector.detener()
        estadoSomnolencia = detector.estado
    }

    fun establecerSonidoHabilitado(habilitado: Boolean) {
        sonidoHabilitado = habilitado
    }

    fun iniciarCalibracionAbiertos() = iniciarCalibracion("abiertos")
    fun iniciarCalibracionCerrados() = iniciarCalibracion("cerrados")

    private fun iniciarCalibracion(tipo: String) {
        if (!monitoreando || tipoCalibracion != null) return
        detector.detener()
        estadoSomnolencia = detector.estado
        muestrasCalibracion = emptyList()
        tipoCalibracion = tipo
    }

    fun cancelarCalibracion() {
        tipoCalibracion = null
        muestrasCalibracion = emptyList()
    }

    fun reiniciarCalibracionYContador() {
        detector.reiniciarTodo()
        estadoSomnolencia = detector.estado
        cancelarCalibracion()
    }

    fun procesarEstadoOcular(nuevoEstado: EstadoOcular) {
        if (!monitoreando) return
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
                    val ordenadas = nuevasMuestras.sorted()
                    val referencia = (ordenadas[14] + ordenadas[15]) / 2f
                    if (tipo == "abiertos") {
                        detector.calibrarAbierto(referencia)
                    } else {
                        detector.calibrarCerrado(referencia)
                    }
                    cancelarCalibracion()
                    estadoSomnolencia = detector.estado
                }
            }
        } else {
            estadoSomnolencia = detector.procesar(nuevoEstado)
        }
    }

    override fun onCleared() {
        detector.detener()
        super.onCleared()
    }
}
