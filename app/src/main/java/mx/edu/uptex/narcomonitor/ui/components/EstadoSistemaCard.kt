package mx.edu.uptex.narcomonitor.ui.components
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
@Composable
fun EstadoSistemaCard(monitoreando: Boolean, permisoConcedido: Boolean, eventos: Int, onAccion: () -> Unit) {
    val activo = monitoreando && permisoConcedido
    StatusCard("Estado del sistema", if (activo) "Monitoreo solicitado · consulta el estado de captura" else "Monitoreo detenido", NarcoTone.Neutral) {
        Text("Eventos registrados: $eventos")
        PrimaryActionButton(if (monitoreando) "Detener monitoreo" else if (!permisoConcedido) "Permitir cámara" else "Iniciar monitoreo", onAccion, destructive = monitoreando)
    }
}
