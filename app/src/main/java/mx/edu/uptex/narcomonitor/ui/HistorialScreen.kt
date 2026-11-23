package mx.edu.uptex.narcomonitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity
import mx.edu.uptex.narcomonitor.ui.components.EventoHistorialCard
import mx.edu.uptex.narcomonitor.viewmodel.NarcoMonitorViewModel
import kotlinx.coroutines.CancellationException

@Composable
fun HistorialScreen(viewModel: NarcoMonitorViewModel, onVolver: () -> Unit) {
    var eventos by remember { mutableStateOf<List<EventoEntity>?>(null) }
    var errorConsulta by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(viewModel) {
        try {
            viewModel.historialEventos.collect { eventos = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorConsulta = "No se pudo consultar el historial."
        }
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF101827))
        .padding(20.dp)) {
        Button(onClick = onVolver) { Text("Volver al monitoreo") }
        Spacer(Modifier.height(16.dp))
        Text("Historial de eventos", color = Color.White, fontSize = 26.sp,
            fontWeight = FontWeight.Bold)
        Text("Registros de cierres oculares prolongados", color = Color.LightGray)
        Spacer(Modifier.height(16.dp))
        viewModel.errorAlmacenamiento?.let {
            Text("Error de almacenamiento: $it", color = Color(0xFFFFB4AB))
        }
        val lista = eventos
        when {
            errorConsulta != null -> Text(errorConsulta.orEmpty(), color = Color(0xFFFFB4AB))
            lista == null -> Text("Cargando historial...", color = Color.White)
            lista.isEmpty() -> Text("Todavía no hay eventos guardados.", color = Color.LightGray)
            else -> {
                Text("Eventos almacenados: ${lista.size}", color = Color.White,
                    fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                LazyColumn(Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(lista, key = { it.id }) { evento -> EventoHistorialCard(evento) }
                }
            }
        }
    }
}
