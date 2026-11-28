package mx.edu.uptex.narcomonitor.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import mx.edu.uptex.narcomonitor.data.local.dao.EventoDao
import mx.edu.uptex.narcomonitor.data.local.entity.EventoEntity
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [EventoEntity::class],
    version = 2,
    exportSchema = false
)
abstract class NarcoMonitorDatabase : RoomDatabase() {

    abstract fun eventoDao(): EventoDao

    companion object {

        @Volatile
        private var INSTANCE: NarcoMonitorDatabase? = null

        private val MIGRATION_1_2 =
            object : Migration(1, 2) {

                override fun migrate(db: SupportSQLiteDatabase) {

                    db.execSQL(
                        "ALTER TABLE eventos ADD COLUMN usuarioId TEXT"
                    )

                    db.execSQL(
                        """
                        ALTER TABLE eventos
                        ADD COLUMN sincronizado
                        INTEGER NOT NULL DEFAULT 0
                        """.trimIndent()
                    )

                    db.execSQL(
                        """
                        ALTER TABLE eventos
                        ADD COLUMN fechaSincronizacion INTEGER
                        """.trimIndent()
                    )

                    db.execSQL(
                        """
                        CREATE INDEX IF NOT EXISTS
                        index_eventos_usuarioId_fechaHoraInicio
                        ON eventos (usuarioId, fechaHoraInicio)
                        """.trimIndent()
                    )

                    db.execSQL(
                        """
                        CREATE INDEX IF NOT EXISTS
                        index_eventos_usuarioId_sincronizado
                        ON eventos (usuarioId, sincronizado)
                        """.trimIndent()
                    )
                }
            }

        fun obtenerInstancia(
            context: Context
        ): NarcoMonitorDatabase {

            return INSTANCE ?: synchronized(this) {

                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NarcoMonitorDatabase::class.java,
                    DatabaseEncryptionMigration.ENCRYPTED
                )
                    .openHelperFactory(
                        EncryptedDatabaseFactory(
                            context.applicationContext
                        )
                    )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also {
                        INSTANCE = it
                    }
            }
        }
    }
}

private class EncryptedDatabaseFactory(
    private val context: Context
) : SupportSQLiteOpenHelper.Factory {

    override fun create(
        configuration: SupportSQLiteOpenHelper.Configuration
    ): SupportSQLiteOpenHelper {

        return DeferredEncryptedOpenHelper(
            context,
            configuration
        )
    }
}

private class DeferredEncryptedOpenHelper(
    private val context: Context,
    private val configuration:
    SupportSQLiteOpenHelper.Configuration
) : SupportSQLiteOpenHelper {

    private var delegate: SupportSQLiteOpenHelper? = null

    private var walEnabled = false

    override val databaseName: String?
        get() = configuration.name

    @Synchronized
    private fun obtenerDelegate(): SupportSQLiteOpenHelper {

        delegate?.let {
            return it
        }

        check(
            android.os.Looper.myLooper() !=
                    android.os.Looper.getMainLooper()
        ) {
            "La apertura cifrada requiere un hilo secundario."
        }

        val clave =
            DatabaseEncryptionMigration.preparar(context)

        try {

            val factory = SupportOpenHelperFactory(clave)

            val helper = factory.create(configuration)

            helper.setWriteAheadLoggingEnabled(walEnabled)

            try {
                helper.writableDatabase
                DatabaseEncryptionMigration.confirmar(context)
            } catch (e: Exception) {
                helper.close()
                throw e
            }

            delegate = helper

            return helper

        } catch (e: Exception) {

            clave.fill(0)
            throw e
        }
    }

    override val writableDatabase: SupportSQLiteDatabase
        get() = obtenerDelegate().writableDatabase

    override val readableDatabase: SupportSQLiteDatabase
        get() = obtenerDelegate().readableDatabase

    @Synchronized
    override fun setWriteAheadLoggingEnabled(enabled: Boolean) {

        walEnabled = enabled

        delegate?.setWriteAheadLoggingEnabled(enabled)
    }

    @Synchronized
    override fun close() {

        delegate?.close()
        delegate = null
    }
}
