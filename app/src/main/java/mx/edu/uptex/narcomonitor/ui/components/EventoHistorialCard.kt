package mx.edu.uptex.narcomonitor.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EventoHistorialCard(evento: EventoEntity) {
    val fecha = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM)
    val colorEstado = when (evento.estado) {
        "FINALIZADO" -> Color(0xFF4ADE80)
        "INTERRUMPIDO" -> Color(0xFFFBBF24)
        else -> Color(0xFF93C5FD)
    }
    val motivo = when (evento.motivoFinalizacion) {
        "OJOS_ABIERTOS" -> "Ojos abiertos según el umbral"
        "ROSTRO_NO_DETECTADO" -> "Rostro no detectado o EAR inválido"
        "MONITOREO_DETENIDO" -> "Monitoreo detenido"
        "INICIO_CALIBRACION" -> "Inicio de calibración"
        "REINICIO_CALIBRACION" -> "Reinicio de calibración"
        "CIERRE_VIEWMODEL", "CIERRE_APLICACION" -> "Cierre del sistema"
        "SIN_CALIBRACION" -> "Sin calibración"
        else -> evento.motivoFinalizacion ?: "Sin finalización registrada"
    }
    Card(modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Inicio: ${fecha.format(Date(evento.fechaHoraInicio))}", color = Color.LightGray)
            evento.fechaHoraFin?.let { Text("Fin: ${fecha.format(Date(it))}", color = Color.LightGray) }
            val segundos = String.format(Locale.getDefault(), "%.2f", evento.duracionMs / 1000.0)
            Text("$segundos s", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            if (evento.estado != "FINALIZADO") Text("Duración registrada, no necesariamente total", color = Color.LightGray, fontSize = 12.sp)
            Text("EAR mínimo: ${String.format(Locale.getDefault(), "%.3f", evento.earMinimo)}", color = Color.White)
            Text("Umbral EAR: ${String.format(Locale.getDefault(), "%.3f", evento.umbralEar)}", color = Color.White)
            Text(evento.estado, color = colorEstado, fontWeight = FontWeight.Bold)
            Text(motivo, color = Color.LightGray)
        }
    }
}
