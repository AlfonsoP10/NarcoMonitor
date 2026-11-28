package mx.edu.uptex.narcomonitor.ui

import mx.edu.uptex.narcomonitor.ui.theme.*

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
import kotlinx.coroutines.launch
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import mx.edu.uptex.narcomonitor.export.ExportadorCsv
import mx.edu.uptex.narcomonitor.data.session.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun HistorialScreen(viewModel: NarcoMonitorViewModel, onVolver: () -> Unit) {
    var eventos by remember(viewModel) { mutableStateOf<List<EventoEntity>?>(null) }
    var errorConsulta by remember(viewModel) { mutableStateOf<String?>(null) }
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var exportando by remember { mutableStateOf(false) }
    var mensajeExportacion by remember { mutableStateOf<String?>(null) }
    var tokenExportacion by remember(viewModel) { mutableStateOf<String?>(null) }
    val crearArchivo = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val token = tokenExportacion
        tokenExportacion = null
        if (uri == null) {
            exportando = false
            mensajeExportacion = "Exportación cancelada."
        } else {
            val copia = eventos.orEmpty().toList()
            scope.launch {
                try {
                    ExportadorCsv.exportar(context, uri, copia, requireNotNull(token), viewModel.propietarioHistorial)
                    mensajeExportacion = "CSV guardado: ${copia.size} eventos."
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    mensajeExportacion = "No se pudo exportar. El archivo podría estar incompleto."
                } finally {
                    exportando = false
                }
            }
        }
    }
    LaunchedEffect(viewModel) {
        try {
            viewModel.historialEventos.collect { eventos = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorConsulta = "No se pudo consultar el historial."
        }
    }
    Column(Modifier.fillMaxSize().background(FondoNarco)
        .padding(20.dp)) {
        Button(onClick = onVolver, enabled = !exportando) { Text("Volver al monitoreo") }
        Spacer(Modifier.height(16.dp))
        Text("Historial de eventos", color = TextoNarco, fontSize = 26.sp,
            fontWeight = FontWeight.Bold)
        Text("Registros de cierres oculares prolongados", color = SecundarioNarco)
        Spacer(Modifier.height(16.dp))
        viewModel.errorAlmacenamiento?.let {
            Text("Error de almacenamiento: $it", color = ErrorTextoNarco)
        }
        Button(
            enabled = !exportando && !eventos.isNullOrEmpty() && errorConsulta == null,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                exportando = true
                mensajeExportacion = null
                scope.launch {
                    try {
                        tokenExportacion = withContext(Dispatchers.IO) {
                            val sesion = requireNotNull(SessionManager(context).obtenerSesionGuardada())
                            check(sesion.usuario?.get("id")?.asString == viewModel.propietarioHistorial)
                            sesion.token
                        }
                        val fecha = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
                        crearArchivo.launch("NarcoMonitor_$fecha.csv")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        tokenExportacion = null
                        exportando = false
                        mensajeExportacion = "No se pudo iniciar la exportación."
                    }
                }
            }
        ) { Text(if (exportando) "Exportando..." else "Exportar CSV") }
        Text("El CSV contiene datos personales sin cifrar. Guárdalo en un lugar privado.", color = SecundarioNarco)
        mensajeExportacion?.let { Text(it, color = TextoNarco) }
        val lista = eventos
        when {
            errorConsulta != null -> Text(errorConsulta.orEmpty(), color = ErrorTextoNarco)
            lista == null -> Text("Cargando historial...", color = TextoNarco)
            lista.isEmpty() -> Text("Todavía no hay eventos guardados.", color = SecundarioNarco)
            else -> {
                Text("Eventos almacenados: ${lista.size}", color = TextoNarco,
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
