package com.example.electra

import com.example.electra.data.EnvioPendientes
import com.example.electra.data.PendientesEnMemoria
import com.example.electra.data.PendientesRepository
import com.example.electra.data.ProtocolosRepositoryEnMemoria
import com.example.electra.data.PruebasRepositoryEnMemoria
import com.example.electra.data.ResultadoEnvio
import com.example.electra.data.SesionEnMemoria
import com.example.electra.data.UsuariosRepositoryEnMemoria
import com.example.electra.data.local.PruebaPendienteDao
import com.example.electra.data.local.PruebaPendienteEntity
import com.example.electra.data.local.RoomPendientesRepository
import com.example.electra.data.local.aEntidad
import com.example.electra.data.local.aModelo
import com.example.electra.data.remote.ArchivosRemoto
import com.example.electra.data.remote.Conexion
import com.example.electra.data.remote.RemotoPruebasRepository
import com.example.electra.device.Coordenadas
import com.example.electra.device.ResultadoUbicacion
import com.example.electra.ui.viewmodel.HomeViewModel
import com.example.electra.ui.viewmodel.PendientesViewModel
import com.example.electra.ui.viewmodel.RegistrarPruebaViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * PERSISTENCIA LOCAL (Room): pruebas registradas sin conexión que quedan en el teléfono hasta
 * enviarse. Se prueba el ViewModel que las guarda, el envío al servidor (falso), la pantalla de
 * pendientes, el resumen del Home y el repositorio de Room con un DAO falso (el DAO real lo
 * genera Room y necesita un dispositivo Android).
 */
class PendientesTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val santiago = Coordenadas(-33.45, -70.66)

    private lateinit var api: PruebasApiFalsa
    private lateinit var conexion: Conexion
    private lateinit var remoto: RemotoPruebasRepository
    private lateinit var pendientes: PendientesEnMemoria
    private var sesionActual: String? = "tec"

    @Before
    fun preparar() {
        api = PruebasApiFalsa()
        conexion = Conexion()
        val archivos = ArchivosRemoto(ArchivosApiFalsa(), conexion) { byteArrayOf(1, 2, 3) }
        remoto = RemotoPruebasRepository(api, conexion, archivos, { sesionActual })
        pendientes = PendientesEnMemoria(reloj = { 1_000 })
    }

    // Función de apoyo: formulario de prueba completo y válido, conectado al servidor falso
    private fun formularioCompleto(
        pruebas: com.example.electra.data.PruebasRepository = remoto,
        repositorioLocal: PendientesRepository? = pendientes
    ) = RegistrarPruebaViewModel(
        pruebas,
        { ResultadoUbicacion.Exito(santiago) },
        "TR-001",
        pendientes = repositorioLocal,
        sinConexion = { conexion.sinConexion.value },
        usuarioActual = { sesionActual }
    ).apply { onMedicionChange("1500") }

    // ---------------------------------------------------------------- guardar sin conexión

    @Test
    fun registrar_sinConexion_guardaLaPruebaEnElTelefono() = runBlocking {
        api.caido = true
        val viewModel = formularioCompleto()

        viewModel.guardar()

        val estado = viewModel.uiState.value
        assertTrue(estado.guardadaEnTelefono)
        assertFalse(estado.errorAlGuardar)
        assertNull(estado.idGuardado)
        val guardada = pendientes.listar("tec").single()
        assertEquals("TR-001", guardada.prueba.equipo)
        assertEquals("1500", guardada.prueba.medicion)
        assertEquals("tec", guardada.usuario)
    }

    @Test
    fun registrar_conConexion_seEnviaAlServidorYNoQuedaEnElTelefono() = runBlocking {
        val viewModel = formularioCompleto()

        viewModel.guardar()

        assertEquals(1L, viewModel.uiState.value.idGuardado)
        assertFalse(viewModel.uiState.value.guardadaEnTelefono)
        assertTrue(pendientes.listar("tec").isEmpty())
    }

    @Test
    fun registrar_rechazadaPorElServidor_noSeGuardaEnElTelefono() = runBlocking {
        // El servidor respondió (hay conexión) pero no la aceptó: reintentarla daría el mismo error.
        val rechaza = object : com.example.electra.data.PruebasRepository by PruebasRepositoryEnMemoria() {
            override suspend fun insertar(prueba: com.example.electra.model.Prueba): Long? = null
        }
        val viewModel = formularioCompleto(pruebas = rechaza)

        viewModel.guardar()

        assertTrue(viewModel.uiState.value.errorAlGuardar)
        assertFalse(viewModel.uiState.value.guardadaEnTelefono)
        assertTrue(pendientes.todas.isEmpty())
    }

    @Test
    fun registrar_sinConexionNiSesion_muestraErrorSinGuardar() = runBlocking {
        api.caido = true
        sesionActual = null
        val viewModel = formularioCompleto()

        viewModel.guardar()

        assertTrue(viewModel.uiState.value.errorAlGuardar)
        assertTrue(pendientes.todas.isEmpty())
    }

    @Test
    fun registrar_sinRepositorioLocal_secomportaComoAntes() {
        api.caido = true
        val viewModel = formularioCompleto(repositorioLocal = null)

        viewModel.guardar()

        assertTrue(viewModel.uiState.value.errorAlGuardar)
        assertFalse(viewModel.uiState.value.guardadaEnTelefono)
    }

    @Test
    fun guardadoConsumido_limpiaElAvisoDeGuardadaEnTelefono() {
        api.caido = true
        val viewModel = formularioCompleto()
        viewModel.guardar()

        viewModel.guardadoConsumido()

        assertFalse(viewModel.uiState.value.guardadaEnTelefono)
    }

    // ---------------------------------------------------------------- envío de pendientes

    @Test
    fun enviar_conConexion_lasMandaEnOrdenYLasBorraDelTelefono() = runBlocking {
        pendientes.guardar(prueba(equipo = "TR-001"), "tec")
        pendientes.guardar(prueba(equipo = "TR-002"), "tec")

        val resultado = EnvioPendientes(pendientes, remoto).enviar("tec")

        assertEquals(ResultadoEnvio(enviadas = 2, fallidas = 0), resultado)
        assertEquals(listOf("TR-001", "TR-002"), api.guardadas.map { it.equipo })
        assertEquals(listOf("tec", "tec"), api.guardadas.map { it.creadoPor })
        assertTrue(pendientes.listar("tec").isEmpty())
    }

    @Test
    fun enviar_sinConexion_lasConservaConUnIntentoMas() = runBlocking {
        pendientes.guardar(prueba(), "tec")
        api.caido = true

        val resultado = EnvioPendientes(pendientes, remoto).enviar("tec")

        assertEquals(ResultadoEnvio(enviadas = 0, fallidas = 1), resultado)
        assertEquals(1, pendientes.listar("tec").single().intentos)
    }

    @Test
    fun enviar_soloMandaLasDelUsuarioIndicado() = runBlocking {
        pendientes.guardar(prueba(equipo = "TR-001"), "tec")
        pendientes.guardar(prueba(equipo = "TR-009"), "otro")

        EnvioPendientes(pendientes, remoto).enviar("tec")

        assertEquals(listOf("TR-001"), api.guardadas.map { it.equipo })
        assertEquals(1, pendientes.listar("otro").size)
    }

    @Test
    fun resultadoEnvio_nada_soloCuandoNoHabiaPendientes() {
        assertTrue(ResultadoEnvio(0, 0).nada)
        assertFalse(ResultadoEnvio(0, 1).nada)
    }

    // ---------------------------------------------------------------- pantalla de pendientes

    private fun pantalla(sesion: String? = "tec") =
        PendientesViewModel(pendientes, EnvioPendientes(pendientes, remoto), SesionEnMemoria(sesion))

    @Test
    fun pantalla_muestraSoloLasPendientesDelUsuario() = runBlocking {
        pendientes.guardar(prueba(equipo = "TR-001"), "tec")
        pendientes.guardar(prueba(equipo = "TR-009"), "otro")

        val estado = pantalla().uiState.value

        assertFalse(estado.cargando)
        assertEquals(listOf("TR-001"), estado.pendientes.map { it.prueba.equipo })
        assertFalse(estado.vacia)
    }

    @Test
    fun pantalla_seActualizaSolaAlGuardarOtra() = runBlocking {
        val viewModel = pantalla()
        assertTrue(viewModel.uiState.value.vacia)

        pendientes.guardar(prueba(), "tec")

        assertEquals(1, viewModel.uiState.value.pendientes.size)
    }

    @Test
    fun pantalla_enviarAhora_vaciaLaListaYMuestraElResultado() = runBlocking {
        pendientes.guardar(prueba(), "tec")
        val viewModel = pantalla()

        viewModel.enviarAhora()

        val estado = viewModel.uiState.value
        assertEquals(ResultadoEnvio(1, 0), estado.resultado)
        assertFalse(estado.enviando)
        assertTrue(estado.vacia)
        assertEquals(1, api.guardadas.size)

        viewModel.mensajeVisto()
        assertNull(viewModel.uiState.value.resultado)
    }

    @Test
    fun pantalla_enviarAhoraSinConexion_lasMantieneYAvisa() = runBlocking {
        pendientes.guardar(prueba(), "tec")
        api.caido = true
        val viewModel = pantalla()

        viewModel.enviarAhora()

        assertEquals(ResultadoEnvio(0, 1), viewModel.uiState.value.resultado)
        assertEquals(1, viewModel.uiState.value.pendientes.single().intentos)
    }

    @Test
    fun pantalla_descartar_laBorraDelTelefonoSinEnviarla() = runBlocking {
        val id = pendientes.guardar(prueba(), "tec")
        val viewModel = pantalla()

        viewModel.descartar(id)

        assertTrue(viewModel.uiState.value.vacia)
        assertTrue(api.guardadas.isEmpty())
    }

    @Test
    fun pantalla_sinSesion_quedaVaciaYNoEnvia() = runBlocking {
        pendientes.guardar(prueba(), "tec")
        val viewModel = pantalla(sesion = null)

        viewModel.enviarAhora()

        assertTrue(viewModel.uiState.value.vacia)
        assertNull(viewModel.uiState.value.resultado)
    }

    // ---------------------------------------------------------------- Home

    @Test
    fun home_muestraCuantasPruebasQuedanSinEnviar() = runBlocking {
        pendientes.guardar(prueba(), "tec")
        pendientes.guardar(prueba(), "tec")
        val home = HomeViewModel(
            PruebasRepositoryEnMemoria(), ProtocolosRepositoryEnMemoria(), UsuariosRepositoryEnMemoria(),
            SesionEnMemoria("tec"), pendientes
        )

        home.cargar()

        assertEquals(2, home.uiState.value.pruebasSinEnviar)
    }

    // ---------------------------------------------------------------- repositorio Room

    /** DAO falso: guarda las filas en una lista, como haría la tabla de SQLite. */
    private class DaoFalso : PruebaPendienteDao {
        val filas = MutableStateFlow<List<PruebaPendienteEntity>>(emptyList())
        private var siguienteId = 1L

        override suspend fun insertar(pendiente: PruebaPendienteEntity): Long {
            val id = siguienteId++
            filas.value = filas.value + pendiente.copy(id = id)
            return id
        }

        override fun observar(usuario: String): Flow<List<PruebaPendienteEntity>> =
            filas.map { lista -> lista.filter { it.usuario == usuario }.sortedByDescending { it.guardadaEn } }

        override suspend fun listar(usuario: String) = filas.value.filter { it.usuario == usuario }.sortedBy { it.guardadaEn }

        override suspend fun sumarIntento(id: Long): Int {
            if (filas.value.none { it.id == id }) return 0
            filas.value = filas.value.map { if (it.id == id) it.copy(intentos = it.intentos + 1) else it }
            return 1
        }

        override suspend fun eliminar(id: Long): Int {
            val antes = filas.value.size
            filas.value = filas.value.filterNot { it.id == id }
            return antes - filas.value.size
        }
    }

    @Test
    fun room_guardar_convierteLaPruebaEnUnaFilaConUsuarioYHora() = runBlocking {
        val dao = DaoFalso()
        val repositorio = RoomPendientesRepository(dao, reloj = { 42 })

        val id = repositorio.guardar(prueba(medicion = "980").copy(latitud = -33.4, longitud = -70.6), " tec ")

        val fila = dao.filas.value.single()
        assertEquals(1L, id)
        assertEquals("tec", fila.usuario)
        assertEquals(42L, fila.guardadaEn)
        assertEquals("980", fila.medicion)
        assertEquals(-33.4, fila.latitud!!, 0.0)
        assertEquals(0, fila.intentos)
    }

    @Test
    fun room_listarYObservar_devuelvenElModeloDeLaApp() = runBlocking {
        val repositorio = RoomPendientesRepository(DaoFalso(), reloj = { 7 })
        repositorio.guardar(prueba(equipo = "TR-003"), "tec")

        val listada = repositorio.listar("tec").single()
        val observada = repositorio.observar("tec").first().single()

        assertEquals("TR-003", listada.prueba.equipo)
        assertEquals("tec", listada.prueba.creadoPor)
        assertEquals(7L, listada.guardadaEn)
        assertEquals(listada, observada)
    }

    @Test
    fun room_registrarIntentoYEliminar_informanSiLaFilaExistia() = runBlocking {
        val repositorio = RoomPendientesRepository(DaoFalso())
        val id = repositorio.guardar(prueba(), "tec")

        assertTrue(repositorio.registrarIntento(id))
        assertEquals(1, repositorio.listar("tec").single().intentos)
        assertTrue(repositorio.eliminar(id))
        assertFalse(repositorio.eliminar(id))
        assertFalse(repositorio.registrarIntento(id))
    }

    @Test
    fun entidad_idaYVuelta_conservaTodosLosDatos() {
        val original = prueba(medicion = "15").copy(
            observaciones = "Humedad alta", fotoUri = "content://foto/1", latitud = 1.5, longitud = 2.5
        )

        val modelo = original.aEntidad("tec", guardadaEn = 99).copy(id = 5, intentos = 2).aModelo()

        assertEquals(original.copy(creadoPor = "tec"), modelo.prueba)
        assertEquals(5L, modelo.id)
        assertEquals(2, modelo.intentos)
        assertEquals(99L, modelo.guardadaEn)
    }
}
