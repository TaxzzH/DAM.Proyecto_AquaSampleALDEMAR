package com.duoc.proyectoaldemar.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.RoomDatabase

@Entity(tableName = "muestras", indices = [Index(value = ["uuid"], unique = true)])
data class MuestraV4(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String,
    val fechaHora: Long,
    val centro: String,
    val tren: String,
    val linea: String,
    val tramoCm: Int,
    val operador: String,
    val conteo: Int,
    val conteoManual: Int = 0,
    val conteoAsistido: Int = 0,
    val calibreMm: Double? = null,
    val fotoPath: String? = null,
    val observaciones: String = "",
    val estado: String = "BORRADOR",
    val comentarioSupervisor: String = "",
    val sincronizada: Boolean = false,
    val estadoSincronizacion: String = "PENDIENTE"
)

@Entity(
    tableName = "marcas_conteo",
    foreignKeys = [
        ForeignKey(
            entity = MuestraV4::class,
            parentColumns = ["uuid"],
            childColumns = ["muestraUuid"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["muestraUuid"])]
)
data class MarcaConteoV4(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val muestraUuid: String,
    val xNorm: Double,
    val yNorm: Double,
    val orden: Int
)

@Dao
interface RoomSchemaV4MuestraDao {
    @Insert
    suspend fun insertar(muestra: MuestraV4)
}

@Dao
interface RoomSchemaV4MarcaDao {
    @Insert
    suspend fun insertar(marca: MarcaConteoV4)
}

@Database(entities = [MuestraV4::class, MarcaConteoV4::class], version = 4, exportSchema = false)
abstract class RoomSchemaV4 : RoomDatabase() {
    abstract fun muestraDao(): RoomSchemaV4MuestraDao
    abstract fun marcaDao(): RoomSchemaV4MarcaDao
}
