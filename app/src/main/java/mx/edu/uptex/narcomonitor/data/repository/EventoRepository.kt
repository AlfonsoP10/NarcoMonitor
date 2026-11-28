
package mx.edu.uptex.narcomonitor.data.repository

import kotlinx.coroutines.flow.Flow
import mx.edu.uptex.narcomonitor.data.local.dao.EventoDao
import mx.edu.uptex.narcomonitor.data.local.dao.ResultadoIncorporacionRemota
import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity
import java.util.UUID

class EventoRepository(
    private val eventoDao: EventoDao,
    private val usuarioId: String
) {

    init {

        require(
            UUID.fromString(usuarioId).toString() == usuarioId
        ) {
            "Identificador de usuario inválido"
        }
    }

    // Historial del usuario autenticado.
    val eventos: Flow<List<EventoEntity>> =
        eventoDao.obtenerEventos(usuarioId)

    // Cantidad de eventos del usuario.
    val cantidadEventos: Flow<Int> =
        eventoDao.obtenerCantidadEventos(usuarioId)

    // Cantidad reactiva de eventos pendientes
    // de sincronización del usuario autenticado.
    val cantidadEventosPendientes: Flow<Int> =
        eventoDao.observarCantidadEventosPendientes(usuarioId)

    // Registrar un nuevo evento generado localmente.
    suspend fun insertarEvento(
        evento: EventoEntity
    ) {

        require(
            evento.usuarioId == null ||
                    evento.usuarioId == usuarioId
        ) {
            "El evento pertenece a otro usuario"
        }

        eventoDao.insertarEvento(
            evento.copy(
                usuarioId = usuarioId,
                sincronizado = false,
                fechaSincronizacion = null
            )
        )
    }

    // Actualizar un evento existente.
    suspend fun actualizarEvento(
        evento: EventoEntity
    ) {

        require(evento.usuarioId == usuarioId) {
            "El evento no pertenece al usuario activo"
        }

        val filas = eventoDao.actualizarEvento(

            id = evento.id,

            usuarioId = usuarioId,

            fechaHoraFin = evento.fechaHoraFin,

            duracionMs = evento.duracionMs,

            earMinimo = evento.earMinimo,

            alarmaActivada = evento.alarmaActivada,

            estado = evento.estado,

            motivoFinalizacion = evento.motivoFinalizacion
        )

        check(filas == 1) {
            "No se pudo actualizar el evento"
        }
    }

    // Consultar evento individual.
    suspend fun obtenerEventoPorId(
        id: String
    ): EventoEntity? {

        return eventoDao.obtenerEventoPorId(
            id = id,
            usuarioId = usuarioId
        )
    }

    // Recuperar eventos interrumpidos.
    suspend fun recuperarEventosPendientes(): Int {

        return eventoDao.recuperarEventosPendientes(
            usuarioId = usuarioId
        )
    }

    // Consultar eventos pendientes de sincronización.
    suspend fun obtenerEventosPendientesSincronizacion(
        limite: Int = 50
    ): List<EventoEntity> {

        require(limite in 1..100)

        return eventoDao.obtenerEventosPendientesSincronizacion(
            usuarioId = usuarioId,
            limite = limite
        )
    }

    // Confirmar recepción por parte del servidor.
    suspend fun marcarComoSincronizado(
        id: String
    ): Boolean {

        return eventoDao.marcarComoSincronizado(
            id = id,
            usuarioId = usuarioId,
            fecha = System.currentTimeMillis()
        ) == 1
    }

    // ==========================================
    // DESCARGA Y RECONCILIACIÓN DE EVENTOS
    // ==========================================

    // Incorporar un evento descargado desde el servidor.
    //
    // El evento debe haber sido convertido y validado
    // previamente mediante EventoRemoto.toEventoEntity().
    //
    // No se reasigna el propietario ni se modifica
    // el contenido recibido desde PostgreSQL.
    suspend fun incorporarEventoRemoto(
        evento: EventoEntity
    ): ResultadoIncorporacionRemota {

        // Rechazar eventos sin propietario o que
        // pertenezcan a otro usuario.
        if (evento.usuarioId != usuarioId) {

            return ResultadoIncorporacionRemota.INVALIDO
        }

        // Los eventos descargados deben estar
        // identificados como sincronizados.
        if (!evento.sincronizado) {

            return ResultadoIncorporacionRemota.INVALIDO
        }

        // Comprobar los metadatos de sincronización.
        val fechaSincronizacion =
            evento.fechaSincronizacion
                ?: return ResultadoIncorporacionRemota.INVALIDO

        if (fechaSincronizacion <= 0L) {

            return ResultadoIncorporacionRemota.INVALIDO
        }

        // Solo incorporar eventos terminados.
        if (
            evento.estado != "FINALIZADO" &&
            evento.estado != "INTERRUMPIDO"
        ) {

            return ResultadoIncorporacionRemota.INVALIDO
        }

        // Los eventos terminados deben tener
        // una fecha de finalización.
        if (evento.fechaHoraFin == null) {

            return ResultadoIncorporacionRemota.INVALIDO
        }

        // Delegar la incorporación al DAO.
        //
        // Room realiza la búsqueda, comparación,
        // inserción o confirmación en una transacción.
        return eventoDao.incorporarEventoRemoto(
            evento = evento,
            usuarioId = usuarioId
        )
    }
}
