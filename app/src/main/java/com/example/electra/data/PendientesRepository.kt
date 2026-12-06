package com.example.electra.data

import com.example.electra.model.Prueba
import com.example.electra.model.PruebaPendiente
import kotlinx.coroutines.flow.Flow

/**
 * Pruebas registradas sin conexión, guardadas en el teléfono hasta que se envían al servidor.
 * Cada usuario ve solo las suyas. Implementaciones: [com.example.electra.data.local.RoomPendientesRepository]
 * (la real, con Room) y [PendientesEnMemoria] (pruebas unitarias y vistas previas).
 */
interface PendientesRepository {

    /** Lista que se actualiza sola cada vez que se guarda, envía o descarta una pendiente. */
    fun observar(usuario: String): Flow<List<PruebaPendiente>>

    /** En el orden en que se registraron (el orden de envío). */
    suspend fun listar(usuario: String): List<PruebaPendiente>

    suspend fun guardar(prueba: Prueba, usuario: String): Long
    suspend fun registrarIntento(id: Long): Boolean
    suspend fun eliminar(id: Long): Boolean
}
