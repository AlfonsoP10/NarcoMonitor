
package mx.edu.uptex.narcomonitor.viewmodel

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import mx.edu.uptex.narcomonitor.data.local.NarcoMonitorDatabase
import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity
import mx.edu.uptex.narcomonitor.data.repository.EventoRepository
import mx.edu.uptex.narcomonitor.detection.DetectorSomnolencia
import mx.edu.uptex.narcomonitor.detection.EstadoOcular
import mx.edu.uptex.narcomonitor.detection.EstadoSomnolencia
import java.util.UUID

class NarcoMonitorViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val detector = DetectorSomnolencia()

    // BASE DE DATOS

    private val repository = EventoRepository(
        NarcoMonitorDatabase
            .obtenerInstancia(application)
            .eventoDao()
    )

    val historialEventos = repository.eventos
    val cantidadEventosGuardados = repository.cantidadEventos

    var errorAlmacenamiento by mutableStateOf<String?>(null)
        private set

    private val operacionesBD =
        Channel<suspend () -> Unit>(Channel.UNLIMITED)

    private val almacenamientoScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Main)

    init {
        almacenamientoScope.launch {

            try {
                repository.recuperarEventosPendientes()
            } catch (e: Exception) {
                registrarErrorBD(e)
            }

            for (operacion in operacionesBD) {
                try {
                    operacion()
                } catch (e: Exception) {
                    registrarErrorBD(e)
                }
            }
        }
    }

    private fun registrarErrorBD(e: Exception) {
        errorAlmacenamiento = e.message
            ?: "Error de almacenamiento"

        Log.e("NarcoMonitorDB", "Error en Room", e)
    }

    // ESTADO DEL MONITOREO

    var monitoreando by mutableStateOf(false)
        private set

    var estadoOcular by mutableStateOf(EstadoOcular())
        private set

    var estadoSomnolencia by mutableStateOf(
        EstadoSomnolencia()
    )
        private set

    var sonidoHabilitado by mutableStateOf(true)
        private set

    var muestrasCalibracion by mutableStateOf<List<Float>>(
        emptyList()
    )
        private set

    var tipoCalibracion by mutableStateOf<String?>(null)
        private set

    // CONTROL DE EVENTOS

    private var inicioCierreMs: Long? = null

    private var fechaInicioCierre: Long = 0L

    private var ultimoCierreObservadoMs: Long = 0L

    private var earMinimoCierre: Float =
        Float.POSITIVE_INFINITY

    private var eventoActivo: EventoEntity? = null

    // MONITOREO

    fun iniciarMonitoreo() {
        monitoreando = true
    }

    fun detenerMonitoreo() {

        finalizarEvento(
            motivo = "MONITOREO_DETENIDO",
            interrumpido = true
        )

        monitoreando = false

        estadoOcular = EstadoOcular()

        cancelarCalibracion()

        detector.detener()

        estadoSomnolencia = detector.estado
    }

    fun establecerSonidoHabilitado(
        habilitado: Boolean
    ) {
        sonidoHabilitado = habilitado
    }

    // CALIBRACION

    fun iniciarCalibracionAbiertos() =
        iniciarCalibracion("abiertos")

    fun iniciarCalibracionCerrados() =
        iniciarCalibracion("cerrados")

    private fun iniciarCalibracion(tipo: String) {

        if (!monitoreando || tipoCalibracion != null) {
            return
        }

        finalizarEvento(
            motivo = "INICIO_CALIBRACION",
            interrumpido = true
        )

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

        finalizarEvento(
            motivo = "REINICIO_CALIBRACION",
            interrumpido = true
        )

        detector.reiniciarTodo()

        estadoSomnolencia = detector.estado

        cancelarCalibracion()
    }

    // PROCESAMIENTO OCULAR

    fun procesarEstadoOcular(
        nuevoEstado: EstadoOcular
    ) {

        if (!monitoreando) return

        estadoOcular = nuevoEstado

        val tipo = tipoCalibracion

        if (tipo != null) {

            procesarCalibracion(
                nuevoEstado,
                tipo
            )

        } else {

            val tiempoActual =
                SystemClock.elapsedRealtime()

            estadoSomnolencia = detector.procesar(
                nuevoEstado,
                tiempoActual
            )

            gestionarEvento(
                nuevoEstado,
                tiempoActual
            )
        }
    }

    private fun procesarCalibracion(
        nuevoEstado: EstadoOcular,
        tipo: String
    ) {

        if (
            nuevoEstado.rostroDetectado &&
            nuevoEstado.earPromedio.isFinite() &&
            nuevoEstado.earPromedio > 0f
        ) {

            val nuevasMuestras =
                muestrasCalibracion +
                        nuevoEstado.earPromedio

            muestrasCalibracion = nuevasMuestras

            if (nuevasMuestras.size >= 30) {

                val ordenadas =
                    nuevasMuestras.sorted()

                val referencia =
                    (ordenadas[14] + ordenadas[15]) / 2f

                if (tipo == "abiertos") {

                    detector.calibrarAbierto(
                        referencia
                    )

                } else {

                    detector.calibrarCerrado(
                        referencia
                    )
                }

                cancelarCalibracion()

                estadoSomnolencia = detector.estado
            }
        }
    }

    // REGISTRO DE EVENTOS

    private fun gestionarEvento(
        nuevoEstado: EstadoOcular,
        tiempoActual: Long
    ) {

        if (!estadoSomnolencia.calibrado) {

            finalizarEvento(
                motivo = "SIN_CALIBRACION",
                interrumpido = true
            )

            return
        }

        if (
            !nuevoEstado.rostroDetectado ||
            !nuevoEstado.earPromedio.isFinite()
        ) {

            finalizarEvento(
                motivo = "ROSTRO_NO_DETECTADO",
                interrumpido = true
            )

            return
        }

        if (estadoSomnolencia.ojosCerrados) {

            if (inicioCierreMs == null) {

                inicioCierreMs = tiempoActual

                fechaInicioCierre =
                    System.currentTimeMillis()

                earMinimoCierre =
                    nuevoEstado.earPromedio
            }

            ultimoCierreObservadoMs = tiempoActual

            earMinimoCierre = minOf(
                earMinimoCierre,
                nuevoEstado.earPromedio
            )

            if (
                estadoSomnolencia.alertaActiva &&
                eventoActivo == null
            ) {

                crearEvento()
            }

        } else {

            finalizarEvento(
                motivo = "OJOS_ABIERTOS",
                interrumpido = false,
                tiempoFin = tiempoActual
            )
        }
    }

    private fun crearEvento() {

        val evento = EventoEntity(

            id = UUID.randomUUID().toString(),

            fechaHoraInicio = fechaInicioCierre,

            duracionMs =
                estadoSomnolencia.duracionCierreMs,

            earMinimo = earMinimoCierre,

            umbralEar = estadoSomnolencia.umbralEAR,

            alarmaActivada = true,

            estado = "EN_CURSO"
        )

        eventoActivo = evento

        operacionesBD.trySend {

            repository.insertarEvento(evento)

            Log.d(
                "NarcoMonitorDB",
                "Evento guardado: ${evento.id}"
            )
        }
    }

    private fun finalizarEvento(
        motivo: String,
        interrumpido: Boolean,
        tiempoFin: Long = SystemClock.elapsedRealtime()
    ) {

        val evento = eventoActivo

        val inicio = inicioCierreMs

        if (evento != null && inicio != null) {

            val finObservado = if (interrumpido) {
                ultimoCierreObservadoMs
            } else {
                tiempoFin
            }

            val duracion = (
                    finObservado - inicio
                    ).coerceAtLeast(0L)

            val eventoActualizado = evento.copy(

                fechaHoraFin =
                    fechaInicioCierre + duracion,

                duracionMs = duracion,

                earMinimo = earMinimoCierre,

                estado = if (interrumpido) {
                    "INTERRUMPIDO"
                } else {
                    "FINALIZADO"
                },

                motivoFinalizacion = motivo
            )

            operacionesBD.trySend {

                repository.actualizarEvento(
                    eventoActualizado
                )

                Log.d(
                    "NarcoMonitorDB",
                    "Evento terminado: " +
                            "${eventoActualizado.duracionMs} ms"
                )
            }
        }

        eventoActivo = null

        inicioCierreMs = null

        fechaInicioCierre = 0L

        ultimoCierreObservadoMs = 0L

        earMinimoCierre = Float.POSITIVE_INFINITY
    }

    override fun onCleared() {

        finalizarEvento(
            motivo = "CIERRE_VIEWMODEL",
            interrumpido = true
        )

        detector.detener()

        operacionesBD.close()

        super.onCleared()
    }
}
