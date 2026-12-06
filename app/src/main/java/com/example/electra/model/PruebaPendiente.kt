package com.example.electra.model

/**
 * Prueba que se registró sin conexión y quedó guardada en el teléfono (Room) a la espera de
 * enviarse a pruebas-service. [intentos] cuenta los envíos fallidos.
 */
data class PruebaPendiente(
    val id: Long,
    val prueba: Prueba,
    val usuario: String,
    val guardadaEn: Long,
    val intentos: Int = 0
)
