package com.example.electra.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.electra.data.SesionRepository
import com.example.electra.data.UsuariosRepository
import com.example.electra.model.Avatar
import com.example.electra.model.ResultadoEdicionCuenta
import com.example.electra.validation.Validaciones
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class EditarPerfilUiState(
    val usuario: String = "",
    /** Usuario nuevo que escribe el administrador; los demás roles no pueden cambiarlo. */
    val nuevoUsuario: String = "",
    val puedeCambiarUsuario: Boolean = false,
    /** Diálogo "¿Cambiar tu usuario?" abierto antes de guardar. */
    val confirmando: Boolean = false,
    /** Se cambió el usuario: la sesión se cerró para entrar con el nuevo. */
    val debeIniciarSesion: Boolean = false,
    val errorGeneral: String? = null,
    val nombre: String = "",
    val avatar: Avatar = Avatar(),
    val mostrarErrores: Boolean = false,
    val guardando: Boolean = false,
    val intentosFallidos: Int = 0,
    val guardado: Boolean = false,
    val errorFoto: String? = null
) {
    val errorNombre: String? get() = if (mostrarErrores) Validaciones.nombre(nombre) else null
    val nombreValido get() = Validaciones.nombre(nombre) == null

    val cambiaUsuario: Boolean get() = puedeCambiarUsuario && nuevoUsuario != usuario
    val errorUsuario: String? get() = if (mostrarErrores && cambiaUsuario) Validaciones.usuarioCorreo(nuevoUsuario) else null
    val usuarioValido: Boolean get() = !cambiaUsuario || Validaciones.usuarioCorreo(nuevoUsuario) == null
}

/**
 * @param eliminarArchivo borra una foto por su Uri. Se usa para no dejar archivos huérfanos:
 * la foto anterior al guardar una nueva, y la foto nueva si el técnico sale sin guardar.
 */
class EditarPerfilViewModel(
    private val usuarios: UsuariosRepository,
    private val sesion: SesionRepository,
    private val eliminarArchivo: (String) -> Unit = {}
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditarPerfilUiState())
    val uiState: StateFlow<EditarPerfilUiState> = _uiState.asStateFlow()

    // Foto que está guardada en la cuenta; cualquier otra en el estado es temporal hasta "Guardar".
    private var fotoGuardada: String? = null

    init {
        viewModelScope.launch {
            val usuario = sesion.usuarioActual().orEmpty()
            val nombre = usuarios.nombre(usuario).orEmpty()
            val avatar = usuarios.avatar(usuario)
            fotoGuardada = avatar.foto
            val esAdmin = usuarios.rol(usuario).puedeGestionarUsuarios
            _uiState.update {
                it.copy(usuario = usuario, nuevoUsuario = usuario, puedeCambiarUsuario = esAdmin, nombre = nombre, avatar = avatar)
            }
        }
    }

    fun onNombreChange(valor: String) = _uiState.update { it.copy(nombre = valor) }

    /** En minúsculas y sin espacios: "Admin@Demo.cl" y "admin@demo.cl" son la misma cuenta. */
    fun onUsuarioChange(valor: String) =
        _uiState.update { it.copy(nuevoUsuario = valor.trim().lowercase(Locale.ROOT), errorGeneral = null) }
    fun onColorChange(clave: String) = _uiState.update { it.copy(avatar = it.avatar.copy(color = clave)) }
    fun onFondoChange(clave: String) = _uiState.update { it.copy(avatar = it.avatar.copy(fondo = clave)) }

    fun onFotoElegida(uri: String) {
        descartarFotoTemporal()
        _uiState.update { it.copy(avatar = it.avatar.copy(foto = uri), errorFoto = null) }
    }

    fun onQuitarFoto() {
        descartarFotoTemporal()
        _uiState.update { it.copy(avatar = it.avatar.copy(foto = null), errorFoto = null) }
    }

    fun onErrorFoto(mensaje: String) = _uiState.update { it.copy(errorFoto = mensaje) }

    fun guardar() {
        val estado = _uiState.value.copy(mostrarErrores = true, errorGeneral = null)
        if (estado.guardando) return

        if (!estado.nombreValido || !estado.usuarioValido) {
            _uiState.value = estado.copy(intentosFallidos = estado.intentosFallidos + 1)
            return
        }
        if (estado.cambiaUsuario) {
            // Cambiar el usuario cierra la sesión: antes se pide confirmación.
            _uiState.value = estado.copy(confirmando = true)
            return
        }

        _uiState.value = estado.copy(guardando = true)
        viewModelScope.launch {
            val ok = usuarios.actualizarNombre(estado.usuario, estado.nombre.trim()) &&
                    usuarios.actualizarAvatar(estado.usuario, estado.avatar)
            if (ok) {
                val anterior = fotoGuardada
                if (anterior != null && anterior != estado.avatar.foto) eliminarArchivo(anterior)
                fotoGuardada = estado.avatar.foto
            }
            _uiState.update {
                it.copy(
                    guardando = false,
                    intentosFallidos = if (ok) it.intentosFallidos else it.intentosFallidos + 1,
                    guardado = ok
                )
            }
        }
    }

    fun cancelarConfirmacion() = _uiState.update { it.copy(confirmando = false) }

    /** Cambia el usuario (y el nombre) en usuarios-service, guarda el avatar y cierra la sesión. */
    fun confirmarGuardado() {
        val estado = _uiState.value
        if (!estado.confirmando || estado.guardando) return
        _uiState.value = estado.copy(confirmando = false, guardando = true)
        viewModelScope.launch {
            val resultado = usuarios.actualizarCuenta(
                usuario = estado.usuario,
                nuevoUsuario = estado.nuevoUsuario,
                nombre = estado.nombre.trim(),
                contrasena = null,
                solicitante = estado.usuario
            )
            if (resultado != ResultadoEdicionCuenta.Actualizada) {
                _uiState.update {
                    it.copy(guardando = false, errorGeneral = resultado.mensaje, intentosFallidos = it.intentosFallidos + 1)
                }
                return@launch
            }
            usuarios.actualizarAvatar(estado.nuevoUsuario, estado.avatar)
            val anterior = fotoGuardada
            if (anterior != null && anterior != estado.avatar.foto) eliminarArchivo(anterior)
            fotoGuardada = estado.avatar.foto
            sesion.cerrar()
            _uiState.update { it.copy(guardando = false, guardado = true, debeIniciarSesion = true) }
        }
    }

    fun guardadoConsumido() {
        _uiState.update { it.copy(guardado = false) }
    }

    override fun onCleared() {
        descartarFotoTemporal()
    }

    private fun descartarFotoTemporal() {
        val actual = _uiState.value.avatar.foto
        if (actual != null && actual != fotoGuardada) eliminarArchivo(actual)
    }
}
