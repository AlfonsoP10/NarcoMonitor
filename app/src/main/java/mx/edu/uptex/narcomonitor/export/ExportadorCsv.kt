package mx.edu.uptex.narcomonitor.export

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity
import mx.edu.uptex.narcomonitor.data.session.SessionManager
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

object ExportadorCsv {
    internal fun celdaTexto(valor: String?): String {
        val texto = valor.orEmpty()
        val inicio = texto.dropWhile { it.isWhitespace() || it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt() }
        val peligro = texto.firstOrNull()?.let { it.isISOControl() } == true ||
            inicio.firstOrNull() in listOf('=', '+', '-', '@', '＝', '＋', '－', '＠')
        return celda(if (peligro) "'$texto" else texto)
    }

    private fun celda(valor: Any?): String = "\"" + valor?.toString().orEmpty().replace("\"", "\"\"") + "\""

    internal fun validarEventos(eventos: List<EventoEntity>, propietario: String) {
        require(UUID.fromString(propietario).toString() == propietario)
        require(eventos.isNotEmpty())
        require(eventos.all { it.usuarioId == propietario && it.earMinimo.isFinite() && it.umbralEar.isFinite() })
    }

    suspend fun exportar(context: Context, uri: Uri, eventos: List<EventoEntity>, token: String, propietario: String) =
        withContext(Dispatchers.IO) {
            val copia = eventos.toList()
            validarEventos(copia, propietario)
            val sesiones = SessionManager(context)
            fun verificarSesion() {
                val sesion = requireNotNull(sesiones.obtenerSesionGuardada())
                check(sesion.token == token && sesion.usuario?.get("id")?.asString == propietario)
            }
            verificarSesion()
            val formato = DateTimeFormatter.ISO_OFFSET_DATE_TIME.withZone(ZoneId.systemDefault())
            fun fecha(ms: Long?) = ms?.let { formato.format(Instant.ofEpochMilli(it)) }.orEmpty()
            val salida = context.contentResolver.openOutputStream(uri, "wt") ?: error("No se pudo abrir el archivo")
            salida.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write("\uFEFF")
                writer.write("id,fechaHoraInicio,fechaHoraFin,duracionMs,duracionS,earMinimo,umbralEar,alarmaActivada,estado,motivoFinalizacion\r\n")
                copia.forEach { e ->
                    ensureActive()
                    check(sesiones.esTokenActual(token))
                    val fila = listOf(celdaTexto(e.id), celdaTexto(fecha(e.fechaHoraInicio)), celdaTexto(fecha(e.fechaHoraFin)),
                        celda(e.duracionMs), celda(String.format(Locale.US, "%.3f", e.duracionMs / 1000.0)),
                        celda(e.earMinimo), celda(e.umbralEar), celda(e.alarmaActivada), celdaTexto(e.estado), celdaTexto(e.motivoFinalizacion))
                    writer.write(fila.joinToString(","))
                    writer.write("\r\n")
                }
                ensureActive()
                verificarSesion()
            }
        }
}
