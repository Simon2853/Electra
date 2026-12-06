package com.example.electra.data

import com.example.electra.model.Prueba
import com.example.electra.model.ResultadoEliminacion

/**
 * Pruebas visibles para quien tiene la sesión (ver [Alcance]): las consultas solo devuelven lo
 * que le corresponde y [insertar] guarda como creador al usuario conectado.
 */
interface PruebasRepository {

    suspend fun insertar(prueba: Prueba): Long?
    suspend fun buscarPorId(id: Long): Prueba?
    suspend fun listarPorEquipo(codigoEquipo: String): List<Prueba>

    suspend fun listarTodas(): List<Prueba>
    suspend fun equiposConRegistros(): List<String>

    /** Borra [prueba] (y su foto). Solo quien la registró o un administrador; lo decide el servidor. */
    suspend fun eliminar(prueba: Prueba): ResultadoEliminacion
}
