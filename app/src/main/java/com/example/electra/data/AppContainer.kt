package com.example.electra.data

import android.content.Context
import androidx.core.net.toUri
import com.example.electra.data.remote.ArchivosApi
import com.example.electra.data.remote.ArchivosRemoto
import com.example.electra.data.remote.Conexion
import com.example.electra.data.remote.ConfiguracionApi
import com.example.electra.data.remote.ProtocolosApi
import com.example.electra.data.remote.PruebasApi
import com.example.electra.data.remote.RemotoClimaRepository
import com.example.electra.data.remote.RemotoProtocolosRepository
import com.example.electra.data.remote.RemotoPruebasRepository
import com.example.electra.data.remote.RemotoUsuariosRepository
import com.example.electra.data.remote.UsuariosApi
import com.example.electra.data.local.ElectraDatabase
import com.example.electra.data.local.RoomPendientesRepository
import com.example.electra.device.ArchivosEvidencia
import com.example.electra.device.ProveedorUbicacion
import com.example.electra.device.ProveedorUbicacionAndroid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Crea los repositorios que usa toda la app. Los ViewModels solo conocen las interfaces
 * (UsuariosRepository, PruebasRepository...), así que pasar de SQLite a los microservicios
 * se hizo cambiando las implementaciones aquí, sin tocar las pantallas.
 *
 * - En el servidor (Retrofit): usuarios, pruebas, protocolos y fotos.
 * - En el teléfono (SharedPreferences): la sesión abierta y el tema (son de este dispositivo, no de la cuenta).
 * - En el teléfono (Room, "electra.db"): las pruebas registradas sin conexión, hasta que se envían.
 */
class AppContainer(context: Context) {

    private val contexto = context.applicationContext

    /** Para tareas que no dependen de una pantalla (p. ej. borrar una foto vieja del servidor). */
    private val alcanceApp = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Avisa a la interfaz cuando el servidor no responde. */
    val conexion = Conexion()

    val sesion: SesionRepository by lazy { SesionPreferencias(contexto) }
    val ajustes: AjustesRepository by lazy { AjustesPreferencias(contexto) }

    private val retrofit get() = ConfiguracionApi.retrofit

    private val archivosRemoto by lazy {
        ArchivosRemoto(retrofit.create(ArchivosApi::class.java), conexion, leerLocal = ::leerArchivoLocal)
    }

    val usuarios: UsuariosRepository by lazy {
        RemotoUsuariosRepository(
            retrofit.create(UsuariosApi::class.java), conexion, archivosRemoto, eliminarLocal = ::eliminarArchivoLocal
        )
    }

    val pruebas: PruebasRepository by lazy {
        RemotoPruebasRepository(
            retrofit.create(PruebasApi::class.java), conexion, archivosRemoto,
            usuarioActual = sesion::usuarioActual, eliminarLocal = ::eliminarArchivoLocal
        )
    }

    private val protocolosApi by lazy { retrofit.create(ProtocolosApi::class.java) }

    val protocolos: ProtocolosRepository by lazy {
        RemotoProtocolosRepository(protocolosApi, conexion, usuarioActual = sesion::usuarioActual)
    }

    /** Base de datos local (Room). Se abre la primera vez que se usa. */
    private val baseLocal by lazy { ElectraDatabase.crear(contexto) }

    val pendientes: PendientesRepository by lazy { RoomPendientesRepository(baseLocal.pruebasPendientes()) }

    val envioPendientes by lazy { EnvioPendientes(pendientes, pruebas) }

    init {
        // Mientras se muestre "sin conexión", cada 10 s se hace una consulta liviana al Gateway
        // (el próximo número de protocolo, que no necesita sesión). Al responder, el aviso se apaga solo.
        conexion.vigilar(alcanceApp) { conexion.llamar { protocolosApi.siguienteNumero() } }

        // Al volver la conexión se envían solas las pruebas que quedaron guardadas en el teléfono.
        alcanceApp.launch {
            conexion.reconexiones.drop(1).collect {
                sesion.usuarioActual()?.let { envioPendientes.enviar(it) }
            }
        }
    }

    val ubicacion: ProveedorUbicacion by lazy { ProveedorUbicacionAndroid(contexto) }

    /** API externa (Open-Meteo): no pasa por el API Gateway ni por nuestros microservicios. */
    val clima: ClimaRepository by lazy { RemotoClimaRepository.crear() }

    /**
     * Borra una foto que ya no se usa (p. ej. la foto de perfil anterior), esté en el teléfono o en el
     * servidor. Así los ViewModels no dependen de Context ni de Retrofit.
     */
    val eliminarArchivo: (String) -> Unit = { uri ->
        if (archivosRemoto.esLocal(uri)) {
            eliminarArchivoLocal(uri)
        } else {
            val usuario = sesion.usuarioActual()
            if (usuario != null) alcanceApp.launch { archivosRemoto.eliminar(uri, usuario) }
        }
    }

    private fun leerArchivoLocal(uri: String): ByteArray? =
        runCatching { contexto.contentResolver.openInputStream(uri.toUri())?.use { it.readBytes() } }.getOrNull()

    private fun eliminarArchivoLocal(uri: String) = ArchivosEvidencia.eliminar(contexto, uri)
}
