
package mx.edu.uptex.narcomonitor.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity

@Dao
interface EventoDao {

    @Insert
    suspend fun insertarEvento(evento: EventoEntity)

    @Update
    suspend fun actualizarEvento(evento: EventoEntity)

    @Query(
        "SELECT * FROM eventos ORDER BY fechaHoraInicio DESC"
    )
    fun obtenerEventos(): Flow<List<EventoEntity>>

    @Query("SELECT COUNT(*) FROM eventos")
    fun obtenerCantidadEventos(): Flow<Int>

    @Query("SELECT * FROM eventos WHERE id = :id LIMIT 1")
    suspend fun obtenerEventoPorId(id: String): EventoEntity?

    @Query("DELETE FROM eventos WHERE id = :id")
    suspend fun eliminarEvento(id: String)

    @Query("DELETE FROM eventos")
    suspend fun eliminarTodosLosEventos()

    @Query(
        """
        UPDATE eventos
        SET estado = 'INTERRUMPIDO',
            motivoFinalizacion = 'CIERRE_APLICACION'
        WHERE estado = 'EN_CURSO'
        """
    )
    suspend fun recuperarEventosPendientes()
}
