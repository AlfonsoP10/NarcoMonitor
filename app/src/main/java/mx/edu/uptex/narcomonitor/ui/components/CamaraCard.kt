package mx.edu.uptex.narcomonitor.ui.components

import mx.edu.uptex.narcomonitor.ui.theme.*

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
import mx.edu.uptex.narcomonitor.camera.CameraPreview
import mx.edu.uptex.narcomonitor.detection.EstadoOcular

@Composable
fun CamaraCard(monitoreando: Boolean, permisoConcedido: Boolean, onEstadoOcular: (EstadoOcular) -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().height(300.dp), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SuperficieNarco)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (monitoreando && permisoConcedido) CameraPreview(onEstadoOcular = onEstadoOcular)
            else Text("Camara frontal\nInicia para visualizar", color = SecundarioNarco, textAlign = TextAlign.Center)
        }
    }
}
