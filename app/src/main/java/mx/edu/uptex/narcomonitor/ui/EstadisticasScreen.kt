package mx.edu.uptex.narcomonitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity
import mx.edu.uptex.narcomonitor.ui.components.*
import mx.edu.uptex.narcomonitor.viewmodel.NarcoMonitorViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

@Composable
fun EstadisticasScreen(viewModel: NarcoMonitorViewModel, onVolver: () -> Unit) {
    var eventos by remember { mutableStateOf<List<EventoEntity>?>(null) }
    var error by remember { mutableStateOf(false) }
    var hoy by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) { hoy = LocalDate.now(); delay(30000) }
    }
    LaunchedEffect(viewModel) {
        try { viewModel.historialEventos.collect { eventos = it } }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = true }
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF101827))
        .verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = onVolver) { Text("Volver al monitoreo") }
        Text("Estadísticas NarcoMonitor", color = Color.White, fontSize = 26.sp,
            fontWeight = FontWeight.Bold)
        viewModel.errorAlmacenamiento?.let { Text("Error de almacenamiento: $it", color = Color(0xFFFFB4AB)) }
        val lista = eventos
        when {
            error -> Text("No se pudieron consultar los registros.", color = Color(0xFFFFB4AB))
            lista == null -> Text("Cargando estadísticas...", color = Color.White)
            else -> {
                val zona = ZoneId.systemDefault()
                val porDia = lista.groupingBy { Instant.ofEpochMilli(it.fechaHoraInicio).atZone(zona).toLocalDate() }.eachCount()
                val finalizados = lista.filter { it.estado == "FINALIZADO" }
                val interrumpidos = lista.count { it.estado == "INTERRUMPIDO" }
                val enCurso = lista.count { it.estado == "EN_CURSO" }
                val duraciones = finalizados.map { it.duracionMs }
                fun segundos(ms: Double) = String.format(Locale.getDefault(), "%.2f s", ms / 1000.0)
                val minimo = lista.filter { it.earMinimo.isFinite() }.minOfOrNull { it.earMinimo }
                FilaEstadisticas("Total de eventos", lista.size.toString(), "Eventos de hoy", (porDia[hoy] ?: 0).toString())
                FilaEstadisticas("Duración promedio", if (duraciones.isEmpty()) "—" else segundos(duraciones.average()), "Duración máxima", duraciones.maxOrNull()?.let { segundos(it.toDouble()) } ?: "—")
                FilaEstadisticas("Tiempo acumulado", segundos(duraciones.sum().toDouble()), "EAR mínimo", minimo?.let { String.format(Locale.getDefault(), "%.3f", it) } ?: "—")
                Text("Duraciones: únicamente eventos finalizados. EAR mínimo: todos los registros.", color = Color.LightGray, fontSize = 12.sp)
                GraficaEventosCard((6 downTo 0).map { hoy.minusDays(it.toLong()) }.map { it to (porDia[it] ?: 0) })
                ClasificacionEventosCard(finalizados.size, interrumpidos, enCurso, lista.size - finalizados.size - interrumpidos - enCurso)
                if (lista.isEmpty()) Text("Todavía no hay eventos guardados.", color = Color.LightGray)
                Text("Los registros indican cierres oculares detectados, no diagnósticos de narcolepsia.", color = Color.LightGray, fontSize = 12.sp)
            }
        }
    }
}
