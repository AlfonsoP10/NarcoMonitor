package mx.edu.uptex.narcomonitor.data.remote

import mx.edu.uptex.narcomonitor.BuildConfig
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    // Dirección provisional para desarrollo
    // mediante USB y ADB reverse.
    private val BASE_URL: String
        get() = BuildConfig.API_BASE_URL.also {
            require(it.isNotBlank()) { "URL HTTPS de produccion no configurada" }
        }

    private val httpClient: OkHttpClient by lazy {

        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    private val retrofit: Retrofit by lazy {

        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(httpClient)
            .addConverterFactory(
                GsonConverterFactory.create()
            )
            .build()
    }

    val iotApi: IotApi by lazy { retrofit.create(IotApi::class.java) }

    // Servicio de autenticación.
    val authApi: AuthApi by lazy {

        retrofit.create(AuthApi::class.java)
    }

    // Servicio de eventos de monitoreo.
    val eventoApi: EventoApi by lazy {

        retrofit.create(EventoApi::class.java)
    }
}
