package mx.edu.uptex.narcomonitor.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.edu.uptex.narcomonitor.detection.EstadoOcular
import mx.edu.uptex.narcomonitor.detection.EstadoSomnolencia

@Composable
fun AlertaCard(monitoreando: Boolean, tipoCalibracion: String?, estadoOcular: EstadoOcular,
               estadoSomnolencia: EstadoSomnolencia) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = if (estadoSomnolencia.alertaActiva) Color(0xFF7F1D1D) else Color(0xFF1E293B))) {
        Column(Modifier.padding(16.dp)) {
            Text("Detector de cierre ocular", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            val mensaje = when {
                !monitoreando -> "Monitoreo detenido"
                tipoCalibracion != null -> "Calibracion en curso"
                !estadoSomnolencia.calibrado -> "Esperando calibracion"
                !estadoOcular.rostroDetectado -> "Rostro no detectado"
                estadoSomnolencia.alertaActiva -> "ALERTA: CIERRE OCULAR PROLONGADO"
                estadoSomnolencia.ojosCerrados -> "Ojos cerrados"
                else -> "Sin cierre prolongado detectado"
            }
            Text(mensaje, color = if (estadoSomnolencia.alertaActiva) Color.Yellow else Color.White,
                fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Duracion del cierre: %.2f s".format(estadoSomnolencia.duracionCierreMs / 1000f), color = Color.White)
            Text("Eventos detectados: ${estadoSomnolencia.eventosRegistrados}", color = Color(0xFF4ADE80))
        }
    }
}
