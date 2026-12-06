package com.example.electra.navigation

object Routes {
    const val LOGIN = "login"
    const val REGISTRO = "registro"
    const val RECUPERAR_CONTRASENA = "recuperar_contrasena"

    const val HOME = "home"
    const val EQUIPOS = "equipos"

    const val DETALLE_EQUIPO = "detalle_equipo"
    const val DETALLE_EQUIPO_PARAM = "detalle_equipo/{codigo}"

    const val REGISTRAR_PRUEBA = "registrar_prueba"
    const val REGISTRAR_PRUEBA_PARAM = "registrar_prueba/{codigo}"

    const val CONFIRMACION_PRUEBA = "confirmacion_prueba"
    const val CONFIRMACION_PRUEBA_PARAM = "confirmacion_prueba/{idPrueba}"

    const val PROTOCOLOS = "protocolos"
    const val PROTOCOLO = "protocolo"
    const val PROTOCOLO_PARAM = "protocolo/{numero}"
    const val CREAR_PROTOCOLO = "crear_protocolo"

    const val HISTORIAL_EQUIPO = "historial_equipo"
    const val HISTORIAL_EQUIPO_PARAM = "historial_equipo/{codigo}"

    const val DETALLE_PRUEBA = "detalle_prueba"
    const val DETALLE_PRUEBA_PARAM = "detalle_prueba/{idPrueba}"

    const val PERFIL = "perfil"
    const val EDITAR_PERFIL = "editar_perfil"
    const val CAMBIAR_CONTRASENA = "cambiar_contrasena"
    const val CONFIGURAR_PREGUNTA = "configurar_pregunta"
    const val USUARIOS = "usuarios"
    const val EDITAR_CUENTA = "editar_cuenta"
    const val EDITAR_CUENTA_PARAM = "editar_cuenta/{usuario}"
    const val PENDIENTES = "pendientes"

    fun detalleEquipo(codigo: String): String = "$DETALLE_EQUIPO/$codigo"

    fun registrarPrueba(codigo: String): String = "$REGISTRAR_PRUEBA/$codigo"

    fun historialEquipo(codigo: String): String = "$HISTORIAL_EQUIPO/$codigo"

    fun confirmacionPrueba(idPrueba: Long): String = "$CONFIRMACION_PRUEBA/$idPrueba"

    fun detallePrueba(idPrueba: Long): String {
        return "detalle_prueba/$idPrueba"
    }


    /** El login puede traer @ o puntos: se codifica para que viaje entero en la ruta. */
    fun editarCuenta(usuario: String): String = "$EDITAR_CUENTA/${android.net.Uri.encode(usuario)}"

    fun protocolo(numero: String): String {
        return "protocolo/${numero.removePrefix("#")}"
    }
}
