package com.example.electra.model

/**
 * Roles de usuario y lo que cada uno puede hacer. Es la ÚNICA fuente de verdad de permisos:
 * pantallas y ViewModels preguntan aquí (rol.puedeFormalizar, etc.) en vez de comparar roles.
 *
 * | Permiso              | Técnico | Supervisor | Auditor | Admin |
 * |----------------------|:-------:|:----------:|:-------:|:-----:|
 * | Ver equipos/historial|   ✔     |     ✔      |    ✔    |   ✔   |
 * | Registrar prueba     |   ✔     |     ✘      |    ✘    |   ✔   |
 * | Crear protocolo      |   ✔     |     ✘      |    ✘    |   ✔   |
 * | Observaciones        |   ✔     |     ✔      |    ✘    |   ✔   |
 * | Formalizar protocolo |   ✘     |     ✔      |    ✘    |   ✔   |
 * | Gestionar usuarios   |   ✘     |     ✘      |    ✘    |   ✔   |
 * | Ver registros ajenos |   ✘     |     ✔      |    ✔    |   ✔   |
 * | Eliminar lo propio   |   ✔     |     ✔      |    —    |   ✔   |
 * | Eliminar lo ajeno    |   ✘     |     ✘      |    ✘    |   ✔   |
 *
 * Quien formaliza no genera los datos que revisa (separación de funciones).
 * El auditor (cliente o inspector externo) solo consulta: revisa todo, pero no modifica nada.
 * "clave" es lo que se guarda en el almacenamiento: no cambiarla.
 */
enum class Rol(
    val clave: String,
    val nombre: String,
    val descripcion: String,
    val puedeRegistrarPruebas: Boolean,
    val puedeCrearProtocolos: Boolean,
    val puedeFormalizar: Boolean,
    val puedeGestionarUsuarios: Boolean
) {
    TECNICO(
        clave = "tecnico",
        nombre = "Técnico de terreno",
        descripcion = "Registra pruebas y crea protocolos en terreno.",
        puedeRegistrarPruebas = true,
        puedeCrearProtocolos = true,
        puedeFormalizar = false,
        puedeGestionarUsuarios = false
    ),
    SUPERVISOR(
        clave = "supervisor",
        nombre = "Supervisor / Ingeniero",
        descripcion = "Revisa los protocolos y los formaliza.",
        puedeRegistrarPruebas = false,
        puedeCrearProtocolos = false,
        puedeFormalizar = true,
        puedeGestionarUsuarios = false
    ),
    ADMINISTRADOR(
        clave = "admin",
        nombre = "Administrador",
        descripcion = "Acceso completo y gestión de usuarios y roles.",
        puedeRegistrarPruebas = true,
        puedeCrearProtocolos = true,
        puedeFormalizar = true,
        puedeGestionarUsuarios = true
    ),
    AUDITOR(
        clave = "auditor",
        nombre = "Auditor / Cliente",
        descripcion = "Consulta pruebas y protocolos sin modificarlos.",
        puedeRegistrarPruebas = false,
        puedeCrearProtocolos = false,
        puedeFormalizar = false,
        puedeGestionarUsuarios = false
    );

    /** El auditor es de solo lectura; protocolos-service aplica la misma regla. */
    val puedeEditarObservaciones: Boolean get() = this != AUDITOR

    /** true si su cuenta es de solo consulta (no crea, modifica ni elimina nada). */
    val soloLectura: Boolean
        get() = !puedeRegistrarPruebas && !puedeCrearProtocolos && !puedeFormalizar &&
            !puedeGestionarUsuarios && !puedeEditarObservaciones

    /**
     * Si ve las pruebas y protocolos de todos los usuarios o solo los que creó él mismo.
     * Supervisor y auditor revisan el trabajo de otros, así que necesitan verlo; el técnico solo ve lo suyo.
     */
    val veRegistrosDeTodos: Boolean get() = this != TECNICO

    /**
     * Si puede eliminar una prueba o protocolo creado por [creadoPor] (pruebas-service y
     * protocolos-service aplican la misma regla): el administrador cualquiera; los demás solo lo suyo.
     */
    fun puedeEliminar(creadoPor: String?, usuario: String?): Boolean =
        this == ADMINISTRADOR || (!usuario.isNullOrBlank() && creadoPor == usuario)

    /** Lista legible de permisos, para mostrar en el perfil. */
    val permisos: List<Pair<String, Boolean>>
        get() = listOf(
            "Registrar pruebas" to puedeRegistrarPruebas,
            "Crear protocolos" to puedeCrearProtocolos,
            "Formalizar protocolos" to puedeFormalizar,
            "Editar observaciones" to puedeEditarObservaciones,
            "Ver registros de todos" to veRegistrosDeTodos,
            "Gestionar usuarios" to puedeGestionarUsuarios
        )

    companion object {
        /** Cuentas creadas antes de existir los roles no tienen uno guardado: quedan como técnico. */
        val POR_DEFECTO = TECNICO

        fun desdeClave(clave: String?): Rol = entries.firstOrNull { it.clave == clave } ?: POR_DEFECTO
    }
}

data class UsuarioResumen(
    val usuario: String,
    val nombre: String,
    val rol: Rol,
    val avatar: Avatar = Avatar()
)
