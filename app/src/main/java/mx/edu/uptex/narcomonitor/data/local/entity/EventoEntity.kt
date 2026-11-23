package mx.edu.uptex.narcomonitor.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "eventos")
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

    val motivoFinalizacion: String? = null
)
