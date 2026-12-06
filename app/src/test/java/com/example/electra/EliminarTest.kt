package com.example.electra

import com.example.electra.data.ProtocolosRepositoryEnMemoria
import com.example.electra.data.PruebasRepositoryEnMemoria
import com.example.electra.data.remote.ArchivosRemoto
import com.example.electra.data.remote.Conexion
import com.example.electra.data.remote.ProtocoloDto
import com.example.electra.data.remote.PruebaDto
import com.example.electra.data.remote.RemotoProtocolosRepository
import com.example.electra.data.remote.RemotoPruebasRepository
import com.example.electra.model.ResultadoEliminacion
import com.example.electra.model.Rol
import com.example.electra.ui.viewmodel.DetalleProtocoloViewModel
import com.example.electra.ui.viewmodel.DetallePruebaViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * ELIMINAR (DELETE) pruebas y protocolos desde la app. Regla, igual en la app y en el servidor:
 * solo quien lo registró o un administrador, y un protocolo formalizado no se borra.
 * Las pruebas "remoto_" usan pruebas-service, protocolos-service y archivos-service falsos.
 */
class EliminarTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private lateinit var pruebasApi: PruebasApiFalsa
    private lateinit var protocolosApi: ProtocolosApiFalsa
    private lateinit var archivosApi: ArchivosApiFalsa
    private lateinit var pruebas: RemotoPruebasRepository
    private lateinit var protocolos: RemotoProtocolosRepository
    private var sesion: String? = "tec"

    @Before
    fun preparar() {
        pruebasApi = PruebasApiFalsa()
        protocolosApi = ProtocolosApiFalsa()
        archivosApi = ArchivosApiFalsa()
        val conexion = Conexion()
        val archivos = ArchivosRemoto(archivosApi, conexion) { byteArrayOf(1) }
        pruebas = RemotoPruebasRepository(pruebasApi, conexion, archivos, { sesion })
        protocolos = RemotoProtocolosRepository(protocolosApi, conexion, usuarioActual = { sesion })
    }

    // Funciones de apoyo: registros ya guardados en el servidor falso
    private fun pruebaEnServidor(id: Long, creadoPor: String, fotoUrl: String? = null) = PruebaDto(
        id = id, equipo = "TR-001", tipoPrueba = "Resistencia de aislamiento", fecha = "23/10/2026", hora = "10:30",
        medicion = "1200", unidad = "MΩ", resultado = "Aprobado", observaciones = "", fotoUrl = fotoUrl,
        latitud = null, longitud = null, creadoPor = creadoPor, creadoEn = 5_000
    ).also { pruebasApi.guardadas += it }

    private fun protocoloEnServidor(id: Long, creadoPor: String, estado: String = "Registrado en terreno") = ProtocoloDto(
        id, "#" + id.toString().padStart(6, '0'), "TR-001", "01/10/2026", estado, "Responsable", "", creadoPor, 5_000
    ).also { protocolosApi.guardados += it }

    // ---------------------------------------------------------------- modelo

    @Test
    fun resultado_seTraduceDesdeElCodigoHttp() {
        assertEquals(ResultadoEliminacion.Eliminado, ResultadoEliminacion.desdeCodigo(204))
        assertEquals(ResultadoEliminacion.Eliminado, ResultadoEliminacion.desdeCodigo(200))
        assertEquals(ResultadoEliminacion.SinPermiso, ResultadoEliminacion.desdeCodigo(403))
        assertEquals(ResultadoEliminacion.Formalizado, ResultadoEliminacion.desdeCodigo(409))
        assertEquals(ResultadoEliminacion.NoExiste, ResultadoEliminacion.desdeCodigo(404))
        assertEquals(ResultadoEliminacion.SinConexion, ResultadoEliminacion.desdeCodigo(500))
        assertEquals(ResultadoEliminacion.SinConexion, ResultadoEliminacion.desdeCodigo(null))
    }

    @Test
    fun resultado_cadaCasoTraeSuPropioMensaje() {
        val mensajes = listOf(
            ResultadoEliminacion.Eliminado, ResultadoEliminacion.SinPermiso, ResultadoEliminacion.Formalizado,
            ResultadoEliminacion.NoExiste, ResultadoEliminacion.SinConexion
        ).map { it.mensaje }

        assertEquals(5, mensajes.distinct().size)
        assertTrue(ResultadoEliminacion.Formalizado.mensaje.contains("formalizado"))
    }

    @Test
    fun rol_elAdministradorEliminaCualquieraYLosDemasSoloLoSuyo() {
        assertTrue(Rol.ADMINISTRADOR.puedeEliminar("otro", "admin"))
        assertTrue(Rol.TECNICO.puedeEliminar("tec", "tec"))
        assertFalse(Rol.TECNICO.puedeEliminar("otro", "tec"))
        assertFalse(Rol.SUPERVISOR.puedeEliminar("tec", "sup"))
        assertFalse(Rol.TECNICO.puedeEliminar(null, null))
        assertFalse(Rol.TECNICO.puedeEliminar("", ""))
    }

    // ---------------------------------------------------------------- pruebas en el servidor

    @Test
    fun remoto_eliminarPruebaPropia_laBorraJuntoConSuFoto() = runBlocking {
        pruebaEnServidor(1, "tec", fotoUrl = "/api/archivos/foto9")
        val prueba = pruebas.buscarPorId(1)!!

        val resultado = pruebas.eliminar(prueba)

        assertEquals(ResultadoEliminacion.Eliminado, resultado)
        assertTrue(pruebasApi.guardadas.isEmpty())
        assertEquals(listOf("foto9"), archivosApi.eliminados)
    }

    @Test
    fun remoto_eliminarPruebaAjena_sinSerAdmin_elServidorLaRechaza() = runBlocking {
        pruebaEnServidor(1, "otro", fotoUrl = "/api/archivos/foto9")

        val resultado = pruebas.eliminar(prueba(1).copy(fotoUri = "http://x/api/archivos/foto9"))

        assertEquals(ResultadoEliminacion.SinPermiso, resultado)
        assertEquals(1, pruebasApi.guardadas.size)
        assertTrue(archivosApi.eliminados.isEmpty()) // la foto no se toca si la prueba no se borró
    }

    @Test
    fun remoto_elAdministrador_eliminaPruebasDeOtros() = runBlocking {
        pruebaEnServidor(1, "tec")
        sesion = "admin"

        assertEquals(ResultadoEliminacion.Eliminado, pruebas.eliminar(prueba(1)))
        assertTrue(pruebasApi.guardadas.isEmpty())
    }

    @Test
    fun remoto_eliminarPrueba_conFotoQueSigueEnElTelefono_noLlamaAArchivos() = runBlocking {
        pruebaEnServidor(1, "tec")

        pruebas.eliminar(prueba(1).copy(fotoUri = "content://fotos/1"))

        assertTrue(archivosApi.eliminados.isEmpty())
    }

    @Test
    fun remoto_eliminarPruebaQueYaNoExiste_avisaQueNoExiste() = runBlocking {
        assertEquals(ResultadoEliminacion.NoExiste, pruebas.eliminar(prueba(99)))
    }

    @Test
    fun remoto_eliminarPrueba_sinConexionOSinSesion() = runBlocking {
        pruebaEnServidor(1, "tec")
        pruebasApi.caido = true
        assertEquals(ResultadoEliminacion.SinConexion, pruebas.eliminar(prueba(1)))

        sesion = null
        assertEquals(ResultadoEliminacion.SinPermiso, pruebas.eliminar(prueba(1)))
    }

    // ---------------------------------------------------------------- protocolos en el servidor

    @Test
    fun remoto_eliminarProtocoloPropio_loBorra() = runBlocking {
        protocoloEnServidor(1, "tec")

        assertEquals(ResultadoEliminacion.Eliminado, protocolos.eliminar("#000001"))
        assertTrue(protocolosApi.guardados.isEmpty())
    }

    @Test
    fun remoto_eliminarProtocoloFormalizado_elServidorLoImpide() = runBlocking {
        protocoloEnServidor(1, "tec", estado = "Formalizado")

        assertEquals(ResultadoEliminacion.Formalizado, protocolos.eliminar("#000001"))
        assertEquals(1, protocolosApi.guardados.size)
    }

    @Test
    fun remoto_eliminarProtocoloAjeno_soloElAdministrador() = runBlocking {
        protocoloEnServidor(1, "otro")
        assertEquals(ResultadoEliminacion.SinPermiso, protocolos.eliminar("#000001"))

        sesion = "admin"
        assertEquals(ResultadoEliminacion.Eliminado, protocolos.eliminar("#000001"))
    }

    @Test
    fun remoto_eliminarProtocolo_sinConexionOSinSesion() = runBlocking {
        protocoloEnServidor(1, "tec")
        protocolosApi.caido = true
        assertEquals(ResultadoEliminacion.SinConexion, protocolos.eliminar("#000001"))

        sesion = null
        assertEquals(ResultadoEliminacion.SinPermiso, protocolos.eliminar("#000001"))
    }

    // ---------------------------------------------------------------- repositorios en memoria

    @Test
    fun memoria_eliminaPruebasYProtocolosComoElServidor() = runBlocking {
        val enMemoria = PruebasRepositoryEnMemoria(listOf(prueba(1)))
        assertEquals(ResultadoEliminacion.Eliminado, enMemoria.eliminar(prueba(1)))
        assertEquals(ResultadoEliminacion.NoExiste, enMemoria.eliminar(prueba(1)))

        val protocolosEnMemoria = ProtocolosRepositoryEnMemoria(
            listOf(protocolo(1, "#000001"), protocolo(2, "#000002", estado = "Formalizado"))
        )
        assertEquals(ResultadoEliminacion.Eliminado, protocolosEnMemoria.eliminar("#000001"))
        assertEquals(ResultadoEliminacion.Formalizado, protocolosEnMemoria.eliminar("#000002"))
        assertEquals(ResultadoEliminacion.NoExiste, protocolosEnMemoria.eliminar("#000009"))
    }

    // ---------------------------------------------------------------- detalle de prueba

    private fun detallePrueba(rol: Rol) = DetallePruebaViewModel(pruebas, 1, obtenerRol = { rol }, usuarioActual = { sesion })

    @Test
    fun detallePrueba_tecnicoConPruebaPropia_laElimina() {
        pruebaEnServidor(1, "tec")
        val viewModel = detallePrueba(Rol.TECNICO)
        assertTrue(viewModel.uiState.value.puedeEliminar)

        viewModel.eliminar()

        assertTrue(viewModel.uiState.value.eliminado)
        assertFalse(viewModel.uiState.value.eliminando)
        assertNull(viewModel.uiState.value.errorEliminar)
        assertTrue(pruebasApi.guardadas.isEmpty())
    }

    @Test
    fun detallePrueba_supervisorConPruebaAjena_noVeElBotonNiPuedeEliminar() {
        pruebaEnServidor(1, "tec")
        sesion = "sup"
        val viewModel = detallePrueba(Rol.SUPERVISOR)

        assertFalse(viewModel.uiState.value.puedeEliminar)
        viewModel.eliminar()

        assertFalse(viewModel.uiState.value.eliminado)
        assertEquals(1, pruebasApi.guardadas.size)
    }

    @Test
    fun detallePrueba_administrador_eliminaLaDeOtro() {
        pruebaEnServidor(1, "tec")
        sesion = "admin"
        val viewModel = detallePrueba(Rol.ADMINISTRADOR)

        viewModel.eliminar()

        assertTrue(viewModel.uiState.value.eliminado)
    }

    @Test
    fun detallePrueba_siElServidorNoResponde_muestraElMotivoYNoCierra() {
        pruebaEnServidor(1, "tec")
        val viewModel = detallePrueba(Rol.TECNICO)
        pruebasApi.caido = true

        viewModel.eliminar()

        assertFalse(viewModel.uiState.value.eliminado)
        assertEquals(ResultadoEliminacion.SinConexion.mensaje, viewModel.uiState.value.errorEliminar)

        viewModel.errorEliminarVisto()
        assertNull(viewModel.uiState.value.errorEliminar)
    }

    @Test
    fun detallePrueba_sinRolNiSesion_noPermiteEliminar() {
        val viewModel = DetallePruebaViewModel(PruebasRepositoryEnMemoria(listOf(prueba(1))), 1)

        assertFalse(viewModel.uiState.value.puedeEliminar)
    }

    // ---------------------------------------------------------------- detalle de protocolo

    private fun detalleProtocolo(rol: Rol) =
        DetalleProtocoloViewModel(protocolos, pruebas, "#000001", { sesion }) { rol }.apply { cargar() }

    @Test
    fun detalleProtocolo_creadorConProtocoloEnTerreno_loElimina() {
        protocoloEnServidor(1, "tec")
        val viewModel = detalleProtocolo(Rol.TECNICO)
        assertTrue(viewModel.uiState.value.puedeEliminar)

        viewModel.eliminar()

        assertTrue(viewModel.uiState.value.eliminado)
        assertTrue(protocolosApi.guardados.isEmpty())
    }

    @Test
    fun detalleProtocolo_formalizado_nadiePuedeEliminarlo() {
        protocoloEnServidor(1, "tec", estado = "Formalizado")
        sesion = "admin"

        assertFalse(detalleProtocolo(Rol.ADMINISTRADOR).uiState.value.puedeEliminar)
    }

    @Test
    fun detalleProtocolo_supervisorNoEliminaElDeOtro_peroElAdministradorSi() {
        protocoloEnServidor(1, "tec")
        sesion = "sup"
        assertFalse(detalleProtocolo(Rol.SUPERVISOR).uiState.value.puedeEliminar)

        sesion = "admin"
        assertTrue(detalleProtocolo(Rol.ADMINISTRADOR).uiState.value.puedeEliminar)
    }

    @Test
    fun detalleProtocolo_siOtroLoFormalizoAntes_muestraPorQueNoSePudo() {
        protocoloEnServidor(1, "tec")
        val viewModel = detalleProtocolo(Rol.TECNICO)
        // Mientras el técnico tenía la pantalla abierta, un supervisor lo formalizó.
        protocolosApi.guardados[0] = protocolosApi.guardados[0].copy(estado = "Formalizado")

        viewModel.eliminar()

        assertFalse(viewModel.uiState.value.eliminado)
        assertEquals(ResultadoEliminacion.Formalizado.mensaje, viewModel.uiState.value.errorEliminar)

        viewModel.errorEliminarVisto()
        assertNull(viewModel.uiState.value.errorEliminar)
    }
}
