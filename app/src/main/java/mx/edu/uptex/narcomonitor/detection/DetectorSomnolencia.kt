package mx.edu.uptex.narcomonitor.detection

import mx.edu.uptex.narcomonitor.detection.EstadoOcular

import android.os.SystemClock

data class EstadoSomnolencia(
    val calibrado: Boolean = false,
    val umbralEAR: Float = 0f,
    val ojosCerrados: Boolean = false,
    val duracionCierreMs: Long = 0L,
    val alertaActiva: Boolean = false,
    val eventosRegistrados: Int = 0
)

class DetectorSomnolencia(private val duracionAlertaMs: Long = 2000L) {
    private var earAbierto: Float? = null
    private var earCerrado: Float? = null
    private var inicioCierre: Long? = null
    private var alertaRegistrada = false
    private var eventos = 0

    var estado = EstadoSomnolencia()
        private set

    fun calibrarAbierto(ear: Float) {
        if (!ear.isFinite() || ear <= 0f) return
        earAbierto = ear
        actualizarCalibracion()
    }

    fun calibrarCerrado(ear: Float) {
        if (!ear.isFinite() || ear < 0f) return
        earCerrado = ear
        actualizarCalibracion()
    }

    private fun actualizarCalibracion() {
        val abierto = earAbierto
        val cerrado = earCerrado
        inicioCierre = null
        alertaRegistrada = false
        estado = if (abierto != null && cerrado != null && abierto > cerrado + 0.03f) {
            EstadoSomnolencia(
                calibrado = true,
                umbralEAR = (abierto + cerrado) / 2f,
                eventosRegistrados = eventos
            )
        } else {
            EstadoSomnolencia(eventosRegistrados = eventos)
        }
    }

    fun procesar(
        estadoOcular: EstadoOcular,
        tiempoMs: Long = SystemClock.elapsedRealtime()
    ): EstadoSomnolencia {
        if (!estado.calibrado) return estado
        if (!estadoOcular.rostroDetectado || !estadoOcular.earPromedio.isFinite()) {
            detener()
            return estado
        }
        if (estadoOcular.earPromedio >= estado.umbralEAR) {
            detener()
            return estado
        }
        val inicio = inicioCierre ?: tiempoMs.also { inicioCierre = it }
        val duracion = (tiempoMs - inicio).coerceAtLeast(0L)
        val alerta = duracion >= duracionAlertaMs
        if (alerta && !alertaRegistrada) {
            eventos++
            alertaRegistrada = true
        }
        estado = estado.copy(
            ojosCerrados = true,
            duracionCierreMs = duracion,
            alertaActiva = alerta,
            eventosRegistrados = eventos
        )
        return estado
    }

    fun detener() {
        inicioCierre = null
        alertaRegistrada = false
        estado = estado.copy(
            ojosCerrados = false,
            duracionCierreMs = 0L,
            alertaActiva = false
        )
    }

    fun reiniciarTodo() {
        earAbierto = null
        earCerrado = null
        inicioCierre = null
        alertaRegistrada = false
        eventos = 0
        estado = EstadoSomnolencia()
    }
}
