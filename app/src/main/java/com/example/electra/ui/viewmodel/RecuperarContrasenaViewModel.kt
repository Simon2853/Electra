package com.example.electra.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.electra.data.UsuariosRepository
import com.example.electra.model.ResultadoRecuperacion
import com.example.electra.validation.Validaciones
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Etapas de la recuperación. Para el usuario son 2 pasos:
 * paso 1 = [USUARIO] + [PREGUNTA] (verificar identidad), paso 2 = [NUEVA_CONTRASENA].
 */
enum class EtapaRecuperacion(val paso: Int) {
    USUARIO(1),
    PREGUNTA(1),
    NUEVA_CONTRASENA(2);

    companion object {
        const val TOTAL_PASOS = 2
    }
}

data class RecuperarContrasenaUiState(
    val etapa: EtapaRecuperacion = EtapaRecuperacion.USUARIO,
    val usuario: String = "",
    val pregunta: String = "",
    val respuesta: String = "",
    val contrasena: String = "",
    val confirmar: String = "",
    val mostrarErrores: Boolean = false,
    val cargando: Boolean = false,
    /** Aviso general del paso actual (respuesta incorrecta, sin conexión...). */
    val aviso: String? = null,
    /** Error que solo el servidor puede detectar: la nueva contraseña es igual a la actual. */
    val contrasenaRepetida: Boolean = false,
    val segundosBloqueo: Long = 0,
    val intentosFallidos: Int = 0,
    val restablecida: Boolean = false
) {
    val bloqueado: Boolean get() = segundosBloqueo > 0

    val textoBloqueo: String? get() = if (bloqueado) ResultadoRecuperacion.Bloqueado(segundosBloqueo).mensaje else null

    val errorUsuario: String? get() = if (mostrarErrores) Validaciones.usuarioLogin(usuario) else null

    val errorRespuesta: String? get() = if (mostrarErrores) Validaciones.respuestaRecuperacion(respuesta) else null

    val errorContrasena: String? get() = if (mostrarErrores) reglaContrasena() else null

    val errorConfirmar: String? get() = if (mostrarErrores) Validaciones.confirmacion(contrasena, confirmar) else null

    val requisitos: List<Pair<String, Boolean>> get() = Validaciones.requisitosContrasena(contrasena)

    val contrasenaValida get() = reglaContrasena() == null
    val confirmarValido get() = contrasenaValida && Validaciones.confirmacion(contrasena, confirmar) == null

    private fun reglaContrasena(): String? =
        if (contrasenaRepetida) ResultadoRecuperacion.MismaContrasena.mensaje
        else Validaciones.contrasenaRegistro("", usuario, contrasena)
}

/**
 * Recuperar la contraseña en dos pasos:
 * 1. Se ingresa el usuario, el servidor responde su pregunta de seguridad y se verifica la respuesta.
 * 2. Solo con la respuesta correcta se pide la contraseña nueva.
 *
 * Tras 5 respuestas incorrectas el servidor bloquea la recuperación 15 minutos; aquí se muestra la
 * cuenta regresiva. Ningún mensaje distingue "el usuario no existe" de "la respuesta es incorrecta".
 */
class RecuperarContrasenaViewModel(
    private val usuarios: UsuariosRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(RecuperarContrasenaUiState())
    val uiState: StateFlow<RecuperarContrasenaUiState> = _uiState.asStateFlow()

    private var cuentaRegresiva: Job? = null

    fun onUsuarioChange(valor: String) = _uiState.update { it.copy(usuario = valor, aviso = null) }
    fun onRespuestaChange(valor: String) = _uiState.update { it.copy(respuesta = valor, aviso = null) }
    fun onContrasenaChange(valor: String) = _uiState.update { it.copy(contrasena = valor, contrasenaRepetida = false) }
    fun onConfirmarChange(valor: String) = _uiState.update { it.copy(confirmar = valor) }

    /** Botón principal: hace lo que corresponde a la etapa actual. */
    fun continuar() = when (_uiState.value.etapa) {
        EtapaRecuperacion.USUARIO -> buscarPregunta()
        EtapaRecuperacion.PREGUNTA -> verificarRespuesta()
        EtapaRecuperacion.NUEVA_CONTRASENA -> restablecer()
    }

    /** Volver a escribir otro usuario (desde la pregunta). */
    fun cambiarUsuario() = _uiState.update {
        it.copy(etapa = EtapaRecuperacion.USUARIO, pregunta = "", respuesta = "", aviso = null, mostrarErrores = false)
    }

    fun buscarPregunta() {
        val estado = _uiState.value.copy(mostrarErrores = true)
        if (estado.cargando) return
        if (estado.errorUsuario != null) return fallar(estado)

        _uiState.value = estado.copy(cargando = true, aviso = null)
        viewModelScope.launch {
            val pregunta = usuarios.preguntaSeguridad(estado.usuario.trim())
            _uiState.update {
                if (pregunta == null) {
                    it.copy(cargando = false, aviso = ResultadoRecuperacion.SinConexion.mensaje)
                } else {
                    it.copy(cargando = false, etapa = EtapaRecuperacion.PREGUNTA, pregunta = pregunta, mostrarErrores = false)
                }
            }
        }
    }

    fun verificarRespuesta() {
        val estado = _uiState.value.copy(mostrarErrores = true)
        if (estado.cargando || estado.bloqueado) return
        if (estado.errorRespuesta != null) return fallar(estado)

        _uiState.value = estado.copy(cargando = true, aviso = null)
        viewModelScope.launch {
            when (val resultado = usuarios.verificarRespuesta(estado.usuario.trim(), estado.respuesta)) {
                ResultadoRecuperacion.Correcto -> _uiState.update {
                    it.copy(cargando = false, etapa = EtapaRecuperacion.NUEVA_CONTRASENA, mostrarErrores = false)
                }
                else -> aplicarFallo(resultado)
            }
        }
    }

    fun restablecer() {
        val estado = _uiState.value.copy(mostrarErrores = true)
        if (estado.cargando) return
        if (!estado.confirmarValido) return fallar(estado)

        _uiState.value = estado.copy(cargando = true, aviso = null)
        viewModelScope.launch {
            when (val resultado = usuarios.restablecer(estado.usuario.trim(), estado.respuesta, estado.contrasena)) {
                ResultadoRecuperacion.Correcto -> _uiState.update { it.copy(cargando = false, restablecida = true) }
                ResultadoRecuperacion.MismaContrasena -> _uiState.update {
                    it.copy(cargando = false, contrasenaRepetida = true, intentosFallidos = it.intentosFallidos + 1)
                }
                ResultadoRecuperacion.SinConexion -> aplicarFallo(resultado)
                // La respuesta dejó de valer (p. ej. alguien la cambió entretanto): se vuelve al paso 1.
                is ResultadoRecuperacion.Incorrecto, is ResultadoRecuperacion.Bloqueado -> {
                    _uiState.update { it.copy(etapa = EtapaRecuperacion.PREGUNTA, respuesta = "") }
                    aplicarFallo(resultado)
                }
            }
        }
    }

    fun restablecidaConsumida() {
        _uiState.update { it.copy(restablecida = false) }
    }

    /** Validación local fallida: muestra los errores y sacude la tarjeta. */
    private fun fallar(estado: RecuperarContrasenaUiState) {
        _uiState.value = estado.copy(intentosFallidos = estado.intentosFallidos + 1)
    }

    private fun aplicarFallo(resultado: ResultadoRecuperacion) {
        _uiState.update {
            it.copy(
                cargando = false,
                aviso = resultado.takeUnless { r -> r is ResultadoRecuperacion.Bloqueado }?.mensaje,
                intentosFallidos = it.intentosFallidos + 1
            )
        }
        if (resultado is ResultadoRecuperacion.Bloqueado) iniciarBloqueo(resultado.segundos)
    }

    /** Cuenta regresiva visible; al llegar a cero se puede volver a intentar. */
    private fun iniciarBloqueo(segundos: Long) {
        cuentaRegresiva?.cancel()
        _uiState.update { it.copy(segundosBloqueo = segundos) }
        cuentaRegresiva = viewModelScope.launch {
            while (_uiState.value.segundosBloqueo > 0) {
                delay(1_000)
                _uiState.update { it.copy(segundosBloqueo = (it.segundosBloqueo - 1).coerceAtLeast(0)) }
            }
        }
    }
}
