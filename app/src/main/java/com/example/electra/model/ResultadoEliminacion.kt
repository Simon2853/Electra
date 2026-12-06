package com.example.electra.model

/**
 * Lo que respondió el servidor al pedir eliminar una prueba o un protocolo (DELETE).
 * Clase sellada: cada caso trae su propio [mensaje] (polimorfismo), así la pantalla muestra
 * el texto sin preguntar con if/when qué pasó.
 */
sealed interface ResultadoEliminacion {
    val mensaje: String

    data object Eliminado : ResultadoEliminacion {
        override val mensaje = "Se eliminó correctamente."
    }

    /** 403: no es quien lo creó ni un administrador. */
    data object SinPermiso : ResultadoEliminacion {
        override val mensaje = "Solo quien lo registró o un administrador puede eliminarlo."
    }

    /** 409: un protocolo formalizado ya tiene valor ante el cliente y no se borra. */
    data object Formalizado : ResultadoEliminacion {
        override val mensaje = "Un protocolo formalizado no se puede eliminar."
    }

    /** 404: otra persona ya lo eliminó. */
    data object NoExiste : ResultadoEliminacion {
        override val mensaje = "Ya no existe: puede que otra persona lo haya eliminado."
    }

    /** Sin respuesta del servidor u otro error. */
    data object SinConexion : ResultadoEliminacion {
        override val mensaje = "No se pudo eliminar. Revisa la conexión e inténtalo de nuevo."
    }

    companion object {
        /** Traduce el código HTTP (null = no hubo respuesta). */
        fun desdeCodigo(codigo: Int?): ResultadoEliminacion = when (codigo) {
            200, 204 -> Eliminado
            403 -> SinPermiso
            409 -> Formalizado
            404 -> NoExiste
            else -> SinConexion
        }
    }
}
