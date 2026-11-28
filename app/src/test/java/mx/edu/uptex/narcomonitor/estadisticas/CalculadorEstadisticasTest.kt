
package mx.edu.uptex.narcomonitor.estadisticas

import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class CalculadorEstadisticasTest {

    private val hoy = LocalDate.of(2026, 11, 27)

    private val usuarioId =
        "550e8400-e29b-41d4-a716-446655440000"

    private fun evento(
        duracion: Long = 3200L,
        ear: Float = 0.082f,
        estado: String = "FINALIZADO",
        alarma: Boolean = true,
        inicio: String = "2026-11-27T18:00:00Z",
        id: String = UUID.randomUUID().toString()
    ): EventoEntity {

        val inicioMs = Instant.parse(inicio).toEpochMilli()

        return EventoEntity(
            id = id,
            fechaHoraInicio = inicioMs,
            fechaHoraFin = if (estado == "EN_CURSO") {
                null
            } else {
                inicioMs + duracion
            },
            duracionMs = duracion,
            earMinimo = ear,
            umbralEar = 0.20f,
            alarmaActivada = alarma,
            estado = estado,
            usuarioId = usuarioId
        )
    }

    @Test
    fun historialVacio() {

        val resultado = CalculadorEstadisticas.calcular(
            eventos = emptyList(),
            hoy = hoy
        )

        val r = resultado.resumen

        assertEquals(0, r.total)
        assertEquals(0, r.finalizados)
        assertEquals(0, r.interrumpidos)
        assertEquals(0, r.enCurso)
        assertEquals(0, r.otros)
        assertEquals(0.0, r.duracionTotalMs, 0.000001)
        assertNull(r.duracionPromedioMs)
        assertNull(r.duracionMinimaMs)
        assertNull(r.duracionMaximaMs)
        assertNull(r.earMinimoGlobal)
        assertNull(r.earMinimoPromedio)
        assertEquals(0, r.conAlarma)
        assertEquals(0.0, r.porcentajeConAlarma, 0.000001)
        assertEquals(0, resultado.eventosHoy)
        assertTrue(resultado.serie.isEmpty())
        assertFalse(resultado.serieTruncada)
        assertEquals(7, resultado.eventosUltimosSieteDias.size)

        assertTrue(
            resultado.eventosUltimosSieteDias.all {
                it.second == 0
            }
        )
    }

    @Test
    fun coincideConEjemploDeEstadisticasWeb() {

        val eventos = listOf(
            evento(duracion = 3200L, ear = 0.082f),
            evento(duracion = 4500L, ear = 0.075f)
        )

        val r = CalculadorEstadisticas.calcular(
            eventos = eventos,
            hoy = hoy
        ).resumen

        assertEquals(2, r.total)
        assertEquals(2, r.finalizados)
        assertEquals(7700.0, r.duracionTotalMs, 0.000001)
        assertEquals(3850.0, r.duracionPromedioMs!!, 0.000001)
        assertEquals(3200L, r.duracionMinimaMs!!)
        assertEquals(4500L, r.duracionMaximaMs!!)
        assertEquals(0.075, r.earMinimoGlobal!!, 0.000001)
        assertEquals(0.0785, r.earMinimoPromedio!!, 0.000001)
        assertEquals(2, r.conAlarma)
        assertEquals(100.0, r.porcentajeConAlarma, 0.000001)
    }

    @Test
    fun incluyeDuracionesDeTodosLosEstados() {

        val eventos = listOf(
            evento(duracion = 3200L, ear = 0.082f),
            evento(duracion = 4500L, ear = 0.075f),
            evento(
                duracion = 2100L,
                ear = 0.090f,
                estado = "INTERRUMPIDO"
            ),
            evento(
                duracion = 1000L,
                ear = 0.110f,
                estado = "EN_CURSO",
                alarma = false
            )
        )

        val r = CalculadorEstadisticas.calcular(
            eventos = eventos,
            hoy = hoy
        ).resumen

        assertEquals(4, r.total)
        assertEquals(2, r.finalizados)
        assertEquals(1, r.interrumpidos)
        assertEquals(1, r.enCurso)
        assertEquals(0, r.otros)

        assertEquals(10800.0, r.duracionTotalMs, 0.000001)
        assertEquals(2700.0, r.duracionPromedioMs!!, 0.000001)
        assertEquals(1000L, r.duracionMinimaMs!!)
        assertEquals(4500L, r.duracionMaximaMs!!)

        assertEquals(0.075, r.earMinimoGlobal!!, 0.000001)
        assertEquals(0.08925, r.earMinimoPromedio!!, 0.000001)

        assertEquals(3, r.conAlarma)
        assertEquals(75.0, r.porcentajeConAlarma, 0.000001)
    }

    @Test
    fun filtraPorEstado() {

        val eventos = listOf(
            evento(duracion = 3200L),
            evento(
                duracion = 2100L,
                estado = "INTERRUMPIDO"
            ),
            evento(
                duracion = 1000L,
                estado = "EN_CURSO"
            )
        )

        val resultado = CalculadorEstadisticas.calcular(
            eventos = eventos,
            filtros = FiltrosEstadisticas(
                estado = "INTERRUMPIDO"
            ),
            hoy = hoy
        )

        assertEquals(1, resultado.resumen.total)
        assertEquals(1, resultado.resumen.interrumpidos)
        assertEquals(0, resultado.resumen.finalizados)
        assertEquals(0, resultado.resumen.enCurso)

        assertEquals(
            2100.0,
            resultado.resumen.duracionTotalMs,
            0.000001
        )
    }

    @Test
    fun fechaInicialInclusivaYFechaFinalExclusiva() {

        val eventos = listOf(
            evento(inicio = "2026-11-27T11:59:59Z"),
            evento(inicio = "2026-11-27T12:00:00Z"),
            evento(inicio = "2026-11-27T12:30:00Z"),
            evento(inicio = "2026-11-27T13:00:00Z")
        )

        val resultado = CalculadorEstadisticas.calcular(
            eventos = eventos,
            filtros = FiltrosEstadisticas(
                desde = Instant.parse(
                    "2026-11-27T12:00:00Z"
                ).toEpochMilli(),
                hasta = Instant.parse(
                    "2026-11-27T13:00:00Z"
                ).toEpochMilli()
            ),
            hoy = hoy
        )

        assertEquals(2, resultado.resumen.total)
    }

    @Test
    fun agrupaEventosEnZonaHorariaDeMexico() {

        val eventos = listOf(
            evento(inicio = "2026-11-27T05:59:59Z"),
            evento(inicio = "2026-11-27T06:00:00Z"),
            evento(inicio = "2026-11-28T05:59:59Z"),
            evento(inicio = "2026-11-28T06:00:00Z")
        )

        val resultado = CalculadorEstadisticas.calcular(
            eventos = eventos,
            hoy = hoy
        )

        val porDia =
            resultado.eventosUltimosSieteDias.toMap()

        assertEquals(2, resultado.eventosHoy)
        assertEquals(1, porDia[hoy.minusDays(1)]!!)
        assertEquals(2, porDia[hoy]!!)
        assertEquals(7, porDia.size)
        assertEquals(4, resultado.resumen.total)
    }

    @Test
    fun limitaSerieSinLimitarResumen() {

        val inicioBase = Instant.parse(
            "2026-11-27T12:00:00Z"
        )

        val eventos = (0 until 150).map { indice ->

            evento(
                duracion = 1000L,
                inicio = inicioBase
                    .plusSeconds(indice.toLong())
                    .toString()
            )
        }

        val resultado = CalculadorEstadisticas.calcular(
            eventos = eventos,
            hoy = hoy
        )

        assertEquals(150, resultado.resumen.total)

        assertEquals(
            150000.0,
            resultado.resumen.duracionTotalMs,
            0.000001
        )

        assertEquals(100, resultado.serie.size)
        assertEquals(100, resultado.limiteSerie)
        assertTrue(resultado.serieTruncada)

        assertEquals(
            eventos[50].id,
            resultado.serie.first().id
        )

        assertEquals(
            eventos[149].id,
            resultado.serie.last().id
        )
    }

    @Test
    fun descartaValoresEarInvalidos() {

        val eventos = listOf(
            evento(ear = 0.080f),
            evento(ear = Float.NaN),
            evento(ear = Float.POSITIVE_INFINITY),
            evento(ear = -0.10f)
        )

        val r = CalculadorEstadisticas.calcular(
            eventos = eventos,
            hoy = hoy
        ).resumen

        assertEquals(4, r.total)
        assertEquals(0.080, r.earMinimoGlobal!!, 0.000001)
        assertEquals(0.080, r.earMinimoPromedio!!, 0.000001)
    }

    @Test
    fun calculaPorcentajeSinAlarmas() {

        val eventos = listOf(
            evento(alarma = false),
            evento(alarma = false)
        )

        val r = CalculadorEstadisticas.calcular(
            eventos = eventos,
            hoy = hoy
        ).resumen

        assertEquals(2, r.total)
        assertEquals(0, r.conAlarma)
        assertEquals(0.0, r.porcentajeConAlarma, 0.000001)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rechazaEstadoInvalido() {

        CalculadorEstadisticas.calcular(
            eventos = emptyList(),
            filtros = FiltrosEstadisticas(
                estado = "DESCONOCIDO"
            ),
            hoy = hoy
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rechazaIntervaloInvalido() {

        CalculadorEstadisticas.calcular(
            eventos = emptyList(),
            filtros = FiltrosEstadisticas(
                desde = 2000L,
                hasta = 1000L
            ),
            hoy = hoy
        )
    }
}
