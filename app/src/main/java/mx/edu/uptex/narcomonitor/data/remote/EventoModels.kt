
package mx.edu.uptex.narcomonitor.data.remote

import com.google.gson.annotations.SerializedName
import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity
import java.time.Instant
import java.util.UUID

private const val DURACION_MAXIMA_API = 9_007_199_254_740_991L

// Datos del evento que se enviarán al servidor.
data class EventoRequest(

    @SerializedName("id")
    val id: String,

    @SerializedName("fecha_inicio")
    val fechaInicio: String,

    @SerializedName("fecha_fin")
    val fechaFin: String,

    @SerializedName("duracion_ms")
    val duracionMs: Long,

    @SerializedName("ear_minimo")
    val earMinimo: Float,

    @SerializedName("umbral_ear")
    val umbralEar: Float,

    @SerializedName("alarma_activada")
    val alarmaActivada: Boolean,

    @SerializedName("estado")
    val estado: String,

    @SerializedName("motivo_finalizacion")
    val motivoFinalizacion: String?
)

// Evento devuelto por el servidor.
//
// Los campos son anulables para detectar datos
// obligatorios ausentes durante la deserialización.
data class EventoRemoto(

    @SerializedName("id")
    val id: String?,

    @SerializedName("usuario_id")
    val usuarioId: String?,

    @SerializedName("fecha_inicio")
    val fechaInicio: String?,

    @SerializedName("fecha_fin")
    val fechaFin: String?,

    @SerializedName("duracion_ms")
    val duracionMs: Long?,

    @SerializedName("ear_minimo")
    val earMinimo: Float?,

    @SerializedName("umbral_ear")
    val umbralEar: Float?,

    @SerializedName("alarma_activada")
    val alarmaActivada: Boolean?,

    @SerializedName("estado")
    val estado: String?,

    @SerializedName("motivo_finalizacion")
    val motivoFinalizacion: String?
)

// Respuesta al registrar o consultar un evento.
data class EventoResponse(

    @SerializedName("evento")
    val evento: EventoRemoto?,

    @SerializedName("duplicado")
    val duplicado: Boolean?
)

// Respuesta al consultar el historial remoto.
data class EventosResponse(

    @SerializedName("eventos")
    val eventos: List<EventoRemoto?>?,

    @SerializedName("total")
    val total: Int?,

    @SerializedName("limite")
    val limite: Int?,

    @SerializedName("offset")
    val offset: Int?
)

// Error devuelto por la API de eventos.
data class EventoErrorResponse(

    @SerializedName("error")
    val error: String?
)

// Convierte un evento local de Room al formato
// requerido por la API REST.
fun EventoEntity.toEventoRequest(): EventoRequest {

    require(!usuarioId.isNullOrBlank()) {
        "El evento no tiene un propietario asignado"
    }

    require(!sincronizado) {
        "El evento ya fue sincronizado"
    }

    require(
        estado == "FINALIZADO" ||
                estado == "INTERRUMPIDO"
    ) {
        "Solo se pueden sincronizar eventos terminados"
    }

    val fechaFin = requireNotNull(fechaHoraFin) {
        "El evento no tiene fecha de finalización"
    }

    require(fechaFin >= fechaHoraInicio) {
        "La fecha de finalización no es válida"
    }

    require(duracionMs >= 0) {
        "La duración del evento no es válida"
    }

    require(duracionMs <= DURACION_MAXIMA_API) {
        "La duración supera el límite admitido por la API"
    }

    require(earMinimo.isFinite() && earMinimo >= 0f) {
        "El EAR mínimo no es válido"
    }

    require(umbralEar.isFinite() && umbralEar > 0f) {
        "El umbral EAR no es válido"
    }

    require(
        motivoFinalizacion == null ||
                motivoFinalizacion.length <= 200
    ) {
        "El motivo de finalización es demasiado largo"
    }

    return EventoRequest(

        id = id,

        fechaInicio = Instant
            .ofEpochMilli(fechaHoraInicio)
            .toString(),

        fechaFin = Instant
            .ofEpochMilli(fechaFin)
            .toString(),

        duracionMs = duracionMs,

        earMinimo = earMinimo,

        umbralEar = umbralEar,

        alarmaActivada = alarmaActivada,

        estado = estado,

        motivoFinalizacion = motivoFinalizacion
    )
}

// Convierte un evento recibido desde el servidor
// en una entidad local de Room.
//
// Solo admite eventos terminados pertenecientes
// al usuario autenticado.
fun EventoRemoto.toEventoEntity(
    usuarioIdEsperado: String,
    fechaSincronizacion: Long = System.currentTimeMillis()
): EventoEntity {

    require(esUuidCanonico(usuarioIdEsperado)) {
        "El identificador del usuario activo no es válido"
    }

    val idValidado = requireNotNull(id) {
        "El evento remoto no tiene identificador"
    }

    require(esUuidCanonico(idValidado)) {
        "El identificador del evento remoto no es válido"
    }

    val propietario = requireNotNull(usuarioId) {
        "El evento remoto no tiene propietario"
    }

    require(esUuidCanonico(propietario)) {
        "El propietario del evento remoto no es válido"
    }

    require(propietario == usuarioIdEsperado) {
        "El evento remoto pertenece a otro usuario"
    }

    val estadoValidado = requireNotNull(estado) {
        "El evento remoto no tiene estado"
    }

    require(
        estadoValidado == "FINALIZADO" ||
                estadoValidado == "INTERRUMPIDO"
    ) {
        "Solo se pueden descargar eventos terminados"
    }

    val inicio = convertirFechaRemota(
        fechaInicio,
        "fecha_inicio"
    )

    val fin = convertirFechaRemota(
        fechaFin,
        "fecha_fin"
    )

    require(fin >= inicio) {
        "La fecha de finalización remota no es válida"
    }

    val duracion = requireNotNull(duracionMs) {
        "El evento remoto no tiene duración"
    }

    require(duracion in 0L..DURACION_MAXIMA_API) {
        "La duración remota no es válida"
    }

    val ear = requireNotNull(earMinimo) {
        "El evento remoto no tiene EAR mínimo"
    }

    require(ear.isFinite() && ear >= 0f) {
        "El EAR mínimo remoto no es válido"
    }

    val umbral = requireNotNull(umbralEar) {
        "El evento remoto no tiene umbral EAR"
    }

    require(umbral.isFinite() && umbral > 0f) {
        "El umbral EAR remoto no es válido"
    }

    val alarma = requireNotNull(alarmaActivada) {
        "El evento remoto no tiene estado de alarma"
    }

    require(
        motivoFinalizacion == null ||
                motivoFinalizacion.length <= 200
    ) {
        "El motivo de finalización remoto es demasiado largo"
    }

    require(fechaSincronizacion > 0L) {
        "La fecha de sincronización no es válida"
    }

    return EventoEntity(

        id = idValidado,

        fechaHoraInicio = inicio,

        fechaHoraFin = fin,

        duracionMs = duracion,

        earMinimo = ear,

        umbralEar = umbral,

        alarmaActivada = alarma,

        estado = estadoValidado,

        motivoFinalizacion = motivoFinalizacion,

        usuarioId = propietario,

        sincronizado = true,

        fechaSincronizacion = fechaSincronizacion
    )
}

// Comprueba que un identificador UUID tenga
// su representación canónica.
private fun esUuidCanonico(valor: String): Boolean {

    return runCatching {

        UUID.fromString(valor).toString() == valor

    }.getOrDefault(false)
}

// Convierte una fecha ISO-8601 remota a milisegundos
// desde la época Unix, conservando el instante UTC.
private fun convertirFechaRemota(
    valor: String?,
    campo: String
): Long {

    val fecha = requireNotNull(valor) {
        "El campo $campo no está disponible"
    }

    require(fecha.isNotBlank()) {
        "El campo $campo está vacío"
    }

    return try {

        val instante = Instant.parse(fecha)

        require(instante.nano % 1_000_000 == 0) {
            "El campo $campo supera la precisión admitida"
        }

        instante.toEpochMilli()

    } catch (e: Exception) {

        throw IllegalArgumentException(
            "El campo $campo no contiene una fecha válida",
            e
        )
    }
}
