package com.example.electra

import com.example.electra.data.PruebasRepositoryEnMemoria
import com.example.electra.data.ProtocolosRepositoryEnMemoria
import com.example.electra.data.SesionEnMemoria
import com.example.electra.data.UsuariosRepositoryEnMemoria
import com.example.electra.data.remote.ArchivosRemoto
import com.example.electra.data.remote.Conexion
import com.example.electra.data.remote.ConfiguracionApi
import com.example.electra.data.remote.RemotoUsuariosRepository
import com.example.electra.model.Avatar
import com.example.electra.model.ModoTema
import com.example.electra.model.PreguntaSeguridad
import com.example.electra.model.PreguntasSeguridad
import com.example.electra.model.ResultadoRecuperacion
import com.example.electra.ui.viewmodel.ConfigurarPreguntaViewModel
import com.example.electra.model.Rol
import com.example.electra.model.ResultadoEdicionCuenta
import com.example.electra.ui.viewmodel.CambiarContrasenaViewModel
import com.example.electra.ui.viewmodel.EditarPerfilViewModel
import com.example.electra.ui.viewmodel.MensajeUsuarios
import com.example.electra.ui.viewmodel.PerfilViewModel
import com.example.electra.ui.viewmodel.UsuariosViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * PERFIL Y USUARIOS: cambiar contraseña, editar nombre/avatar/foto, ver el perfil, cerrar sesión
 * y la gestión de roles que hace el administrador.
 * Las pruebas "remoto_" usan RemotoUsuariosRepository con usuarios-service y archivos-service falsos.
 */
class PerfilTest {

    // Hace que viewModelScope funcione en las pruebas
    @get:Rule
    val mainRule = MainDispatcherRule()

    private lateinit var usuarios: UsuariosRepositoryEnMemoria

    // Para las pruebas contra el servidor falso
    private lateinit var api: UsuariosApiFalsa
    private lateinit var archivosApi: ArchivosApiFalsa
    private lateinit var conexion: Conexion
    private val fotosLocalesBorradas = mutableListOf<String>()
    private lateinit var remoto: RemotoUsuariosRepository

    @Before
    fun preparar() {
        // "admin" hace de administrador inicial (en el servidor lo crea usuarios-service al arrancar).
        usuarios = UsuariosRepositoryEnMemoria(rolesIniciales = mapOf("admin" to Rol.ADMINISTRADOR))
        runBlocking {
            usuarios.registrar("Camila Rojas", "camila", "Segura#2026")
            usuarios.registrar("Admin Electra", "admin", "Admin#2026x")
        }

        api = UsuariosApiFalsa()
        api.agregar("camila", "Camila Rojas", "Segura#2026")
        archivosApi = ArchivosApiFalsa()
        conexion = Conexion()
        // leerLocal simula leer la foto del teléfono: solo existen las Uri "content://..."
        val archivos = ArchivosRemoto(archivosApi, conexion) { uri -> if (uri.startsWith("content://")) byteArrayOf(1, 2, 3) else null }
        remoto = RemotoUsuariosRepository(api, conexion, archivos, eliminarLocal = { fotosLocalesBorradas += it })
    }

    // Función de apoyo (no es una prueba: no tiene @Test)
    private fun cambiarContrasena(actual: String, nueva: String) =
        CambiarContrasenaViewModel(usuarios, SesionEnMemoria("camila")).apply {
            onActualChange(actual)
            onNuevaChange(nueva)
            onConfirmarChange(nueva)
            cambiar()
        }

    // ---------------------------------------------------------------- contraseña

    @Test
    fun cambiar_conContrasenaActualIncorrecta_muestraError() {
        val viewModel = cambiarContrasena(actual = "Equivocada#1", nueva = "Nueva#2027x")

        assertEquals("La contraseña actual no es correcta.", viewModel.uiState.value.errorActual)
        assertFalse(viewModel.uiState.value.cambiada)
    }

    @Test
    fun cambiar_conDatosCorrectos_guardaLaNuevaContrasena() = runBlocking {
        val viewModel = cambiarContrasena(actual = "Segura#2026", nueva = "Nueva#2027x")

        assertTrue(viewModel.uiState.value.cambiada)
        assertTrue(usuarios.validar("camila", "Nueva#2027x"))
    }

    @Test
    fun cambiar_aLaMismaContrasena_esRechazado() {
        val viewModel = cambiarContrasena(actual = "Segura#2026", nueva = "Segura#2026")

        assertEquals("La nueva contraseña debe ser distinta de la actual.", viewModel.uiState.value.errorNueva)
    }

    // ---------------------------------------------------------------- pregunta de seguridad

    // Función de apoyo (no es una prueba: no tiene @Test)
    private fun configurarPregunta(contrasena: String, respuesta: String = "Talca") =
        ConfigurarPreguntaViewModel(usuarios, SesionEnMemoria("camila")).apply {
            onPreguntaChange(PreguntasSeguridad.CATALOGO[1])
            onRespuestaChange(respuesta)
            onContrasenaChange(contrasena)
            guardar()
        }

    @Test
    fun configurarPregunta_enUnaCuentaSinPregunta_laGuardaYPermiteRecuperar() = runBlocking {
        assertFalse(ConfigurarPreguntaViewModel(usuarios, SesionEnMemoria("camila")).uiState.value.yaConfigurada)

        val viewModel = configurarPregunta(contrasena = "Segura#2026")

        assertTrue(viewModel.uiState.value.guardada)
        assertTrue(usuarios.tienePregunta("camila"))
        assertEquals(PreguntasSeguridad.CATALOGO[1], usuarios.preguntaSeguridad("camila"))
        assertEquals(ResultadoRecuperacion.Correcto, usuarios.verificarRespuesta("camila", "talca"))
    }

    @Test
    fun configurarPregunta_conContrasenaIncorrecta_noLaGuarda() = runBlocking {
        val viewModel = configurarPregunta(contrasena = "Mala#2026")

        assertFalse(viewModel.uiState.value.guardada)
        assertEquals("La contraseña no es correcta.", viewModel.uiState.value.errorContrasena)
        assertFalse(usuarios.tienePregunta("camila"))
    }

    @Test
    fun configurarPregunta_conRespuestaCorta_muestraErrorSinGuardar() = runBlocking {
        val viewModel = configurarPregunta(contrasena = "Segura#2026", respuesta = "ab")

        assertEquals("La respuesta debe tener al menos 3 caracteres.", viewModel.uiState.value.errorRespuesta)
        assertEquals(1, viewModel.uiState.value.intentosFallidos)
        assertFalse(usuarios.tienePregunta("camila"))
    }

    @Test
    fun perfil_indicaSiLaCuentaTienePreguntaDeSeguridad() {
        val perfil = PerfilViewModel(usuarios, SesionEnMemoria("camila"), PruebasRepositoryEnMemoria(), ProtocolosRepositoryEnMemoria())

        perfil.cargar()
        assertFalse(perfil.uiState.value.tienePregunta)

        configurarPregunta(contrasena = "Segura#2026")
        perfil.cargar()
        assertTrue(perfil.uiState.value.tienePregunta)
    }

    @Test
    fun remoto_configurarPregunta_exigeLaContrasenaYActualizaTienePregunta() = runBlocking {
        val talca = PreguntaSeguridad(PreguntasSeguridad.CATALOGO[1], "Talca")
        assertFalse(remoto.tienePregunta("camila"))

        assertFalse(remoto.configurarPregunta("camila", "mala", talca)) // 401
        assertTrue(remoto.configurarPregunta("camila", "Segura#2026", talca))

        assertTrue(remoto.tienePregunta("camila")) // se volvió a consultar: la caché se olvidó al guardar
        assertEquals(ResultadoRecuperacion.Correcto, remoto.verificarRespuesta("camila", "TALCA"))
    }

    // ---------------------------------------------------------------- editar perfil: cambiar el usuario

    @Test
    fun tecnico_noPuedeCambiarSuUsuario() {
        val estado = EditarPerfilViewModel(usuarios, SesionEnMemoria("camila")).uiState.value

        assertFalse(estado.puedeCambiarUsuario)
        assertEquals("camila", estado.nuevoUsuario)
    }

    @Test
    fun admin_usuarioNuevoInvalido_muestraErrorYNoGuarda() = runBlocking {
        val viewModel = EditarPerfilViewModel(usuarios, SesionEnMemoria("admin"))
        assertTrue(viewModel.uiState.value.puedeCambiarUsuario)

        val casos = mapOf(
            "jefe" to "El usuario debe ser un correo, por ejemplo admin@demo.cl.",
            "jefe@demo" to "Escribe un correo válido, por ejemplo admin@demo.cl.",
            "jefe@@demo.cl" to "El usuario solo puede tener una @.",
            "@demo.cl" to "Falta el nombre antes de la @ (ej: admin@demo.cl).",
            "jefe@demo.cljjjjj" to "Escribe un correo válido, por ejemplo admin@demo.cl."
        )
        casos.forEach { (usuario, error) ->
            viewModel.onUsuarioChange(usuario)
            viewModel.guardar()
            assertEquals(error, viewModel.uiState.value.errorUsuario)
            assertFalse(viewModel.uiState.value.confirmando)
        }
        assertTrue(usuarios.validar("admin", "Admin#2026x")) // nada cambió
    }

    @Test
    fun admin_cambiaSuUsuario_confirmaYEntraConElNuevo() = runBlocking {
        val sesion = SesionEnMemoria("admin")
        val viewModel = EditarPerfilViewModel(usuarios, sesion)
        viewModel.onUsuarioChange(" Jefe@Demo.CL ")
        assertEquals("jefe@demo.cl", viewModel.uiState.value.nuevoUsuario) // minúsculas y sin espacios

        viewModel.guardar()
        assertTrue(viewModel.uiState.value.confirmando)       // primero pide confirmación
        assertTrue(usuarios.validar("admin", "Admin#2026x"))  // todavía no cambia nada

        viewModel.confirmarGuardado()

        assertTrue(viewModel.uiState.value.guardado)
        assertTrue(viewModel.uiState.value.debeIniciarSesion)
        assertNull(sesion.usuarioActual())                       // se cerró la sesión
        assertTrue(usuarios.validar("jefe@demo.cl", "Admin#2026x")) // entra con el usuario nuevo
        assertFalse(usuarios.validar("admin", "Admin#2026x"))
        assertEquals(Rol.ADMINISTRADOR, usuarios.rol("jefe@demo.cl"))
    }

    @Test
    fun admin_cancelaElCambioDeUsuario_noCambiaNada() = runBlocking {
        val viewModel = EditarPerfilViewModel(usuarios, SesionEnMemoria("admin"))
        viewModel.onUsuarioChange("jefe@demo.cl")
        viewModel.guardar()

        viewModel.cancelarConfirmacion()
        viewModel.confirmarGuardado() // sin diálogo abierto no hace nada

        assertFalse(viewModel.uiState.value.guardado)
        assertTrue(usuarios.validar("admin", "Admin#2026x"))
    }

    @Test
    fun admin_usuarioOcupado_muestraElMensajeDelServidor() = runBlocking {
        usuarios.registrar("Otra Cuenta", "otra@demo.cl", "Otra#2026xx")
        val sesion = SesionEnMemoria("admin")
        val viewModel = EditarPerfilViewModel(usuarios, sesion)
        viewModel.onUsuarioChange("otra@demo.cl")
        viewModel.guardar()
        viewModel.confirmarGuardado()

        assertEquals(ResultadoEdicionCuenta.UsuarioOcupado.mensaje, viewModel.uiState.value.errorGeneral)
        assertFalse(viewModel.uiState.value.guardado)
        assertEquals("admin", sesion.usuarioActual()) // la sesión sigue abierta

        viewModel.onUsuarioChange("libre@demo.cl")
        assertNull(viewModel.uiState.value.errorGeneral) // al escribir se borra el aviso
    }

    // ---------------------------------------------------------------- editar perfil

    @Test
    fun guardar_conNombreNuevo_actualizaElUsuario() = runBlocking {
        val viewModel = EditarPerfilViewModel(usuarios, SesionEnMemoria("camila"))
        viewModel.onNombreChange("Camila Andrea Rojas")
        viewModel.onColorChange("verde")

        viewModel.guardar()

        assertTrue(viewModel.uiState.value.guardado)
        assertEquals("Camila Andrea Rojas", usuarios.nombre("camila"))
        assertEquals("verde", usuarios.avatar("camila").color)
    }

    @Test
    fun guardar_conNombreInvalido_noGuarda() = runBlocking {
        val viewModel = EditarPerfilViewModel(usuarios, SesionEnMemoria("camila"))
        viewModel.onNombreChange("C4")

        viewModel.guardar()

        assertEquals("El nombre debe tener al menos 3 letras.", viewModel.uiState.value.errorNombre)
        assertEquals("Camila Rojas", usuarios.nombre("camila"))
    }

    @Test
    fun cambiarFoto_variasVeces_borraLasFotosQueNoSeGuardaronYLaAnterior() = runBlocking {
        usuarios.actualizarAvatar("camila", Avatar(foto = "content://vieja"))
        val borradas = mutableListOf<String>()
        val viewModel = EditarPerfilViewModel(usuarios, SesionEnMemoria("camila")) { borradas += it }

        viewModel.onFotoElegida("content://primera")
        viewModel.onFotoElegida("content://segunda") // la primera ya no sirve
        viewModel.guardar()                            // al guardar, la vieja tampoco

        assertEquals(listOf("content://primera", "content://vieja"), borradas)
        assertEquals("content://segunda", usuarios.avatar("camila").foto)
    }

    // ---------------------------------------------------------------- ver perfil y gestión de usuarios

    @Test
    fun perfil_cargar_muestraDatosYConteos_yCerrarSesionLaTermina() {
        val sesion = SesionEnMemoria("camila")
        val viewModel = PerfilViewModel(
            usuarios, sesion,
            PruebasRepositoryEnMemoria(listOf(prueba(1), prueba(2))),
            ProtocolosRepositoryEnMemoria(listOf(protocolo(1, "#000001"), protocolo(2, "#000002", estado = "Formalizado")))
        )

        viewModel.cargar()
        assertEquals("Camila Rojas", viewModel.uiState.value.nombre)
        assertEquals(Rol.TECNICO, viewModel.uiState.value.rol)
        assertEquals(2, viewModel.uiState.value.pruebasGuardadas)
        assertEquals(1, viewModel.uiState.value.protocolosPendientes)

        viewModel.cerrarSesion()
        assertTrue(viewModel.uiState.value.sesionCerrada)
        assertNull(sesion.usuarioActual())
    }

    @Test
    fun administrador_cambiaElRolDeOtroUsuario() = runBlocking {
        val viewModel = UsuariosViewModel(usuarios, SesionEnMemoria("admin"))
        viewModel.cargar()
        val camila = viewModel.uiState.value.usuarios.first { it.usuario == "camila" }

        viewModel.abrirCambioRol(camila)
        viewModel.onRolElegido(Rol.SUPERVISOR)
        viewModel.confirmarCambioRol()

        assertEquals(MensajeUsuarios.ROL_ACTUALIZADO, viewModel.uiState.value.mensaje)
        assertEquals(Rol.SUPERVISOR, usuarios.rol("camila"))
        assertEquals(1, viewModel.uiState.value.conteoPorRol[Rol.SUPERVISOR])
    }

    @Test
    fun administrador_noPuedeCambiarSuPropioRol() {
        val viewModel = UsuariosViewModel(usuarios, SesionEnMemoria("admin"))
        viewModel.cargar()
        val propio = viewModel.uiState.value.usuarios.first { it.usuario == "admin" }

        viewModel.abrirCambioRol(propio)

        assertEquals(MensajeUsuarios.PROPIO_ROL, viewModel.uiState.value.mensaje)
        assertNull(viewModel.uiState.value.editando)
    }

    @Test
    fun soloUnAdministrador_cambiaRoles_aunqueSeLlameDirectoAlRepositorio() = runBlocking {
        // Un técnico no puede subirse de rol ni cambiar el de otro; tampoco un login inexistente.
        assertFalse(usuarios.actualizarRol("camila", Rol.ADMINISTRADOR, "camila"))
        assertFalse(usuarios.actualizarRol("admin", Rol.TECNICO, "camila"))
        assertFalse(usuarios.actualizarRol("camila", Rol.ADMINISTRADOR, "nadie"))
        // El administrador tampoco puede cambiar el suyo: así siempre queda al menos uno.
        assertFalse(usuarios.actualizarRol("admin", Rol.TECNICO, "admin"))
        assertEquals(Rol.TECNICO, usuarios.rol("camila"))
        assertEquals(Rol.ADMINISTRADOR, usuarios.rol("admin"))
    }

    @Test
    fun remoto_cambiarRol_sinSerAdministrador_elServidorLoRechaza() = runBlocking {
        api.agregar("admin", "Admin Electra", "Admin#2026x", rol = "admin")

        assertFalse(remoto.actualizarRol("admin", Rol.TECNICO, "camila")) // 403: camila no es admin
        assertFalse(remoto.actualizarRol("admin", Rol.TECNICO, "admin")) // 409: su propio rol
        assertEquals("admin", api.cuentas.getValue("admin").rol)
    }

    @Test
    fun tecnico_noVeLaListaDeUsuarios() {
        val viewModel = UsuariosViewModel(usuarios, SesionEnMemoria("camila"))

        viewModel.cargar()

        assertTrue(viewModel.uiState.value.usuarios.isEmpty())
        assertFalse(viewModel.uiState.value.rolActual!!.puedeGestionarUsuarios)
    }

    // ---------------------------------------------------------------- modelos del perfil

    @Test
    fun iniciales_seFormanConElPrimerYUltimoNombre() {
        assertEquals("AT", Avatar.iniciales("Ana María Torres"))
        assertEquals("A", Avatar.iniciales("ana"))
        assertEquals("?", Avatar.iniciales("  "))
    }

    @Test
    fun modoTema_decideSiUsarLaPaletaOscura() {
        assertTrue(ModoTema.SISTEMA.esOscuro(sistemaOscuro = true))
        assertFalse(ModoTema.CLARO.esOscuro(sistemaOscuro = true))
        assertTrue(ModoTema.OSCURO.esOscuro(sistemaOscuro = false))
        assertEquals(ModoTema.OSCURO, ModoTema.desdeClave("oscuro"))
        assertEquals(ModoTema.SISTEMA, ModoTema.desdeClave("desconocido"))
    }

    @Test
    fun roles_separanQuienRegistraDeQuienFormaliza() {
        assertTrue(Rol.TECNICO.puedeRegistrarPruebas)
        assertFalse(Rol.TECNICO.puedeFormalizar)
        assertFalse(Rol.SUPERVISOR.puedeRegistrarPruebas)
        assertTrue(Rol.SUPERVISOR.veRegistrosDeTodos)
        assertEquals(Rol.ADMINISTRADOR, Rol.desdeClave("admin"))
        assertEquals(Rol.ADMINISTRADOR.permisos.size, Rol.ADMINISTRADOR.permisos.count { it.second }) // el admin tiene todos
    }

    @Test
    fun hayCuatroRoles_yElAuditorEsDeSoloLectura() {
        assertEquals(4, Rol.entries.size)
        assertEquals(Rol.AUDITOR, Rol.desdeClave("auditor"))

        val auditor = Rol.AUDITOR
        assertTrue(auditor.soloLectura)
        assertTrue(auditor.veRegistrosDeTodos) // consulta todo
        assertFalse(auditor.puedeRegistrarPruebas)
        assertFalse(auditor.puedeCrearProtocolos)
        assertFalse(auditor.puedeFormalizar)
        assertFalse(auditor.puedeEditarObservaciones)
        assertFalse(auditor.puedeGestionarUsuarios)
        assertFalse(auditor.puedeEliminar(creadoPor = "camila", usuario = "cliente"))
        assertEquals(listOf("Ver registros de todos"), auditor.permisos.filter { it.second }.map { it.first })

        // Los otros tres roles sí modifican algo.
        assertFalse(Rol.TECNICO.soloLectura || Rol.SUPERVISOR.soloLectura || Rol.ADMINISTRADOR.soloLectura)
        assertFalse(Rol.TECNICO.veRegistrosDeTodos)
    }

    @Test
    fun admin_puedeAsignarElRolAuditor() = runBlocking {
        assertTrue(usuarios.actualizarRol("camila", Rol.AUDITOR, "admin"))
        assertEquals(Rol.AUDITOR, usuarios.rol("camila"))
    }

    // ---------------------------------------------------------------- usuarios-service y archivos-service (falsos)

    @Test
    fun remoto_actualizarAvatar_subeLaFotoLocalYGuardaSoloSuRuta() = runBlocking {
        val ok = remoto.actualizarAvatar("camila", Avatar(color = "verde", foto = "content://perfil.jpg"))

        assertTrue(ok)
        assertEquals(1, archivosApi.subidas)
        assertEquals("/api/archivos/foto1", api.cuentas.getValue("camila").avatar?.foto) // ruta relativa en el servidor
        assertEquals(listOf("content://perfil.jpg"), fotosLocalesBorradas)               // la copia local sobra
        assertEquals(ConfiguracionApi.urlCompleta("/api/archivos/foto1"), remoto.avatar("camila").foto) // URL para Coil
    }

    @Test
    fun remoto_actualizarAvatar_siFallaLaSubidaNoCambiaNada() = runBlocking {
        archivosApi.caido = true

        assertFalse(remoto.actualizarAvatar("camila", Avatar(foto = "content://perfil.jpg")))
        assertNull(api.cuentas.getValue("camila").avatar?.foto)
        assertTrue(fotosLocalesBorradas.isEmpty()) // la foto local se conserva para reintentar
    }

    @Test
    fun remoto_avatarYaSubido_noSeVuelveASubir() = runBlocking {
        val url = ConfiguracionApi.urlCompleta("/api/archivos/existente")

        assertTrue(remoto.actualizarAvatar("camila", Avatar(foto = url)))
        assertEquals(0, archivosApi.subidas)
        assertEquals("/api/archivos/existente", api.cuentas.getValue("camila").avatar?.foto)
    }

    @Test
    fun remoto_nombreRolYListado_seActualizanEnElServidor() = runBlocking {
        assertTrue(remoto.actualizarNombre("camila", " Camila A. Rojas "))
        api.agregar("admin", "Admin Electra", "Admin#2026x", rol = "admin")
        assertTrue(remoto.actualizarRol("camila", Rol.ADMINISTRADOR, "admin"))
        assertFalse(remoto.actualizarRol("nadie", Rol.ADMINISTRADOR, "admin")) // 404

        val camila = remoto.listar().single { it.usuario == "camila" }
        assertEquals("Camila A. Rojas", camila.nombre)
        assertEquals(Rol.ADMINISTRADOR, camila.rol)
    }
}
