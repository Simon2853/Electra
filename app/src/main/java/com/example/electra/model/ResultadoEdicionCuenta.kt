package com.example.electra.model

/**
 * Lo que respondió usuarios-service al modificar una cuenta (PUT /api/usuarios/{usuario}/cuenta).
 * Como ResultadoEliminacion: cada caso trae su propio [mensaje] (polimorfismo).
 */
sealed interface ResultadoEdicionCuenta {
    val mensaje: String

    data object Actualizada : ResultadoEdicionCuenta {
        override val mensaje = "Cuenta actualizada."
    }

    /** 409: otra cuenta ya usa ese nombre de usuario. */
    data object UsuarioOcupado : ResultadoEdicionCuenta {
        override val mensaje = "Ese nombre de usuario ya está en uso."
    }

    /** 403: quien la modifica no es administrador. */
    data object SinPermiso : ResultadoEdicionCuenta {
        override val mensaje = "Solo un administrador puede modificar cuentas."
    }

    /** 404: la cuenta ya no existe. */
    data object NoExiste : ResultadoEdicionCuenta {
        override val mensaje = "La cuenta ya no existe."
    }

    /** 400: el servidor rechazó los datos (p. ej. la contraseña no cumple las reglas). */
    data object DatosInvalidos : ResultadoEdicionCuenta {
        override val mensaje = "El servidor rechazó los datos. Revisa el usuario y la contraseña."
    }

    /** 503: otro microservicio no respondió; el servidor no cambió nada. */
    data object ServicioNoDisponible : ResultadoEdicionCuenta {
        override val mensaje = "Un servicio no está disponible: no se cambió nada. Inténtalo de nuevo."
    }

    data object SinConexion : ResultadoEdicionCuenta {
        override val mensaje = "No se pudo guardar. Revisa la conexión e inténtalo de nuevo."
    }

    companion object {
        fun desdeCodigo(codigo: Int?): ResultadoEdicionCuenta = when (codigo) {
            200 -> Actualizada
            409 -> UsuarioOcupado
            403 -> SinPermiso
            404 -> NoExiste
            400 -> DatosInvalidos
            503 -> ServicioNoDisponible
            else -> SinConexion
        }
    }
}
