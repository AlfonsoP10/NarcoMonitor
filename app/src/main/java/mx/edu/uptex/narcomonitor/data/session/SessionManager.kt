package mx.edu.uptex.narcomonitor.data.session

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class SesionGuardada(
    val token: String,
    val usuario: JsonObject?,
    val fechaVerificacion: Long?
)

class SessionManager(context: Context) {

    companion object {

        private const val PREFS_NAME =
            "narcomonitor_session"

        private const val KEY_ALIAS =
            "narcomonitor_session_key"

        private const val ANDROID_KEYSTORE =
            "AndroidKeyStore"

        private const val TRANSFORMATION =
            "AES/GCM/NoPadding"

        // Formato anterior.
        private const val KEY_TOKEN =
            "encrypted_token"

        private const val KEY_IV =
            "token_iv"

        // Nuevo formato de sesión completa.
        private const val KEY_SESION =
            "encrypted_session"

        private const val KEY_SESION_IV =
            "session_iv"

        private const val TAG = "NarcoSession"
        private val bloqueoSesion = Any()
    }

    private val preferences =
        context.applicationContext.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        )

    private fun obtenerClave(permitirCreacion: Boolean): SecretKey {

        val keyStore = KeyStore
            .getInstance(ANDROID_KEYSTORE)
            .apply {
                load(null)
            }

        val claveExistente =
            keyStore.getKey(
                KEY_ALIAS,
                null
            ) as? SecretKey

        if (claveExistente != null) {
            return claveExistente
        }

        check(permitirCreacion) { "Clave de sesión no disponible." }

        val keyGenerator =
            KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )

        val configuracion =
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or
                        KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(
                    KeyProperties.BLOCK_MODE_GCM
                )
                .setEncryptionPaddings(
                    KeyProperties.ENCRYPTION_PADDING_NONE
                )
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()

        keyGenerator.init(configuracion)

        return keyGenerator.generateKey()
    }

    // Guardar token y perfil previamente verificado.
    fun guardarSesion(
        token: String,
        usuario: JsonObject
    ) {

        synchronized(bloqueoSesion) {

            require(token.isNotBlank()) {
                "El token no puede estar vacío."
            }

            validarUsuario(usuario)

            guardarSesionInterna(
                SesionGuardada(
                    token = token,
                    usuario = usuario.deepCopy(),
                    fechaVerificacion =
                        System.currentTimeMillis()
                )
            )
        }
    }

    // Mantener compatibilidad con el código existente.
    // Un token aislado no autoriza el acceso offline.
    fun guardarToken(token: String) {

        synchronized(bloqueoSesion) {

            require(token.isNotBlank()) {
                "El token no puede estar vacío."
            }

            guardarSesionInterna(
                SesionGuardada(
                    token = token,
                    usuario = null,
                    fechaVerificacion = null
                )
            )
        }
    }

    // Actualizar el perfil únicamente si el token
    // continúa perteneciendo a la sesión actual.
    fun actualizarPerfilSiCoincide(
        tokenEsperado: String,
        usuario: JsonObject
    ): Boolean {

        return synchronized(bloqueoSesion) {

            val actual = obtenerSesionInterna()

            if (
                actual == null ||
                actual.token != tokenEsperado
            ) {
                return@synchronized false
            }

            val usuarioId = validarUsuario(usuario)

            val usuarioAnterior = actual.usuario

            if (usuarioAnterior != null) {

                check(
                    validarUsuario(usuarioAnterior) ==
                            usuarioId
                ) {
                    "El propietario de la sesión cambió."
                }
            }

            guardarSesionInterna(
                SesionGuardada(
                    token = actual.token,
                    usuario = usuario.deepCopy(),
                    fechaVerificacion =
                        System.currentTimeMillis()
                )
            )

            true
        }
    }

    // Cifrar toda la sesión como una sola unidad.
    private fun guardarSesionInterna(
        sesion: SesionGuardada
    ) {

        val contenido = JsonObject().apply {

            addProperty("token", sesion.token)

            sesion.usuario?.let {
                add("usuario", it)
            }

            sesion.fechaVerificacion?.let {
                addProperty("fecha_verificacion", it)
            }
        }

        val cipher =
            Cipher.getInstance(TRANSFORMATION)

        cipher.init(
            Cipher.ENCRYPT_MODE,
            obtenerClave(permitirCreacion = true)
        )

        val datosCifrados = cipher.doFinal(
            contenido.toString()
                .toByteArray(Charsets.UTF_8)
        )

        val guardado = preferences.edit()

            .putString(
                KEY_SESION,
                Base64.encodeToString(
                    datosCifrados,
                    Base64.NO_WRAP
                )
            )

            .putString(
                KEY_SESION_IV,
                Base64.encodeToString(
                    cipher.iv,
                    Base64.NO_WRAP
                )
            )

            // Retirar el formato anterior después
            // de guardar el nuevo formato.
            .remove(KEY_TOKEN)
            .remove(KEY_IV)

            .commit()

        check(guardado) {
            "No se pudo guardar la sesión."
        }
    }

    // Recuperar la sesión completa.
    fun obtenerSesionGuardada(): SesionGuardada? {

        return synchronized(bloqueoSesion) {
            obtenerSesionInterna()
        }
    }

    // Recuperar el token para AuthViewModel
    // y EventoSyncRepository.
    fun obtenerToken(): String? {

        return synchronized(bloqueoSesion) {
            obtenerSesionInterna()?.token
        }
    }

    private fun obtenerSesionInterna(): SesionGuardada? {

        val datos = preferences.all

        val sesionCifrada =
            datos[KEY_SESION] as? String

        val sesionIv =
            datos[KEY_SESION_IV] as? String

        val tokenAnterior =
            datos[KEY_TOKEN] as? String

        val ivAnterior =
            datos[KEY_IV] as? String

        return try {

            if (
                datos.containsKey(KEY_SESION) ||
                datos.containsKey(KEY_SESION_IV)
            ) {

                require(
                    !sesionCifrada.isNullOrBlank() &&
                            !sesionIv.isNullOrBlank()
                ) {
                    "La sesión almacenada está incompleta."
                }

                val contenido = descifrar(
                    sesionCifrada,
                    sesionIv
                )

                val json = JsonParser
                    .parseString(contenido)
                    .asJsonObject

                val token = json.get("token")
                    ?.takeIf {
                        it.isJsonPrimitive &&
                                it.asJsonPrimitive.isString
                    }
                    ?.asString
                    ?: throw IllegalStateException(
                        "Token almacenado inválido."
                    )

                require(token.isNotBlank())

                val usuario = json.get("usuario")
                    ?.let {
                        require(it.isJsonObject)
                        it.asJsonObject
                    }

                val fecha = json.get(
                    "fecha_verificacion"
                )?.let {
                    require(
                        it.isJsonPrimitive &&
                                it.asJsonPrimitive.isNumber
                    )
                    it.asLong
                }

                if (usuario != null) {

                    validarUsuario(usuario)

                    require(
                        fecha != null && fecha > 0L
                    )

                } else {

                    require(fecha == null)
                }

                SesionGuardada(
                    token = token,
                    usuario = usuario,
                    fechaVerificacion = fecha
                )

            } else if (
                datos.containsKey(KEY_TOKEN) ||
                datos.containsKey(KEY_IV)
            ) {

                // Compatibilidad con sesiones
                // guardadas antes de esta modificación.

                require(
                    !tokenAnterior.isNullOrBlank() &&
                            !ivAnterior.isNullOrBlank()
                )

                val token = descifrar(
                    tokenAnterior,
                    ivAnterior
                )

                require(token.isNotBlank())

                // El perfil todavía no está verificado
                // para su recuperación sin conexión.
                SesionGuardada(
                    token = token,
                    usuario = null,
                    fechaVerificacion = null
                )

            } else {

                null
            }

        } catch (e: Exception) {

            Log.e(TAG, "Error de lectura de sesión: ${e.javaClass.simpleName}")
            throw IllegalStateException("No se pudo recuperar la sesión cifrada.", e)
        }
    }

    private fun descifrar(
        contenidoCifrado: String,
        ivGuardado: String
    ): String {

        val cipher =
            Cipher.getInstance(TRANSFORMATION)

        val iv = Base64.decode(
            ivGuardado,
            Base64.NO_WRAP
        )

        cipher.init(
            Cipher.DECRYPT_MODE,
            obtenerClave(permitirCreacion = false),
            GCMParameterSpec(128, iv)
        )

        val contenido = cipher.doFinal(
            Base64.decode(
                contenidoCifrado,
                Base64.NO_WRAP
            )
        )

        return String(
            contenido,
            Charsets.UTF_8
        )
    }

    private fun validarUsuario(
        usuario: JsonObject
    ): String {

        val usuarioId = usuario.get("id")
            ?.takeIf {
                it.isJsonPrimitive &&
                        it.asJsonPrimitive.isString
            }
            ?.asString
            ?: throw IllegalArgumentException(
                "No se pudo identificar al usuario."
            )

        require(
            UUID.fromString(usuarioId).toString() ==
                    usuarioId
        ) {
            "Identificador de usuario inválido."
        }

        val activo = usuario.get("activo")

        require(
            activo != null &&
                    activo.isJsonPrimitive &&
                    activo.asJsonPrimitive.isBoolean &&
                    activo.asBoolean
        ) {
            "La cuenta no está activa."
        }

        return usuarioId
    }

    fun tieneTokenGuardado(): Boolean {

        return obtenerToken() != null
    }

    fun esTokenActual(token: String): Boolean {

        return synchronized(bloqueoSesion) {

            token.isNotBlank() &&
                    obtenerSesionInterna()?.token == token
        }
    }

    fun cerrarSesion() {

        synchronized(bloqueoSesion) {

            eliminarSesionInterna()
        }
    }

    fun cerrarSesionSiCoincide(
        tokenEsperado: String
    ): Boolean {

        return synchronized(bloqueoSesion) {

            val actual =
                obtenerSesionInterna()

            if (
                actual == null ||
                actual.token != tokenEsperado
            ) {
                return@synchronized false
            }

            eliminarSesionInterna()

            true
        }
    }

    private fun eliminarSesionInterna() {

        val eliminado = preferences.edit()

            .remove(KEY_TOKEN)
            .remove(KEY_IV)
            .remove(KEY_SESION)
            .remove(KEY_SESION_IV)

            .commit()

        check(eliminado) {
            "No se pudo eliminar la sesión."
        }
    }
}
