package mx.edu.uptex.narcomonitor.ui.components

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

private val fondo = Color(0xFF1E293B)
private val azul = Color(0xFF60A5FA)

@Composable
fun FilaEstadisticas(titulo1: String, valor1: String, titulo2: String, valor2: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Indicador(titulo1, valor1, Modifier.weight(1f))
        Indicador(titulo2, valor2, Modifier.weight(1f))
    }
}

@Composable
private fun Indicador(titulo: String, valor: String, modifier: Modifier) {
    Column(modifier.background(fondo, RoundedCornerShape(12.dp)).padding(12.dp)) {
        Text(titulo, color = Color.LightGray, fontSize = 13.sp)
        Text(valor, color = azul, fontSize = 23.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun GraficaEventosCard(datos: List<Pair<LocalDate, Int>>) {
    val maximo = (datos.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().background(fondo, RoundedCornerShape(12.dp)).padding(12.dp)) {
        Text("Eventos de los últimos 7 días", color = Color.White, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            datos.forEach { (fecha, cantidad) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(cantidad.toString(), color = Color.White, fontSize = 12.sp)
                    Box(Modifier.height(120.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxWidth(0.65f).height((120f * cantidad / maximo).dp).background(azul, RoundedCornerShape(4.dp)))
                    }
                    Text(fecha.format(DateTimeFormatter.ofPattern("dd/MM")), color = Color.LightGray, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
fun ClasificacionEventosCard(finalizados: Int, interrumpidos: Int, enCurso: Int, otros: Int) {
    val valores = listOf(Triple("Finalizados", finalizados, Color(0xFF4ADE80)), Triple("Interrumpidos", interrumpidos, Color(0xFFFBBF24)), Triple("En curso", enCurso, azul), Triple("Otros", otros, Color.Gray))
    val total = valores.sumOf { it.second }
    Column(Modifier.fillMaxWidth().background(fondo, RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Clasificación de eventos", color = Color.White, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().height(18.dp)) {
            if (total == 0) Box(Modifier.fillMaxSize().background(Color.DarkGray))
            else valores.filter { it.second > 0 }.forEach { (_, cantidad, color) ->
                Box(Modifier.weight(cantidad.toFloat()).fillMaxHeight().background(color))
            }
        }
        valores.filter { it.first != "Otros" || it.second > 0 }.forEach { (nombre, cantidad, color) ->
            Text("$nombre: $cantidad", color = color)
        }
    }
}
