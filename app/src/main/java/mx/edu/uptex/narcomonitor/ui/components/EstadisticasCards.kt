package mx.edu.uptex.narcomonitor.ui.components

import mx.edu.uptex.narcomonitor.ui.theme.*

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val fondo: Color @Composable get() = SuperficieNarco
private val azul: Color @Composable get() = IdentidadNarco

@Composable
fun FilaEstadisticas(titulo1: String, valor1: String, titulo2: String, valor2: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Indicador(titulo1, valor1, Modifier.weight(1f))
        Indicador(titulo2, valor2, Modifier.weight(1f))
    }
}

@Composable
private fun Indicador(titulo: String, valor: String, modifier: Modifier) {
    MetricCard(titulo, valor, modifier)
}

@Composable
fun GraficaEventosCard(datos: List<Pair<LocalDate, Int>>) {
    val maximo = (datos.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().background(fondo, RoundedCornerShape(12.dp)).padding(12.dp)) {
        Text("Eventos de los últimos 7 días", color = TextoNarco, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            datos.forEach { (fecha, cantidad) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(cantidad.toString(), color = TextoNarco, fontSize = 12.sp)
                    Box(Modifier.height(120.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxWidth(0.65f).height((120f * cantidad / maximo).dp).background(azul, RoundedCornerShape(4.dp)))
                    }
                    Text(fecha.format(DateTimeFormatter.ofPattern("dd/MM")), color = SecundarioNarco, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
fun ClasificacionEventosCard(finalizados: Int, interrumpidos: Int, enCurso: Int, otros: Int) {
    val valores = listOf(Triple("Finalizados", finalizados, ExitoNarco), Triple("Interrumpidos", interrumpidos, AvisoNarco), Triple("En curso", enCurso, azul), Triple("Otros", otros, SecundarioNarco))
    val total = valores.sumOf { it.second }
    Column(Modifier.fillMaxWidth().background(fondo, RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Clasificación de eventos", color = TextoNarco, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().height(18.dp)) {
            if (total == 0) Box(Modifier.fillMaxSize().background(PanelNarco))
            else valores.filter { it.second > 0 }.forEach { (_, cantidad, color) ->
                Box(Modifier.weight(cantidad.toFloat()).fillMaxHeight().background(color))
            }
        }
        valores.filter { it.first != "Otros" || it.second > 0 }.forEach { (nombre, cantidad, color) ->
            Text("$nombre: $cantidad", color = color)
        }
    }
}
