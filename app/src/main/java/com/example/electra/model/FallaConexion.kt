package com.example.electra.model

/**
 * Por qué falló la comunicación con el servidor. Conexion.llamar captura cada excepción específica
 * (try-catch) y la traduce a uno de estos casos; el aviso rojo de arriba muestra su [mensaje].
 * Clase sellada: cada caso trae su propio texto (polimorfismo), la pantalla no pregunta cuál es.
 */
sealed interface FallaConexion {
    val mensaje: String

    /** UnknownHostException: no se encontró la dirección (sin internet o túnel apagado). */
    data object ServidorNoEncontrado : FallaConexion {
        override val mensaje = "No se encuentra el servidor. Revisa tu internet o que el túnel esté activo."
    }

    /** SocketTimeoutException: el servidor no respondió a tiempo. */
    data object TiempoAgotado : FallaConexion {
        override val mensaje = "El servidor tardó demasiado en responder. Inténtalo de nuevo."
    }

    /** Cualquier otra IOException: conexión rechazada o cortada. */
    data object SinRed : FallaConexion {
        override val mensaje = "Sin conexión con el servidor. Los datos pueden no estar actualizados."
    }

    /** 502/503/504: el Gateway respondió, pero el microservicio de atrás está caído. */
    data object ServicioCaido : FallaConexion {
        override val mensaje = "Un servicio del servidor no está disponible en este momento."
    }

    /** JsonParseException / MalformedJsonException: llegó una respuesta que la app no entiende. */
    data object RespuestaInvalida : FallaConexion {
        override val mensaje = "El servidor envió una respuesta inválida. Inténtalo más tarde."
    }
}
