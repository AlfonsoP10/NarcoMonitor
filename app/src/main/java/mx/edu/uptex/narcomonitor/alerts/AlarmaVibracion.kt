package mx.edu.uptex.narcomonitor.alerts

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Suppress("DEPRECATION")
fun obtenerVibrador(context: Context): Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

@Composable
fun AlarmaVibracion(activa: Boolean, habilitada: Boolean) {
    val context = LocalContext.current
    val vibrador = remember(context) { obtenerVibrador(context) }
    DisposableEffect(vibrador, activa, habilitada) {
        var iniciada = false
        if (activa && habilitada && vibrador?.hasVibrator() == true) {
            try {
                vibrador.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 350L, 550L), 0))
                iniciada = true
            } catch (e: SecurityException) {
                Log.e("NarcoMonitor", "Permiso VIBRATE no disponible", e)
            }
        }
        onDispose {
            if (iniciada) {
                try { vibrador?.cancel() } catch (e: SecurityException) {
                    Log.e("NarcoMonitor", "No se pudo cancelar vibración", e)
                }
            }
        }
    }
}
