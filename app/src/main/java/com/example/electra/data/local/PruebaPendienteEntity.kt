package com.example.electra.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.electra.model.Prueba
import com.example.electra.model.PruebaPendiente

/**
 * ENTIDAD de Room: cada objeto es una fila de la tabla "pruebas_pendientes" en la base SQLite del
 * teléfono. Guarda los mismos datos que se enviarían a pruebas-service, más quién la registró
 * ([usuario]), cuándo ([guardadaEn]) y cuántos envíos fallaron ([intentos]).
 *
 * La foto queda como la ruta del archivo local (fotoUri): se sube recién al enviarse.
 */
@Entity(
    tableName = "pruebas_pendientes",
    indices = [Index("usuario")] // se consulta siempre por usuario
)
data class PruebaPendienteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val usuario: String,
    val equipo: String,
    @ColumnInfo(name = "tipo_prueba") val tipoPrueba: String,
    val fecha: String,
    val hora: String,
    val medicion: String,
    val unidad: String,
    val resultado: String,
    val observaciones: String,
    @ColumnInfo(name = "foto_uri") val fotoUri: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
    @ColumnInfo(name = "guardada_en") val guardadaEn: Long,
    val intentos: Int = 0
)

/** Fila de la base de datos -> modelo que usan los ViewModels. */
fun PruebaPendienteEntity.aModelo() = PruebaPendiente(
    id = id,
    prueba = Prueba(
        equipo = equipo,
        tipoPrueba = tipoPrueba,
        fecha = fecha,
        hora = hora,
        medicion = medicion,
        unidad = unidad,
        resultado = resultado,
        observaciones = observaciones,
        fotoUri = fotoUri,
        latitud = latitud,
        longitud = longitud,
        creadoPor = usuario
    ),
    usuario = usuario,
    guardadaEn = guardadaEn,
    intentos = intentos
)

/** Prueba del formulario -> fila nueva (id 0: Room asigna el siguiente). */
fun Prueba.aEntidad(usuario: String, guardadaEn: Long) = PruebaPendienteEntity(
    usuario = usuario,
    equipo = equipo,
    tipoPrueba = tipoPrueba,
    fecha = fecha,
    hora = hora,
    medicion = medicion,
    unidad = unidad,
    resultado = resultado,
    observaciones = observaciones,
    fotoUri = fotoUri,
    latitud = latitud,
    longitud = longitud,
    guardadaEn = guardadaEn
)
