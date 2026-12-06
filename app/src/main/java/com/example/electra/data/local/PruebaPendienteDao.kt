package com.example.electra.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO (Data Access Object) de Room: las operaciones sobre la tabla "pruebas_pendientes".
 * Room genera la implementación al compilar (PruebaPendienteDao_Impl) a partir de estas anotaciones;
 * las consultas SQL se revisan en ese momento, así que un error de escritura no llega a ejecutarse.
 *
 * Las funciones suspend corren fuera del hilo principal; [observar] devuelve un Flow que emite
 * la lista de nuevo cada vez que la tabla cambia, así la pantalla se actualiza sola.
 */
@Dao
interface PruebaPendienteDao {

    /** CREATE: guarda una prueba y devuelve el id asignado. */
    @Insert
    suspend fun insertar(pendiente: PruebaPendienteEntity): Long

    /** READ (en vivo): las pendientes de [usuario], la más reciente primero. */
    @Query("SELECT * FROM pruebas_pendientes WHERE usuario = :usuario ORDER BY guardada_en DESC, id DESC")
    fun observar(usuario: String): Flow<List<PruebaPendienteEntity>>

    /** READ: las pendientes de [usuario] en el orden en que se registraron (así se envían). */
    @Query("SELECT * FROM pruebas_pendientes WHERE usuario = :usuario ORDER BY guardada_en ASC, id ASC")
    suspend fun listar(usuario: String): List<PruebaPendienteEntity>

    /** UPDATE: suma un envío fallido. Devuelve cuántas filas cambió (0 si ya no existía). */
    @Query("UPDATE pruebas_pendientes SET intentos = intentos + 1 WHERE id = :id")
    suspend fun sumarIntento(id: Long): Int

    /** DELETE: la quita (ya se envió o el técnico la descartó). Devuelve cuántas filas borró. */
    @Query("DELETE FROM pruebas_pendientes WHERE id = :id")
    suspend fun eliminar(id: Long): Int
}
