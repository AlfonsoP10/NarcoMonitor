package mx.edu.uptex.narcomonitor.worker

import android.content.Context
import android.os.SystemClock
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import mx.edu.uptex.narcomonitor.data.local.EventoDescargaStore
import mx.edu.uptex.narcomonitor.data.local.ProgresoDescarga
import mx.edu.uptex.narcomonitor.data.repository.EstadoSincronizacion
import mx.edu.uptex.narcomonitor.data.repository.EventoSyncRepository
import java.util.UUID

class EventoSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {

        const val KEY_USUARIO_ID = "usuario_id"

        const val KEY_ESTADO = "estado"

        const val KEY_SINCRONIZADOS = "sincronizados"

        const val KEY_MENSAJE = "mensaje"

        const val KEY_FASE = "fase"

        const val KEY_DESCARGADOS = "descargados"

        const val KEY_CONFIRMADOS = "confirmados"

        const val KEY_EXISTENTES = "existentes"

        const val KEY_CONFLICTOS = "conflictos"

        const val KEY_INVALIDOS = "invalidos"

        const val ESTADO_EN_EJECUCION = "EN_EJECUCION"

        const val FASE_ENVIO = "ENVIO"

        const val FASE_DESCARGA = "DESCARGA"

        const val FASE_FINALIZADA = "FINALIZADA"

        private const val LIMITE_POR_LOTE = 50

        private const val MAX_LOTES_POR_EJECUCION = 3

        private const val LIMITE_POR_PAGINA = 100

        private const val MAX_PAGINAS_POR_EJECUCION = 3

        private const val MAX_REINTENTOS = 5

        private const val PRESUPUESTO_ENVIO_MS = 120_000L

        private const val PRESUPUESTO_TOTAL_MS = 420_000L

        // Exclusión mutua entre los trabajadores
        // de sincronización del proceso.
        private val mutexSincronizacion = Mutex()
    }

    // Contadores independientes de envío y descarga.
    private data class Contadores(

        var sincronizados: Int = 0,

        var descargados: Int = 0,

        var confirmados: Int = 0,

        var existentes: Int = 0,

        var conflictos: Int = 0,

        var invalidos: Int = 0
    )

    override suspend fun doWork(): Result {

        val usuarioId = inputData
            .getString(KEY_USUARIO_ID)

        if (
            usuarioId.isNullOrBlank() ||
            !esUsuarioValido(usuarioId)
        ) {

            return Result.failure(
                workDataOf(
                    KEY_ESTADO to "USUARIO_INVALIDO",
                    KEY_MENSAJE to
                            "Identificador de usuario inválido."
                )
            )
        }

        return mutexSincronizacion.withLock {

            withContext(Dispatchers.IO) {

                ejecutarSincronizacion(usuarioId)
            }
        }
    }

    private suspend fun ejecutarSincronizacion(
        usuarioId: String
    ): Result {

        val contadores = Contadores()

        val inicio = SystemClock.elapsedRealtime()

        var fase = FASE_ENVIO

        var envioPendiente = true

        var descargaPendiente = true

        var errorEnvio: String? = null

        return try {

            val repository = EventoSyncRepository(
                context = applicationContext
            )

            val descargaStore = EventoDescargaStore(
                context = applicationContext
            )

            publicarProgreso(
                estado = ESTADO_EN_EJECUCION,
                fase = fase,
                contadores = contadores,
                mensaje = "Enviando eventos pendientes..."
            )

            // ======================================
            // FASE 1: ENVÍO DE EVENTOS LOCALES
            // ======================================

            for (lote in 0 until MAX_LOTES_POR_EJECUCION) {

                comprobarCancelacion()

                if (
                    SystemClock.elapsedRealtime() - inicio >=
                    PRESUPUESTO_ENVIO_MS
                ) {

                    break
                }

                val resultado =
                    repository.sincronizarEventos(
                        usuarioId = usuarioId,
                        limite = LIMITE_POR_LOTE
                    )

                contadores.sincronizados +=
                    resultado.sincronizados

                publicarProgreso(
                    estado = resultado.estado.name,
                    fase = fase,
                    contadores = contadores,
                    mensaje = resultado.mensaje ?: ""
                )

                when (resultado.estado) {

                    EstadoSincronizacion.COMPLETADA,

                    EstadoSincronizacion.SIN_EVENTOS -> {

                        envioPendiente = false

                        // Continuar con la descarga.
                        break
                    }

                    EstadoSincronizacion.MAS_EVENTOS_PENDIENTES -> {

                        envioPendiente = true
                    }

                    EstadoSincronizacion.SIN_SESION,

                    EstadoSincronizacion.SESION_INVALIDA,

                    EstadoSincronizacion.USUARIO_DIFERENTE -> {

                        return Result.success(
                            crearDatos(
                                estado = resultado.estado.name,
                                fase = fase,
                                contadores = contadores,
                                mensaje = resultado.mensaje ?: ""
                            )
                        )
                    }

                    EstadoSincronizacion.REINTENTAR -> {

                        return resolverReintento(
                            fase = fase,
                            contadores = contadores,
                            mensaje = resultado.mensaje ?: ""
                        )
                    }

                    EstadoSincronizacion.ERROR_PERMANENTE -> {

                        // Conservar el error de envío,
                        // pero permitir intentar la descarga.
                        errorEnvio = resultado.mensaje
                            ?: "Error permanente durante el envío."

                        break
                    }
                }
            }

            // ======================================
            // FASE 2: DESCARGA DEL HISTORIAL
            // ======================================

            fase = FASE_DESCARGA

            comprobarCancelacion()

            publicarProgreso(
                estado = ESTADO_EN_EJECUCION,
                fase = fase,
                contadores = contadores,
                mensaje = "Descargando historial remoto..."
            )

            var progreso = descargaStore.obtenerProgreso(
                usuarioId
            )

            for (pagina in 0 until MAX_PAGINAS_POR_EJECUCION) {

                comprobarCancelacion()

                if (
                    SystemClock.elapsedRealtime() - inicio >=
                    PRESUPUESTO_TOTAL_MS
                ) {

                    break
                }

                val resultado = repository.descargarEventos(

                    usuarioId = usuarioId,

                    estadoEvento = progreso.estado,

                    offset = progreso.offset,

                    limite = LIMITE_POR_PAGINA
                )

                contadores.descargados +=
                    resultado.descargados

                contadores.confirmados +=
                    resultado.confirmados

                contadores.existentes +=
                    resultado.existentes

                contadores.conflictos +=
                    resultado.conflictos

                contadores.invalidos +=
                    resultado.invalidos

                publicarProgreso(
                    estado = resultado.estado.name,
                    fase = fase,
                    contadores = contadores,
                    mensaje = resultado.mensaje ?: ""
                )

                comprobarCancelacion()

                when (resultado.estado) {

                    EstadoSincronizacion.MAS_EVENTOS_PENDIENTES -> {

                        check(
                            resultado.siguienteOffset >
                                    progreso.offset
                        ) {
                            "La descarga no avanzó."
                        }

                        progreso = ProgresoDescarga(

                            estado = progreso.estado,

                            offset = resultado.siguienteOffset
                        )

                        descargaStore.guardarProgreso(
                            usuarioId = usuarioId,
                            progreso = progreso
                        )
                    }

                    EstadoSincronizacion.COMPLETADA,

                    EstadoSincronizacion.SIN_EVENTOS -> {

                        if (progreso.estado == "FINALIZADO") {

                            // Comenzar la descarga de
                            // los eventos interrumpidos.
                            progreso = ProgresoDescarga(

                                estado = "INTERRUMPIDO",

                                offset = 0
                            )

                            descargaStore.guardarProgreso(
                                usuarioId = usuarioId,
                                progreso = progreso
                            )

                        } else {

                            // Ambos estados fueron recorridos.
                            // El próximo ciclo comenzará de cero.
                            descargaStore.reiniciarProgreso(
                                usuarioId
                            )

                            descargaPendiente = false

                            break
                        }
                    }

                    EstadoSincronizacion.SIN_SESION,

                    EstadoSincronizacion.SESION_INVALIDA,

                    EstadoSincronizacion.USUARIO_DIFERENTE -> {

                        return Result.success(
                            crearDatos(
                                estado = resultado.estado.name,
                                fase = fase,
                                contadores = contadores,
                                mensaje = resultado.mensaje ?: ""
                            )
                        )
                    }

                    EstadoSincronizacion.REINTENTAR -> {

                        // No avanzar el offset de una
                        // página incompleta.
                        return resolverReintento(
                            fase = fase,
                            contadores = contadores,
                            mensaje = resultado.mensaje ?: ""
                        )
                    }

                    EstadoSincronizacion.ERROR_PERMANENTE -> {

                        return Result.failure(
                            crearDatos(
                                estado = resultado.estado.name,
                                fase = fase,
                                contadores = contadores,
                                mensaje = resultado.mensaje ?: ""
                            )
                        )
                    }
                }
            }

            // ======================================
            // FASE 3: RESULTADO FINAL
            // ======================================

            fase = FASE_FINALIZADA

            val resumen =
                "Enviados: ${contadores.sincronizados}; " +
                        "descargados: ${contadores.descargados}; " +
                        "confirmados: ${contadores.confirmados}; " +
                        "existentes: ${contadores.existentes}; " +
                        "conflictos: ${contadores.conflictos}; " +
                        "inválidos: ${contadores.invalidos}."

            val estadoFinal = when {

                errorEnvio != null ->

                    EstadoSincronizacion.ERROR_PERMANENTE.name

                contadores.conflictos > 0 ||
                        contadores.invalidos > 0 ->

                    "COMPLETADA_CON_INCIDENCIAS"

                envioPendiente || descargaPendiente ->

                    EstadoSincronizacion
                        .MAS_EVENTOS_PENDIENTES.name

                else ->

                    EstadoSincronizacion.COMPLETADA.name
            }

            val mensajeFinal = buildString {

                append(resumen)

                if (envioPendiente) {

                    append(" Quedan envíos pendientes.")
                }

                if (descargaPendiente) {

                    append(" La descarga continuará.")
                }

                if (errorEnvio != null) {

                    append(" Error de envío: ")
                    append(errorEnvio)
                }
            }

            publicarProgreso(
                estado = estadoFinal,
                fase = fase,
                contadores = contadores,
                mensaje = mensajeFinal
            )

            android.util.Log.i(
                "NarcoMonitorSync",
                "Finalizó el ciclo de sincronización."
            )

            val datosSalida = crearDatos(
                estado = estadoFinal,
                fase = fase,
                contadores = contadores,
                mensaje = mensajeFinal
            )

            if (errorEnvio != null) {

                Result.failure(datosSalida)

            } else {

                Result.success(datosSalida)
            }

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            android.util.Log.w(
                "NarcoMonitorSync",
                "Error interno de sincronización."
            )

            Result.failure(
                crearDatos(
                    estado = "ERROR_INTERNO",
                    fase = fase,
                    contadores = contadores,
                    mensaje = "Error interno de sincronización."
                )
            )
        }
    }

    // Gestionar errores temporales.
    private fun resolverReintento(
        fase: String,
        contadores: Contadores,
        mensaje: String
    ): Result {

        return if (runAttemptCount < MAX_REINTENTOS) {

            Result.retry()

        } else {

            Result.failure(
                crearDatos(
                    estado = EstadoSincronizacion.REINTENTAR.name,
                    fase = fase,
                    contadores = contadores,
                    mensaje = "Límite de reintentos alcanzado. $mensaje"
                )
            )
        }
    }

    // Crear datos de progreso o resultado final.
    private fun crearDatos(
        estado: String,
        fase: String,
        contadores: Contadores,
        mensaje: String
    ) = workDataOf(

        KEY_ESTADO to estado,

        KEY_FASE to fase,

        KEY_SINCRONIZADOS to contadores.sincronizados,

        KEY_DESCARGADOS to contadores.descargados,

        KEY_CONFIRMADOS to contadores.confirmados,

        KEY_EXISTENTES to contadores.existentes,

        KEY_CONFLICTOS to contadores.conflictos,

        KEY_INVALIDOS to contadores.invalidos,

        KEY_MENSAJE to mensaje
    )

    // Publicar información temporal de la ejecución.
    private suspend fun publicarProgreso(
        estado: String,
        fase: String,
        contadores: Contadores,
        mensaje: String
    ) {

        try {

            setProgress(
                crearDatos(
                    estado = estado,
                    fase = fase,
                    contadores = contadores,
                    mensaje = mensaje
                )
            )

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            android.util.Log.w(
                "NarcoMonitorSync",
                "No se pudo publicar el progreso."
            )
        }
    }

    private fun comprobarCancelacion() {

        if (isStopped) {

            throw CancellationException(
                "Sincronización cancelada."
            )
        }
    }

    private fun esUsuarioValido(
        usuarioId: String
    ): Boolean {

        return runCatching {

            UUID.fromString(usuarioId).toString() ==
                    usuarioId

        }.getOrDefault(false)
    }
}
