package com.example.electra.data.remote

import android.util.Log
import com.example.electra.model.FallaConexion
import com.google.gson.JsonParseException
import com.google.gson.stream.MalformedJsonException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Estado de la comunicación con el servidor, para mostrar un aviso en toda la app.
 *
 * Los repositorios remotos hacen cada llamada con [llamar]: si falla, captura la excepción
 * específica, guarda el motivo en [falla] (el aviso rojo muestra su mensaje) y devuelve null en vez
 * de dejar que la excepción cierre la app. Apenas una llamada vuelve a responder, el aviso desaparece.
 */
class Conexion {

    private val _falla = MutableStateFlow<FallaConexion?>(null)

    /** Motivo de la última falla, o null si el servidor está respondiendo. */
    val falla: StateFlow<FallaConexion?> = _falla.asStateFlow()

    private val _sinConexion = MutableStateFlow(false)
    val sinConexion: StateFlow<Boolean> = _sinConexion.asStateFlow()

    /**
     * Cuántas veces volvió la conexión después de perderse. Las pantallas lo observan para recargar
     * sus datos al reconectar (lo que mostraban sin conexión estaba vacío o desactualizado).
     */
    private val _reconexiones = MutableStateFlow(0)
    val reconexiones: StateFlow<Int> = _reconexiones.asStateFlow()

    /**
     * Las subclases van antes que IOException: Kotlin usa el primer catch que calza, así cada
     * caso tiene su propio mensaje. CancellationException no se captura (la corrutina debe poder cancelarse).
     */
    suspend fun <T> llamar(llamada: suspend () -> Response<T>): Response<T>? =
        try {
            llamada().also { respuesta ->
                cambiarEstado(if (respuesta.code() in 502..504) FallaConexion.ServicioCaido else null)
            }
        } catch (e: UnknownHostException) {
            fallo(FallaConexion.ServidorNoEncontrado, e)
        } catch (e: SocketTimeoutException) {
            fallo(FallaConexion.TiempoAgotado, e)
        } catch (e: MalformedJsonException) {
            fallo(FallaConexion.RespuestaInvalida, e)
        } catch (e: IOException) {
            fallo(FallaConexion.SinRed, e)
        } catch (e: JsonParseException) {
            // No es IOException: sin este catch, un JSON con otra forma cerraría la app.
            fallo(FallaConexion.RespuestaInvalida, e)
        }

    private fun fallo(motivo: FallaConexion, e: Exception): Nothing? {
        // Queda en Logcat (filtro "Electra") para saber exactamente qué pasó.
        // runCatching: en las pruebas unitarias Log no existe y lanzaría una excepción.
        runCatching { Log.w("Electra", "Falla con el servidor (${motivo.javaClass.simpleName}): ${e.javaClass.simpleName}: ${e.message}") }
        cambiarEstado(motivo)
        return null
    }

    private fun cambiarEstado(motivo: FallaConexion?) {
        val caido = motivo != null
        if (_sinConexion.value && !caido) _reconexiones.value++
        _falla.value = motivo
        _sinConexion.value = caido
    }

    /**
     * Reintento automático: mientras [sinConexion] sea true, ejecuta [ping] cada [intervaloMs].
     * [ping] debe llamar al servidor con [llamar]; cuando responda, el aviso se apaga y se dejan de
     * hacer reintentos (con conexión no hay llamadas extra). Si se vuelve a caer, empieza de nuevo.
     */
    fun vigilar(alcance: CoroutineScope, intervaloMs: Long = 10_000, ping: suspend () -> Unit): Job =
        alcance.launch {
            // collectLatest cancela el ciclo de reintentos apenas el estado cambia a "con conexión".
            sinConexion.collectLatest { caido ->
                while (caido) {
                    delay(intervaloMs)
                    ping()
                }
            }
        }
}

/** true si el servidor respondió con el código esperado (p. ej. 201 al crear). */
fun Response<*>?.respondio(codigo: Int): Boolean = this?.code() == codigo

/** El cuerpo solo si la respuesta fue exitosa (2xx). */
fun <T> Response<T>?.cuerpo(): T? = this?.takeIf { it.isSuccessful }?.body()
