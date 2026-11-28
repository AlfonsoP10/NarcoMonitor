package mx.edu.uptex.narcomonitor.data.remote
import com.google.gson.JsonObject
import retrofit2.http.*
interface IotApi {
 @GET suspend fun get(@Url path: String, @Header("Authorization") token: String): JsonObject
 @POST suspend fun post(@Url path: String, @Header("Authorization") token: String, @Body body: JsonObject): JsonObject
 @PATCH suspend fun patch(@Url path: String, @Header("Authorization") token: String, @Body body: JsonObject): JsonObject
}
