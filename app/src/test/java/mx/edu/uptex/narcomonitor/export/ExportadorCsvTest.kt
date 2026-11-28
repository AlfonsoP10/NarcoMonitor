package mx.edu.uptex.narcomonitor.export

import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity
import org.junit.Assert.*
import org.junit.Test

class ExportadorCsvTest {

    private val propietario =
        "11111111-1111-4111-8111-111111111111"

    private val otroUsuario =
        "22222222-2222-4222-8222-222222222222"

    private fun evento(usuario: String? = propietario) =
        EventoEntity(
            id = "33333333-3333-4333-8333-333333333333",
            fechaHoraInicio = 1000L,
            fechaHoraFin = 3000L,
            duracionMs = 2000L,
            earMinimo = 0.10f,
            umbralEar = 0.20f,
            alarmaActivada = true,
            estado = "FINALIZADO",
            usuarioId = usuario
        )

    @Test
    fun neutralizaFormulas() {
        val valores = listOf(
            "=1+1",
            "+1+1",
            "-1+1",
            "@SUM(A1)",
            "  =1+1",
            "\t=1+1",
            "\r=1+1",
            "\n=1+1",
            "\uFEFF=1+1",
            "\uFF1D1+1"
        )

        valores.forEach {
            assertTrue(
                ExportadorCsv.celdaTexto(it)
                    .startsWith("\"'")
            )
        }
    }

    @Test
    fun conservaTextoNormal() {
        assertEquals(
            "\"FINALIZADO\"",
            ExportadorCsv.celdaTexto("FINALIZADO")
        )
    }

    @Test
    fun escapaComillas() {
        assertEquals(
            "\"texto \"\"seguro\"\"\"",
            ExportadorCsv.celdaTexto("texto \"seguro\"")
        )
    }

    @Test
    fun aceptaEventosPropios() {
        ExportadorCsv.validarEventos(
            listOf(evento()), propietario
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rechazaEventosAjenos() {
        ExportadorCsv.validarEventos(
            listOf(evento(), evento(otroUsuario)),
            propietario
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rechazaEventosSinPropietario() {
        ExportadorCsv.validarEventos(
            listOf(evento(null)), propietario
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rechazaValoresNoFinitos() {
        ExportadorCsv.validarEventos(
            listOf(evento().copy(earMinimo = Float.NaN)),
            propietario
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rechazaPropietarioInvalido() {
        ExportadorCsv.validarEventos(
            listOf(evento()), "invalido"
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rechazaListaVacia() {
        ExportadorCsv.validarEventos(
            emptyList(), propietario
        )
    }
}
