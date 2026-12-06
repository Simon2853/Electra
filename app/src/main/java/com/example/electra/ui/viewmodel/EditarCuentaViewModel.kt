package com.example.electra.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.electra.data.SesionRepository
import com.example.electra.data.UsuariosRepository
import com.example.electra.model.ResultadoEdicionCuenta
import com.example.electra.validation.Validaciones
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class EditarCuentaUiState(
    val cargando: Boolean = true,
    /** Login que tiene la cuenta ahora (el que se está editando). */
    val original: String = "",
    val nombreOriginal: String = "",
    val esTuCuenta: Boolean = false,
    val nombre: String = "",
    val usuario: String = "",
    val contrasena: String = "",
    val confirmar: String = "",
    val mostrarErrores: Boolean = false,
    val guardando: Boolean = false,
    val intentosFallidos: Int = 0,
    /** Aviso general bajo el formulario: no hay cambios, usuario ocupado, sin conexión... */
    val errorGeneral: String? = null,
    /** Diálogo "¿Continuar?" abierto antes de cambiar el usuario o la contraseña. */
    val confirmando: Boolean = false,
    val guardada: Boolean = false,
    /** Se cambió el usuario o la contraseña de la propia cuenta: se cerró la sesión para entrar con los datos nuevos. */
    val debeIniciarSesion: Boolean = false
) {
    /** La contraseña es opcional: si ambos campos quedan vacíos se conserva la actual. */
    val cambiaContrasena: Boolean get() = contrasena.isNotEmpty() || confirmar.isNotEmpty()
    val cambiaUsuario: Boolean get() = usuario != original
    val cambiaNombre: Boolean get() = nombre.trim() != nombreOriginal

    /** Cambia algo con lo que se inicia sesión: se pide confirmación antes de guardar. */
    val cambiaAcceso: Boolean get() = cambiaUsuario || cambiaContrasena
    val sinCambios: Boolean get() = !cambiaNombre && !cambiaAcceso

    val errorNombre: String? get() = if (mostrarErrores) Validaciones.nombre(nombre) else null
    /** Solo se valida si cambia: el usuario nuevo debe ser un correo como admin@demo.cl. */
    val errorUsuario: String? get() = if (mostrarErrores && cambiaUsuario) Validaciones.usuarioCorreo(usuario) else null
    val errorContrasena: String?
        get() = if (mostrarErrores && cambiaContrasena) Validaciones.contrasenaRegistro(nombre, usuario, contrasena) else null
    val errorConfirmar: String?
        get() = if (mostrarErrores && cambiaContrasena) Validaciones.confirmacion(contrasena, confirmar) else null

    val requisitos: List<Pair<String, Boolean>> get() = Validaciones.requisitosContrasena(contrasena)

    val nombreValido: Boolean get() = Validaciones.nombre(nombre) == null
    val usuarioValido: Boolean get() = !cambiaUsuario || Validaciones.usuarioCorreo(usuario) == null
    val contrasenaValida: Boolean
        get() = cambiaContrasena && Validaciones.contrasenaRegistro(nombre, usuario, contrasena) == null
    val confirmarValido: Boolean
        get() = contrasenaValida && Validaciones.confirmacion(contrasena, confirmar) == null

    val formularioValido: Boolean get() = nombreValido && usuarioValido && (!cambiaContrasena || confirmarValido)

    /** Texto del diálogo de confirmación: qué datos usará esa persona para entrar. */
    val mensajeConfirmacion: String
        get() {
            val datos = when {
                cambiaUsuario && cambiaContrasena -> "el usuario \"$usuario\" y la nueva contraseña"
                cambiaUsuario -> "el usuario \"$usuario\""
                else -> "la nueva contraseña"
            }
            return if (esTuCuenta) "Se cerrará tu sesión y deberás entrar con $datos."
            else "${nombre.trim()} deberá iniciar sesión con $datos."
        }
}

/**
 * El administrador modifica el usuario (login), el nombre y la contraseña de una cuenta; después esa
 * persona entra con los datos nuevos. Las validaciones son las del registro (Validaciones) y el
 * servidor vuelve a comprobarlas. Antes de cambiar el acceso se pide confirmación.
 */
class EditarCuentaViewModel(
    private val usuarios: UsuariosRepository,
    private val sesion: SesionRepository,
    private val usuarioObjetivo: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditarCuentaUiState())
    val uiState: StateFlow<EditarCuentaUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val nombre = usuarios.nombre(usuarioObjetivo).orEmpty()
            _uiState.update {
                it.copy(
                    cargando = false,
                    original = usuarioObjetivo,
                    nombreOriginal = nombre,
                    esTuCuenta = usuarioObjetivo == sesion.usuarioActual(),
                    nombre = nombre,
                    usuario = usuarioObjetivo
                )
            }
        }
    }

    fun onNombreChange(valor: String) = _uiState.update { it.copy(nombre = valor, errorGeneral = null) }

    /** Siempre en minúsculas y sin espacios: "Tec@Demo.cl" y "tec@demo.cl" son la misma cuenta. */
    fun onUsuarioChange(valor: String) =
        _uiState.update { it.copy(usuario = valor.trim().lowercase(Locale.ROOT), errorGeneral = null) }

    fun onContrasenaChange(valor: String) = _uiState.update { it.copy(contrasena = valor, errorGeneral = null) }
    fun onConfirmarChange(valor: String) = _uiState.update { it.copy(confirmar = valor, errorGeneral = null) }

    /** Valida; si cambia el usuario o la contraseña, primero abre la confirmación. */
    fun guardar() {
        val estado = _uiState.value.copy(mostrarErrores = true, errorGeneral = null)
        if (estado.guardando || estado.cargando) return
        when {
            estado.sinCambios -> _uiState.value = estado.copy(errorGeneral = "No hiciste cambios.")
            !estado.formularioValido -> _uiState.value = estado.copy(intentosFallidos = estado.intentosFallidos + 1)
            estado.cambiaAcceso -> _uiState.value = estado.copy(confirmando = true)
            else -> enviar(estado) // solo cambió el nombre
        }
    }

    fun confirmarGuardado() {
        val estado = _uiState.value
        if (!estado.confirmando) return
        enviar(estado.copy(confirmando = false))
    }

    fun cancelarConfirmacion() = _uiState.update { it.copy(confirmando = false) }

    private fun enviar(estado: EditarCuentaUiState) {
        _uiState.value = estado.copy(guardando = true)
        viewModelScope.launch {
            val resultado = usuarios.actualizarCuenta(
                usuario = estado.original,
                nuevoUsuario = estado.usuario,
                nombre = estado.nombre.trim(),
                contrasena = estado.contrasena.takeIf { estado.cambiaContrasena },
                solicitante = sesion.usuarioActual().orEmpty()
            )
            if (resultado == ResultadoEdicionCuenta.Actualizada) {
                // Si el admin cambió su propio acceso, la sesión guardada quedó con el login antiguo.
                val reingresar = estado.esTuCuenta && estado.cambiaAcceso
                if (reingresar) sesion.cerrar()
                _uiState.update { it.copy(guardando = false, guardada = true, debeIniciarSesion = reingresar) }
            } else {
                _uiState.update {
                    it.copy(guardando = false, errorGeneral = resultado.mensaje, intentosFallidos = it.intentosFallidos + 1)
                }
            }
        }
    }

    fun guardadaConsumida() = _uiState.update { it.copy(guardada = false) }
}
