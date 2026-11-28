
package mx.edu.uptex.narcomonitor.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface EventoApi {

    // Registrar un evento en PostgreSQL.
    @POST("api/eventos")
    suspend fun registrarEvento(
        @Header("Authorization")
        authorization: String,

        @Body
        evento: EventoRequest
    ): Response<EventoResponse>

    // Consultar los eventos del usuario autenticado.
    @GET("api/eventos")
    suspend fun obtenerEventos(
        @Header("Authorization")
        authorization: String,

        @Query("desde")
        desde: String? = null,

        @Query("hasta")
        hasta: String? = null,

        @Query("estado")
        estado: String? = null,

        @Query("limite")
        limite: Int = 50,

        @Query("offset")
        offset: Int = 0
    ): Response<EventosResponse>

    // Consultar un evento específico.
    @GET("api/eventos/{id}")
    suspend fun obtenerEventoPorId(
        @Header("Authorization")
        authorization: String,

        @Path("id")
        id: String
    ): Response<EventoResponse>
}
