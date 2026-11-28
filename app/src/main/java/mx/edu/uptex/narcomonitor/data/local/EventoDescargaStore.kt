
package mx.edu.uptex.narcomonitor.data.local

import android.content.Context
import java.util.UUID

// Posición de continuación de la descarga.
data class ProgresoDescarga(

    val estado: String = "FINALIZADO",

    val offset: Int = 0
)

// Almacenamiento persistente del progreso
// de descarga del historial remoto.
class EventoDescargaStore(
    context: Context
) {

    companion object {

        private const val PREFERENCIAS =
            "narcomonitor_descarga_eventos"

        private const val PREFIJO_ESTADO =
            "estado_"

        private const val PREFIJO_OFFSET =
            "offset_"

        private const val OFFSET_MAXIMO =
            1_000_000

        private val bloqueo = Any()
    }

    private val preferencias =
        context.applicationContext.getSharedPreferences(
            PREFERENCIAS,
            Context.MODE_PRIVATE
        )

    // Recuperar el progreso del usuario.
    fun obtenerProgreso(
        usuarioId: String
    ): ProgresoDescarga = synchronized(bloqueo) {

        validarUsuario(usuarioId)

        val estado = preferencias.getString(
            PREFIJO_ESTADO + usuarioId,
            "FINALIZADO"
        )

        val offset = preferencias.getInt(
            PREFIJO_OFFSET + usuarioId,
            0
        )

        // Si los metadatos no son válidos,
        // comenzar nuevamente la reconciliación.
        if (
            estado == null ||
            !esEstadoValido(estado) ||
            offset !in 0..OFFSET_MAXIMO
        ) {

            ProgresoDescarga()

        } else {

            ProgresoDescarga(
                estado = estado,
                offset = offset
            )
        }
    }

    // Guardar el progreso después de procesar
    // correctamente una página de eventos.
    fun guardarProgreso(
        usuarioId: String,
        progreso: ProgresoDescarga
    ) = synchronized(bloqueo) {

        validarUsuario(usuarioId)

        require(esEstadoValido(progreso.estado)) {
            "Estado de descarga inválido."
        }

        require(progreso.offset in 0..OFFSET_MAXIMO) {
            "Desplazamiento de descarga inválido."
        }

        val guardado = preferencias.edit()

            .putString(
                PREFIJO_ESTADO + usuarioId,
                progreso.estado
            )

            .putInt(
                PREFIJO_OFFSET + usuarioId,
                progreso.offset
            )

            .commit()

        check(guardado) {
            "No se pudo guardar el progreso de descarga."
        }
    }

    // Reiniciar la reconciliación completa.
    //
    // No elimina eventos almacenados en Room.
    fun reiniciarProgreso(
        usuarioId: String
    ) = synchronized(bloqueo) {

        validarUsuario(usuarioId)

        val eliminado = preferencias.edit()

            .remove(
                PREFIJO_ESTADO + usuarioId
            )

            .remove(
                PREFIJO_OFFSET + usuarioId
            )

            .commit()

        check(eliminado) {
            "No se pudo reiniciar el progreso de descarga."
        }
    }

    // Validar los estados admitidos.
    private fun esEstadoValido(
        estado: String
    ): Boolean {

        return estado == "FINALIZADO" ||
                estado == "INTERRUMPIDO"
    }

    // Validar el identificador del usuario.
    private fun validarUsuario(
        usuarioId: String
    ) {

        require(

            runCatching {

                UUID.fromString(usuarioId).toString() ==
                        usuarioId

            }.getOrDefault(false)

        ) {
            "Identificador de usuario inválido."
        }
    }
}
