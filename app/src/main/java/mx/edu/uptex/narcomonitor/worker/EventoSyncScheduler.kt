
package mx.edu.uptex.narcomonitor.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.Operation
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import java.util.concurrent.TimeUnit

object EventoSyncScheduler {

    private const val PREFIJO_INMEDIATO =
        "narcomonitor_sync_inmediato_"

    private const val PREFIJO_PERIODICO =
        "narcomonitor_sync_periodico_"

    private const val PREFIJO_ETIQUETA =
        "narcomonitor_sync_usuario_"

    private const val INTERVALO_MINUTOS = 15L

    private const val RETARDO_REINTENTO_SEGUNDOS = 30L

    // Restricciones necesarias para sincronizar.
    private fun obtenerRestricciones(): Constraints {

        return Constraints.Builder()

            .setRequiredNetworkType(
                NetworkType.CONNECTED
            )

            .build()
    }

    // Observar los trabajos de sincronización
    // correspondientes al usuario autenticado.
    fun observarTrabajosSincronizacion(
        context: Context,
        usuarioId: String
    ): Flow<List<WorkInfo>> {

        validarUsuario(usuarioId)

        return WorkManager
            .getInstance(context.applicationContext)
            .getWorkInfosByTagFlow(
                PREFIJO_ETIQUETA + usuarioId
            )
    }

    // Programar una sincronización inmediata.
    fun sincronizarAhora(
        context: Context,
        usuarioId: String
    ): Operation {

        validarUsuario(usuarioId)

        val solicitud =
            OneTimeWorkRequestBuilder<EventoSyncWorker>()

                .setConstraints(
                    obtenerRestricciones()
                )

                .setInputData(
                    workDataOf(
                        EventoSyncWorker.KEY_USUARIO_ID
                                to usuarioId
                    )
                )

                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    RETARDO_REINTENTO_SEGUNDOS,
                    TimeUnit.SECONDS
                )

                .addTag(
                    PREFIJO_ETIQUETA + usuarioId
                )

                .build()

        return WorkManager
            .getInstance(context.applicationContext)

            .enqueueUniqueWork(

                PREFIJO_INMEDIATO + usuarioId,

                ExistingWorkPolicy.KEEP,

                solicitud
            )
    }

    // Programar sincronización periódica.
    fun programarSincronizacionPeriodica(
        context: Context,
        usuarioId: String
    ): Operation {

        validarUsuario(usuarioId)

        val solicitud =
            PeriodicWorkRequestBuilder<EventoSyncWorker>(
                INTERVALO_MINUTOS,
                TimeUnit.MINUTES
            )

                .setConstraints(
                    obtenerRestricciones()
                )

                .setInputData(
                    workDataOf(
                        EventoSyncWorker.KEY_USUARIO_ID
                                to usuarioId
                    )
                )

                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    RETARDO_REINTENTO_SEGUNDOS,
                    TimeUnit.SECONDS
                )

                .addTag(
                    PREFIJO_ETIQUETA + usuarioId
                )

                .build()

        return WorkManager
            .getInstance(context.applicationContext)

            .enqueueUniquePeriodicWork(

                PREFIJO_PERIODICO + usuarioId,

                ExistingPeriodicWorkPolicy.KEEP,

                solicitud
            )
    }

    // Cancelar todas las sincronizaciones
    // correspondientes a un usuario.
    fun cancelarSincronizacion(
        context: Context,
        usuarioId: String
    ): Operation {

        validarUsuario(usuarioId)

        return WorkManager
            .getInstance(context.applicationContext)

            .cancelAllWorkByTag(
                PREFIJO_ETIQUETA + usuarioId
            )
    }

    // Validar el identificador del propietario.
    private fun validarUsuario(
        usuarioId: String
    ) {

        require(
            UUID.fromString(usuarioId).toString() ==
                    usuarioId
        ) {
            "Identificador de usuario inválido."
        }
    }
}
