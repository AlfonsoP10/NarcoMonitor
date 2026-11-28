
package mx.edu.uptex.narcomonitor.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "eventos",
    indices = [
        Index(value = ["usuarioId", "fechaHoraInicio"]),
        Index(value = ["usuarioId", "sincronizado"])
    ]
)
data class EventoEntity(

    @PrimaryKey
    val id: String,

    val fechaHoraInicio: Long,

    val fechaHoraFin: Long? = null,

    val duracionMs: Long,

    val earMinimo: Float,

    val umbralEar: Float,

    val alarmaActivada: Boolean,

    val estado: String = "EN_CURSO",

    val motivoFinalizacion: String? = null,

    // Propietario del evento
    val usuarioId: String? = null,

    // Estado de sincronización con el servidor
    @ColumnInfo(defaultValue = "0")
    val sincronizado: Boolean = false,

    // Fecha de confirmación de sincronización
    val fechaSincronizacion: Long? = null
)
