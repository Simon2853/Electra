package com.example.electra

import com.example.electra.data.remote.Conexion
import com.example.electra.data.remote.RemotoClimaRepository
import com.example.electra.model.FallaConexion
import com.google.gson.JsonSyntaxException
import com.google.gson.stream.MalformedJsonException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * MANEJO DE EXCEPCIONES en la comunicación con el servidor (Conexion.llamar).
 * Se simula cada error lanzando la excepción real que lanzaría Retrofit/OkHttp/Gson, y se comprueba:
 * 1) que la app NO se cae (llamar devuelve null en vez de propagar la excepción),
 * 2) que se identifica el motivo correcto (FallaConexion), que es el mensaje que ve el usuario.
 */
class ExcepcionesTest {

    private lateinit var conexion: Conexion

    @Before
    fun preparar() {
        conexion = Conexion()
    }

    /** Ejecuta una llamada que lanza [error] y devuelve lo que respondió llamar. */
    private fun llamarConError(error: Exception): Response<String>? = runBlocking {
        conexion.llamar<String> { throw error }
    }

    @Test
    fun servidorNoEncontrado_noCaeLaApp_yMuestraQueNoSeEncuentra() {
        assertNull(llamarConError(UnknownHostException("zn6r5l5v-8080.brs.devtunnels.ms")))
        assertEquals(FallaConexion.ServidorNoEncontrado, conexion.falla.value)
        assertTrue(conexion.sinConexion.value)
    }

    @Test
    fun tiempoAgotado_muestraQueTardoDemasiado() {
        assertNull(llamarConError(SocketTimeoutException("timeout")))
        assertEquals(FallaConexion.TiempoAgotado, conexion.falla.value)
        assertTrue(conexion.sinConexion.value)
    }

    @Test
    fun conexionRechazada_esOtraIOException_yMuestraSinConexion() {
        assertNull(llamarConError(ConnectException("Connection refused")))
        assertEquals(FallaConexion.SinRed, conexion.falla.value)
    }

    @Test
    fun ioExceptionGenerica_muestraSinConexion() {
        assertNull(llamarConError(IOException("unexpected end of stream")))
        assertEquals(FallaConexion.SinRed, conexion.falla.value)
    }

    @Test
    fun jsonMalFormado_esIOException_peroSeIdentificaComoRespuestaInvalida() {
        // MalformedJsonException hereda de IOException: su catch va antes para no confundirla con "sin red".
        assertNull(llamarConError(MalformedJsonException("Unterminated object")))
        assertEquals(FallaConexion.RespuestaInvalida, conexion.falla.value)
    }

    @Test
    fun jsonConOtraForma_noEsIOException_yAunAsiNoCaeLaApp() {
        // JsonSyntaxException es una RuntimeException: antes de este cambio cerraba la app.
        assertNull(llamarConError(JsonSyntaxException("Expected BEGIN_OBJECT but was STRING")))
        assertEquals(FallaConexion.RespuestaInvalida, conexion.falla.value)
    }

    @Test
    fun excepcionNoPrevista_noSeOcultaYSePropaga() {
        // Solo se capturan los errores esperables de red y de formato; un error de programación
        // (p. ej. IllegalStateException) debe verse, no esconderse como "sin conexión".
        val lanzada = runCatching { llamarConError(IllegalStateException("error del programador")) }.exceptionOrNull()
        assertTrue(lanzada is IllegalStateException)
        assertNull(conexion.falla.value)
    }

    @Test
    fun gatewaySinMicroservicio_502_503_504_muestraServicioCaido() = runBlocking {
        for (codigo in listOf(502, 503, 504)) {
            val respuesta = conexion.llamar { errorHttp<String>(codigo) }
            assertNotNull("Con $codigo el servidor sí respondió", respuesta)
            assertEquals(FallaConexion.ServicioCaido, conexion.falla.value)
        }
    }

    @Test
    fun erroresDeNegocio_403_404_409_noSonFallasDeConexion() = runBlocking {
        for (codigo in listOf(400, 403, 404, 409)) {
            conexion.llamar { errorHttp<String>(codigo) }
            assertNull("$codigo lo maneja cada pantalla con su mensaje", conexion.falla.value)
            assertFalse(conexion.sinConexion.value)
        }
    }

    @Test
    fun alVolverLaConexion_seBorraElMotivo_yCuentaUnaReconexion() = runBlocking {
        llamarConError(SocketTimeoutException())
        assertEquals(0, conexion.reconexiones.value)

        val respuesta = conexion.llamar { respuesta(200, "ok") }

        assertEquals("ok", respuesta?.body())
        assertNull(conexion.falla.value)
        assertFalse(conexion.sinConexion.value)
        assertEquals(1, conexion.reconexiones.value)
    }

    @Test
    fun cadaFallaTieneSuPropioMensaje() {
        val fallas = listOf(
            FallaConexion.ServidorNoEncontrado, FallaConexion.TiempoAgotado, FallaConexion.SinRed,
            FallaConexion.ServicioCaido, FallaConexion.RespuestaInvalida
        )
        assertEquals(fallas.size, fallas.map { it.mensaje }.toSet().size)
        assertTrue(fallas.all { it.mensaje.isNotBlank() })
    }

    // ---------- API externa (Open-Meteo): un error no debe afectar a la app ----------

    private fun climaQueLanza(error: Exception) = RemotoClimaRepository(OpenMeteoFalsa { throw error })

    @Test
    fun clima_sinRed_devuelveNull() = runBlocking {
        assertNull(climaQueLanza(UnknownHostException()).actual(-33.4, -70.6))
    }

    @Test
    fun clima_respuestaConOtroFormato_devuelveNull_sinCerrarLaApp() = runBlocking {
        assertNull(climaQueLanza(JsonSyntaxException("formato distinto")).actual(-33.4, -70.6))
    }
}
