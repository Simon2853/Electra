package com.example.electra.data

/**
 * Misma regla que usuarios-service (service/LimiteIntentos.kt): tras [MAX_INTENTOS] respuestas
 * incorrectas seguidas, el login queda bloqueado [BLOQUEO_MS]. Lo usa el repositorio en memoria
 * (vistas previas y pruebas); con el servidor real, quien bloquea es el backend.
 */
class LimiteIntentos(private val reloj: () -> Long = System::currentTimeMillis) {

    private data class Registro(val fallos: Int = 0, val bloqueadoHasta: Long = 0)

    private val registros = mutableMapOf<String, Registro>()

    /** Segundos que faltan para desbloquear (0 si no está bloqueado), redondeados hacia arriba. */
    fun segundosBloqueo(usuario: String): Long {
        val restante = (registros[clave(usuario)]?.bloqueadoHasta ?: 0) - reloj()
        return if (restante > 0) (restante + 999) / 1000 else 0
    }

    /** Suma un fallo y devuelve cuántos intentos quedan; con 0 el login queda bloqueado. */
    fun registrarFallo(usuario: String): Int {
        val previo = registros[clave(usuario)]
            ?.takeIf { it.bloqueadoHasta == 0L || it.bloqueadoHasta > reloj() } ?: Registro()
        val fallos = previo.fallos + 1
        registros[clave(usuario)] =
            if (fallos >= MAX_INTENTOS) Registro(fallos, reloj() + BLOQUEO_MS) else Registro(fallos)
        return (MAX_INTENTOS - fallos).coerceAtLeast(0)
    }

    fun reiniciar(usuario: String) {
        registros.remove(clave(usuario))
    }

    private fun clave(usuario: String) = usuario.trim().lowercase()

    companion object {
        const val MAX_INTENTOS = 5
        const val BLOQUEO_MS = 15 * 60 * 1000L
    }
}
