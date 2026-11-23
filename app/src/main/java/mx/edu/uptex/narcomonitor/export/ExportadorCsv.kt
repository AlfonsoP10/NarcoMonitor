package mx.edu.uptex.narcomonitor.export

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object ExportadorCsv {
    suspend fun exportar(context: Context, uri: Uri, eventos: List<EventoEntity>) =
        withContext(Dispatchers.IO) {
            val formato = DateTimeFormatter.ISO_OFFSET_DATE_TIME.withZone(ZoneId.systemDefault())
            fun fecha(ms: Long?) = ms?.let { formato.format(Instant.ofEpochMilli(it)) }.orEmpty()
            fun celda(valor: Any?) = "\"" + (valor?.toString() ?: "").replace("\"", "\"\"") + "\""
            val salida = context.contentResolver.openOutputStream(uri, "wt")
                ?: error("No se pudo abrir el archivo")
            salida.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write("\uFEFF")
                writer.write("id,fechaHoraInicio,fechaHoraFin,duracionMs,duracionS,earMinimo,umbralEar,alarmaActivada,estado,motivoFinalizacion\r\n")
                eventos.forEach { e ->
                    val fila = listOf(e.id, fecha(e.fechaHoraInicio), fecha(e.fechaHoraFin),
                        e.duracionMs, String.format(Locale.US, "%.3f", e.duracionMs / 1000.0),
                        e.earMinimo, e.umbralEar, e.alarmaActivada, e.estado, e.motivoFinalizacion)
                    writer.write(fila.joinToString(",") { celda(it) })
                    writer.write("\r\n")
                }
            }
        }
}
