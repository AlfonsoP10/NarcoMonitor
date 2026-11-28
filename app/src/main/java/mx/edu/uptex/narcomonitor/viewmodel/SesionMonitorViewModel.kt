package mx.edu.uptex.narcomonitor.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

data class SesionMonitorUiState(
    val cerrandoSesion: Boolean = false,
    val monitoreoFinalizado: Boolean = false,
    val error: String? = null
)

class SesionMonitorViewModel(application: Application) : AndroidViewModel(application) {
    private var usuarioActual: String? = null
    private var monitorActual: NarcoMonitorViewModel? = null
    private val propietarioMonitor = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }
    private val _uiState = MutableStateFlow(SesionMonitorUiState())
    val uiState = _uiState.asStateFlow()

    fun obtenerMonitor(usuarioId: String): NarcoMonitorViewModel {
        require(UUID.fromString(usuarioId).toString() == usuarioId)
        monitorActual?.let {
            check(usuarioActual == usuarioId)
            return it
        }
        val application = getApplication<Application>()
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(NarcoMonitorViewModel::class.java)) {
                    return NarcoMonitorViewModel(application = application, usuarioId = usuarioId) as T
                }
                throw IllegalArgumentException("ViewModel no reconocido.")
            }
        }
        return ViewModelProvider(propietarioMonitor, factory)[NarcoMonitorViewModel::class.java].also {
            usuarioActual = usuarioId
            monitorActual = it
        }
    }

    fun detenerMonitoreo() { monitorActual?.detenerMonitoreo() }

    fun finalizarSesion(onCerrarSesion: () -> Unit) {
        val estado = _uiState.value
        // Ambas solicitudes comparten el mismo cierre de autenticación.
        if (estado.cerrandoSesion) return
        if (estado.monitoreoFinalizado || monitorActual == null) {
            onCerrarSesion()
            return
        }
        val monitor = monitorActual ?: return
        _uiState.value = estado.copy(cerrandoSesion = true, error = null)
        viewModelScope.launch {
            try {
                val correcto = monitor.finalizarSesionMonitoreo()
                _uiState.value = SesionMonitorUiState(
                    cerrandoSesion = true,
                    monitoreoFinalizado = true,
                    error = if (correcto) null else
                        "Se detectaron errores al guardar los eventos. Algunos registros podrían no haberse almacenado. Confirma el cierre de sesión."
                )
                if (correcto) onCerrarSesion()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = SesionMonitorUiState(cerrandoSesion = true,
                    error = "No se pudo finalizar el monitoreo. Intenta nuevamente.")
            } finally {
                _uiState.value = _uiState.value.copy(cerrandoSesion = false)
            }
        }
    }

    fun liberarSesion() {
        check(!_uiState.value.cerrandoSesion)
        check(monitorActual == null || _uiState.value.monitoreoFinalizado)
        propietarioMonitor.viewModelStore.clear()
        monitorActual = null
        usuarioActual = null
        _uiState.value = SesionMonitorUiState()
    }

    override fun onCleared() {
        propietarioMonitor.viewModelStore.clear()
        monitorActual = null
        usuarioActual = null
        super.onCleared()
    }
}
