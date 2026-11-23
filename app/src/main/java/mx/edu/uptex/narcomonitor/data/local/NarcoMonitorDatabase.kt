
package mx.edu.uptex.narcomonitor.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import mx.edu.uptex.narcomonitor.data.local.dao.EventoDao
import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity

@Database(
    entities = [EventoEntity::class],
    version = 1,
    exportSchema = false
)
abstract class NarcoMonitorDatabase : RoomDatabase() {

    abstract fun eventoDao(): EventoDao

    companion object {

        @Volatile
        private var INSTANCE: NarcoMonitorDatabase? = null

        fun obtenerInstancia(
            context: Context
        ): NarcoMonitorDatabase {

            return INSTANCE ?: synchronized(this) {

                val instancia = INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NarcoMonitorDatabase::class.java,
                    "narcomonitor_database"
                ).build()

                INSTANCE = instancia

                instancia
            }
        }
    }
}
