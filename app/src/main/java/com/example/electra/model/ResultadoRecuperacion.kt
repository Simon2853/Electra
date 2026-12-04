package com.example.electra.model

/**
 * Resultado de verificar la respuesta de seguridad o de restablecer la contraseña.
 *
 * Es una jerarquía cerrada (sealed): el ViewModel usa `when` sobre el tipo y el compilador obliga a
 * cubrir todos los casos. Cada subclase sobrescribe [mensaje] (polimorfismo), así la pantalla
 * muestra el texto correcto sin preguntar de qué caso se trata.
 */
sealed class ResultadoRecuperacion {

    /** Texto para el usuario; null cuando no hay nada que avisar. */
    abstract val mensaje: String?

    data object Correcto : ResultadoRecuperacion() {
        override val mensaje: String? = null
    }

    /** Respuesta incorrecta (o usuario inexistente: se trata igual para no revelar cuentas). */
    data class Incorrecto(val intentosRestantes: Int?) : ResultadoRecuperacion() {
        override val mensaje: String
            get() = when (intentosRestantes) {
                null -> "No pudimos verificar tu identidad."
                1 -> "No pudimos verificar tu identidad. Te queda 1 intento."
                else -> "No pudimos verificar tu identidad. Te quedan $intentosRestantes intentos."
            }
    }

    /** Demasiados intentos fallidos: el servidor no acepta más hasta que pasen [segundos]. */
    data class Bloqueado(val segundos: Long) : ResultadoRecuperacion() {
        override val mensaje: String
            get() = "Demasiados intentos fallidos. Podrás volver a intentarlo en ${formatearEspera(segundos)}."
    }

    data object MismaContrasena : ResultadoRecuperacion() {
        override val mensaje = "La nueva contraseña debe ser distinta de la actual."
    }

    data object SinConexion : ResultadoRecuperacion() {
        override val mensaje = "No se pudo conectar con el servidor. Revisa tu conexión e inténtalo de nuevo."
    }

    companion object {
        /** 900 -> "15:00", 65 -> "1:05". */
        fun formatearEspera(segundos: Long): String = "%d:%02d".format(segundos / 60, segundos % 60)
    }
}
