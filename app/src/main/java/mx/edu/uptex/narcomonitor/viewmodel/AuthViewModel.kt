package mx.edu.uptex.narcomonitor.viewmodel

import android.app.Application
import android.util.Log
import android.util.Patterns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import mx.edu.uptex.narcomonitor.data.repository.AuthException
import mx.edu.uptex.narcomonitor.data.repository.AuthRepository
import mx.edu.uptex.narcomonitor.data.session.SessionManager
import mx.edu.uptex.narcomonitor.data.session.SesionGuardada
import mx.edu.uptex.narcomonitor.worker.EventoSyncScheduler
import java.io.IOException
import java.util.UUID

data class AuthUiState(
    val verificandoSesion: Boolean = true,
    val cargando: Boolean = false,
    val autenticado: Boolean = false,
    val usuario: JsonObject? = null,
    val error: String? = null,
    val mensaje: String? = null,
    val modoOffline: Boolean = false,
    val revalidandoSesion: Boolean = false,
    val cierreSesionRequerido: Boolean = false,
    val motivoCierre: String? = null
)

class AuthViewModel(
    application: Application
) : AndroidViewModel(application) {

    companion object {

        private const val VIGENCIA_OFFLINE_MS =
            7L * 24L * 60L * 60L * 1000L
    }

    private val repository = AuthRepository()

    private val sessionManager =
        SessionManager(application)

    private val _uiState =
        MutableStateFlow(AuthUiState())

    val uiState = _uiState.asStateFlow()

    init {
        verificarSesion()
    }

    private var jobRevalidacion: Job? = null

    fun iniciarRevalidacion() {
        if (jobRevalidacion?.isActive == true) return
        jobRevalidacion = viewModelScope.launch {
            while (isActive) {
                revalidarSesionActual()
                delay(30_000L)
            }
        }
    }

    fun detenerRevalidacion() {
        jobRevalidacion?.cancel()
        jobRevalidacion = null
    }

    private fun solicitarCierre(motivo: String) {
        _uiState.update { it.copy(cierreSesionRequerido = true,
            motivoCierre = motivo, error = motivo) }
    }

    private suspend fun revalidarSesionActual() {
        val estado = _uiState.value
        if (!estado.autenticado || estado.cargando || estado.cierreSesionRequerido) return
        _uiState.update { it.copy(revalidandoSesion = true) }
        try {
            val sesion = withContext(Dispatchers.IO) { sessionManager.obtenerSesionGuardada() }
            if (sesion == null) {
                solicitarCierre("No se encontró la sesión local.")
                return
            }
            val usuarioId = obtenerUsuarioId(estado.usuario ?: error("Sin usuario"))
            val perfil = try {
                repository.obtenerPerfil(sesion.token)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!esErrorTemporal(e)) {
                    solicitarCierre(obtenerMensajeError(e))
                    return
                }
                val local = sesion.usuario
                val fecha = sesion.fechaVerificacion
                val ahora = System.currentTimeMillis()
                val vigente = local != null && fecha != null && fecha > 0 &&
                        fecha <= ahora && ahora - fecha < VIGENCIA_OFFLINE_MS &&
                        obtenerUsuarioId(local) == usuarioId &&
                        local.get("activo")?.let { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean && it.asBoolean } == true &&
                        withContext(Dispatchers.IO) { sessionManager.esTokenActual(sesion.token) }
                if (!vigente) solicitarCierre("La sesión local ya no es vigente.")
                else _uiState.update { it.copy(modoOffline = true) }
                return
            }
            check(obtenerUsuarioId(perfil) == usuarioId)
            val actualizado = withContext(Dispatchers.IO) {
                sessionManager.actualizarPerfilSiCoincide(sesion.token, perfil)
            }
            check(actualizado)
            if (_uiState.value.cargando || _uiState.value.cierreSesionRequerido) return
            val reconexion = _uiState.value.modoOffline
            _uiState.update { it.copy(usuario = perfil, modoOffline = false, mensaje = null) }
            if (reconexion) activarSincronizacion(usuarioId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            solicitarCierre("No se pudo verificar la sesión de forma segura.")
        } finally {
            _uiState.update { it.copy(revalidandoSesion = false) }
        }
    }

    // Verificar una sesión previamente almacenada.
    fun verificarSesion() {

        val estado = _uiState.value

        if (estado.cargando || estado.autenticado) return

        _uiState.update {
            it.copy(
                verificandoSesion = true,
                cargando = true,
                error = null,
                mensaje = null
            )
        }

        viewModelScope.launch {

            var sesionGuardada: SesionGuardada? = null

            try {

                sesionGuardada =
                    withContext(Dispatchers.IO) {

                        sessionManager.obtenerSesionGuardada()
                    }

                val sesion = sesionGuardada

                if (sesion == null) {

                    _uiState.value = AuthUiState(
                        verificandoSesion = false
                    )

                    return@launch
                }

                val usuario =
                    repository.obtenerPerfil(sesion.token)

                val usuarioId =
                    obtenerUsuarioId(usuario)

                val actualizado =
                    withContext(Dispatchers.IO) {

                        sessionManager
                            .actualizarPerfilSiCoincide(
                                tokenEsperado = sesion.token,
                                usuario = usuario
                            )
                    }

                check(actualizado) {
                    "La sesión cambió durante la verificación."
                }

                _uiState.update {
                    it.copy(
                        autenticado = true,
                        usuario = usuario,
                        modoOffline = false,
                        error = null
                    )
                }

                activarSincronizacion(usuarioId)

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                val sesion = sesionGuardada

                // Una respuesta explícita de rechazo
                // del servidor no permite acceso offline.
                if (
                    e is AuthException &&
                    e.statusCode in listOf(401, 403)
                ) {

                    try {

                        if (sesion != null) {

                            withContext(Dispatchers.IO) {

                                sessionManager
                                    .cerrarSesionSiCoincide(
                                        sesion.token
                                    )
                            }

                            sesion.usuario?.let { usuario ->

                                cancelarSincronizacion(
                                    obtenerUsuarioId(usuario)
                                )
                            }
                        }

                    } catch (cancel: CancellationException) {

                        throw cancel

                    } catch (_: Exception) {

                        mostrarError(
                            "No se pudo eliminar la sesión guardada."
                        )

                        return@launch
                    }

                    _uiState.update {
                        it.copy(
                            autenticado = false,
                            usuario = null,
                            modoOffline = false,
                            error = obtenerMensajeError(e)
                        )
                    }

                    return@launch
                }

                // Recuperar el perfil local solamente
                // ante problemas temporales de conexión
                // o indisponibilidad del servidor.
                if (
                    sesion != null &&
                    esErrorTemporal(e)
                ) {

                    val recuperada =
                        recuperarSesionOffline(sesion)

                    if (recuperada) {
                        return@launch
                    }

                    mostrarError(
                        "No existe una sesión local vigente. " +
                                "Conéctate al servidor para continuar."
                    )

                    return@launch
                }

                _uiState.update {
                    it.copy(
                        autenticado = false,
                        usuario = null,
                        modoOffline = false,
                        error = obtenerMensajeError(e)
                    )
                }

            } finally {

                _uiState.update {
                    it.copy(
                        verificandoSesion = false,
                        cargando = false
                    )
                }
            }
        }
    }

    // Recuperar una identidad previamente verificada.
    private suspend fun recuperarSesionOffline(
        sesion: SesionGuardada
    ): Boolean {

        val usuario =
            sesion.usuario ?: return false

        val fechaVerificacion =
            sesion.fechaVerificacion ?: return false

        val ahora =
            System.currentTimeMillis()

        // Rechazar fechas inválidas o futuras.
        if (
            fechaVerificacion <= 0L ||
            fechaVerificacion > ahora
        ) {
            return false
        }

        val antiguedad =
            ahora - fechaVerificacion

        if (antiguedad >= VIGENCIA_OFFLINE_MS) {

            return false
        }

        val usuarioId = runCatching {

            obtenerUsuarioId(usuario)

        }.getOrNull() ?: return false

        val activo = usuario.get("activo")

        if (
            activo == null ||
            !activo.isJsonPrimitive ||
            !activo.asJsonPrimitive.isBoolean ||
            !activo.asBoolean
        ) {
            return false
        }

        val tokenActual =
            withContext(Dispatchers.IO) {

                sessionManager.esTokenActual(
                    sesion.token
                )
            }

        if (!tokenActual) return false

        _uiState.update {
            it.copy(
                autenticado = true,
                usuario = usuario,
                modoOffline = true,
                error = null,
                mensaje =
                    "Modo sin conexión. " +
                            "Los eventos se guardarán en este dispositivo."
            )
        }

        activarSincronizacion(usuarioId)

        return true
    }

    // Determinar si el problema es temporal.
    private fun esErrorTemporal(
        e: Exception
    ): Boolean {

        return when (e) {

            is IOException -> true

            is AuthException ->

                e.statusCode == 408 ||
                        e.statusCode == 429 ||
                        e.statusCode?.let {
                            it in 500..599
                        } == true

            else -> false
        }
    }

    // Iniciar sesión con correo y contraseña.
    fun iniciarSesion(
        correo: String,
        password: String
    ) {

        val estado = _uiState.value

        if (estado.cargando || estado.autenticado) return

        if (!correoValido(correo)) {

            mostrarError("Ingresa un correo válido.")

            return
        }

        if (password.isEmpty()) {

            mostrarError("Ingresa tu contraseña.")

            return
        }

        _uiState.update {
            it.copy(
                cargando = true,
                error = null,
                mensaje = null
            )
        }

        viewModelScope.launch {

            try {

                val sesion = repository.login(
                    correo = correo,
                    password = password
                )

                val usuarioId =
                    obtenerUsuarioId(sesion.usuario)

                // Guardar conjuntamente el token
                // y el perfil verificado por la API.
                withContext(Dispatchers.IO) {

                    sessionManager.guardarSesion(
                        token = sesion.token,
                        usuario = sesion.usuario
                    )
                }

                _uiState.update {
                    it.copy(
                        autenticado = true,
                        usuario = sesion.usuario,
                        modoOffline = false,
                        mensaje =
                            "Sesión iniciada correctamente."
                    )
                }

                activarSincronizacion(usuarioId)

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                mostrarError(obtenerMensajeError(e))

            } finally {

                _uiState.update {
                    it.copy(cargando = false)
                }
            }
        }
    }

    // Registrar una cuenta nueva.
    fun registrarUsuario(
        nombre: String,
        correo: String,
        password: String,
        confirmacion: String
    ) {

        val estado = _uiState.value

        if (estado.cargando || estado.autenticado) return

        when {

            nombre.isBlank() -> {

                mostrarError("Ingresa tu nombre.")

                return
            }

            !correoValido(correo) -> {

                mostrarError("Ingresa un correo válido.")

                return
            }

            password.length < 12 -> {

                mostrarError(
                    "Utiliza al menos 12 caracteres."
                )

                return
            }

            password.toByteArray(Charsets.UTF_8).size > 72 -> {

                mostrarError(
                    "La contraseña no debe superar 72 bytes."
                )

                return
            }

            password != confirmacion -> {

                mostrarError(
                    "Las contraseñas no coinciden."
                )

                return
            }
        }

        _uiState.update {
            it.copy(
                cargando = true,
                error = null,
                mensaje = null
            )
        }

        viewModelScope.launch {

            try {

                repository.register(
                    nombre = nombre,
                    correo = correo,
                    password = password
                )

                _uiState.update {
                    it.copy(
                        mensaje =
                            "Cuenta creada. Ahora inicia sesión."
                    )
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                mostrarError(obtenerMensajeError(e))

            } finally {

                _uiState.update {
                    it.copy(cargando = false)
                }
            }
        }
    }

    // Cerrar primero el acceso local y después intentar revocar el JWT.
    fun cerrarSesion() {
        val estado = _uiState.value
        if (estado.cargando || !estado.autenticado) return

        detenerRevalidacion()
        val usuarioId = estado.usuario?.let { usuario ->
            runCatching { obtenerUsuarioId(usuario) }.getOrNull()
        }
        _uiState.update {
            it.copy(cargando = true, error = null, mensaje = null)
        }

        viewModelScope.launch {
            try {
                val token = withContext(Dispatchers.IO) {
                    // Incluso si el cifrado no se puede leer, intentar borrar la sesión.
                    val anterior = try {
                        sessionManager.obtenerToken()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                    sessionManager.cerrarSesion()
                    anterior
                }

                if (usuarioId != null) cancelarSincronizacion(usuarioId)

                _uiState.value = AuthUiState(
                    verificandoSesion = false,
                    mensaje = estado.motivoCierre ?: "Sesión cerrada localmente."
                )

                // No bloquear la interfaz ni persistir el token para reintentos.
                val confirmado = if (token == null) false else {
                    try {
                        withTimeoutOrNull(5_000L) {
                            repository.revocarSesion(token)
                            true
                        } ?: false
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        false
                    }
                }
                // No sobrescribir una sesión nueva ni una operación de login.
                _uiState.update { actual ->
                    if (actual.autenticado || actual.cargando || actual.mensaje !=
                        (estado.motivoCierre ?: "Sesión cerrada localmente.")) actual
                    else actual.copy(mensaje = estado.motivoCierre ?: if (confirmado)
                        "Sesión cerrada correctamente." else
                        "Sesión cerrada localmente. No se confirmó la revocación remota.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(cargando = false,
                    error = "No se pudo cerrar la sesión. Intenta nuevamente.") }
            }
        }
    }

    // Activar sincronización inmediata y periódica.
    private suspend fun activarSincronizacion(
        usuarioId: String
    ) {

        try {

            withContext(Dispatchers.IO) {

                val application =
                    getApplication<Application>()

                EventoSyncScheduler
                    .programarSincronizacionPeriodica(
                        context = application,
                        usuarioId = usuarioId
                    )
                    .result
                    .get()

                EventoSyncScheduler
                    .sincronizarAhora(
                        context = application,
                        usuarioId = usuarioId
                    )
                    .result
                    .get()
            }

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            Log.e(
                "NarcoMonitorSync",
                "No se pudo programar la sincronización."
            )

            _uiState.update {
                it.copy(
                    error =
                        "No se pudo activar la sincronización automática."
                )
            }
        }
    }

    // Cancelar las tareas del propietario de la sesión.
    private suspend fun cancelarSincronizacion(
        usuarioId: String
    ) {

        try {

            withContext(Dispatchers.IO) {

                EventoSyncScheduler
                    .cancelarSincronizacion(
                        context = getApplication<Application>(),
                        usuarioId = usuarioId
                    )
                    .result
                    .get()
            }

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            Log.e(
                "NarcoMonitorSync",
                "No se pudo cancelar la sincronización."
            )
        }
    }

    // Extraer y validar el UUID del propietario.
    private fun obtenerUsuarioId(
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

        return usuarioId
    }

    private fun correoValido(
        correo: String
    ): Boolean {

        return Patterns.EMAIL_ADDRESS
            .matcher(correo.trim())
            .matches()
    }

    private fun obtenerMensajeError(
        e: Exception
    ): String {

        return when (e) {

            is AuthException ->

                e.message ?: "Error de autenticación."

            is IOException ->

                "No se pudo conectar con el servidor. " +
                        "Revisa tu conexión."

            else ->

                "Ocurrió un error inesperado. " +
                        "Intenta nuevamente."
        }
    }

    private fun mostrarError(
        error: String
    ) {

        _uiState.update {
            it.copy(
                error = error,
                mensaje = null
            )
        }
    }

    fun limpiarMensajes() {

        _uiState.update {
            it.copy(
                error = null,
                mensaje = null
            )
        }
    }
}
