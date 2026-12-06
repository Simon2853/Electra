package com.example.electra.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Base de datos LOCAL del teléfono (SQLite a través de Room), archivo "electra.db".
 *
 * Qué se guarda dónde:
 * - Aquí: solo las pruebas registradas sin conexión, hasta que se envían (son de este teléfono).
 * - En los microservicios (MySQL): usuarios, pruebas, protocolos y fotos (los datos de la empresa).
 * - En SharedPreferences: la sesión abierta y el tema elegido.
 *
 * Si se cambia una entidad hay que subir [version] y agregar una migración.
 */
@Database(entities = [PruebaPendienteEntity::class], version = 1, exportSchema = false)
abstract class ElectraDatabase : RoomDatabase() {

    abstract fun pruebasPendientes(): PruebaPendienteDao

    companion object {
        fun crear(context: Context): ElectraDatabase =
            Room.databaseBuilder(context.applicationContext, ElectraDatabase::class.java, "electra.db").build()
    }
}
