package com.example.electra.data.remote

import com.example.electra.data.LimiteIntentos
import com.example.electra.data.UsuariosRepository
import com.example.electra.model.Avatar
import com.example.electra.model.PreguntaSeguridad
import com.example.electra.model.ResultadoEdicionCuenta
import com.example.electra.model.ResultadoRecuperacion
import com.example.electra.model.Rol
import retrofit2.Response
import com.example.electra.model.UsuarioResumen

/**
 * Cuentas guardadas en usuarios-service (antes estaban en SharedPreferences del teléfono).
 *
 * Varias pantallas preguntan por separado el nombre, el rol y el avatar de la misma cuenta; para no
 * hacer una llamada por cada dato, la respuesta se recuerda unos segundos ([vigenciaMs]) y se olvida
 * al modificar la cuenta.
 */
class RemotoUsuariosRepository(
    private val api: UsuariosApi,
    private val conexion: Conexion,
    private val archivos: ArchivosRemoto,
    private val eliminarLocal: (String) -> Unit = {},
    private val reloj: () -> Long = System::currentTimeMillis,
    private val vigenciaMs: Long = 30_000
) : UsuariosRepository {

    private val cache = mutableMapOf<String, Pair<UsuarioDto, Long>>()

    private fun recordar(dto: UsuarioDto?): UsuarioDto? = dto?.also { cache[it.usuario] = it to reloj() }

    private suspend fun cuenta(usuario: String): UsuarioDto? {
        val clave = usuario.trim()
        if (clave.isBlank()) return null
        cache[clave]?.let { (dto, cuando) -> if (reloj() - cuando < vigenciaMs) return dto }
        return recordar(conexion.llamar { api.obtener(clave) }.cuerpo())
    }

    override suspend fun registrar(
        nombre: String,
        usuario: String,
        contrasena: String,
        seguridad: PreguntaSeguridad?
    ): Boolean {
        val datos = RegistroDto(nombre.trim(), usuario.trim(), contrasena, seguridad?.pregunta, seguridad?.respuesta)
        val respuesta = conexion.llamar { api.registrar(datos) }
        recordar(respuesta.cuerpo())
        return respuesta.respondio(201)
    }

    override suspend fun validar(usuario: String, contrasena: String): Boolean {
        val respuesta = conexion.llamar { api.login(LoginDto(usuario.trim(), contrasena)) }
        recordar(respuesta.cuerpo())
        return respuesta.respondio(200)
    }

    override suspend fun preguntaSeguridad(usuario: String): String? =
        conexion.llamar { api.preguntaSeguridad(PreguntaRequestDto(usuario.trim())) }.cuerpo()?.pregunta

    override suspend fun verificarRespuesta(usuario: String, respuesta: String): ResultadoRecuperacion =
        conexion.llamar { api.verificarRespuesta(VerificarRespuestaDto(usuario.trim(), respuesta)) }.aResultado()

    override suspend fun restablecer(usuario: String, respuesta: String, nueva: String): ResultadoRecuperacion =
        conexion.llamar { api.restablecer(RestablecerDto(usuario.trim(), respuesta, nueva)) }.aResultado()

    override suspend fun configurarPregunta(usuario: String, contrasena: String, seguridad: PreguntaSeguridad): Boolean {
        val login = usuario.trim()
        val ok = conexion.llamar {
            api.configurarPregunta(login, PreguntaSeguridadDto(contrasena, seguridad.pregunta, seguridad.respuesta))
        }.respondio(204)
        if (ok) cache.remove(login) // tienePregunta cambió: la próxima consulta va al servidor
        return ok
    }

    override suspend fun tienePregunta(usuario: String): Boolean = cuenta(usuario)?.tienePregunta == true

    override suspend fun cambiarContrasena(usuario: String, actual: String, nueva: String): Boolean =
        conexion.llamar { api.cambiarContrasena(usuario.trim(), CambiarContrasenaDto(actual, nueva)) }.respondio(204)

    override suspend fun actualizarNombre(usuario: String, nombre: String): Boolean =
        recordar(conexion.llamar { api.actualizarNombre(usuario.trim(), NombreDto(nombre.trim())) }.cuerpo()) != null

    override suspend fun avatar(usuario: String): Avatar = cuenta(usuario)?.avatar.aAvatar()

    /** Si la foto es nueva (está en el teléfono), primero se sube a archivos-service y se guarda su ruta. */
    override suspend fun actualizarAvatar(usuario: String, avatar: Avatar): Boolean {
        val login = usuario.trim()
        val foto = when (val preparada = archivos.preparar(avatar.foto, "perfil", login)) {
            FotoPreparada.SinFoto -> null
            FotoPreparada.Fallo -> return false
            is FotoPreparada.Lista -> preparada
        }
        val actualizado = recordar(
            conexion.llamar { api.actualizarAvatar(login, AvatarDto(avatar.color, avatar.fondo, foto?.ruta)) }.cuerpo()
        )
        // Ya está en el servidor: la copia local sobra.
        if (actualizado != null) foto?.subidaDesde?.let(eliminarLocal)
        return actualizado != null
    }

    override suspend fun nombre(usuario: String): String? = cuenta(usuario)?.nombre

    override suspend fun rol(usuario: String): Rol = Rol.desdeClave(cuenta(usuario)?.rol)

    /** El servidor responde 403 si [solicitante] no es administrador y 409 si es su propia cuenta: ambos dan false. */
    override suspend fun actualizarRol(usuario: String, rol: Rol, solicitante: String): Boolean =
        recordar(conexion.llamar { api.actualizarRol(usuario.trim(), RolDto(rol.clave, solicitante.trim())) }.cuerpo()) != null

    override suspend fun actualizarCuenta(
        usuario: String,
        nuevoUsuario: String,
        nombre: String,
        contrasena: String?,
        solicitante: String
    ): ResultadoEdicionCuenta {
        val datos = CuentaDto(nuevoUsuario.trim(), nombre.trim(), contrasena, solicitante.trim())
        val respuesta = conexion.llamar { api.actualizarCuenta(usuario.trim(), datos) }
        if (respuesta?.isSuccessful == true) {
            cache.remove(usuario.trim()) // el login anterior ya no existe
            recordar(respuesta.body())
        }
        return ResultadoEdicionCuenta.desdeCodigo(respuesta?.code())
    }

    override suspend fun listar(): List<UsuarioResumen> =
        conexion.llamar { api.listar() }.cuerpo().orEmpty().map { dto ->
            recordar(dto)
            UsuarioResumen(dto.usuario, dto.nombre, Rol.desdeClave(dto.rol), dto.avatar.aAvatar())
        }

    override suspend fun creadaEn(usuario: String): Long? = cuenta(usuario)?.creadaEn
}

/**
 * Traduce la respuesta HTTP de la recuperación a un [ResultadoRecuperacion].
 * Los datos extra vienen en cabeceras: X-Intentos-Restantes (401) y Retry-After (429).
 */
internal fun Response<Unit>?.aResultado(): ResultadoRecuperacion = when (this?.code()) {
    null, in 502..504 -> ResultadoRecuperacion.SinConexion
    204 -> ResultadoRecuperacion.Correcto
    409 -> ResultadoRecuperacion.MismaContrasena
    429 -> ResultadoRecuperacion.Bloqueado(
        headers()["Retry-After"]?.toLongOrNull() ?: (LimiteIntentos.BLOQUEO_MS / 1000)
    )
    else -> ResultadoRecuperacion.Incorrecto(headers()["X-Intentos-Restantes"]?.toIntOrNull())
}

/** La foto llega como ruta relativa; Coil necesita la URL completa. */
internal fun AvatarDto?.aAvatar(): Avatar = Avatar(
    color = this?.color ?: Avatar.COLOR_POR_DEFECTO,
    fondo = this?.fondo ?: Avatar.FONDO_POR_DEFECTO,
    foto = this?.foto?.let(ConfiguracionApi::urlCompleta)
)
