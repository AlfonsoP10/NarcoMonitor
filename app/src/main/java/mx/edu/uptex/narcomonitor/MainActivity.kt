package mx.edu.uptex.narcomonitor

import mx.edu.uptex.narcomonitor.ui.theme.*

import android.os.Bundle
import androidx.compose.ui.platform.LocalContext
import androidx.work.WorkInfo
import mx.edu.uptex.narcomonitor.worker.EventoSyncScheduler
import mx.edu.uptex.narcomonitor.worker.EventoSyncWorker
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import mx.edu.uptex.narcomonitor.ui.LoginScreen
import mx.edu.uptex.narcomonitor.ui.NarcoMonitorScreen
import mx.edu.uptex.narcomonitor.viewmodel.AuthViewModel
import mx.edu.uptex.narcomonitor.viewmodel.SesionMonitorViewModel
import java.util.UUID

class MainActivity : ComponentActivity() {

    private val authViewModel:
            AuthViewModel by viewModels()

    private val sesionMonitorViewModel:
            SesionMonitorViewModel by viewModels()

    override fun onCreate(
        savedInstanceState: Bundle?
    ) {

        super.onCreate(savedInstanceState)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                try {
                    authViewModel.uiState.map { it.autenticado }
                        .distinctUntilChanged().collect { autenticado ->
                            if (autenticado) authViewModel.iniciarRevalidacion()
                            else authViewModel.detenerRevalidacion()
                        }
                } finally {
                    authViewModel.detenerRevalidacion()
                }
            }
        }

        setContent {

            PersistentNarcoTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = FondoNarco) {

                NarcoMonitorApp(
                    authViewModel = authViewModel,

                    sesionMonitorViewModel =
                        sesionMonitorViewModel
                )
                }
            }
        }
    }

    override fun onStop() {

        // Detener el monitoreo cuando la Activity
        // deja de estar visible.
        sesionMonitorViewModel.detenerMonitoreo()

        super.onStop()
    }
}

@Composable
private fun NarcoMonitorApp(

    authViewModel: AuthViewModel,

    sesionMonitorViewModel: SesionMonitorViewModel

) {

    val estado by
    authViewModel.uiState.collectAsState()

    val estadoMonitor by
    sesionMonitorViewModel.uiState.collectAsState()

    if (
        !estado.autenticado ||
        estado.verificandoSesion
    ) {

        if (
            estadoMonitor.monitoreoFinalizado &&
            !estadoMonitor.cerrandoSesion
        ) {

            LaunchedEffect(Unit) {

                sesionMonitorViewModel.liberarSesion()
            }

            Box(
                modifier = Modifier.fillMaxSize(),

                contentAlignment = Alignment.Center
            ) {

                CircularProgressIndicator()
            }

        } else {

            LoginScreen(
                authViewModel = authViewModel
            )
        }

        return
    }

    val usuarioId = estado.usuario
        ?.get("id")
        ?.takeIf {

            it.isJsonPrimitive &&
                    it.asJsonPrimitive.isString
        }
        ?.asString

    val identidadValida = usuarioId != null &&
            runCatching {

                UUID.fromString(usuarioId).toString() ==
                        usuarioId

            }.getOrDefault(false)

    if (!identidadValida) {

        Column(

            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),

            verticalArrangement =
                Arrangement.Center,

            horizontalAlignment =
                Alignment.CenterHorizontally
        ) {

            Text(
                text = "No se pudo identificar al usuario.",

                color = MaterialTheme.colorScheme.error
            )

            Spacer(Modifier.height(16.dp))

            Button(

                onClick = {

                    sesionMonitorViewModel.finalizarSesion {

                        authViewModel.cerrarSesion()
                    }
                },

                enabled = !estado.cargando &&
                        !estadoMonitor.cerrandoSesion

            ) {

                Text("Cerrar sesión")
            }
        }

        return
    }

    val nombre = estado.usuario
        ?.get("nombre")
        ?.takeIf {

            it.isJsonPrimitive &&
                    it.asJsonPrimitive.isString
        }
        ?.asString
        ?.takeIf {

            it.isNotBlank()
        }
        ?: "Usuario"

    LaunchedEffect(estado.cierreSesionRequerido) {
        if (estado.cierreSesionRequerido) {
            sesionMonitorViewModel.finalizarSesion { authViewModel.cerrarSesion() }
        }
    }

    key(usuarioId) {

        PantallaSesionAutenticada(

            usuarioId = usuarioId,

            nombre = nombre,

            modoOffline = estado.modoOffline,
            cargando = estado.cargando,
            cierreRequerido = estado.cierreSesionRequerido,

            errorAutenticacion = estado.error,

            sesionMonitorViewModel =
                sesionMonitorViewModel,

            onCerrarSesion = {

                authViewModel.cerrarSesion()
            }
        )
    }
}

@Composable
private fun PantallaSesionAutenticada(

    usuarioId: String,

    nombre: String,

    modoOffline: Boolean,
    cargando: Boolean,
    cierreRequerido: Boolean,

    errorAutenticacion: String?,

    sesionMonitorViewModel: SesionMonitorViewModel,

    onCerrarSesion: () -> Unit

) {

    val estadoMonitor by
    sesionMonitorViewModel.uiState.collectAsState()

    var confirmarSalida by rememberSaveable {

        mutableStateOf(false)
    }

    // La instancia pertenece al administrador
    // de la sesión, no a la composición.
    val monitorViewModel = remember(
        sesionMonitorViewModel,
        usuarioId
    ) {

        sesionMonitorViewModel.obtenerMonitor(
            usuarioId
        )
    }

    val cerrandoSesion =
        estadoMonitor.cerrandoSesion

    val monitoreoFinalizado =
        estadoMonitor.monitoreoFinalizado

    Column(

        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {

        errorAutenticacion?.let { error ->

            Text(

                text = error,

                color = MaterialTheme
                    .colorScheme.error,

                modifier = Modifier.padding(12.dp)
            )
        }

        estadoMonitor.error?.let { error ->

            Text(

                text = error,

                color = MaterialTheme
                    .colorScheme.error,

                modifier = Modifier.padding(12.dp)
            )
        }

        Box(

            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {

            when {

                cerrandoSesion || cargando -> {

                    Column(

                        modifier = Modifier.align(
                            Alignment.Center
                        ),

                        horizontalAlignment =
                            Alignment.CenterHorizontally
                    ) {

                        CircularProgressIndicator(

                            color = IdentidadNarco
                        )

                        Spacer(Modifier.height(16.dp))

                        Text("Finalizando sesión...")
                    }
                }

                monitoreoFinalizado || cierreRequerido || estadoMonitor.error != null -> {

                    Column(

                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),

                        horizontalAlignment =
                            Alignment.CenterHorizontally
                    ) {

                        Text(
                            "El monitoreo se ha detenido."
                        )

                        Spacer(Modifier.height(16.dp))

                        Button(

                            onClick = {

                                sesionMonitorViewModel
                                    .finalizarSesion(
                                        onCerrarSesion
                                    )
                            },

                            enabled = !cargando &&
                                    !cerrandoSesion
                        ) {

                            Text("Cerrar sesión")
                        }
                    }
                }

                else -> {

            val context = LocalContext.current.applicationContext
            val trabajosFlow = remember(context, usuarioId) {
                EventoSyncScheduler.observarTrabajosSincronizacion(
                    context, usuarioId
                )
            }
            val trabajos by trabajosFlow.collectAsState(initial = null)
            val pendientes by monitorViewModel.cantidadEventosPendientes
                .collectAsState(initial = null)


                    NarcoMonitorScreen(

                        viewModel = monitorViewModel,
                        nombre = nombre,
                        sincronizacion = mx.edu.uptex.narcomonitor.ui.EstadoSync(modoOffline, pendientes, trabajos),
                        onSalir = { confirmarSalida = true }
                    )
                }
            }
        }
    }

    if (confirmarSalida && !cierreRequerido) {

        AlertDialog(

            onDismissRequest = {

                confirmarSalida = false
            },

            title = {

                Text("Cerrar sesión")
            },

            text = {

                Text(

                    "El monitoreo se detendrá y se " +
                            "guardarán las operaciones " +
                            "pendientes antes de cerrar " +
                            "tu sesión. ¿Deseas continuar?"
                )
            },

            confirmButton = {

                TextButton(

                    onClick = {

                        confirmarSalida = false

                        sesionMonitorViewModel
                            .finalizarSesion(
                                onCerrarSesion
                            )
                    },

                    enabled = !cerrandoSesion &&
                            !cargando
                ) {

                    Text("Cerrar sesión")
                }
            },

            dismissButton = {

                TextButton(

                    onClick = {

                        confirmarSalida = false
                    }
                ) {

                    Text("Cancelar")
                }
            }
        )
    }
}
