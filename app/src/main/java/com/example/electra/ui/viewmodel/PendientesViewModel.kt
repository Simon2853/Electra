package com.example.electra.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.electra.data.EnvioPendientes
import com.example.electra.data.PendientesRepository
import com.example.electra.data.ResultadoEnvio
import com.example.electra.data.SesionRepository
import com.example.electra.model.PruebaPendiente
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PendientesUiState(
    val cargando: Boolean = true,
    val pendientes: List<PruebaPendiente> = emptyList(),
    val enviando: Boolean = false,
    /** Resultado del último "Enviar ahora", para el mensaje en pantalla (null: no hay mensaje). */
    val resultado: ResultadoEnvio? = null
) {
    val vacia get() = !cargando && pendientes.isEmpty()
}

/**
 * Pantalla "Pendientes de envío": muestra en vivo las pruebas guardadas en el teléfono (Room) y
 * permite enviarlas ahora o descartarlas. La lista se actualiza sola porque observa la tabla:
 * al enviar o descartar no hay que volver a cargarla.
 */
class PendientesViewModel(
    private val pendientes: PendientesRepository,
    private val envio: EnvioPendientes,
    private val sesion: SesionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PendientesUiState())
    val uiState: StateFlow<PendientesUiState> = _uiState.asStateFlow()

    init {
        val usuario = sesion.usuarioActual()
        if (usuario == null) {
            _uiState.update { it.copy(cargando = false) }
        } else {
            viewModelScope.launch {
                pendientes.observar(usuario).collect { lista ->
                    _uiState.update { it.copy(cargando = false, pendientes = lista) }
                }
            }
        }
    }

    fun enviarAhora() {
        val usuario = sesion.usuarioActual() ?: return
        if (_uiState.value.enviando) return
        _uiState.update { it.copy(enviando = true, resultado = null) }
        viewModelScope.launch {
            val resultado = envio.enviar(usuario)
            _uiState.update { it.copy(enviando = false, resultado = resultado) }
        }
    }

    fun descartar(id: Long) {
        viewModelScope.launch { pendientes.eliminar(id) }
    }

    fun mensajeVisto() = _uiState.update { it.copy(resultado = null) }
}
