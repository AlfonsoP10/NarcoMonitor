package mx.edu.uptex.narcomonitor.data.local

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase as PlainDatabase
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.io.File
import java.security.MessageDigest

internal object DatabaseEncryptionMigration {

    const val ORIGINAL = "narcomonitor_database"
    const val ENCRYPTED = "narcomonitor_database_encrypted"

    private const val PREFS =
        "narcomonitor_database_security"

    private const val MIGRATION_COMPLETED =
        "migration_completed"

    private var falloConfirmacion = false

    @Synchronized
    fun preparar(context: Context): ByteArray {

        check(!falloConfirmacion) { "Reinicie el proceso tras un fallo de confirmacion." }
        System.loadLibrary("sqlcipher")

        val app = context.applicationContext
        val original = app.getDatabasePath(ORIGINAL)
        val encrypted = app.getDatabasePath(ENCRYPTED)

        val prefs = app.getSharedPreferences(
            PREFS,
            Context.MODE_PRIVATE
        )

        val completada = prefs.getBoolean(
            MIGRATION_COMPLETED,
            false
        )

        if (completada) {

            check(encrypted.exists()) {
                "No se encontró la base cifrada."
            }

            val clave = DatabaseKeyManager.obtenerClave(
                app,
                permitirCreacion = false
            )

            try {
                verificarCifrada(encrypted, clave)
                return clave
            } catch (e: Exception) {
                clave.fill(0)
                throw e
            }
        }

        check(!tieneAuxiliares(encrypted) || encrypted.exists())
        val clave = DatabaseKeyManager.obtenerClave(
            app,
            permitirCreacion = !encrypted.exists()
        )

        try {

            if (original.exists()) {

                // Una copia incompleta puede reconstruirse
                // mientras se conserve el origen.
                if (encrypted.exists()) {
                    check(SQLiteDatabase.deleteDatabase(encrypted)) {
                        "No se pudo retirar la copia incompleta."
                    }
                }

                migrar(original, encrypted, clave)

            } else {

                check(!tieneAuxiliares(original)) {
                    "Existen archivos auxiliares sin base original."
                }

                if (encrypted.exists()) {
                    verificarCifrada(encrypted, clave)
                }
            }

            return clave

        } catch (e: Exception) {

            clave.fill(0)
            throw e
        }
    }

    private fun migrar(
        original: File,
        encrypted: File,
        clave: ByteArray
    ) {

        val origen = PlainDatabase.openDatabase(
            original.absolutePath,
            null,
            PlainDatabase.OPEN_READWRITE,
            android.database.DatabaseErrorHandler { error("Base original danada") }
        )

        try {

            origen.rawQuery(
                "PRAGMA wal_checkpoint(TRUNCATE)",
                null
            ).use { cursor ->

                check(cursor.moveToFirst())
                check(cursor.getInt(0) == 0) {
                    "No se pudo completar el checkpoint WAL."
                }
            }

            origen.rawQuery(
                "PRAGMA integrity_check",
                null
            ).use {
                verificarIntegridad(it)
            }

            val version = origen.version

            check(version == 1 || version == 2) {
                "Versión de base de datos no soportada."
            }

            val destino = SQLiteDatabase.openOrCreateDatabase(
                encrypted,
                clave,
                null,
                null,
                null
            )

            try {

                destino.beginTransaction()

                try {

                    origen.rawQuery(
                        """
                        SELECT sql
                        FROM sqlite_master
                        WHERE type = 'table'
                        AND name NOT LIKE 'sqlite_%'
                        AND sql IS NOT NULL
                        ORDER BY name
                        """.trimIndent(),
                        null
                    ).use { tablas ->

                        while (tablas.moveToNext()) {
                            destino.execSQL(tablas.getString(0))
                        }
                    }

                    val tablas = mutableListOf<String>()

                    origen.rawQuery(
                        """
                        SELECT name
                        FROM sqlite_master
                        WHERE type = 'table'
                        AND name NOT LIKE 'sqlite_%'
                        ORDER BY name
                        """.trimIndent(),
                        null
                    ).use { cursor ->

                        while (cursor.moveToNext()) {
                            tablas.add(cursor.getString(0))
                        }
                    }

                    check("eventos" in tablas) {
                        "No se encontró la tabla de eventos."
                    }

                    for (tabla in tablas) {

                        val nombre = identificador(tabla)

                        origen.rawQuery(
                            "SELECT * FROM $nombre",
                            null
                        ).use { cursor ->

                            val columnas = cursor.columnNames
                                .joinToString(",") {
                                    identificador(it)
                                }

                            val parametros =
                                List(cursor.columnCount) { "?" }
                                    .joinToString(",")

                            val sql =
                                "INSERT INTO $nombre " +
                                        "($columnas) VALUES ($parametros)"

                            while (cursor.moveToNext()) {

                                val valores =
                                    Array<Any?>(cursor.columnCount) {
                                            indice -> valor(cursor, indice)
                                    }

                                destino.execSQL(sql, valores)
                            }
                        }
                    }

                    origen.rawQuery(
                        """
                        SELECT sql
                        FROM sqlite_master
                        WHERE type IN ('index', 'view', 'trigger')
                        AND sql IS NOT NULL
                        ORDER BY
                            CASE type
                                WHEN 'index' THEN 1
                                WHEN 'view' THEN 2
                                ELSE 3
                            END
                        """.trimIndent(),
                        null
                    ).use { cursor ->

                        while (cursor.moveToNext()) {
                            destino.execSQL(cursor.getString(0))
                        }
                    }

                    destino.version = version

                    destino.setTransactionSuccessful()

                } finally {
                    destino.endTransaction()
                }

            } finally {
                destino.close()
            }

            verificarCifrada(encrypted, clave)

            val lectura = SQLiteDatabase.openDatabase(
                encrypted.absolutePath,
                clave,
                null,
                SQLiteDatabase.OPEN_READONLY,
                null
            )

            try {

                check(lectura.version == version) {
                    "La versión del esquema no coincide."
                }

                origen.rawQuery(
                    "SELECT * FROM eventos ORDER BY id",
                    null
                ).use { anterior ->

                    lectura.rawQuery(
                        "SELECT * FROM eventos ORDER BY id",
                        emptyArray<String>()
                    ).use { posterior ->

                        check(anterior.count == posterior.count) {
                            "La cantidad de eventos no coincide."
                        }

                        check(
                            huella(anterior)
                                .contentEquals(huella(posterior))
                        ) {
                            "El contenido de los eventos no coincide."
                        }
                    }
                }

            } finally {
                lectura.close()
            }

        } finally {
            origen.close()
        }
    }

    private fun verificarCifrada(
        archivo: File,
        clave: ByteArray
    ) {

        check(archivo.exists())

        val db = SQLiteDatabase.openDatabase(
            archivo.absolutePath,
            clave,
            null,
            SQLiteDatabase.OPEN_READONLY,
            null
        )

        try {

            db.rawQuery(
                "PRAGMA integrity_check",
                emptyArray<String>()
            ).use {
                verificarIntegridad(it)
            }

            db.rawQuery(
                "SELECT COUNT(*) FROM eventos",
                emptyArray<String>()
            ).use {
                check(it.moveToFirst())
            }

        } finally {
            db.close()
        }

        val encabezado = ByteArray(16)

        archivo.inputStream().use {
            check(it.read(encabezado) == encabezado.size)
        }

        check(
            !encabezado.contentEquals(
                "SQLite format 3\u0000"
                    .toByteArray(Charsets.US_ASCII)
            )
        ) {
            "La base conserva un encabezado SQLite abierto."
        }
    }

    private fun verificarIntegridad(cursor: Cursor) {

        check(cursor.moveToFirst())
        check(cursor.getString(0) == "ok")
        check(!cursor.moveToNext())
    }

    private fun valor(
        cursor: Cursor,
        indice: Int
    ): Any? {

        return when (cursor.getType(indice)) {

            Cursor.FIELD_TYPE_NULL -> null
            Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(indice)
            Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(indice)
            Cursor.FIELD_TYPE_STRING -> cursor.getString(indice)
            Cursor.FIELD_TYPE_BLOB -> cursor.getBlob(indice)

            else -> error("Tipo de dato no soportado.")
        }
    }

    private fun huella(cursor: Cursor): ByteArray {

        val digest = MessageDigest.getInstance("SHA-256")

        fun agregar(bytes: ByteArray) {

            val longitud = java.nio.ByteBuffer
                .allocate(4)
                .putInt(bytes.size)
                .array()

            digest.update(longitud)
            digest.update(bytes)
        }

        for (columna in cursor.columnNames) {
            agregar(columna.toByteArray(Charsets.UTF_8))
        }

        while (cursor.moveToNext()) {

            for (i in 0 until cursor.columnCount) {

                digest.update(cursor.getType(i).toByte())

                when (val dato = valor(cursor, i)) {

                    null -> agregar(ByteArray(0))

                    is ByteArray -> agregar(dato)

                    else -> agregar(
                        dato.toString()
                            .toByteArray(Charsets.UTF_8)
                    )
                }
            }
        }

        return digest.digest()
    }

    private fun identificador(nombre: String): String {

        return "\"" +
                nombre.replace("\"", "\"\"") +
                "\""
    }

    private fun tieneAuxiliares(archivo: File): Boolean {

        return listOf("-wal", "-shm", "-journal")
            .any { File(archivo.path + it).exists() }
    }

    private fun eliminarOriginal(
        context: Context,
        original: File
    ) {

        if (original.exists() || tieneAuxiliares(original)) {

            context.deleteDatabase(ORIGINAL)

            check(
                !original.exists() &&
                        !tieneAuxiliares(original)
            ) {
                "No se pudo retirar la base sin cifrar."
            }
        }
    }

    @Synchronized
    fun confirmar(context: Context) {

        val app = context.applicationContext
        val original = app.getDatabasePath(ORIGINAL)
        val encrypted = app.getDatabasePath(ENCRYPTED)

        val clave = DatabaseKeyManager.obtenerClave(
            app,
            permitirCreacion = false
        )

        try {

            verificarCifrada(encrypted, clave)

            val prefs = app.getSharedPreferences(
                PREFS,
                Context.MODE_PRIVATE
            )

            val guardado = prefs.edit()
                .putBoolean(MIGRATION_COMPLETED, true).commit()
            if (!guardado) falloConfirmacion = true
            check(guardado) {
                "No se pudo confirmar la migracion."
            }

            eliminarOriginal(app, original)

        } finally {
            clave.fill(0)
        }
    }
}
