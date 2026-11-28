
package mx.edu.uptex.narcomonitor.estadisticas

import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class ResumenEstadisticas(
    val total: Int,
    val finalizados: Int,
    val interrumpidos: Int,
    val enCurso: Int,
    val otros: Int,
    val duracionTotalMs: Double,
    val duracionPromedioMs: Double?,
    val duracionMinimaMs: Long?,
    val duracionMaximaMs: Long?,
    val earMinimoGlobal: Double?,
    val earMinimoPromedio: Double?,
    val conAlarma: Int,
    val porcentajeConAlarma: Double
)

data class FiltrosEstadisticas(
    val desde: Long? = null,
    val hasta: Long? = null,
    val estado: String? = null
)

data class ResultadoEstadisticas(
    val resumen: ResumenEstadisticas,
    val eventosHoy: Int,
    val eventosUltimosSieteDias: List<Pair<LocalDate, Int>>,
    val serie: List<EventoEntity>,
    val limiteSerie: Int,
    val serieTruncada: Boolean
)

object CalculadorEstadisticas {

    const val LIMITE_SERIE = 100

    val ZONA_HORARIA: ZoneId =
        ZoneId.of("America/Mexico_City")

    private val estadosPermitidos = setOf(
        "FINALIZADO",
        "INTERRUMPIDO",
        "EN_CURSO"
    )

    fun calcular(
        eventos: List<EventoEntity>,
        filtros: FiltrosEstadisticas = FiltrosEstadisticas(),
        hoy: LocalDate = LocalDate.now(ZONA_HORARIA)
    ): ResultadoEstadisticas {

        validarFiltros(filtros)

        val filtrados = eventos.filter { evento ->

            val cumpleDesde =
                filtros.desde == null ||
                        evento.fechaHoraInicio >= filtros.desde

            val cumpleHasta =
                filtros.hasta == null ||
                        evento.fechaHoraInicio < filtros.hasta

            val cumpleEstado =
                filtros.estado == null ||
                        evento.estado == filtros.estado

            cumpleDesde && cumpleHasta && cumpleEstado
        }

        val total = filtrados.size

        val finalizados = filtrados.count {
            it.estado == "FINALIZADO"
        }

        val interrumpidos = filtrados.count {
            it.estado == "INTERRUMPIDO"
        }

        val enCurso = filtrados.count {
            it.estado == "EN_CURSO"
        }

        val otros =
            total - finalizados - interrumpidos - enCurso

        // Duraciones de todos los eventos seleccionados.
        val duraciones = filtrados.map {
            it.duracionMs
        }

        val duracionTotal = duraciones.sumOf {
            it.toDouble()
        }

        val duracionPromedio =
            if (duraciones.isEmpty()) {
                null
            } else {
                duracionTotal / duraciones.size
            }

        // EAR mínimo registrado individualmente por evento.
        val valoresEar = filtrados
            .map { it.earMinimo.toDouble() }
            .filter { it.isFinite() && it >= 0.0 }

        val earMinimoGlobal =
            valoresEar.minOrNull()

        val earMinimoPromedio =
            if (valoresEar.isEmpty()) {
                null
            } else {
                valoresEar.average()
            }

        val conAlarma = filtrados.count {
            it.alarmaActivada
        }

        val porcentajeConAlarma =
            if (total == 0) {
                0.0
            } else {
                conAlarma * 100.0 / total
            }

        val resumen = ResumenEstadisticas(
            total = total,
            finalizados = finalizados,
            interrumpidos = interrumpidos,
            enCurso = enCurso,
            otros = otros,
            duracionTotalMs = duracionTotal,
            duracionPromedioMs = duracionPromedio,
            duracionMinimaMs = duraciones.minOrNull(),
            duracionMaximaMs = duraciones.maxOrNull(),
            earMinimoGlobal = earMinimoGlobal,
            earMinimoPromedio = earMinimoPromedio,
            conAlarma = conAlarma,
            porcentajeConAlarma = porcentajeConAlarma
        )

        // Agrupación por fecha de inicio en la zona de México.
        val eventosPorDia = filtrados.groupingBy { evento ->

            Instant.ofEpochMilli(evento.fechaHoraInicio)
                .atZone(ZONA_HORARIA)
                .toLocalDate()

        }.eachCount()

        val eventosHoy = eventosPorDia[hoy] ?: 0

        val eventosUltimosSieteDias =
            (6 downTo 0).map { dias ->

                val fecha = hoy.minusDays(dias.toLong())

                fecha to (eventosPorDia[fecha] ?: 0)
            }

        // Seleccionar los 100 eventos más recientes.
        // Después ordenarlos cronológicamente para las gráficas.
        val serie = filtrados.sortedWith(
            compareByDescending<EventoEntity> {
                it.fechaHoraInicio
            }.thenByDescending {
                it.id
            }
        ).take(LIMITE_SERIE).reversed()

        return ResultadoEstadisticas(
            resumen = resumen,
            eventosHoy = eventosHoy,
            eventosUltimosSieteDias = eventosUltimosSieteDias,
            serie = serie,
            limiteSerie = LIMITE_SERIE,
            serieTruncada = total > serie.size
        )
    }

    private fun validarFiltros(
        filtros: FiltrosEstadisticas
    ) {

        require(
            filtros.estado == null ||
                    filtros.estado in estadosPermitidos
        ) {
            "Estado de evento inválido."
        }

        require(
            filtros.desde == null ||
                    filtros.hasta == null ||
                    filtros.desde < filtros.hasta
        ) {
            "El intervalo de fechas es inválido."
        }
    }
}
