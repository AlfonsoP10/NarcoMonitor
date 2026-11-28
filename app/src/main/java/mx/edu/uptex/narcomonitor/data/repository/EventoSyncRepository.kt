package mx.edu.uptex.narcomonitor.data.repository

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import mx.edu.uptex.narcomonitor.data.local.NarcoMonitorDatabase
import mx.edu.uptex.narcomonitor.data.remote.ApiClient
import mx.edu.uptex.narcomonitor.data.remote.EventoApi
import mx.edu.uptex.narcomonitor.data.remote.EventoRemoto
import mx.edu.uptex.narcomonitor.data.remote.EventoRequest
import mx.edu.uptex.narcomonitor.data.local.dao.ResultadoIncorporacionRemota
import mx.edu.uptex.narcomonitor.data.remote.toEventoEntity
import mx.edu.uptex.narcomonitor.data.remote.toEventoRequest
import mx.edu.uptex.narcomonitor.data.session.SessionManager
import java.io.IOException
import java.time.Instant
import java.util.UUID

enum class EstadoSincronizacion {
    COMPLETADA,
    SIN_EVENTOS,
    MAS_EVENTOS_PENDIENTES,
    SIN_SESION,
    SESION_INVALIDA,
    USUARIO_DIFERENTE,
    REINTENTAR,
    ERROR_PERMANENTE
}

data class ResultadoSincronizacion(
    val estado: EstadoSincronizacion,
    val sincronizados: Int = 0,
    val mensaje: String? = null
)

data class ResultadoDescarga(
    val estado: EstadoSincronizacion,
    val descargados: Int = 0,
    val confirmados: Int = 0,
    val existentes: Int = 0,
    val conflictos: Int = 0,
    val invalidos: Int = 0,
    val siguienteOffset: Int = 0,
    val mensaje: String? = null
)

class EventoSyncRepository(
    context: Context,
    private val eventoApi: EventoApi = ApiClient.eventoApi,
    private val authRepository: AuthRepository = AuthRepository()
) {

    private val applicationContext = context.applicationContext

    private val sessionManager = SessionManager(applicationContext)

    private val eventoDao = NarcoMonitorDatabase
        .obtenerInstancia(applicationContext)
        .eventoDao()

    suspend fun sincronizarEventos(
        usuarioId: String,
        limite: Int = 50
    ): ResultadoSincronizacion = withContext(Dispatchers.IO) {

        var sincronizados = 0

        try {

            require(UUID.fromString(usuarioId).toString() == usuarioId) {
                "Identificador de usuario inválido."
            }

            require(limite in 1..100) {
                "Límite de eventos inválido."
            }

            val repository = EventoRepository(
                eventoDao = eventoDao,
                usuarioId = usuarioId
            )

            val pendientes =
                repository.obtenerEventosPendientesSincronizacion(
                    limite = limite
                )

            if (pendientes.isEmpty()) {
                return@withContext ResultadoSincronizacion(
                    estado = EstadoSincronizacion.SIN_EVENTOS
                )
            }

            // Obtener el token de la sesión actual.
            val token = sessionManager.obtenerToken()

            if (token.isNullOrBlank()) {
                return@withContext ResultadoSincronizacion(
                    estado = EstadoSincronizacion.SIN_SESION,
                    mensaje = "No existe una sesión disponible."
                )
            }

            // Comprobar la sesión antes de consultar el perfil.
            if (!sessionManager.esTokenActual(token)) {
                return@withContext resultadoSesionModificada(
                    sincronizados
                )
            }

            // Verificar el propietario del token.
            val perfil = authRepository.obtenerPerfil(token)

            val propietarioToken = perfil.get("id")
                ?.takeIf {
                    it.isJsonPrimitive &&
                            it.asJsonPrimitive.isString
                }
                ?.asString

            // Comprobar si cambió la sesión durante la solicitud.
            if (!sessionManager.esTokenActual(token)) {
                return@withContext resultadoSesionModificada(
                    sincronizados
                )
            }

            if (propietarioToken != usuarioId) {
                return@withContext ResultadoSincronizacion(
                    estado = EstadoSincronizacion.USUARIO_DIFERENTE,
                    mensaje = "La sesión no corresponde al propietario."
                )
            }

            val authorization = "Bearer $token"

            for (evento in pendientes) {

                // Comprobar la sesión antes de procesar el evento.
                if (!sessionManager.esTokenActual(token)) {
                    return@withContext resultadoSesionModificada(
                        sincronizados
                    )
                }

                // Validar el propietario local.
                if (evento.usuarioId != usuarioId) {
                    return@withContext ResultadoSincronizacion(
                        estado = EstadoSincronizacion.USUARIO_DIFERENTE,
                        sincronizados = sincronizados,
                        mensaje = "El evento pertenece a otro usuario."
                    )
                }

                val solicitud = evento.toEventoRequest()

                // Última comprobación antes del POST.
                if (!sessionManager.esTokenActual(token)) {
                    return@withContext resultadoSesionModificada(
                        sincronizados
                    )
                }

                val respuesta = eventoApi.registrarEvento(
                    authorization = authorization,
                    evento = solicitud
                )

                val codigo = respuesta.code()

                if (codigo != 200 && codigo != 201) {

                    respuesta.errorBody()?.close()

                    val estado = when (codigo) {
                        401, 403 ->
                            EstadoSincronizacion.SESION_INVALIDA

                        408, 429, in 500..599 ->
                            EstadoSincronizacion.REINTENTAR

                        else ->
                            EstadoSincronizacion.ERROR_PERMANENTE
                    }

                    return@withContext ResultadoSincronizacion(
                        estado = estado,
                        sincronizados = sincronizados,
                        mensaje = "El servidor respondió con HTTP $codigo."
                    )
                }

                val eventoRemoto = respuesta.body()?.evento

                // Verificar la confirmación del servidor.
                if (
                    eventoRemoto == null ||
                    !confirmarEvento(
                        eventoRemoto,
                        solicitud,
                        usuarioId
                    )
                ) {
                    return@withContext ResultadoSincronizacion(
                        estado = EstadoSincronizacion.ERROR_PERMANENTE,
                        sincronizados = sincronizados,
                        mensaje = "La respuesta del servidor no coincide con el evento enviado."
                    )
                }

                // Comprobar la sesión antes de modificar Room.
                if (!sessionManager.esTokenActual(token)) {
                    return@withContext resultadoSesionModificada(sincronizados)
                }

                // Confirmar la sincronización en Room.
                val actualizado = repository.marcarComoSincronizado(
                    id = evento.id
                )

                if (!actualizado) {

                    val eventoLocal =
                        repository.obtenerEventoPorId(evento.id)

                    if (eventoLocal?.sincronizado != true) {
                        return@withContext ResultadoSincronizacion(
                            estado = EstadoSincronizacion.ERROR_PERMANENTE,
                            sincronizados = sincronizados,
                            mensaje = "El servidor recibió el evento, pero no se pudo confirmar en Room."
                        )
                    }

                } else {

                    sincronizados++
                }

                // Detener los siguientes envíos si cambió la sesión.
                if (!sessionManager.esTokenActual(token)) {
                    return@withContext resultadoSesionModificada(
                        sincronizados
                    )
                }
            }

            val restantes =
                repository.obtenerEventosPendientesSincronizacion(
                    limite = 1
                )

            ResultadoSincronizacion(
                estado = if (restantes.isEmpty()) {
                    EstadoSincronizacion.COMPLETADA
                } else {
                    EstadoSincronizacion.MAS_EVENTOS_PENDIENTES
                },
                sincronizados = sincronizados,
                mensaje = "Eventos sincronizados: $sincronizados"
            )

        } catch (e: CancellationException) {

            // Respetar la cancelación de WorkManager.
            throw e

        } catch (e: AuthException) {

            val estado = when (e.statusCode) {
                401, 403 ->
                    EstadoSincronizacion.SESION_INVALIDA

                408, 429, in 500..599 ->
                    EstadoSincronizacion.REINTENTAR

                else ->
                    EstadoSincronizacion.ERROR_PERMANENTE
            }

            ResultadoSincronizacion(
                estado = estado,
                sincronizados = sincronizados,
                mensaje = e.message
            )

        } catch (e: IOException) {

            ResultadoSincronizacion(
                estado = EstadoSincronizacion.REINTENTAR,
                sincronizados = sincronizados,
                mensaje = "No se pudo establecer comunicación con el servidor."
            )

        } catch (e: IllegalArgumentException) {

            ResultadoSincronizacion(
                estado = EstadoSincronizacion.ERROR_PERMANENTE,
                sincronizados = sincronizados,
                mensaje = "Los datos del evento no son válidos."
            )

        } catch (e: Exception) {

            ResultadoSincronizacion(
                estado = EstadoSincronizacion.ERROR_PERMANENTE,
                sincronizados = sincronizados,
                mensaje = "Error interno durante la sincronización."
            )
        }
    }

    // Descarga una página de un estado terminal.
    // El llamador conserva el offset y coordina las ejecuciones.
    suspend fun descargarEventos(
        usuarioId: String,
        estadoEvento: String,
        offset: Int = 0,
        limite: Int = 100
    ): ResultadoDescarga = withContext(Dispatchers.IO) {

        var descargados = 0
        var confirmados = 0
        var existentes = 0
        var conflictos = 0
        var invalidos = 0

        fun resultado(
            estado: EstadoSincronizacion,
            mensaje: String? = null,
            siguiente: Int = offset
        ) = ResultadoDescarga(
            estado = estado,
            descargados = descargados,
            confirmados = confirmados,
            existentes = existentes,
            conflictos = conflictos,
            invalidos = invalidos,
            siguienteOffset = siguiente,
            mensaje = mensaje
        )

        try {
            require(UUID.fromString(usuarioId).toString() == usuarioId)
            require(estadoEvento == "FINALIZADO" || estadoEvento == "INTERRUMPIDO")
            require(limite in 1..100)
            require(offset in 0..1_000_000)

            val token = sessionManager.obtenerToken()
            if (token.isNullOrBlank()) {
                return@withContext resultado(EstadoSincronizacion.SIN_SESION)
            }

            fun sesionVigente() = sessionManager.esTokenActual(token)
            if (!sesionVigente()) {
                return@withContext resultado(EstadoSincronizacion.SESION_INVALIDA)
            }

            val perfil = authRepository.obtenerPerfil(token)
            val propietario = perfil.get("id")?.takeIf {
                it.isJsonPrimitive && it.asJsonPrimitive.isString
            }?.asString

            if (!sesionVigente()) {
                return@withContext resultado(EstadoSincronizacion.SESION_INVALIDA)
            }
            if (propietario != usuarioId) {
                return@withContext resultado(EstadoSincronizacion.USUARIO_DIFERENTE)
            }

            val respuesta = eventoApi.obtenerEventos(
                authorization = "Bearer $token",
                estado = estadoEvento,
                limite = limite,
                offset = offset
            )

            if (respuesta.code() != 200) {
                respuesta.errorBody()?.close()
                return@withContext resultado(
                    clasificarCodigo(respuesta.code()),
                    "Descarga: HTTP ${respuesta.code()}."
                )
            }
            if (!sesionVigente()) {
                return@withContext resultado(EstadoSincronizacion.SESION_INVALIDA)
            }

            val pagina = requireNotNull(respuesta.body())
            val eventos = requireNotNull(pagina.eventos)
            val total = requireNotNull(pagina.total)
            require(total >= 0 && pagina.limite == limite && pagina.offset == offset)
            require(eventos.size <= limite)
            // COUNT y SELECT son consultas separadas en el servidor.
            // Una página corta incompatible con COUNT se vuelve a intentar.
            if (eventos.size < limite && offset + eventos.size < total) {
                return@withContext resultado(
                    EstadoSincronizacion.REINTENTAR,
                    "El historial remoto cambió durante la consulta."
                )
            }

            val repository = EventoRepository(eventoDao, usuarioId)
            for (remoto in eventos) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                if (!sesionVigente()) {
                    return@withContext resultado(EstadoSincronizacion.SESION_INVALIDA)
                }
                val entidad = try {
                    requireNotNull(remoto).toEventoEntity(usuarioId).also {
                        require(it.estado == estadoEvento)
                    }
                } catch (_: IllegalArgumentException) {
                    invalidos++
                    continue
                }

                if (!sesionVigente()) {
                    return@withContext resultado(EstadoSincronizacion.SESION_INVALIDA)
                }
                when (repository.incorporarEventoRemoto(entidad)) {
                    ResultadoIncorporacionRemota.INSERTADO -> descargados++
                    ResultadoIncorporacionRemota.CONFIRMADO -> confirmados++
                    ResultadoIncorporacionRemota.YA_EXISTENTE -> existentes++
                    ResultadoIncorporacionRemota.CONFLICTO -> conflictos++
                    ResultadoIncorporacionRemota.INVALIDO -> invalidos++
                }
            }
            if (!sesionVigente()) {
                return@withContext resultado(EstadoSincronizacion.SESION_INVALIDA)
            }

            val siguiente = offset + eventos.size
            // Una página llena requiere otra consulta, incluso si COUNT
            // indica que terminó: pueden haberse añadido registros.
            val hayMas = eventos.size == limite
            if (hayMas && siguiente > 1_000_000) {
                return@withContext resultado(
                    EstadoSincronizacion.ERROR_PERMANENTE,
                    "Se alcanzó el límite de paginación de la API."
                )
            }
            resultado(
                if (hayMas) EstadoSincronizacion.MAS_EVENTOS_PENDIENTES
                else EstadoSincronizacion.COMPLETADA,
                "Página procesada. Conflictos: $conflictos; inválidos: $invalidos.",
                siguiente
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: AuthException) {
            resultado(clasificarCodigo(e.statusCode), e.message)
        } catch (e: IOException) {
            resultado(EstadoSincronizacion.REINTENTAR, "No se pudo descargar el historial.")
        } catch (e: IllegalArgumentException) {
            resultado(EstadoSincronizacion.ERROR_PERMANENTE, "Página o parámetros inválidos.")
        } catch (e: Exception) {
            resultado(EstadoSincronizacion.ERROR_PERMANENTE, "Error interno durante la descarga.")
        }
    }

    private fun clasificarCodigo(codigo: Int?): EstadoSincronizacion = when (codigo) {
        401, 403 -> EstadoSincronizacion.SESION_INVALIDA
        408, 429, in 500..599 -> EstadoSincronizacion.REINTENTAR
        else -> EstadoSincronizacion.ERROR_PERMANENTE
    }

    // Resultado común cuando cambia la sesión.
    private fun resultadoSesionModificada(
        sincronizados: Int
    ): ResultadoSincronizacion {

        return ResultadoSincronizacion(
            estado = EstadoSincronizacion.SESION_INVALIDA,
            sincronizados = sincronizados,
            mensaje = "La sesión cambió durante la sincronización."
        )
    }

    // Comparar la respuesta remota con el evento enviado.
    private fun confirmarEvento(
        remoto: EventoRemoto,
        solicitud: EventoRequest,
        usuarioId: String
    ): Boolean {

        return try {

            remoto.id == solicitud.id &&
                    remoto.usuarioId == usuarioId &&
                    Instant.parse(requireNotNull(remoto.fechaInicio)) ==
                    Instant.parse(solicitud.fechaInicio) &&
                    remoto.fechaFin?.let {
                        Instant.parse(it)
                    } == Instant.parse(solicitud.fechaFin) &&
                    remoto.duracionMs == solicitud.duracionMs &&
                    remoto.earMinimo == solicitud.earMinimo &&
                    remoto.umbralEar == solicitud.umbralEar &&
                    remoto.alarmaActivada == solicitud.alarmaActivada &&
                    remoto.estado == solicitud.estado &&
                    remoto.motivoFinalizacion == solicitud.motivoFinalizacion

        } catch (_: Exception) {

            false
        }
    }
}
