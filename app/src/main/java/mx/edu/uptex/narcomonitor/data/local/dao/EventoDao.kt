
package mx.edu.uptex.narcomonitor.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity
import java.util.UUID

// Resultado de incorporar un evento remoto
// en la base de datos local.
enum class ResultadoIncorporacionRemota {

    INSERTADO,

    YA_EXISTENTE,

    CONFIRMADO,

    CONFLICTO,

    INVALIDO
}

@Dao
interface EventoDao {

    // Registrar un nuevo evento.
    @Insert
    suspend fun insertarEvento(
        evento: EventoEntity
    )

    // Actualizar únicamente eventos en curso.
    @Query("""
        UPDATE eventos
        SET fechaHoraFin = :fechaHoraFin,
            duracionMs = :duracionMs,
            earMinimo = :earMinimo,
            alarmaActivada = :alarmaActivada,
            estado = :estado,
            motivoFinalizacion = :motivoFinalizacion
        WHERE id = :id
          AND usuarioId = :usuarioId
          AND estado = 'EN_CURSO'
          AND sincronizado = 0
    """)
    suspend fun actualizarEvento(
        id: String,
        usuarioId: String,
        fechaHoraFin: Long?,
        duracionMs: Long,
        earMinimo: Float,
        alarmaActivada: Boolean,
        estado: String,
        motivoFinalizacion: String?
    ): Int

    // Consultar el historial del usuario.
    @Query("""
        SELECT * FROM eventos
        WHERE usuarioId = :usuarioId
        ORDER BY fechaHoraInicio DESC
    """)
    fun obtenerEventos(
        usuarioId: String
    ): Flow<List<EventoEntity>>

    // Consultar la cantidad de eventos.
    @Query("""
        SELECT COUNT(*) FROM eventos
        WHERE usuarioId = :usuarioId
    """)
    fun obtenerCantidadEventos(
        usuarioId: String
    ): Flow<Int>

    // Observar la cantidad de eventos pendientes
    // de sincronización del usuario.
    @Query("""
        SELECT COUNT(*) FROM eventos
        WHERE usuarioId = :usuarioId
          AND sincronizado = 0
          AND estado IN ('FINALIZADO', 'INTERRUMPIDO')
          AND fechaHoraFin IS NOT NULL
    """)
    fun observarCantidadEventosPendientes(
        usuarioId: String
    ): Flow<Int>

    // Consultar un evento individual.
    @Query("""
        SELECT * FROM eventos
        WHERE id = :id
          AND usuarioId = :usuarioId
        LIMIT 1
    """)
    suspend fun obtenerEventoPorId(
        id: String,
        usuarioId: String
    ): EventoEntity?

    // Recuperar eventos interrumpidos.
    @Query("""
        UPDATE eventos
        SET estado = 'INTERRUMPIDO',
            motivoFinalizacion = 'CIERRE_APLICACION',
            fechaHoraFin = fechaHoraInicio + duracionMs
        WHERE usuarioId = :usuarioId
          AND estado = 'EN_CURSO'
          AND sincronizado = 0
    """)
    suspend fun recuperarEventosPendientes(
        usuarioId: String
    ): Int

    // Consultar los eventos pendientes de envío.
    @Query("""
        SELECT * FROM eventos
        WHERE usuarioId = :usuarioId
          AND sincronizado = 0
          AND estado IN ('FINALIZADO', 'INTERRUMPIDO')
          AND fechaHoraFin IS NOT NULL
        ORDER BY fechaHoraInicio ASC
        LIMIT :limite
    """)
    suspend fun obtenerEventosPendientesSincronizacion(
        usuarioId: String,
        limite: Int = 50
    ): List<EventoEntity>

    // Confirmar la sincronización con PostgreSQL.
    @Query("""
        UPDATE eventos
        SET sincronizado = 1,
            fechaSincronizacion = :fecha
        WHERE id = :id
          AND usuarioId = :usuarioId
          AND sincronizado = 0
          AND estado IN ('FINALIZADO', 'INTERRUMPIDO')
          AND fechaHoraFin IS NOT NULL
    """)
    suspend fun marcarComoSincronizado(
        id: String,
        usuarioId: String,
        fecha: Long
    ): Int

    // ==========================================
    // DESCARGA Y RECONCILIACIÓN DE EVENTOS
    // ==========================================

    // Consulta global por identificador.
    //
    // Uso exclusivo para detectar colisiones durante
    // la incorporación transaccional.
    //
    // No utilizar para mostrar el historial al usuario.
    @Query("""
        SELECT * FROM eventos
        WHERE id = :id
        LIMIT 1
    """)
    suspend fun obtenerEventoPorIdGlobal(
        id: String
    ): EventoEntity?

    // Insertar un evento descargado sin sobrescribir
    // registros existentes.
    //
    // Room devuelve -1 cuando ignora la inserción.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertarEventoRemoto(
        evento: EventoEntity
    ): Long

    // Incorporar un evento remoto mediante una
    // transacción atómica de Room.
    @Transaction
    suspend fun incorporarEventoRemoto(
        evento: EventoEntity,
        usuarioId: String
    ): ResultadoIncorporacionRemota {

        // Validar el evento antes de consultar
        // o modificar la base de datos.
        if (!esEventoRemotoValido(evento, usuarioId)) {

            return ResultadoIncorporacionRemota.INVALIDO
        }

        // Buscar el identificador globalmente para
        // detectar también colisiones entre usuarios.
        var existente = obtenerEventoPorIdGlobal(
            evento.id
        )

        // Si no existe, intentar incorporarlo.
        if (existente == null) {

            val resultado = insertarEventoRemoto(
                evento
            )

            if (resultado != -1L) {

                return ResultadoIncorporacionRemota.INSERTADO
            }

            // Comprobar nuevamente el identificador
            // si la inserción fue ignorada.
            existente = obtenerEventoPorIdGlobal(
                evento.id
            )

            // Si no existe el identificador, la
            // inserción fue ignorada por otra causa.
            checkNotNull(existente) {
                "No se pudo incorporar el evento remoto"
            }
        }

        // Nunca modificar registros de otro usuario
        // ni registros antiguos sin propietario.
        if (existente.usuarioId != usuarioId) {

            return ResultadoIncorporacionRemota.CONFLICTO
        }

        // Comparar el contenido completo, excluyendo
        // únicamente los metadatos de sincronización.
        if (!contenidoEventoCoincide(existente, evento)) {

            return ResultadoIncorporacionRemota.CONFLICTO
        }

        // Si ya está sincronizado, conservarlo.
        if (existente.sincronizado) {

            return ResultadoIncorporacionRemota.YA_EXISTENTE
        }

        // Si el contenido local coincide exactamente
        // con el remoto, confirmar su sincronización.
        val fecha = requireNotNull(
            evento.fechaSincronizacion
        )

        val filasActualizadas = marcarComoSincronizado(
            id = evento.id,
            usuarioId = usuarioId,
            fecha = fecha
        )

        // Un resultado inesperado debe cancelar
        // la transacción, no simular una confirmación.
        check(filasActualizadas == 1) {
            "No se pudo confirmar el evento remoto"
        }

        return ResultadoIncorporacionRemota.CONFIRMADO
    }
}

// ==============================================
// FUNCIONES AUXILIARES DE VALIDACIÓN
// ==============================================

// Validación defensiva antes de incorporar
// un evento remoto en Room.
private fun esEventoRemotoValido(
    evento: EventoEntity,
    usuarioId: String
): Boolean {

    if (!esUuidCanonico(usuarioId)) {
        return false
    }

    if (!esUuidCanonico(evento.id)) {
        return false
    }

    if (evento.usuarioId != usuarioId) {
        return false
    }

    if (!evento.sincronizado) {
        return false
    }

    val fechaSincronizacion =
        evento.fechaSincronizacion ?: return false

    if (fechaSincronizacion <= 0L) {
        return false
    }

    if (
        evento.estado != "FINALIZADO" &&
        evento.estado != "INTERRUMPIDO"
    ) {
        return false
    }

    val fechaFin =
        evento.fechaHoraFin ?: return false

    if (fechaFin < evento.fechaHoraInicio) {
        return false
    }

    if (
        evento.duracionMs < 0L ||
        evento.duracionMs > 9_007_199_254_740_991L
    ) {
        return false
    }

    if (
        !evento.earMinimo.isFinite() ||
        evento.earMinimo < 0f
    ) {
        return false
    }

    if (
        !evento.umbralEar.isFinite() ||
        evento.umbralEar <= 0f
    ) {
        return false
    }

    if (
        evento.motivoFinalizacion != null &&
        evento.motivoFinalizacion.length > 200
    ) {
        return false
    }

    return true
}

// Comparar el contenido funcional de dos eventos.
//
// No se comparan sincronizado ni fechaSincronizacion,
// porque son metadatos exclusivos del almacenamiento local.
private fun contenidoEventoCoincide(
    local: EventoEntity,
    remoto: EventoEntity
): Boolean {

    return local.id == remoto.id &&
            local.usuarioId == remoto.usuarioId &&
            local.fechaHoraInicio == remoto.fechaHoraInicio &&
            local.fechaHoraFin == remoto.fechaHoraFin &&
            local.duracionMs == remoto.duracionMs &&
            local.earMinimo == remoto.earMinimo &&
            local.umbralEar == remoto.umbralEar &&
            local.alarmaActivada == remoto.alarmaActivada &&
            local.estado == remoto.estado &&
            local.motivoFinalizacion == remoto.motivoFinalizacion
}

// Validar la representación canónica de un UUID.
private fun esUuidCanonico(
    valor: String
): Boolean {

    return runCatching {

        UUID.fromString(valor).toString() == valor

    }.getOrDefault(false)
}
