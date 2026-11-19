package mx.edu.uptex.narcomonitor.alerts

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay

/** Pitidos repetidos mientras la alerta permanece activa. */
@Composable
fun AlarmaSonora(activa: Boolean, habilitada: Boolean) {
    val tono = remember { ToneGenerator(AudioManager.STREAM_ALARM, 85) }

    DisposableEffect(tono) {
        onDispose {
            tono.stopTone()
            tono.release()
        }
    }

    LaunchedEffect(activa, habilitada, tono) {
        try {
            while (activa && habilitada) {
                tono.startTone(ToneGenerator.TONE_PROP_BEEP2, 450)
                delay(900L) // 450 ms de sonido + pausa aproximada
            }
        } finally {
            tono.stopTone()
        }
    }
}
