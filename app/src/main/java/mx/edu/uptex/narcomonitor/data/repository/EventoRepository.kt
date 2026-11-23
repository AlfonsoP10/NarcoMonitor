
package mx.edu.uptex.narcomonitor.data.repository

import kotlinx.coroutines.flow.Flow
import mx.edu.uptex.narcomonitor.data.local.dao.EventoDao
import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity

class EventoRepository(
    private val eventoDao: EventoDao
) {

    val eventos: Flow<List<EventoEntity>> =
        eventoDao.obtenerEventos()

    val cantidadEventos: Flow<Int> =
        eventoDao.obtenerCantidadEventos()

    suspend fun insertarEvento(evento: EventoEntity) {
        eventoDao.insertarEvento(evento)
    }

    suspend fun actualizarEvento(evento: EventoEntity) {
        eventoDao.actualizarEvento(evento)
    }

    suspend fun obtenerEventoPorId(
        id: String
    ): EventoEntity? {

        return eventoDao.obtenerEventoPorId(id)
    }

    suspend fun eliminarEvento(id: String) {
        eventoDao.eliminarEvento(id)
    }

    suspend fun eliminarTodosLosEventos() {
        eventoDao.eliminarTodosLosEventos()
    }

    suspend fun recuperarEventosPendientes() {
        eventoDao.recuperarEventosPendientes()
    }
}
