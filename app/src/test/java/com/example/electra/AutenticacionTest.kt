package com.example.electra

import com.example.electra.data.LimiteIntentos
import com.example.electra.data.SesionEnMemoria
import com.example.electra.data.UsuariosRepositoryEnMemoria
import com.example.electra.data.remote.ArchivosRemoto
import com.example.electra.data.remote.Conexion
import com.example.electra.data.remote.RemotoUsuariosRepository
import com.example.electra.model.PreguntaSeguridad
import com.example.electra.model.PreguntasSeguridad
import com.example.electra.model.ResultadoRecuperacion
import com.example.electra.model.Rol
import com.example.electra.ui.viewmodel.EtapaRecuperacion
import com.example.electra.ui.viewmodel.LoginViewModel
import com.example.electra.ui.viewmodel.RecuperarContrasenaViewModel
import com.example.electra.ui.viewmodel.RegistroViewModel
import com.example.electra.validation.Validaciones
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * AUTENTICACIÓN: iniciar sesión, crear cuenta y recuperar la contraseña.
 * - Pruebas de ViewModel: usan el repositorio en memoria (sin servidor).
 * - Pruebas "remoto_": usan RemotoUsuariosRepository contra un usuarios-service falso (UsuariosApiFalsa).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AutenticacionTest {

    // Hace que viewModelScope funcione en las pruebas
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val mascota = PreguntasSeguridad.CATALOGO[0]

    // Reloj falso del repositorio en memoria: permite "adelantar" los 15 minutos de bloqueo
    private var ahora = 0L
    private lateinit var usuarios: UsuariosRepositoryEnMemoria
    private lateinit var sesion: SesionEnMemoria

    // Para las pruebas contra el servidor falso
    private lateinit var api: UsuariosApiFalsa
    private lateinit var conexion: Conexion
    private lateinit var remoto: RemotoUsuariosRepository

    @Before
    fun preparar() {
        usuarios = UsuariosRepositoryEnMemoria(reloj = { ahora })
        runBlocking {
            usuarios.registrar("Camila Rojas", "camila", "Segura#2026", seguridad = PreguntaSeguridad(mascota, "Firulais"))
        }
        sesion = SesionEnMemoria()

        api = UsuariosApiFalsa()
        api.agregar("camila", "Camila Rojas", "Segura#2026", rol = "supervisor", creadaEn = 777, pregunta = mascota, respuesta = "Firulais")
        conexion = Conexion()
        remoto = RemotoUsuariosRepository(api, conexion, ArchivosRemoto(ArchivosApiFalsa(), conexion) { null })
    }

    // Función de apoyo (no es una prueba: no tiene @Test)
    private fun loginCon(usuario: String, contrasena: String): LoginViewModel =
        LoginViewModel(usuarios, sesion).apply {
            onUsuarioChange(usuario)
            onContrasenaChange(contrasena)
            iniciarSesion()
        }

    // Función de apoyo (no es una prueba: no tiene @Test)
    private fun registroCon(
        nombre: String,
        usuario: String,
        contrasena: String,
        pregunta: String = mascota,
        respuesta: String = "Cachupín"
    ): RegistroViewModel =
        RegistroViewModel(usuarios).apply {
            onNombreChange(nombre)
            onUsuarioChange(usuario)
            onContrasenaChange(contrasena)
            onConfirmarChange(contrasena)
            onPreguntaChange(pregunta)
            onRespuestaChange(respuesta)
            registrar()
        }

    // Función de apoyo: deja la recuperación en la etapa de la pregunta para [usuario]
    private fun recuperacionDe(usuario: String, repositorio: com.example.electra.data.UsuariosRepository = usuarios) =
        RecuperarContrasenaViewModel(repositorio).apply {
            onUsuarioChange(usuario)
            continuar()
        }

    // Función de apoyo: responde la pregunta (paso 1 completo si es correcta)
    private fun RecuperarContrasenaViewModel.responder(respuesta: String) = apply {
        onRespuestaChange(respuesta)
        continuar()
    }

    // ---------------------------------------------------------------- iniciar sesión

    @Test
    fun iniciarSesion_conCredencialesCorrectas_guardaLaSesion() {
        val viewModel = loginCon("camila", "Segura#2026")

        assertTrue(viewModel.uiState.value.ingresoExitoso)
        assertEquals("camila", sesion.usuarioActual())
    }

    @Test
    fun iniciarSesion_conContrasenaIncorrecta_muestraErrorYNoAbreSesion() {
        val viewModel = loginCon("camila", "Otra#2026")

        assertTrue(viewModel.uiState.value.credencialesInvalidas)
        assertEquals(1, viewModel.uiState.value.intentosFallidos)
        assertNull(sesion.usuarioActual())
    }

    @Test
    fun iniciarSesion_conCamposVacios_muestraErroresSinConsultarAlRepositorio() {
        val viewModel = loginCon("", "")

        assertEquals("Ingresa tu usuario.", viewModel.uiState.value.errorUsuario)
        assertEquals("Ingresa tu contraseña.", viewModel.uiState.value.errorContrasena)
        assertFalse(viewModel.uiState.value.credencialesInvalidas)
    }

    @Test
    fun iniciarSesion_contraElServidor_abreSesionConLaCuentaDeUsuariosService() {
        val viewModel = LoginViewModel(remoto, sesion).apply {
            onUsuarioChange(" camila ")
            onContrasenaChange("Segura#2026")
            iniciarSesion()
        }

        assertTrue(viewModel.uiState.value.ingresoExitoso)
        assertEquals("camila", sesion.usuarioActual())
    }

    // ---------------------------------------------------------------- crear cuenta

    @Test
    fun registrar_conDatosValidos_creaElUsuarioConSuPreguntaDeSeguridad() = runBlocking {
        val viewModel = registroCon("Ana Torres", "atorres", "Clave#2026x")

        assertTrue(viewModel.uiState.value.registroExitoso)
        assertEquals("Ana Torres", usuarios.nombre("atorres"))
        assertTrue(usuarios.tienePregunta("atorres"))
        assertEquals(mascota, usuarios.preguntaSeguridad("atorres"))
        assertEquals(Rol.TECNICO, usuarios.rol("atorres")) // toda cuenta nueva parte como técnico
    }

    @Test
    fun registrar_conUsuarioQueYaExiste_avisaQueEstaOcupado() {
        val viewModel = registroCon("Camila Rojas", "camila", "Clave#2026x")

        assertFalse(viewModel.uiState.value.registroExitoso)
        assertEquals("Ese usuario ya existe.", viewModel.uiState.value.errorUsuario)
    }

    @Test
    fun registrar_conContrasenaDebil_noCreaLaCuenta() = runBlocking {
        val viewModel = registroCon("Ana Torres", "atorres", "clave123")

        assertEquals("La clave debe incluir al menos una letra mayúscula.", viewModel.uiState.value.errorContrasena)
        assertNull(usuarios.nombre("atorres"))
    }

    @Test
    fun registrar_sinPreguntaNiRespuesta_noCreaLaCuenta() = runBlocking {
        val viewModel = registroCon("Ana Torres", "atorres", "Clave#2026x", pregunta = "", respuesta = "")

        assertEquals("Elige una pregunta de seguridad.", viewModel.uiState.value.errorPregunta)
        assertEquals("Ingresa tu respuesta.", viewModel.uiState.value.errorRespuesta)
        assertEquals(1, viewModel.uiState.value.intentosFallidos)
        assertNull(usuarios.nombre("atorres"))
    }

    @Test
    fun contrasenaRegistro_conDatosPersonalesOElNombreDeLaApp_esRechazada() {
        assertEquals("No incluyas tu nombre ni tu usuario.", Validaciones.contrasenaRegistro("Ana Torres", "atorres", "Torres#2026"))
        assertEquals("No incluyas el nombre de la aplicación.", Validaciones.contrasenaRegistro("Ana", "atorres", "Electra#2026"))
        assertEquals("La clave debe incluir un carácter especial: ! @ # $ % & * ?", Validaciones.contrasenaRegistro("Ana", "ana1", "Clave2026x"))
        assertNull(Validaciones.contrasenaRegistro("Ana Torres", "atorres", "Clave#2026x"))
    }

    @Test
    fun usuarioRegistro_conEspaciosOCaracteresInvalidos_esRechazado() {
        assertEquals("El usuario no debe contener espacios.", Validaciones.usuarioRegistro("ana torres"))
        assertEquals("El usuario debe tener al menos 4 caracteres.", Validaciones.usuarioRegistro("ana"))
        assertEquals("Usa solo letras, números, @, punto, guion o guion bajo.", Validaciones.usuarioRegistro("ana#torres"))
        assertNull(Validaciones.usuarioRegistro("ana.torres"))
    }

    @Test
    fun respuestaSeguridad_muyCortaOIgualALaContrasena_esRechazada() {
        assertEquals("Ingresa tu respuesta.", Validaciones.respuestaSeguridad("   "))
        assertEquals("La respuesta debe tener al menos 3 caracteres.", Validaciones.respuestaSeguridad(" ab "))
        assertEquals("La respuesta no puede ser tu contraseña.", Validaciones.respuestaSeguridad("clave#2026X", "Clave#2026x"))
        assertNull(Validaciones.respuestaSeguridad("Firulais", "Clave#2026x"))
        assertEquals("Elige una pregunta de seguridad.", Validaciones.preguntaSeguridad("¿Color favorito?"))
        assertNull(Validaciones.preguntaSeguridad(mascota))
    }

    @Test
    fun normalizarRespuesta_ignoraMayusculasTildesYEspacios() {
        assertEquals("san jose", PreguntasSeguridad.normalizar("  San   JOSÉ "))
        assertEquals(PreguntasSeguridad.normalizar("Firuláis"), PreguntasSeguridad.normalizar("firulais"))
    }

    // ---------------------------------------------------------------- recuperar contraseña: paso 1

    @Test
    fun recuperar_conUsuarioExistente_muestraSuPreguntaDeSeguridad() {
        val estado = recuperacionDe("camila").uiState.value

        assertEquals(EtapaRecuperacion.PREGUNTA, estado.etapa)
        assertEquals(mascota, estado.pregunta)
        assertEquals(1, estado.etapa.paso)
    }

    @Test
    fun recuperar_conUsuarioInexistente_muestraUnaPreguntaSenueloSinRevelarQueNoExiste() {
        val estado = recuperacionDe("nadie").uiState.value

        assertEquals(EtapaRecuperacion.PREGUNTA, estado.etapa) // se comporta igual que una cuenta real
        assertEquals(PreguntasSeguridad.senuelo("nadie"), estado.pregunta)
        assertNull(estado.aviso)
    }

    @Test
    fun recuperar_sinUsuario_muestraErrorYNoAvanza() {
        val estado = recuperacionDe("  ").uiState.value

        assertEquals(EtapaRecuperacion.USUARIO, estado.etapa)
        assertEquals("Ingresa tu usuario.", estado.errorUsuario)
        assertEquals(1, estado.intentosFallidos)
    }

    @Test
    fun recuperar_conRespuestaCorrectaSinImportarMayusculasNiTildes_pasaAlPaso2() {
        val estado = recuperacionDe("camila").responder("  FIRULÁIS ").uiState.value

        assertEquals(EtapaRecuperacion.NUEVA_CONTRASENA, estado.etapa)
        assertEquals(2, estado.etapa.paso)
        assertFalse(estado.mostrarErrores) // el paso 2 empieza sin errores marcados
    }

    @Test
    fun recuperar_conRespuestaVacia_muestraErrorSinConsultarAlRepositorio() {
        val estado = recuperacionDe("camila").responder(" ").uiState.value

        assertEquals("Ingresa tu respuesta.", estado.errorRespuesta)
        assertEquals(EtapaRecuperacion.PREGUNTA, estado.etapa)
        assertNull(estado.aviso)
    }

    @Test
    fun recuperar_conRespuestaIncorrecta_avisaCuantosIntentosQuedan() {
        val viewModel = recuperacionDe("camila").responder("Pelusa")

        assertEquals(EtapaRecuperacion.PREGUNTA, viewModel.uiState.value.etapa)
        assertEquals("No pudimos verificar tu identidad. Te quedan 4 intentos.", viewModel.uiState.value.aviso)

        viewModel.responder("Otra")
        assertEquals("No pudimos verificar tu identidad. Te quedan 3 intentos.", viewModel.uiState.value.aviso)
    }

    @Test
    fun recuperar_conCincoFallos_bloqueaConCuentaRegresivaYNoAceptaNiLaRespuestaCorrecta() {
        val viewModel = recuperacionDe("camila")
        repeat(LimiteIntentos.MAX_INTENTOS) { viewModel.responder("mala") }

        with(viewModel.uiState.value) {
            assertTrue(bloqueado)
            assertEquals(900L, segundosBloqueo)
            assertEquals("Demasiados intentos fallidos. Podrás volver a intentarlo en 15:00.", textoBloqueo)
        }

        viewModel.responder("Firulais") // bloqueado: ni siquiera se consulta
        assertEquals(EtapaRecuperacion.PREGUNTA, viewModel.uiState.value.etapa)

        // La cuenta regresiva avanza con el reloj virtual de las corrutinas
        mainRule.dispatcher.scheduler.advanceTimeBy(60_000)
        mainRule.dispatcher.scheduler.runCurrent()
        assertEquals(840L, viewModel.uiState.value.segundosBloqueo)
        assertEquals("Demasiados intentos fallidos. Podrás volver a intentarlo en 14:00.", viewModel.uiState.value.textoBloqueo)

        mainRule.dispatcher.scheduler.advanceTimeBy(840_000)
        mainRule.dispatcher.scheduler.runCurrent()
        assertFalse(viewModel.uiState.value.bloqueado)
    }

    @Test
    fun recuperar_usuarioInexistenteTambienSeBloquea_igualQueUnaCuentaReal() = runBlocking {
        repeat(LimiteIntentos.MAX_INTENTOS - 1) {
            assertEquals(ResultadoRecuperacion.Incorrecto(4 - it), usuarios.verificarRespuesta("nadie", "x"))
        }
        assertEquals(ResultadoRecuperacion.Bloqueado(900), usuarios.verificarRespuesta("nadie", "x"))
    }

    @Test
    fun repositorio_elBloqueoSeLevantaPasados15Minutos() = runBlocking {
        repeat(LimiteIntentos.MAX_INTENTOS) { usuarios.verificarRespuesta("camila", "mala") }
        assertEquals(ResultadoRecuperacion.Bloqueado(900), usuarios.verificarRespuesta("camila", "Firulais"))

        ahora += LimiteIntentos.BLOQUEO_MS
        assertEquals(ResultadoRecuperacion.Correcto, usuarios.verificarRespuesta("camila", "Firulais"))
    }

    @Test
    fun cambiarUsuario_vuelveAlInicioYLimpiaLaPreguntaYLaRespuesta() {
        val estado = recuperacionDe("camila").apply {
            onRespuestaChange("algo")
            cambiarUsuario()
        }.uiState.value

        assertEquals(EtapaRecuperacion.USUARIO, estado.etapa)
        assertEquals("", estado.pregunta)
        assertEquals("", estado.respuesta)
        assertEquals("camila", estado.usuario) // se conserva para corregirlo
    }

    // ---------------------------------------------------------------- recuperar contraseña: paso 2

    @Test
    fun restablecer_conRespuestaCorrectaYContrasenaValida_cambiaLaContrasena() = runBlocking {
        val viewModel = recuperacionDe("camila").responder("firulais").apply {
            onContrasenaChange("Nueva#2027x")
            onConfirmarChange("Nueva#2027x")
            continuar()
        }

        assertTrue(viewModel.uiState.value.restablecida)
        assertTrue(usuarios.validar("camila", "Nueva#2027x"))
        assertFalse(usuarios.validar("camila", "Segura#2026"))
    }

    @Test
    fun restablecer_conLaMismaContrasenaActual_muestraElErrorEnElCampo() = runBlocking {
        val viewModel = recuperacionDe("camila").responder("firulais").apply {
            onContrasenaChange("Segura#2026")
            onConfirmarChange("Segura#2026")
            continuar()
        }

        assertFalse(viewModel.uiState.value.restablecida)
        assertEquals("La nueva contraseña debe ser distinta de la actual.", viewModel.uiState.value.errorContrasena)

        viewModel.onContrasenaChange("Nueva#2027x") // al escribir otra, el error desaparece
        assertNull(viewModel.uiState.value.errorContrasena)
    }

    @Test
    fun restablecer_conContrasenaDebil_noLlegaAlRepositorio() = runBlocking {
        val viewModel = recuperacionDe("camila").responder("firulais").apply {
            onContrasenaChange("debil")
            onConfirmarChange("debil")
            continuar()
        }

        assertEquals("La clave debe tener al menos 8 caracteres.", viewModel.uiState.value.errorContrasena)
        assertTrue(usuarios.validar("camila", "Segura#2026"))
    }

    @Test
    fun resultadoRecuperacion_cadaCasoTieneSuPropioMensaje() {
        assertNull(ResultadoRecuperacion.Correcto.mensaje)
        assertEquals("No pudimos verificar tu identidad. Te queda 1 intento.", ResultadoRecuperacion.Incorrecto(1).mensaje)
        assertEquals("No pudimos verificar tu identidad.", ResultadoRecuperacion.Incorrecto(null).mensaje)
        assertEquals("Demasiados intentos fallidos. Podrás volver a intentarlo en 1:05.", ResultadoRecuperacion.Bloqueado(65).mensaje)
        assertTrue(ResultadoRecuperacion.SinConexion.mensaje.startsWith("No se pudo conectar"))
    }

    // ---------------------------------------------------------------- usuarios-service (servidor falso)

    @Test
    fun remoto_registrar_enviaLaPreguntaYDevuelveFalsoSiElUsuarioYaExiste() = runBlocking {
        assertTrue(remoto.registrar("Ana Torres", "atorres", "Clave#2026x", PreguntaSeguridad(mascota, "Cachupín")))
        assertFalse(remoto.registrar("Camila Rojas", "camila", "Clave#2026x", PreguntaSeguridad(mascota, "X"))) // 409
        assertFalse(remoto.registrar("Beto", "beto", "Clave#2026x")) // 400: falta la pregunta
        assertEquals("tecnico", api.cuentas.getValue("atorres").rol) // el servidor no recibe rol: crea técnico
        assertTrue(remoto.tienePregunta("atorres"))
    }

    @Test
    fun remoto_validar_respetaLaRespuestaDelServidor() = runBlocking {
        assertTrue(remoto.validar("camila", "Segura#2026"))
        assertFalse(remoto.validar("camila", "mala")) // 401
    }

    @Test
    fun remoto_rolNombreYCreacion_salenDeUnaSolaConsultaAlServidor() = runBlocking {
        assertEquals(Rol.SUPERVISOR, remoto.rol("camila"))
        assertEquals("Camila Rojas", remoto.nombre("camila"))
        assertEquals(777L, remoto.creadaEn("camila"))
        assertEquals(1, api.llamadasObtener) // los otros dos datos se tomaron de la caché
    }

    @Test
    fun remoto_usuarioInexistente_tomaElRolConMenosPermisos() = runBlocking {
        assertEquals(Rol.TECNICO, remoto.rol("nadie"))
        assertNull(remoto.nombre("nadie"))
        assertNull(remoto.nombre(" ")) // sin usuario no se consulta
    }

    @Test
    fun remoto_preguntaYVerificacion_usanLosCodigos204Y401ConLosIntentosRestantes() = runBlocking {
        assertEquals(mascota, remoto.preguntaSeguridad(" camila "))
        assertEquals(PreguntasSeguridad.senuelo("nadie"), remoto.preguntaSeguridad("nadie"))

        assertEquals(ResultadoRecuperacion.Incorrecto(4), remoto.verificarRespuesta("camila", "Pelusa"))
        assertEquals(ResultadoRecuperacion.Correcto, remoto.verificarRespuesta("camila", "firuláis"))
    }

    @Test
    fun remoto_trasCincoFallos_elServidorBloqueaConRetryAfter() = runBlocking {
        repeat(4) { remoto.verificarRespuesta("camila", "mala") }

        assertEquals(ResultadoRecuperacion.Bloqueado(900), remoto.verificarRespuesta("camila", "mala")) // 429
        assertEquals(ResultadoRecuperacion.Bloqueado(900), remoto.restablecer("camila", "Firulais", "Nueva#2027x"))
    }

    @Test
    fun remoto_restablecer_cambiaLaContrasenaYRechazaRepetirLaActual() = runBlocking {
        assertEquals(ResultadoRecuperacion.MismaContrasena, remoto.restablecer("camila", "Firulais", "Segura#2026")) // 409
        assertEquals(ResultadoRecuperacion.Correcto, remoto.restablecer("camila", "Firulais", "Nueva#2027x"))
        assertTrue(remoto.validar("camila", "Nueva#2027x"))
        assertFalse(remoto.cambiarContrasena("camila", "Segura#2026", "Otra#2028x")) // la actual ya cambió
        assertTrue(remoto.cambiarContrasena("camila", "Nueva#2027x", "Otra#2028x"))
    }

    @Test
    fun remoto_recuperarDesdeElViewModel_recorreLosDosPasosContraElServidor() = runBlocking {
        val viewModel = recuperacionDe("camila", remoto).responder("Firulais").apply {
            onContrasenaChange("Nueva#2027x")
            onConfirmarChange("Nueva#2027x")
            continuar()
        }

        assertTrue(viewModel.uiState.value.restablecida)
        assertEquals("Nueva#2027x", api.claves["camila"])
    }

    @Test
    fun remoto_recuperarSinRed_avisaQueNoHayConexionYNoAvanza() = runBlocking {
        api.caido = true

        assertNull(remoto.preguntaSeguridad("camila"))
        assertEquals(ResultadoRecuperacion.SinConexion, remoto.verificarRespuesta("camila", "Firulais"))

        val estado = recuperacionDe("camila", remoto).uiState.value
        assertEquals(EtapaRecuperacion.USUARIO, estado.etapa)
        assertEquals(ResultadoRecuperacion.SinConexion.mensaje, estado.aviso)
    }

    @Test
    fun remoto_sinRed_devuelveFalsoYActivaElAvisoSinConexion() = runBlocking {
        api.caido = true

        assertFalse(remoto.validar("camila", "Segura#2026"))
        assertTrue(conexion.sinConexion.value)

        api.caido = false
        assertTrue(remoto.validar("camila", "Segura#2026"))
        assertFalse(conexion.sinConexion.value) // el aviso se apaga solo cuando el servidor vuelve
    }
}
