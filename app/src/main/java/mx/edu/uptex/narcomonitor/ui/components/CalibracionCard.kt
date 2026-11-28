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
import mx.edu.uptex.narcomonitor.detection.EstadoSomnolencia

@Composable
fun CalibracionCard(
    monitoreando: Boolean, permisoConcedido: Boolean, estado: EstadoSomnolencia,
    tipoCalibracion: String?, cantidadMuestras: Int,
    onCalibrarAbiertos: () -> Unit, onCalibrarCerrados: () -> Unit,
    onCancelar: () -> Unit, onReiniciar: () -> Unit
) {
    val verde = ExitoNarco
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SuperficieNarco)) {
        Column(Modifier.padding(16.dp)) {
            Text("Calibracion personalizada", color = TextoNarco, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Text(if (estado.calibrado) "Calibracion completada" else "Calibracion pendiente: mide ojos abiertos y cerrados",
                color = if (estado.calibrado) verde else SecundarioNarco)
            Spacer(Modifier.height(8.dp))
            val habilitado = monitoreando && permisoConcedido && tipoCalibracion == null
            Button(onClick = onCalibrarAbiertos, enabled = habilitado, modifier = Modifier.fillMaxWidth()) {
                Text("Calibrar ojos abiertos")
            }
            Button(onClick = onCalibrarCerrados, enabled = habilitado, modifier = Modifier.fillMaxWidth()) {
                Text("Calibrar ojos cerrados")
            }
            if (tipoCalibracion != null) {
                Text("Calibrando $tipoCalibracion: $cantidadMuestras/30 muestras", color = AvisoNarco)
                TextButton(onClick = onCancelar) { Text("Cancelar calibracion") }
            }
            if (estado.calibrado) Text("Umbral EAR: %.3f".format(estado.umbralEAR), color = verde)
            TextButton(onClick = onReiniciar) { Text("Reiniciar calibracion y contador") }
        }
    }
}
