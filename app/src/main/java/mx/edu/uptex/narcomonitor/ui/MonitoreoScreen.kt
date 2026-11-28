package mx.edu.uptex.narcomonitor.ui

import mx.edu.uptex.narcomonitor.ui.theme.*

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import mx.edu.uptex.narcomonitor.alerts.AlarmaSonora
import mx.edu.uptex.narcomonitor.alerts.AlarmaVibracion
import mx.edu.uptex.narcomonitor.alerts.obtenerVibrador
import mx.edu.uptex.narcomonitor.ui.components.*
import mx.edu.uptex.narcomonitor.viewmodel.NarcoMonitorViewModel

@Composable
internal fun MonitoreoScreen(viewModel: NarcoMonitorViewModel, permisoConcedido: Boolean, solicitarPermiso: () -> Unit) {
    val monitoreando = viewModel.monitoreando
    val estadoOcular = viewModel.estadoOcular
    val estadoSomnolencia = viewModel.estadoSomnolencia
    val tipoCalibracion = viewModel.tipoCalibracion
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoNarco)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),

        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        SectionHeader("Monitoreo ocular", "Cámara, análisis y calibración del detector.")
        Spacer(Modifier.height(16.dp))
        AlertaCard(monitoreando, tipoCalibracion, estadoOcular, estadoSomnolencia)
        Spacer(Modifier.height(16.dp))

        viewModel.errorAlmacenamiento?.let { error ->

            Text(
                text = "Error de almacenamiento: $error",
                color = ErrorTextoNarco
            )
        }

        Spacer(Modifier.height(16.dp))

        EstadoSistemaCard(
            monitoreando = monitoreando,

            permisoConcedido = permisoConcedido,

            eventos = estadoSomnolencia.eventosRegistrados,

            onAccion = {

                when {

                    monitoreando ->
                        viewModel.detenerMonitoreo()

                    permisoConcedido ->
                        viewModel.iniciarMonitoreo()

                    else ->
                        solicitarPermiso()
                }
            }
        )

        Spacer(Modifier.height(20.dp))

        if (!monitoreando) {
            CamaraCard(false, permisoConcedido, viewModel::procesarEstadoOcular)
        }

        Spacer(Modifier.height(16.dp))

        AnalisisOcularCard(
            monitoreando,
            estadoOcular
        )

        Spacer(Modifier.height(16.dp))

        CalibracionCard(
            monitoreando = monitoreando,

            permisoConcedido = permisoConcedido,

            estado = estadoSomnolencia,

            tipoCalibracion = tipoCalibracion,

            cantidadMuestras =
                viewModel.muestrasCalibracion.size,

            onCalibrarAbiertos =
                viewModel::iniciarCalibracionAbiertos,

            onCalibrarCerrados =
                viewModel::iniciarCalibracionCerrados,

            onCancelar =
                viewModel::cancelarCalibracion,

            onReiniciar =
                viewModel::reiniciarCalibracionYContador
        )

        Spacer(Modifier.height(16.dp))

        Spacer(Modifier.height(20.dp))

        Text(
            text = "Prototipo universitario v0.14 (alertas por vibración)",
            color = SecundarioNarco,
            fontSize = 12.sp
        )
    }
}
