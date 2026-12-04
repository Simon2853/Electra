package com.example.electra.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.electra.data.SesionRepository
import com.example.electra.data.UsuariosRepository
import com.example.electra.model.PreguntaSeguridad
import com.example.electra.validation.Validaciones
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ConfigurarPreguntaUiState(
    val usuario: String = "",
    /** true si la cuenta ya tenía pregunta (se está cambiando, no creando). */
    val yaConfigurada: Boolean = false,
    val pregunta: String = "",
    val respuesta: String = "",
    val contrasena: String = "",
    val mostrarErrores: Boolean = false,
    val contrasenaIncorrecta: Boolean = false,
    val guardando: Boolean = false,
    val intentosFallidos: Int = 0,
    val guardada: Boolean = false
) {
    val errorPregunta: String? get() = if (mostrarErrores) Validaciones.preguntaSeguridad(pregunta) else null

    val errorRespuesta: String?
        get() = if (mostrarErrores) Validaciones.respuestaSeguridad(respuesta, contrasena) else null

    val errorContrasena: String?
        get() = when {
            !mostrarErrores -> null
            contrasenaIncorrecta -> "La contraseña no es correcta."
            else -> Validaciones.contrasenaLogin(contrasena)
        }

    val respuestaValida get() = Validaciones.respuestaSeguridad(respuesta, contrasena) == null

    val formularioValido
        get() = Validaciones.preguntaSeguridad(pregunta) == null && respuestaValida &&
                Validaciones.contrasenaLogin(contrasena) == null
}

/** Definir o cambiar la pregunta de seguridad de la cuenta con sesión abierta (pide la contraseña). */
class ConfigurarPreguntaViewModel(
    private val usuarios: UsuariosRepository,
    private val sesion: SesionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConfigurarPreguntaUiState())
    val uiState: StateFlow<ConfigurarPreguntaUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val usuario = sesion.usuarioActual().orEmpty()
            val yaConfigurada = usuarios.tienePregunta(usuario)
            _uiState.update { it.copy(usuario = usuario, yaConfigurada = yaConfigurada) }
        }
    }

    fun onPreguntaChange(valor: String) = _uiState.update { it.copy(pregunta = valor) }
    fun onRespuestaChange(valor: String) = _uiState.update { it.copy(respuesta = valor) }
    fun onContrasenaChange(valor: String) = _uiState.update { it.copy(contrasena = valor, contrasenaIncorrecta = false) }

    fun guardar() {
        val estado = _uiState.value.copy(mostrarErrores = true)
        if (estado.guardando) return

        if (!estado.formularioValido) {
            _uiState.value = estado.copy(intentosFallidos = estado.intentosFallidos + 1)
            return
        }

        _uiState.value = estado.copy(guardando = true)
        viewModelScope.launch {
            val ok = usuarios.configurarPregunta(
                estado.usuario,
                estado.contrasena,
                PreguntaSeguridad(estado.pregunta, estado.respuesta.trim())
            )
            _uiState.update {
                it.copy(
                    guardando = false,
                    contrasenaIncorrecta = !ok,
                    intentosFallidos = if (ok) it.intentosFallidos else it.intentosFallidos + 1,
                    guardada = ok
                )
            }
        }
    }

    fun guardadaConsumida() {
        _uiState.update { it.copy(guardada = false) }
    }
}
