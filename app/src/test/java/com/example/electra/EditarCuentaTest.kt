package com.example.electra

import com.example.electra.data.SesionEnMemoria
import com.example.electra.data.UsuariosRepositoryEnMemoria
import com.example.electra.data.remote.ArchivosRemoto
import com.example.electra.data.remote.Conexion
import com.example.electra.data.remote.RemotoUsuariosRepository
import com.example.electra.model.ResultadoEdicionCuenta
import com.example.electra.model.Rol
import com.example.electra.ui.viewmodel.EditarCuentaViewModel
import com.example.electra.validation.Validaciones
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * EDITAR CUENTA: el administrador cambia el usuario (login), el nombre y la contraseña de una cuenta,
 * y después esa persona inicia sesión con los datos nuevos.
 * Las pruebas "remoto_" usan un usuarios-service falso.
 */
class EditarCuentaTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private lateinit var usuarios: UsuariosRepositoryEnMemoria
    private lateinit var sesion: SesionEnMemoria

    @Before
    fun preparar() {
        usuarios = UsuariosRepositoryEnMemoria(rolesIniciales = mapOf("admin" to Rol.ADMINISTRADOR))
        runBlocking {
            usuarios.registrar("Admin Electra", "admin", "Admin#2026x")
            usuarios.registrar("Camila Rojas", "camila", "Segura#2026")
            usuarios.registrar("Pedro Soto", "pedro", "Pedro#2026x")
            usuarios.registrar("Pedro Soto", "pedro@demo.cl", "Pedro#2026x")
        }
        sesion = SesionEnMemoria("admin")
    }

    // Función de apoyo (no es una prueba: no tiene @Test)
    private fun editar(objetivo: String = "camila") = EditarCuentaViewModel(usuarios, sesion, objetivo)

    @Test
    fun alAbrir_muestraElNombreYElUsuarioActuales() {
        val estado = editar().uiState.value

        assertFalse(estado.cargando)
        assertEquals("Camila Rojas", estado.nombre)
        assertEquals("camila", estado.usuario)
        assertFalse(estado.esTuCuenta)
    }

    @Test
    fun admin_cambiaUsuarioYContrasena_yLaPersonaEntraConLosDatosNuevos() = runBlocking {
        val viewModel = editar().apply {
            onUsuarioChange("camila.rojas@demo.cl")
            onContrasenaChange("Nueva#2027x")
            onConfirmarChange("Nueva#2027x")
            guardar()
            confirmarGuardado()
        }

        assertTrue(viewModel.uiState.value.guardada)
        assertFalse(viewModel.uiState.value.debeIniciarSesion) // editó otra cuenta: el admin sigue conectado
        assertTrue(usuarios.validar("camila.rojas@demo.cl", "Nueva#2027x"))
        assertFalse(usuarios.validar("camila", "Segura#2026"))     // el usuario anterior ya no existe
        assertFalse(usuarios.validar("camila.rojas@demo.cl", "Segura#2026")) // ni la contraseña anterior
        assertEquals(Rol.TECNICO, usuarios.rol("camila.rojas@demo.cl"))     // conserva su rol
        assertEquals("admin", sesion.usuarioActual())
    }

    @Test
    fun contrasenaVacia_conservaLaActual() = runBlocking {
        val viewModel = editar().apply {
            onNombreChange("Camila Andrea Rojas")
            onUsuarioChange("crojas@demo.cl")
            guardar()
            confirmarGuardado()
        }

        assertTrue(viewModel.uiState.value.guardada)
        assertTrue(usuarios.validar("crojas@demo.cl", "Segura#2026"))
        assertEquals("Camila Andrea Rojas", usuarios.nombre("crojas@demo.cl"))
    }

    @Test
    fun datosInvalidos_muestranErroresPorCampo_yNoSeGuarda() = runBlocking {
        val viewModel = editar().apply {
            onNombreChange("C4")
            onUsuarioChange("")
            onContrasenaChange("debil")
            onConfirmarChange("otra")
            guardar()
        }

        val estado = viewModel.uiState.value
        assertNotNull(estado.errorNombre)
        assertEquals("Ingresa el nuevo usuario.", estado.errorUsuario)
        assertNotNull(estado.errorContrasena)
        assertEquals("Las contraseñas no coinciden.", estado.errorConfirmar)
        assertEquals(1, estado.intentosFallidos) // dispara la animación de sacudida
        assertFalse(estado.guardada)
        assertTrue(usuarios.validar("camila", "Segura#2026")) // nada cambió
    }

    @Test
    fun usuarioOcupado_muestraElMensajeDelServidor() = runBlocking {
        val viewModel = editar().apply {
            onUsuarioChange("pedro@demo.cl")
            guardar()
            confirmarGuardado()
        }

        assertEquals(ResultadoEdicionCuenta.UsuarioOcupado.mensaje, viewModel.uiState.value.errorGeneral)
        assertFalse(viewModel.uiState.value.guardada)
        assertTrue(usuarios.validar("camila", "Segura#2026"))
    }

    @Test
    fun quienNoEsAdmin_noPuedeModificarCuentas() = runBlocking {
        sesion = SesionEnMemoria("pedro")

        val viewModel = editar().apply {
            onUsuarioChange("hackeada@demo.cl")
            guardar()
            confirmarGuardado()
        }

        assertEquals(ResultadoEdicionCuenta.SinPermiso.mensaje, viewModel.uiState.value.errorGeneral)
        assertTrue(usuarios.validar("camila", "Segura#2026"))
    }

    @Test
    fun alEscribir_seBorraElErrorDelServidor() {
        val viewModel = editar().apply {
            onUsuarioChange("pedro@demo.cl")
            guardar()
            confirmarGuardado()
        }
        assertNotNull(viewModel.uiState.value.errorGeneral)

        viewModel.onUsuarioChange("camila2@demo.cl")

        assertNull(viewModel.uiState.value.errorGeneral)
    }

    @Test
    fun admin_cambiaSuPropioUsuario_seCierraLaSesionParaEntrarDeNuevo() = runBlocking {
        val viewModel = editar("admin").apply {
            onUsuarioChange("jefe@demo.cl")
            guardar()
            confirmarGuardado()
        }

        assertTrue(viewModel.uiState.value.esTuCuenta)
        assertTrue(viewModel.uiState.value.debeIniciarSesion)
        assertNull(sesion.usuarioActual())
        assertTrue(usuarios.validar("jefe@demo.cl", "Admin#2026x"))
        assertEquals(Rol.ADMINISTRADOR, usuarios.rol("jefe@demo.cl")) // sigue siendo administrador
    }

    @Test
    fun admin_cambiaSoloSuNombre_mantieneLaSesion() = runBlocking {
        val viewModel = editar("admin").apply {
            onNombreChange("Administrador General")
            guardar()
        }

        assertTrue(viewModel.uiState.value.guardada)
        assertFalse(viewModel.uiState.value.debeIniciarSesion)
        assertEquals("admin", sesion.usuarioActual())
        viewModel.guardadaConsumida()
        assertFalse(viewModel.uiState.value.guardada)
    }

    @Test
    fun usuarioConArroba_esValido() {
        assertNull(Validaciones.usuarioRegistro("tec@demo.cl"))
        assertEquals("El usuario no debe contener espacios.", Validaciones.usuarioRegistro("tec @demo"))
    }

    @Test
    fun cadaResultadoTieneSuPropioMensaje() {
        val codigos = listOf(200, 409, 403, 404, 400, 503, null)
        val resultados = codigos.map { ResultadoEdicionCuenta.desdeCodigo(it) }

        assertEquals(ResultadoEdicionCuenta.Actualizada, resultados.first())
        assertEquals(ResultadoEdicionCuenta.SinConexion, resultados.last())
        assertEquals(codigos.size, resultados.map { it.mensaje }.toSet().size)
    }

    // ------------------------------------------------ validaciones recomendadas

    @Test
    fun correoMalEscrito_muestraError() {
        val esperado = "Si usas @, escribe un correo válido (ej: nombre@dominio.cl)."
        assertEquals(esperado, Validaciones.usuarioRegistro("tec@demo"))
        assertEquals(esperado, Validaciones.usuarioRegistro("tec@@demo.cl"))
        assertEquals(esperado, Validaciones.usuarioRegistro("@demo.cl"))
        assertNull(Validaciones.usuarioRegistro("camila.rojas@demo.cl"))
        assertNull(Validaciones.usuarioRegistro("camila_rojas")) // sin @ no se exige correo
    }

    @Test
    fun usuario_seGuardaEnMinusculasYSinEspacios() {
        val viewModel = editar().apply { onUsuarioChange("  Camila@Demo.CL ") }

        assertEquals("camila@demo.cl", viewModel.uiState.value.usuario)
    }

    @Test
    fun sinCambios_avisaYNoLlamaAlServidor() = runBlocking {
        val viewModel = editar().apply { guardar() }

        assertEquals("No hiciste cambios.", viewModel.uiState.value.errorGeneral)
        assertFalse(viewModel.uiState.value.confirmando)
        assertFalse(viewModel.uiState.value.guardada)
    }

    @Test
    fun soloEspaciosEnElNombre_cuentaComoSinCambios() {
        val viewModel = editar().apply {
            onNombreChange("Camila Rojas  ")
            guardar()
        }

        assertEquals("No hiciste cambios.", viewModel.uiState.value.errorGeneral)
    }

    @Test
    fun cambiarUsuario_pideConfirmacionAntesDeGuardar() = runBlocking {
        val viewModel = editar().apply {
            onUsuarioChange("camila.rojas@demo.cl")
            guardar()
        }

        assertTrue(viewModel.uiState.value.confirmando)
        assertEquals("Camila Rojas deberá iniciar sesión con el usuario \"camila.rojas@demo.cl\".", viewModel.uiState.value.mensajeConfirmacion)
        assertTrue(usuarios.validar("camila", "Segura#2026")) // todavía no se envió

        viewModel.confirmarGuardado()

        assertTrue(viewModel.uiState.value.guardada)
        assertTrue(usuarios.validar("camila.rojas@demo.cl", "Segura#2026"))
    }

    @Test
    fun cancelarConfirmacion_noCambiaNada() = runBlocking {
        val viewModel = editar().apply {
            onContrasenaChange("Nueva#2027x")
            onConfirmarChange("Nueva#2027x")
            guardar()
        }
        assertEquals("Camila Rojas deberá iniciar sesión con la nueva contraseña.", viewModel.uiState.value.mensajeConfirmacion)

        viewModel.cancelarConfirmacion()
        viewModel.confirmarGuardado() // sin diálogo abierto no hace nada

        assertFalse(viewModel.uiState.value.confirmando)
        assertFalse(viewModel.uiState.value.guardada)
        assertTrue(usuarios.validar("camila", "Segura#2026"))
    }

    @Test
    fun cambiarSoloElNombre_noPideConfirmacion() {
        val viewModel = editar().apply {
            onNombreChange("Camila Andrea Rojas")
            guardar()
        }

        assertFalse(viewModel.uiState.value.confirmando)
        assertTrue(viewModel.uiState.value.guardada)
    }

    @Test
    fun confirmacionDeLaPropiaCuenta_avisaQueSeCierraLaSesion() {
        val viewModel = editar("admin").apply {
            onUsuarioChange("jefe@demo.cl")
            onContrasenaChange("Jefe#2027xy")
            onConfirmarChange("Jefe#2027xy")
            guardar()
        }

        assertEquals(
            "Se cerrará tu sesión y deberás entrar con el usuario \"jefe@demo.cl\" y la nueva contraseña.",
            viewModel.uiState.value.mensajeConfirmacion
        )
    }

    // ---------------------------------------------------------------- usuarios-service (falso)

    private fun remoto(api: UsuariosApiFalsa): RemotoUsuariosRepository {
        val conexion = Conexion()
        return RemotoUsuariosRepository(api, conexion, ArchivosRemoto(ArchivosApiFalsa(), conexion) { byteArrayOf(1) })
    }

    private fun servidor() = UsuariosApiFalsa().apply {
        agregar("admin@demo.cl", "Admin", "Admin#2026", rol = "admin")
        agregar("tec@demo.cl", "Tecnico Demo", "123456")
        agregar("sup@demo.cl", "Supervisor Demo", "123456", rol = "supervisor")
    }

    @Test
    fun remoto_cambiaUsuarioYContrasena_yElLoginNuevoFunciona() = runBlocking {
        val api = servidor()
        val repo = remoto(api)
        assertEquals("Tecnico Demo", repo.nombre("tec@demo.cl")) // queda en caché con el login anterior

        val resultado = repo.actualizarCuenta("tec@demo.cl", "camila@demo.cl", "Camila Rojas", "Nueva#2026", "admin@demo.cl")

        assertEquals(ResultadoEdicionCuenta.Actualizada, resultado)
        assertTrue(repo.validar("camila@demo.cl", "Nueva#2026"))
        assertFalse(repo.validar("tec@demo.cl", "123456"))
        assertNull(repo.nombre("tec@demo.cl"))                     // se olvidó la caché del login anterior
        assertEquals("Camila Rojas", repo.nombre("camila@demo.cl"))
    }

    @Test
    fun remoto_sinContrasena_seConservaLaAnterior() = runBlocking {
        val api = servidor()

        remoto(api).actualizarCuenta("tec@demo.cl", "tec2@demo.cl", "Tecnico Demo", null, "admin@demo.cl")

        assertEquals("123456", api.claves["tec2@demo.cl"])
    }

    @Test
    fun remoto_traduceCadaRespuestaDelServidor() = runBlocking {
        val api = servidor()
        val repo = remoto(api)

        assertEquals(ResultadoEdicionCuenta.SinPermiso, repo.actualizarCuenta("tec@demo.cl", "x@demo.cl", "X Y", null, "sup@demo.cl"))
        assertEquals(ResultadoEdicionCuenta.UsuarioOcupado, repo.actualizarCuenta("tec@demo.cl", "sup@demo.cl", "X Y", null, "admin@demo.cl"))
        assertEquals(ResultadoEdicionCuenta.NoExiste, repo.actualizarCuenta("nadie", "n@demo.cl", "X Y", null, "admin@demo.cl"))
        api.renombreCaido = true
        assertEquals(ResultadoEdicionCuenta.ServicioNoDisponible, repo.actualizarCuenta("tec@demo.cl", "t@demo.cl", "X Y", null, "admin@demo.cl"))
        api.caido = true
        assertEquals(ResultadoEdicionCuenta.SinConexion, repo.actualizarCuenta("tec@demo.cl", "t@demo.cl", "X Y", null, "admin@demo.cl"))
        assertTrue(api.cuentas.containsKey("tec@demo.cl")) // nada cambió
    }
}
