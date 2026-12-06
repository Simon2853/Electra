package com.example.electra.data

import com.example.electra.model.Avatar
import com.example.electra.model.PreguntaSeguridad
import com.example.electra.model.PreguntasSeguridad
import com.example.electra.model.ResultadoEdicionCuenta
import com.example.electra.model.ResultadoRecuperacion
import com.example.electra.model.Rol
import com.example.electra.model.UsuarioResumen
import com.example.electra.model.CatalogoEquipos
import com.example.electra.model.EstadosProtocolo
import com.example.electra.model.Protocolo
import com.example.electra.model.Prueba
import com.example.electra.model.siguienteNumero
import com.example.electra.model.PruebaPendiente
import com.example.electra.model.ResultadoEliminacion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update


class PruebasRepositoryEnMemoria(
    iniciales: List<Prueba> = emptyList(),
    private val alcance: suspend () -> Alcance = { Alcance.TODO },
    private val reloj: () -> Long = System::currentTimeMillis
) : PruebasRepository {

    /** Todas las pruebas guardadas, sin filtrar por usuario. */
    val pruebas = iniciales.toMutableList()
    private var siguienteId = (iniciales.maxOfOrNull { it.id } ?: 0L) + 1

    private suspend fun visibles(): List<Prueba> {
        val alcance = alcance()
        return pruebas.filter { alcance.puedeVer(it.creadoPor, it.creadoEn) }
    }

    override suspend fun insertar(prueba: Prueba): Long {
        val id = siguienteId++
        pruebas.add(
            prueba.copy(id = id, creadoPor = alcance().usuario ?: prueba.creadoPor, creadoEn = reloj())
        )
        return id
    }

    override suspend fun buscarPorId(id: Long): Prueba? = visibles().firstOrNull { it.id == id }

    override suspend fun listarPorEquipo(codigoEquipo: String): List<Prueba> =
        visibles().filter { it.equipo.trim() == codigoEquipo.trim() }.sortedByDescending { it.id }

    override suspend fun listarTodas(): List<Prueba> = visibles().sortedByDescending { it.id }

    override suspend fun equiposConRegistros(): List<String> =
        visibles().map { it.equipo }.distinct().sorted()
            .ifEmpty { CatalogoEquipos.CODIGOS_POR_DEFECTO }

    /** Borra la prueba si quien tiene la sesión puede verla (el permiso por rol lo revisa el ViewModel). */
    override suspend fun eliminar(prueba: Prueba): ResultadoEliminacion {
        val actual = buscarPorId(prueba.id) ?: return ResultadoEliminacion.NoExiste
        pruebas.remove(actual)
        return ResultadoEliminacion.Eliminado
    }
}

class ProtocolosRepositoryEnMemoria(
    iniciales: List<Protocolo> = emptyList(),
    private val alcance: suspend () -> Alcance = { Alcance.TODO },
    private val reloj: () -> Long = System::currentTimeMillis
) : ProtocolosRepository {

    /** Todos los protocolos guardados, sin filtrar por usuario. */
    val protocolos = iniciales.toMutableList()
    private var siguienteId = (iniciales.maxOfOrNull { it.id } ?: 0L) + 1

    private fun normalizar(numero: String) = "#" + numero.trim().removePrefix("#")

    private fun buscarEnTodos(numero: String): Protocolo? =
        protocolos.firstOrNull { normalizar(it.numero) == normalizar(numero) }

    override suspend fun listar(): List<Protocolo> {
        val alcance = alcance()
        return protocolos.filter { alcance.puedeVer(it.creadoPor, it.creadoEn) }.sortedByDescending { it.id }
    }

    override suspend fun buscar(numero: String): Protocolo? {
        val alcance = alcance()
        return buscarEnTodos(numero)?.takeIf { alcance.puedeVer(it.creadoPor, it.creadoEn) }
    }

    override suspend fun siguienteNumero(): String = siguienteNumero(protocolos)

    /** Igual que protocolos-service: el número y el estado inicial los asigna el repositorio, no la app. */
    override suspend fun insertar(protocolo: Protocolo): Boolean {
        protocolos.add(
            protocolo.copy(
                id = siguienteId++,
                numero = siguienteNumero(protocolos),
                estado = EstadosProtocolo.EN_TERRENO,
                creadoPor = alcance().usuario ?: protocolo.creadoPor,
                creadoEn = reloj()
            )
        )
        return true
    }

    override suspend fun cambiarEstado(numero: String, estado: String): Boolean =
        actualizar(numero) { it.copy(estado = estado.trim()) }

    override suspend fun actualizarObservaciones(numero: String, observaciones: String): Boolean =
        actualizar(numero) { it.copy(observaciones = observaciones.trim()) }

    /** Igual que protocolos-service: un protocolo formalizado no se borra. */
    override suspend fun eliminar(numero: String): ResultadoEliminacion {
        val actual = buscar(numero) ?: return ResultadoEliminacion.NoExiste
        if (actual.estado.equals(EstadosProtocolo.FORMALIZADO, ignoreCase = true)) return ResultadoEliminacion.Formalizado
        protocolos.remove(actual)
        return ResultadoEliminacion.Eliminado
    }

    private suspend fun actualizar(numero: String, cambio: (Protocolo) -> Protocolo): Boolean {
        val actual = buscar(numero) ?: return false
        protocolos[protocolos.indexOf(actual)] = cambio(actual)
        return true
    }
}

/**
 * Cuentas en memoria (vistas previas y pruebas). Imita al servidor: toda cuenta nueva es técnico y
 * solo un administrador cambia roles. [rolesIniciales] hace el papel del administrador inicial que
 * crea usuarios-service al arrancar: al registrar esos logins quedan con el rol indicado.
 */
class UsuariosRepositoryEnMemoria(
    private val reloj: () -> Long = System::currentTimeMillis,
    private val rolesIniciales: Map<String, Rol> = emptyMap()
) : UsuariosRepository {

    private val usuarios = mutableMapOf<String, Pair<String, String>>()
    private val avatares = mutableMapOf<String, Avatar>()
    private val roles = mutableMapOf<String, Rol>()
    private val creadas = mutableMapOf<String, Long>()

    /** Pregunta y respuesta ya normalizada (en el servidor se guarda su hash). */
    private val preguntas = mutableMapOf<String, PreguntaSeguridad>()
    private val limite = LimiteIntentos(reloj)

    override suspend fun registrar(
        nombre: String,
        usuario: String,
        contrasena: String,
        seguridad: PreguntaSeguridad?
    ): Boolean {
        val clave = usuario.trim()
        if (clave.isBlank() || clave in usuarios) return false
        usuarios[clave] = nombre.trim() to contrasena
        roles[clave] = rolesIniciales[clave] ?: Rol.POR_DEFECTO
        creadas[clave] = reloj()
        seguridad?.let { guardarPregunta(clave, it) }
        return true
    }

    private fun guardarPregunta(clave: String, seguridad: PreguntaSeguridad) {
        preguntas[clave] = PreguntaSeguridad(seguridad.pregunta.trim(), PreguntasSeguridad.normalizar(seguridad.respuesta))
    }

    override suspend fun preguntaSeguridad(usuario: String): String =
        preguntas[usuario.trim()]?.pregunta ?: PreguntasSeguridad.senuelo(usuario)

    override suspend fun verificarRespuesta(usuario: String, respuesta: String): ResultadoRecuperacion =
        comprobarIdentidad(usuario, respuesta)

    override suspend fun restablecer(usuario: String, respuesta: String, nueva: String): ResultadoRecuperacion {
        val resultado = comprobarIdentidad(usuario, respuesta)
        if (resultado != ResultadoRecuperacion.Correcto) return resultado
        val clave = usuario.trim()
        val (nombre, actual) = usuarios.getValue(clave)
        if (actual == nueva) return ResultadoRecuperacion.MismaContrasena
        usuarios[clave] = nombre to nueva
        return ResultadoRecuperacion.Correcto
    }

    /** Igual que el servidor: usuario inexistente, sin pregunta o respuesta incorrecta cuentan como un fallo. */
    private fun comprobarIdentidad(usuario: String, respuesta: String): ResultadoRecuperacion {
        val clave = usuario.trim()
        limite.segundosBloqueo(clave).takeIf { it > 0 }?.let { return ResultadoRecuperacion.Bloqueado(it) }

        if (preguntas[clave]?.respuesta != PreguntasSeguridad.normalizar(respuesta)) {
            val restantes = limite.registrarFallo(clave)
            return if (restantes == 0) ResultadoRecuperacion.Bloqueado(limite.segundosBloqueo(clave))
            else ResultadoRecuperacion.Incorrecto(restantes)
        }
        limite.reiniciar(clave)
        return ResultadoRecuperacion.Correcto
    }

    override suspend fun configurarPregunta(usuario: String, contrasena: String, seguridad: PreguntaSeguridad): Boolean {
        val clave = usuario.trim()
        if (usuarios[clave]?.second != contrasena) return false
        guardarPregunta(clave, seguridad)
        return true
    }

    override suspend fun tienePregunta(usuario: String): Boolean = usuario.trim() in preguntas

    override suspend fun creadaEn(usuario: String): Long? = creadas[usuario.trim()]

    override suspend fun rol(usuario: String): Rol = roles[usuario.trim()] ?: Rol.POR_DEFECTO

    /** Igual que el servidor: solo un administrador existente, y nunca sobre su propia cuenta. */
    override suspend fun actualizarRol(usuario: String, rol: Rol, solicitante: String): Boolean {
        val clave = usuario.trim()
        val quien = solicitante.trim()
        val esAdmin = quien in usuarios && rol(quien) == Rol.ADMINISTRADOR
        if (clave !in usuarios || clave == quien || !esAdmin) return false
        roles[clave] = rol
        return true
    }

    /** Igual que el servidor: solo un administrador; el login nuevo no puede estar ocupado. */
    override suspend fun actualizarCuenta(
        usuario: String,
        nuevoUsuario: String,
        nombre: String,
        contrasena: String?,
        solicitante: String
    ): ResultadoEdicionCuenta {
        val quien = solicitante.trim()
        if (quien !in usuarios || rol(quien) != Rol.ADMINISTRADOR) return ResultadoEdicionCuenta.SinPermiso
        val anterior = usuario.trim()
        val actual = usuarios[anterior]?.second ?: return ResultadoEdicionCuenta.NoExiste
        val login = nuevoUsuario.trim()
        if (login != anterior && login in usuarios) return ResultadoEdicionCuenta.UsuarioOcupado

        usuarios.remove(anterior)
        usuarios[login] = nombre.trim() to (contrasena?.takeIf { it.isNotBlank() } ?: actual)
        mover(avatares, anterior, login)
        mover(roles, anterior, login)
        mover(creadas, anterior, login)
        mover(preguntas, anterior, login)
        return ResultadoEdicionCuenta.Actualizada
    }

    private fun <T> mover(mapa: MutableMap<String, T>, de: String, a: String) {
        mapa.remove(de)?.let { mapa[a] = it }
    }

    override suspend fun listar(): List<UsuarioResumen> =
        usuarios.map { (usuario, datos) -> UsuarioResumen(usuario, datos.first, rol(usuario), avatar(usuario)) }
            .sortedBy { it.nombre.lowercase() }

    override suspend fun validar(usuario: String, contrasena: String): Boolean =
        usuarios[usuario.trim()]?.second == contrasena

    override suspend fun cambiarContrasena(usuario: String, actual: String, nueva: String): Boolean {
        val clave = usuario.trim()
        val (nombre, guardada) = usuarios[clave] ?: return false
        if (guardada != actual) return false
        usuarios[clave] = nombre to nueva
        return true
    }

    override suspend fun actualizarNombre(usuario: String, nombre: String): Boolean {
        val clave = usuario.trim()
        val (_, contrasena) = usuarios[clave] ?: return false
        usuarios[clave] = nombre.trim() to contrasena
        return true
    }

    override suspend fun avatar(usuario: String): Avatar = avatares[usuario.trim()] ?: Avatar()

    override suspend fun actualizarAvatar(usuario: String, avatar: Avatar): Boolean {
        val clave = usuario.trim()
        if (clave !in usuarios) return false
        avatares[clave] = avatar
        return true
    }

    override suspend fun nombre(usuario: String): String? = usuarios[usuario.trim()]?.first
}

/** Pendientes en memoria (vistas previas y pruebas): se comporta igual que la tabla de Room. */
class PendientesEnMemoria(
    private val reloj: () -> Long = System::currentTimeMillis
) : PendientesRepository {

    private val filas = MutableStateFlow<List<PruebaPendiente>>(emptyList())
    private var siguienteId = 1L

    /** Todas las pendientes guardadas, de cualquier usuario. */
    val todas: List<PruebaPendiente> get() = filas.value

    override fun observar(usuario: String): Flow<List<PruebaPendiente>> =
        filas.map { lista -> lista.filter { it.usuario == usuario.trim() }.sortedByDescending { it.guardadaEn } }

    override suspend fun listar(usuario: String): List<PruebaPendiente> =
        filas.value.filter { it.usuario == usuario.trim() }.sortedBy { it.guardadaEn }

    override suspend fun guardar(prueba: Prueba, usuario: String): Long {
        val id = siguienteId++
        val clave = usuario.trim()
        filas.update { it + PruebaPendiente(id, prueba.copy(creadoPor = clave), clave, reloj()) }
        return id
    }

    override suspend fun registrarIntento(id: Long): Boolean = cambiar(id) { it.copy(intentos = it.intentos + 1) }

    override suspend fun eliminar(id: Long): Boolean {
        val antes = filas.value.size
        filas.update { lista -> lista.filterNot { it.id == id } }
        return filas.value.size < antes
    }

    private fun cambiar(id: Long, cambio: (PruebaPendiente) -> PruebaPendiente): Boolean {
        if (filas.value.none { it.id == id }) return false
        filas.update { lista -> lista.map { if (it.id == id) cambio(it) else it } }
        return true
    }
}

class SesionEnMemoria(private var usuario: String? = null) : SesionRepository {
    override fun usuarioActual(): String? = usuario
    override fun iniciar(usuario: String) {
        this.usuario = usuario
    }
    override fun cerrar() {
        usuario = null
    }
}
