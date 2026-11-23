package mx.edu.uptex.narcomonitor.detection
import android.os.SystemClock

data class EstadoSomnolencia(val calibrado: Boolean = false, val umbralEAR: Float = 0f, val ojosCerrados: Boolean = false, val duracionCierreMs: Long = 0L, val alertaActiva: Boolean = false, val eventosRegistrados: Int = 0, val motivoInterrupcion: String? = null)

class DetectorSomnolencia(private val duracionAlertaMs: Long = 2000L) {
    private var abierto: Float? = null
    private var cerrado: Float? = null
    private var inicio: Long? = null
    private var ultimo: Long? = null
    private var izq: Float? = null
    private var der: Float? = null
    private var eventos = 0
    private var registrada = false
    private var margen = 0f
    var estado = EstadoSomnolencia()
        private set
    fun calibrarAbierto(ear: Float) { if (ear.isFinite() && ear > 0f) { abierto = ear; actualizar() } }
    fun calibrarCerrado(ear: Float) { if (ear.isFinite() && ear > 0f) { cerrado = ear; actualizar() } }
    fun referenciasCalibracion(): Pair<Float, Float>? {
        val a = abierto ?: return null
        val c = cerrado ?: return null
        return if (estado.calibrado) Pair(a, c) else null
    }
    fun restaurarCalibracion(a: Float, c: Float): Boolean {
        if (!a.isFinite() || !c.isFinite() || c <= 0f || a <= c + 0.03f) return false
        abierto = a; cerrado = c; actualizar()
        return estado.calibrado
    }
    private fun actualizar() {
        detener()
        val a = abierto; val c = cerrado
        estado = if (a != null && c != null && a > c + 0.03f) {
            margen = minOf(0.015f, (a-c)*0.2f)
            EstadoSomnolencia(true, (a+c)/2f, eventosRegistrados = eventos)
        } else EstadoSomnolencia(eventosRegistrados = eventos)
    }
    fun procesar(estadoOcular: EstadoOcular, tiempoMs: Long = SystemClock.elapsedRealtime()): EstadoSomnolencia {
        if (!estado.calibrado) return estado
        val previo = ultimo
        val motivo = when {
            !estadoOcular.rostroDetectado -> "ROSTRO_NO_DETECTADO"
            !estadoOcular.medicionValida -> "MEDICION_INVALIDA"
            previo != null && (tiempoMs < previo || tiempoMs-previo > 500L) -> "INTERVALO_EXCESIVO"
            else -> null
        }
        if (motivo != null) {
            detener()
            estado = estado.copy(motivoInterrupcion = motivo)
            return estado
        }
        ultimo = tiempoMs
        val l = izq?.let { 0.5f*it + 0.5f*estadoOcular.earIzquierdo } ?: estadoOcular.earIzquierdo
        val r = der?.let { 0.5f*it + 0.5f*estadoOcular.earDerecho } ?: estadoOcular.earDerecho
        izq = l; der = r
        val umbral = estado.umbralEAR + if (estado.ojosCerrados) margen else -margen
        val cierre = l < umbral && r < umbral
        if (!cierre) {
            inicio = null; registrada = false
            estado = estado.copy(ojosCerrados=false, duracionCierreMs=0L, alertaActiva=false, motivoInterrupcion=null)
            return estado
        }
        val comienzo = inicio ?: tiempoMs.also { inicio = it }
        val duracion = tiempoMs - comienzo
        val alerta = duracion >= duracionAlertaMs
        if (alerta && !registrada) { eventos++; registrada=true }
        estado = estado.copy(ojosCerrados=true, duracionCierreMs=duracion, alertaActiva=alerta, eventosRegistrados=eventos, motivoInterrupcion=null)
        return estado
    }
    fun detener() {
        inicio=null; ultimo=null; izq=null; der=null; registrada=false
        estado=estado.copy(ojosCerrados=false, duracionCierreMs=0L, alertaActiva=false, motivoInterrupcion=null)
    }
    fun reiniciarTodo() { detener(); abierto=null; cerrado=null; eventos=0; margen=0f; estado=EstadoSomnolencia() }
}
