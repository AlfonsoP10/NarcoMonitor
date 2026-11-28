package mx.edu.uptex.narcomonitor.ui

import mx.edu.uptex.narcomonitor.ui.theme.*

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
import mx.edu.uptex.narcomonitor.estadisticas.CalculadorEstadisticas
import mx.edu.uptex.narcomonitor.ui.components.*
import mx.edu.uptex.narcomonitor.viewmodel.NarcoMonitorViewModel
import java.time.LocalDate
import java.util.Locale

@Composable
fun EstadisticasScreen(
    viewModel: NarcoMonitorViewModel,
    onVolver: () -> Unit
) {

    var eventos by remember(viewModel) {
        mutableStateOf<List<EventoEntity>?>(null)
    }

    var error by remember(viewModel) {
        mutableStateOf(false)
    }

    var hoy by remember {
        mutableStateOf(
            LocalDate.now(
                CalculadorEstadisticas.ZONA_HORARIA
            )
        )
    }

    LaunchedEffect(Unit) {
        while (true) {

            hoy = LocalDate.now(
                CalculadorEstadisticas.ZONA_HORARIA
            )

            delay(30_000L)
        }
    }

    LaunchedEffect(viewModel) {

        try {

            viewModel.historialEventos.collect { registros ->

                eventos = registros
                error = false
            }

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            error = true
        }
    }

    val resultado = remember(eventos, hoy) {

        eventos?.let { registros ->

            CalculadorEstadisticas.calcular(
                eventos = registros,
                hoy = hoy
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoNarco)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Button(
            onClick = onVolver
        ) {
            Text("Volver al monitoreo")
        }

        Text(
            text = "Estadísticas",
            color = TextoNarco,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Resumen del historial de eventos registrados",
            color = SecundarioNarco,
            fontSize = 14.sp
        )

        when {

            error -> {

                Text(
                    text = "No fue posible consultar el historial local.",
                    color = ErrorTextoNarco,
                    fontSize = 15.sp
                )
            }

            resultado == null -> {

                Text(
                    text = "Cargando estadísticas...",
                    color = TextoNarco,
                    fontSize = 15.sp
                )
            }

            else -> {

                val resumen = resultado.resumen

                FilaEstadisticas(
                    titulo1 = "Total de eventos",
                    valor1 = resumen.total.toString(),
                    titulo2 = "Eventos de hoy",
                    valor2 = resultado.eventosHoy.toString()
                )

                FilaEstadisticas(
                    titulo1 = "Duración acumulada",
                    valor1 = formatearDuracion(
                        resumen.duracionTotalMs
                    ),
                    titulo2 = "Duración promedio",
                    valor2 = formatearDuracion(
                        resumen.duracionPromedioMs
                    )
                )

                FilaEstadisticas(
                    titulo1 = "Duración máxima",
                    valor1 = formatearDuracion(
                        resumen.duracionMaximaMs
                    ),
                    titulo2 = "Duración mínima",
                    valor2 = formatearDuracion(
                        resumen.duracionMinimaMs
                    )
                )

                FilaEstadisticas(
                    titulo1 = "EAR mínimo global",
                    valor1 = formatearEar(
                        resumen.earMinimoGlobal,
                        3
                    ),
                    titulo2 = "Promedio de EAR mínimos",
                    valor2 = formatearEar(
                        resumen.earMinimoPromedio,
                        4
                    )
                )

                FilaEstadisticas(
                    titulo1 = "Eventos con alarma",
                    valor1 = resumen.conAlarma.toString(),
                    titulo2 = "Porcentaje con alarma",
                    valor2 = if (resumen.total == 0) {
                        "Sin datos"
                    } else {
                        String.format(
                            Locale.getDefault(),
                            "%.2f %%",
                            resumen.porcentajeConAlarma
                        )
                    }
                )

                Text(
                    text = "Las duraciones incluyen eventos " +
                            "finalizados, interrumpidos y en curso.",
                    color = SecundarioNarco,
                    fontSize = 12.sp
                )

                GraficaEventosCard(
                    datos = resultado.eventosUltimosSieteDias
                )

                ClasificacionEventosCard(
                    finalizados = resumen.finalizados,
                    interrumpidos = resumen.interrumpidos,
                    enCurso = resumen.enCurso,
                    otros = resumen.otros
                )

                if (resumen.total == 0) {

                    Text(
                        text = "Todavía no existen eventos registrados.",
                        color = SecundarioNarco,
                        fontSize = 14.sp
                    )
                }

                Text(
                    text = "Zona horaria: America/Mexico_City",
                    color = SecundarioNarco,
                    fontSize = 12.sp
                )

                Text(
                    text = "Las estadísticas se calculan con el " +
                            "historial almacenado en este dispositivo. " +
                            "Pueden existir diferencias temporales con " +
                            "la plataforma web durante la sincronización.",
                    color = SecundarioNarco,
                    fontSize = 12.sp
                )

                Text(
                    text = "Los eventos registrados son indicadores " +
                            "del monitoreo ocular y no constituyen " +
                            "un diagnóstico médico de narcolepsia.",
                    color = SecundarioNarco,
                    fontSize = 12.sp
                )
            }
        }
    }
}

private fun formatearDuracion(
    valor: Number?
): String {

    if (valor == null) {
        return "Sin datos"
    }

    return String.format(
        Locale.getDefault(),
        "%.2f s",
        valor.toDouble() / 1000.0
    )
}

private fun formatearEar(
    valor: Double?,
    decimales: Int
): String {

    if (valor == null) {
        return "Sin datos"
    }

    return String.format(
        Locale.getDefault(),
        "%.${decimales}f",
        valor
    )
}
