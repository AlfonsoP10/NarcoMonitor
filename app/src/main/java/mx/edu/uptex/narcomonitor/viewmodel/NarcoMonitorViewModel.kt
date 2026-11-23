package mx.edu.uptex.narcomonitor.viewmodel
import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import mx.edu.uptex.narcomonitor.data.local.NarcoMonitorDatabase
import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity
import mx.edu.uptex.narcomonitor.data.repository.EventoRepository
import mx.edu.uptex.narcomonitor.detection.*
import java.util.UUID
import mx.edu.uptex.narcomonitor.preferences.PreferenciasMonitor

class NarcoMonitorViewModel(application: Application) : AndroidViewModel(application) {
    private val preferencias = PreferenciasMonitor(application)
    private val detector = DetectorSomnolencia().apply {
        preferencias.cargarCalibracion()?.let { restaurarCalibracion(it.first, it.second) }
    }
    private val repository = EventoRepository(NarcoMonitorDatabase.obtenerInstancia(application).eventoDao())
    val historialEventos = repository.eventos
    val cantidadEventosGuardados = repository.cantidadEventos
    var errorAlmacenamiento by mutableStateOf<String?>(null)
        private set
    private val operacionesBD = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private val almacenamientoScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    init {
        almacenamientoScope.launch {
            try { repository.recuperarEventosPendientes() } catch (e: Exception) { registrarErrorBD(e) }
            for (operacion in operacionesBD) {
                try { operacion() } catch (e: Exception) { registrarErrorBD(e) }
            }
        }
    }
    private fun registrarErrorBD(e: Exception) { errorAlmacenamiento = e.message ?: "Error de almacenamiento"; Log.e("NarcoMonitorDB", "Error en Room", e) }
    var monitoreando by mutableStateOf(false)
        private set
    var estadoOcular by mutableStateOf(EstadoOcular())
        private set
    var estadoSomnolencia by mutableStateOf(detector.estado)
        private set
    var sonidoHabilitado by mutableStateOf(preferencias.cargarSonido())
        private set
    var vibracionHabilitada by mutableStateOf(preferencias.cargarVibracion())
        private set
    fun establecerVibracionHabilitada(habilitada: Boolean) { vibracionHabilitada = habilitada; preferencias.guardarVibracion(habilitada) }
    var muestrasCalibracion by mutableStateOf<List<Float>>(emptyList())
        private set
    var tipoCalibracion by mutableStateOf<String?>(null)
        private set
    private var inicioCierreMs: Long? = null
    private var fechaInicioCierre = 0L
    private var ultimoCierreObservadoMs = 0L
    private var earMinimoCierre = Float.POSITIVE_INFINITY
    private var eventoActivo: EventoEntity? = null
    private var ultimoFotograma: Long? = null
    private var vigilancia: Job? = null
    private val vigilanciaScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    fun iniciarMonitoreo() {
        monitoreando = true
        ultimoFotograma = null
        vigilancia?.cancel()
        vigilancia = vigilanciaScope.launch {
            while (isActive) {
                delay(100)
                val ultimo = ultimoFotograma
                if (ultimo != null && SystemClock.elapsedRealtime()-ultimo > 500L) {
                    finalizarEvento("INTERVALO_EXCESIVO", true)
                    detector.detener(); estadoSomnolencia = detector.estado
                    estadoOcular = EstadoOcular(); ultimoFotograma = null
                    muestrasCalibracion = emptyList()
                }
            }
        }
    }
    fun detenerMonitoreo() {
        vigilancia?.cancel(); ultimoFotograma=null
        finalizarEvento("MONITOREO_DETENIDO", true)
        monitoreando=false; estadoOcular=EstadoOcular(); cancelarCalibracion(); detector.detener(); estadoSomnolencia=detector.estado
    }
    fun establecerSonidoHabilitado(habilitado: Boolean) { sonidoHabilitado=habilitado; preferencias.guardarSonido(habilitado) }
    fun iniciarCalibracionAbiertos() = iniciarCalibracion("abiertos")
    fun iniciarCalibracionCerrados() = iniciarCalibracion("cerrados")
    private fun iniciarCalibracion(tipo: String) {
        if (!monitoreando || tipoCalibracion != null) return
        finalizarEvento("INICIO_CALIBRACION", true); detector.detener(); estadoSomnolencia=detector.estado
        muestrasCalibracion=emptyList(); tipoCalibracion=tipo
    }
    fun cancelarCalibracion() { tipoCalibracion=null; muestrasCalibracion=emptyList() }
    fun reiniciarCalibracionYContador() {
        finalizarEvento("REINICIO_CALIBRACION", true); detector.reiniciarTodo(); preferencias.guardarCalibracion(null); estadoSomnolencia=detector.estado; cancelarCalibracion()
    }
    fun procesarEstadoOcular(nuevoEstado: EstadoOcular) {
        if (!monitoreando) return
        val ahora = SystemClock.elapsedRealtime()
        ultimoFotograma=ahora; estadoOcular=nuevoEstado
        val tipo=tipoCalibracion
        if (tipo != null) {
            if (!nuevoEstado.medicionValida) { muestrasCalibracion=emptyList(); return }
            val muestras=muestrasCalibracion+nuevoEstado.earPromedio
            muestrasCalibracion=muestras
            if (muestras.size >= 30) {
                val ordenadas=muestras.sorted(); val referencia=(ordenadas[14]+ordenadas[15])/2f
                if (tipo=="abiertos") detector.calibrarAbierto(referencia) else detector.calibrarCerrado(referencia)
                preferencias.guardarCalibracion(detector.referenciasCalibracion())
                cancelarCalibracion(); estadoSomnolencia=detector.estado
            }
        } else {
            estadoSomnolencia=detector.procesar(nuevoEstado, ahora)
            gestionarEvento(nuevoEstado, ahora)
        }
    }
    private fun gestionarEvento(nuevoEstado: EstadoOcular, tiempoActual: Long) {
        if (!estadoSomnolencia.calibrado) { finalizarEvento("SIN_CALIBRACION", true); return }
        estadoSomnolencia.motivoInterrupcion?.let { finalizarEvento(it, true); return }
        if (estadoSomnolencia.ojosCerrados) {
            if (inicioCierreMs == null) {
                inicioCierreMs=tiempoActual; fechaInicioCierre=System.currentTimeMillis(); earMinimoCierre=nuevoEstado.earPromedio
            }
            ultimoCierreObservadoMs=tiempoActual; earMinimoCierre=minOf(earMinimoCierre,nuevoEstado.earPromedio)
            if (estadoSomnolencia.alertaActiva && eventoActivo == null) crearEvento()
        } else finalizarEvento("OJOS_ABIERTOS", false, tiempoActual)
    }
    private fun crearEvento() {
        val evento=EventoEntity(id=UUID.randomUUID().toString(), fechaHoraInicio=fechaInicioCierre, duracionMs=estadoSomnolencia.duracionCierreMs, earMinimo=earMinimoCierre, umbralEar=estadoSomnolencia.umbralEAR, alarmaActivada=true, estado="EN_CURSO")
        eventoActivo=evento; operacionesBD.trySend { repository.insertarEvento(evento) }
    }
    private fun finalizarEvento(motivo: String, interrumpido: Boolean, tiempoFin: Long = SystemClock.elapsedRealtime()) {
        val evento=eventoActivo; val inicio=inicioCierreMs
        if (evento != null && inicio != null) {
            val fin=if (interrumpido) ultimoCierreObservadoMs else tiempoFin
            val duracion=(fin-inicio).coerceAtLeast(0L)
            val actualizado=evento.copy(fechaHoraFin=fechaInicioCierre+duracion, duracionMs=duracion, earMinimo=earMinimoCierre, estado=if(interrumpido) "INTERRUMPIDO" else "FINALIZADO", motivoFinalizacion=motivo)
            operacionesBD.trySend { repository.actualizarEvento(actualizado) }
        }
        eventoActivo=null; inicioCierreMs=null; fechaInicioCierre=0L; ultimoCierreObservadoMs=0L; earMinimoCierre=Float.POSITIVE_INFINITY
    }
    override fun onCleared() {
        vigilanciaScope.cancel(); finalizarEvento("CIERRE_VIEWMODEL", true); detector.detener(); operacionesBD.close(); super.onCleared()
    }
}
