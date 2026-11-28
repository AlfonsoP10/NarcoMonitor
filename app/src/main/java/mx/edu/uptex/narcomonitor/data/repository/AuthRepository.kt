package mx.edu.uptex.narcomonitor.data.repository

import com.google.gson.Gson
import com.google.gson.JsonObject
import mx.edu.uptex.narcomonitor.data.remote.ApiClient
import mx.edu.uptex.narcomonitor.data.remote.AuthApi
import mx.edu.uptex.narcomonitor.data.remote.AuthErrorResponse
import mx.edu.uptex.narcomonitor.data.remote.LoginRequest
import mx.edu.uptex.narcomonitor.data.remote.RegisterRequest
import retrofit2.Response

class AuthException(
    message: String,
    val statusCode: Int? = null
) : Exception(message)

class AuthSession(
    val token: String,
    val usuario: JsonObject
)

class AuthRepository(
    private val api: AuthApi = ApiClient.authApi
) {

    private val gson = Gson()

    // Iniciar sesión y recuperar el perfil
    suspend fun login(
        correo: String,
        password: String
    ): AuthSession {

        val response = api.login(
            LoginRequest(
                correo = correo.trim(),
                password = password
            )
        )

        if (!response.isSuccessful) {
            throw obtenerError(response)
        }

        val token = response.body()?.token
            ?.takeIf { it.isNotBlank() }
            ?: throw AuthException(
                "El servidor no proporcionó un token válido."
            )

        val usuario = obtenerPerfil(token)

        return AuthSession(
            token = token,
            usuario = usuario
        )
    }

    // Registrar una cuenta
    suspend fun register(
        nombre: String,
        correo: String,
        password: String
    ) {

        val response = api.register(
            RegisterRequest(
                nombre = nombre.trim(),
                correo = correo.trim(),
                password = password
            )
        )

        if (!response.isSuccessful) {
            throw obtenerError(response)
        }
    }

    // Obtener el perfil del usuario autenticado
    suspend fun obtenerPerfil(
        token: String
    ): JsonObject {

        val response = api.me(
            authorization = "Bearer $token"
        )

        if (!response.isSuccessful) {
            throw obtenerError(response)
        }

        val usuario = response.body()?.get("usuario")

        if (usuario == null || !usuario.isJsonObject) {
            throw AuthException(
                "No se pudo obtener el perfil del usuario."
            )
        }

        return usuario.asJsonObject
    }

    // Un 401 indica que el token ya no permite acceso.
    suspend fun revocarSesion(token: String) {
        val response = api.logout(authorization = "Bearer $token")
        if (!response.isSuccessful) {
            val error = obtenerError(response)
            if (response.code() != 401) throw error
        }
    }

    // Interpretar los errores de la API
    private fun obtenerError(
        response: Response<*>
    ): AuthException {

        val codigo = try {
            val contenido = response.errorBody()
                ?.use { it.string() }

            gson.fromJson(
                contenido,
                AuthErrorResponse::class.java
            )?.error

        } catch (_: Exception) {
            null
        }

        val mensaje = when (codigo) {

            "CORREO_REGISTRADO" ->
                "Este correo ya está registrado."

            "CREDENCIALES_INVALIDAS" ->
                "Credenciales incorrectas o cuenta no disponible."

            "DATOS_INVALIDOS" ->
                "Revisa los datos ingresados."

            "DEMASIADOS_INTENTOS" ->
                "Demasiados intentos. Intenta más tarde."

            "TOKEN_INVALIDO",
            "CUENTA_NO_DISPONIBLE" ->
                "Sesión no disponible. Inicia sesión nuevamente."

            else -> when (response.code()) {

                401 ->
                    "No se pudo autenticar al usuario."

                403 ->
                    "No tienes permiso para realizar esta operación."

                429 ->
                    "Demasiados intentos. Intenta más tarde."

                in 500..599 ->
                    "El servidor no está disponible. Intenta más tarde."

                else ->
                    "No se pudo completar la solicitud."
            }
        }

        return AuthException(
            message = mensaje,
            statusCode = response.code()
        )
    }
}
