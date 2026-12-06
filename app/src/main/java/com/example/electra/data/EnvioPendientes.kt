package com.example.electra.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Resultado de un envío: cuántas pendientes llegaron al servidor y cuántas siguen en el teléfono. */
data class ResultadoEnvio(val enviadas: Int, val fallidas: Int) {
    val nada get() = enviadas == 0 && fallidas == 0
}

/**
 * Envía a pruebas-service las pruebas guardadas en el teléfono. Se usa en dos momentos:
 * al volver la conexión (automático, desde AppContainer) y con el botón "Enviar ahora".
 *
 * Cada pendiente que el servidor acepta se borra del teléfono; la que falla queda guardada con un
 * intento más, para reintentarla después. El [Mutex] evita enviar dos veces la misma prueba si el
 * envío automático y el botón coinciden.
 */
class EnvioPendientes(
    private val pendientes: PendientesRepository,
    private val pruebas: PruebasRepository
) {
    private val enCurso = Mutex()

    suspend fun enviar(usuario: String): ResultadoEnvio = enCurso.withLock {
        var enviadas = 0
        var fallidas = 0
        for (pendiente in pendientes.listar(usuario)) {
            val id = pruebas.insertar(pendiente.prueba.copy(creadoPor = usuario))
            if (id != null) {
                pendientes.eliminar(pendiente.id)
                enviadas++
            } else {
                pendientes.registrarIntento(pendiente.id)
                fallidas++
            }
        }
        ResultadoEnvio(enviadas, fallidas)
    }
}
