package mx.edu.uptex.narcomonitor.detection

data class EstadoOcular(val rostroDetectado: Boolean = false, val earIzquierdo: Float = 0f, val earDerecho: Float = 0f) {
    val earPromedio: Float get() = (earIzquierdo + earDerecho) / 2f
    val medicionValida: Boolean get() = rostroDetectado && earIzquierdo.isFinite() && earDerecho.isFinite() && earIzquierdo > 0f && earDerecho > 0f && earPromedio.isFinite()
}
