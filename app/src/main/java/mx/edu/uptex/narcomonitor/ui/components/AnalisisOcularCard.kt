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

@Composable
fun AnalisisOcularCard(monitoreando: Boolean, estadoOcular: EstadoOcular) {
    val verde = Color(0xFF4ADE80)
    val detectado = monitoreando && estadoOcular.rostroDetectado
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))) {
        Column(Modifier.padding(16.dp)) {
            Text("Analisis ocular", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Text(if (detectado) "Rostro detectado: SI" else "Rostro detectado: NO",
                color = if (detectado) verde else Color.LightGray)
            Spacer(Modifier.height(10.dp))
            if (detectado) {
                Text("EAR izquierdo: %.3f".format(estadoOcular.earIzquierdo), color = Color.White)
                Spacer(Modifier.height(6.dp))
                Text("EAR derecho: %.3f".format(estadoOcular.earDerecho), color = Color.White)
                Spacer(Modifier.height(6.dp))
                Text("EAR promedio: %.3f".format(estadoOcular.earPromedio), color = verde, fontWeight = FontWeight.Bold)
            } else Text("Esperando deteccion facial...", color = Color.LightGray)
        }
    }
}
