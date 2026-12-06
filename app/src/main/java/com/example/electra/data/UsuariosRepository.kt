package com.example.electra.data

import com.example.electra.model.Avatar
import com.example.electra.model.PreguntaSeguridad
import com.example.electra.model.ResultadoEdicionCuenta
import com.example.electra.model.ResultadoRecuperacion
import com.example.electra.model.Rol
import com.example.electra.model.UsuarioResumen

interface UsuariosRepository {

    /**
     * Toda cuenta nueva parte como técnico ([Rol.POR_DEFECTO]): el rol no se elige al registrarse, lo
     * asigna después un administrador con [actualizarRol]. [seguridad] es obligatoria en el servidor;
     * el repositorio en memoria la acepta null (cuentas de prueba).
     */
    suspend fun registrar(
        nombre: String,
        usuario: String,
        contrasena: String,
        seguridad: PreguntaSeguridad? = null
    ): Boolean

    suspend fun validar(usuario: String, contrasena: String): Boolean

    // ---------- recuperar contraseña (dos pasos) ----------

    /**
     * Paso 1: la pregunta de seguridad de la cuenta. Si el usuario no existe se recibe igual una
     * pregunta (señuelo), para no revelar qué cuentas existen. null = sin conexión.
     */
    suspend fun preguntaSeguridad(usuario: String): String?

    /** Paso 1: comprueba la respuesta sin cambiar nada. */
    suspend fun verificarRespuesta(usuario: String, respuesta: String): ResultadoRecuperacion

    /** Paso 2: vuelve a comprobar la respuesta y cambia la contraseña. */
    suspend fun restablecer(usuario: String, respuesta: String, nueva: String): ResultadoRecuperacion

    /** Definir o cambiar la pregunta desde el perfil; requiere la contraseña actual. */
    suspend fun configurarPregunta(usuario: String, contrasena: String, seguridad: PreguntaSeguridad): Boolean

    suspend fun tienePregunta(usuario: String): Boolean

    suspend fun cambiarContrasena(usuario: String, actual: String, nueva: String): Boolean

    suspend fun actualizarNombre(usuario: String, nombre: String): Boolean

    suspend fun avatar(usuario: String): Avatar

    suspend fun actualizarAvatar(usuario: String, avatar: Avatar): Boolean

    suspend fun nombre(usuario: String): String?

    suspend fun rol(usuario: String): Rol

    /** Lo hace [solicitante], que debe ser administrador y no puede cambiar su propio rol. */
    suspend fun actualizarRol(usuario: String, rol: Rol, solicitante: String): Boolean

    /**
     * Un administrador ([solicitante]) cambia el login, el nombre y, si [contrasena] no es null, la
     * contraseña de la cuenta [usuario]. Sus pruebas, protocolos y fotos pasan al login nuevo.
     */
    suspend fun actualizarCuenta(
        usuario: String,
        nuevoUsuario: String,
        nombre: String,
        contrasena: String?,
        solicitante: String
    ): ResultadoEdicionCuenta

    suspend fun listar(): List<UsuarioResumen>

    /** Momento en que se creó la cuenta (epoch ms); null en cuentas anteriores a guardar este dato. */
    suspend fun creadaEn(usuario: String): Long?
}

/** Rol de quien tiene la sesión abierta; sin sesión se trata como el rol con menos permisos. */
suspend fun UsuariosRepository.rolActual(sesion: SesionRepository): Rol =
    sesion.usuarioActual()?.let { rol(it) } ?: Rol.POR_DEFECTO
