package mx.edu.uptex.narcomonitor.preferences

import android.content.Context

class PreferenciasMonitor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("narcomonitor_config", Context.MODE_PRIVATE)
    fun cargarCalibracion(): Pair<Float, Float>? {
        if (prefs.getInt("version_ear", 0) != 13) return null
        val a = prefs.getFloat("ear_abierto", Float.NaN)
        val c = prefs.getFloat("ear_cerrado", Float.NaN)
        return if (a.isFinite() && c.isFinite() && c > 0f && a > c + 0.03f) Pair(a, c) else null
    }
    fun guardarCalibracion(referencias: Pair<Float, Float>?) {
        if (referencias == null) {
            prefs.edit().remove("version_ear").remove("ear_abierto").remove("ear_cerrado").apply()
        } else {
            prefs.edit().putInt("version_ear", 13).putFloat("ear_abierto", referencias.first).putFloat("ear_cerrado", referencias.second).apply()
        }
    }
    fun cargarSonido() = prefs.getBoolean("sonido", true)
    fun cargarVibracion() = prefs.getBoolean("vibracion", true)
    fun guardarSonido(valor: Boolean) { prefs.edit().putBoolean("sonido", valor).apply() }
    fun guardarVibracion(valor: Boolean) { prefs.edit().putBoolean("vibracion", valor).apply() }
}
