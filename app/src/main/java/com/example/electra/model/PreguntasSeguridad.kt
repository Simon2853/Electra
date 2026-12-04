package com.example.electra.model

import java.text.Normalizer

/** Pregunta elegida al crear la cuenta y su respuesta (la respuesta solo viaja al servidor, que guarda su hash). */
data class PreguntaSeguridad(val pregunta: String, val respuesta: String)

/**
 * Preguntas que se pueden elegir. usuarios-service tiene la misma lista y rechaza cualquier otra:
 * si se agrega una pregunta, hay que agregarla en los dos lados.
 */
object PreguntasSeguridad {

    val CATALOGO = listOf(
        "¿Cuál fue el nombre de tu primera mascota?",
        "¿En qué ciudad nació tu madre?",
        "¿Cómo se llamaba tu escuela básica?",
        "¿Cuál fue tu primer trabajo?",
        "¿Cuál es el segundo nombre de tu padre?",
        "¿Cómo se llamaba tu mejor amigo de la infancia?"
    )

    /** Igual que en el servidor: un usuario inexistente recibe siempre la misma pregunta "señuelo". */
    fun senuelo(usuario: String): String =
        CATALOGO[Math.floorMod(usuario.trim().lowercase().hashCode(), CATALOGO.size)]

    /** "  Firulais " y "firuláis" son la misma respuesta: sin mayúsculas, tildes ni espacios extra. */
    fun normalizar(respuesta: String): String =
        Normalizer.normalize(respuesta.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}"), "")
            .replace(Regex("\\s+"), " ")
}
