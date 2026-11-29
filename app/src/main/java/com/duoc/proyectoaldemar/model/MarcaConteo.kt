package com.duoc.proyectoaldemar.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Marca normalizada de un individuo en la fotografía de una muestra. */
@Entity(
    tableName = "marcas_conteo",
    foreignKeys = [
        ForeignKey(
            entity = Muestra::class,
            parentColumns = ["uuid"],
            childColumns = ["muestraUuid"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["muestraUuid"])]
)
data class MarcaConteo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val muestraUuid: String,
    val xNorm: Double,
    val yNorm: Double,
    val orden: Int
)
