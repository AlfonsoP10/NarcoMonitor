package mx.edu.uptex.narcomonitor.data.remote

import com.google.gson.JsonObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

interface AuthApi {

    // Inicio de sesión
    @POST("api/auth/login")
    suspend fun login(
        @Body request: LoginRequest
    ): Response<LoginResponse>

    // Registro de nuevos usuarios
    @POST("api/auth/register")
    suspend fun register(
        @Body request: RegisterRequest
    ): Response<JsonObject>

    // Consulta del usuario autenticado
    @GET("api/auth/me")
    suspend fun me(
        @Header("Authorization") authorization: String
    ): Response<JsonObject>
    // Revocar la sesión actual en el servidor.
    @POST("api/auth/logout")
    suspend fun logout(
        @Header("Authorization") authorization: String
    ): Response<JsonObject>
}
