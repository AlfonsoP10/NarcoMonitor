package mx.edu.uptex.narcomonitor.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object DatabaseKeyManager {

    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "narcomonitor_database_key_v1"

    private const val PREFS = "narcomonitor_database_security"
    private const val ENCRYPTED_KEY = "encrypted_database_key"
    private const val KEY_IV = "database_key_iv"

    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val KEY_SIZE_BYTES = 32
    private const val GCM_TAG_BITS = 128

    private var falloPersistencia = false

    @Synchronized
    fun obtenerClave(
        context: Context,
        permitirCreacion: Boolean
    ): ByteArray {

        check(!falloPersistencia) { "Reinicie el proceso tras un fallo de persistencia." }
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        val cifrada = prefs.getString(ENCRYPTED_KEY, null)
        val iv = prefs.getString(KEY_IV, null)

        if (cifrada != null || iv != null) {

            check(!cifrada.isNullOrBlank() && !iv.isNullOrBlank()) {
                "Configuración de cifrado incompleta."
            }

            val clave = descifrar(cifrada, iv)

            if (clave.size != KEY_SIZE_BYTES) {
                clave.fill(0)
                error("Longitud de clave no válida.")
            }

            return clave
        }

        check(permitirCreacion) {
            "No se encontró la clave de la base de datos."
        }

        val clave = ByteArray(KEY_SIZE_BYTES)
        SecureRandom().nextBytes(clave)

        try {

            val cipher = Cipher.getInstance(TRANSFORMATION)

            cipher.init(
                Cipher.ENCRYPT_MODE,
                obtenerClaveKeystore(true)
            )

            val cifradaNueva = cipher.doFinal(clave)

            val guardado = prefs.edit()
                .putString(
                    ENCRYPTED_KEY,
                    Base64.encodeToString(
                        cifradaNueva,
                        Base64.NO_WRAP
                    )
                )
                .putString(
                    KEY_IV,
                    Base64.encodeToString(
                        cipher.iv,
                        Base64.NO_WRAP
                    )
                )
                .commit()

            if (!guardado) falloPersistencia = true
            check(guardado) {
                "No se pudo guardar la clave protegida."
            }

            return clave

        } catch (e: Exception) {

            clave.fill(0)
            throw e
        }
    }

    private fun obtenerClaveKeystore(
        permitirCreacion: Boolean
    ): SecretKey {

        val keyStore = KeyStore.getInstance(KEYSTORE)
        keyStore.load(null)

        val existente = keyStore.getKey(KEY_ALIAS, null)

        if (existente != null) {

            check(existente is SecretKey) {
                "Clave de protección no válida."
            }

            return existente
        }

        check(permitirCreacion) {
            "La clave de protección no está disponible."
        }

        val generador = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            KEYSTORE
        )

        val configuracion = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or
                    KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(
                KeyProperties.ENCRYPTION_PADDING_NONE
            )
            .setRandomizedEncryptionRequired(true)
            .build()

        generador.init(configuracion)

        return generador.generateKey()
    }

    private fun descifrar(
        cifrada: String,
        iv: String
    ): ByteArray {

        val cipher = Cipher.getInstance(TRANSFORMATION)

        val ivBytes = Base64.decode(iv, Base64.NO_WRAP)

        check(ivBytes.size == 12) {
            "Vector de inicialización no válido."
        }

        cipher.init(
            Cipher.DECRYPT_MODE,
            obtenerClaveKeystore(false),
            GCMParameterSpec(GCM_TAG_BITS, ivBytes)
        )

        return cipher.doFinal(
            Base64.decode(cifrada, Base64.NO_WRAP)
        )
    }
}
