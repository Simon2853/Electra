package com.example.electra.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.electra.data.PruebasRepository
import com.example.electra.model.Prueba
import com.example.electra.model.Respaldo
import com.example.electra.model.ResultadoEliminacion
import com.example.electra.model.Rol
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class Comparacion(
    val anterior: Prueba,
    val diferencia: Double,
    val porcentaje: Double?
)

data class DetallePruebaUiState(
    val cargando: Boolean = true,
    val prueba: Prueba? = null,
    val comparacion: Comparacion? = null,
    val rol: Rol? = null,
    val usuario: String? = null,
    val eliminando: Boolean = false,
    /** true cuando el servidor confirmó el borrado: la pantalla se cierra. */
    val eliminado: Boolean = false,
    val errorEliminar: String? = null
) {
    /** Solo quien la registró o un administrador (el servidor lo exige igual). */
    val puedeEliminar get() = prueba != null && rol?.puedeEliminar(prueba.creadoPor, usuario) == true
}

class DetallePruebaViewModel(
    private val pruebas: PruebasRepository,
    idPrueba: Long,
    private val obtenerRol: suspend () -> Rol? = { null },
    private val usuarioActual: () -> String? = { null }
) : ViewModel() {

    private val _uiState = MutableStateFlow(DetallePruebaUiState())
    val uiState: StateFlow<DetallePruebaUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val prueba = pruebas.buscarPorId(idPrueba)
            val comparacion = prueba?.let { compararConAnterior(it, pruebas.listarPorEquipo(it.equipo)) }
            _uiState.value = DetallePruebaUiState(
                cargando = false, prueba = prueba, comparacion = comparacion, rol = obtenerRol(), usuario = usuarioActual()
            )
        }
    }

    fun textoRespaldo(): String? = _uiState.value.prueba?.let(Respaldo::dePrueba)

    fun eliminar() {
        val estado = _uiState.value
        val prueba = estado.prueba ?: return
        if (estado.eliminando || !estado.puedeEliminar) return
        _uiState.update { it.copy(eliminando = true, errorEliminar = null) }
        viewModelScope.launch {
            val resultado = pruebas.eliminar(prueba)
            _uiState.update {
                it.copy(
                    eliminando = false,
                    eliminado = resultado == ResultadoEliminacion.Eliminado,
                    errorEliminar = resultado.takeUnless { r -> r == ResultadoEliminacion.Eliminado }?.mensaje
                )
            }
        }
    }

    fun errorEliminarVisto() = _uiState.update { it.copy(errorEliminar = null) }
}

fun compararConAnterior(actual: Prueba, historial: List<Prueba>): Comparacion? {
    val valorActual = actual.medicion.toDoubleOrNull() ?: return null
    val anterior = historial
        .filter { it.id < actual.id && it.tipoPrueba == actual.tipoPrueba && it.unidad == actual.unidad }
        .maxByOrNull { it.id } ?: return null
    val valorAnterior = anterior.medicion.toDoubleOrNull() ?: return null
    val diferencia = valorActual - valorAnterior
    val porcentaje = if (valorAnterior != 0.0) diferencia / valorAnterior * 100 else null
    return Comparacion(anterior, diferencia, porcentaje)
}
