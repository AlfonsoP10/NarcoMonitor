package mx.edu.uptex.narcomonitor.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import net.zetetic.database.sqlcipher.SQLiteDatabase

@RunWith(AndroidJUnit4::class)
class DatabaseEncryptionTest {
    @Test
    fun migracionAislada() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName == "mx.edu.uptex.narcomonitor.securitytest")
        val original = context.getDatabasePath(DatabaseEncryptionMigration.ORIGINAL)
        val encrypted = context.getDatabasePath(DatabaseEncryptionMigration.ENCRYPTED)
        check(!original.exists() && !encrypted.exists()) { "Se requiere variante de pruebas limpia" }
        val plain = Room.databaseBuilder(context, NarcoMonitorDatabase::class.java,
            DatabaseEncryptionMigration.ORIGINAL).build()
        try {
            val db = plain.openHelper.writableDatabase
            db.execSQL("INSERT INTO eventos (id,fechaHoraInicio,fechaHoraFin,duracionMs,earMinimo,umbralEar,alarmaActivada,estado,motivoFinalizacion,usuarioId,sincronizado,fechaSincronizacion) VALUES ('legacy',1000,2000,1000,0.1,0.2,1,'FINALIZADO',NULL,NULL,0,NULL)")
            db.execSQL("INSERT INTO eventos (id,fechaHoraInicio,fechaHoraFin,duracionMs,earMinimo,umbralEar,alarmaActivada,estado,motivoFinalizacion,usuarioId,sincronizado,fechaSincronizacion) VALUES ('owned',3000,4000,1000,0.1,0.2,1,'FINALIZADO',NULL,'123e4567-e89b-12d3-a456-426614174000',1,5000)")
        } finally { plain.close() }
        val key = DatabaseEncryptionMigration.preparar(context)
        try {
            assertEquals(32, key.size)
            val again = DatabaseKeyManager.obtenerClave(context, false)
            try { assertArrayEquals(key, again) } finally { again.fill(0) }
            assertTrue(original.exists())
            // Simulate retry before confirmation.
            val retry = DatabaseEncryptionMigration.preparar(context)
            try { assertArrayEquals(key, retry) } finally { retry.fill(0) }
            assertTrue(original.exists())
            val room = NarcoMonitorDatabase.obtenerInstancia(context)
            try {
                room.openHelper.writableDatabase.query("SELECT id, usuarioId, sincronizado, fechaSincronizacion FROM eventos ORDER BY id").use {
                    assertEquals(2, it.count)
                    assertTrue(it.moveToFirst()); assertEquals("legacy", it.getString(0)); assertTrue(it.isNull(1)); assertEquals(0,it.getInt(2))
                    assertTrue(it.moveToNext()); assertEquals("owned",it.getString(0)); assertEquals("123e4567-e89b-12d3-a456-426614174000",it.getString(1)); assertEquals(1,it.getInt(2)); assertEquals(5000L,it.getLong(3))
                }
                assertFalse(original.exists())
            } finally { room.close() }
            val db = SQLiteDatabase.openDatabase(encrypted.absolutePath,key,null,SQLiteDatabase.OPEN_READONLY,null)
            try { db.rawQuery("SELECT COUNT(*) FROM eventos",emptyArray<String>()).use { assertTrue(it.moveToFirst()); assertEquals(2,it.getInt(0)) } } finally { db.close() }
        } finally { key.fill(0) }
    }
}
