package com.example.electra.data.local

import com.example.electra.data.PendientesRepository
import com.example.electra.model.Prueba
import com.example.electra.model.PruebaPendiente
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Pendientes guardadas con Room. Traduce entre el modelo de la app ([PruebaPendiente]) y la fila de
 * la tabla ([PruebaPendienteEntity]), así los ViewModels no dependen de Room.
 */
class RoomPendientesRepository(
    private val dao: PruebaPendienteDao,
    private val reloj: () -> Long = System::currentTimeMillis
) : PendientesRepository {

    override fun observar(usuario: String): Flow<List<PruebaPendiente>> =
        dao.observar(usuario.trim()).map { filas -> filas.map { it.aModelo() } }

    override suspend fun listar(usuario: String): List<PruebaPendiente> =
        dao.listar(usuario.trim()).map { it.aModelo() }

    override suspend fun guardar(prueba: Prueba, usuario: String): Long =
        dao.insertar(prueba.aEntidad(usuario.trim(), reloj()))

    override suspend fun registrarIntento(id: Long): Boolean = dao.sumarIntento(id) > 0

    override suspend fun eliminar(id: Long): Boolean = dao.eliminar(id) > 0
}
