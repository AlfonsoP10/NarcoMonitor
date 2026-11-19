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

@Composable
fun EstadoSistemaCard(monitoreando: Boolean, permisoConcedido: Boolean, eventos: Int, onAccion: () -> Unit) {
    val verde = Color(0xFF4ADE80)
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Estado del sistema", color = Color.White, fontSize = 20.sp)
            Spacer(Modifier.height(12.dp))
            Text(if (monitoreando && permisoConcedido) "ANALISIS ACTIVADO" else "MONITOREO DETENIDO",
                color = if (monitoreando && permisoConcedido) verde else Color.LightGray,
                fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Text("Eventos registrados: $eventos", color = Color.White)
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAccion, modifier = Modifier.fillMaxWidth()) {
                Text(if (monitoreando) "Detener monitoreo" else if (!permisoConcedido) "Permitir camara" else "Iniciar monitoreo")
            }
        }
    }
}
