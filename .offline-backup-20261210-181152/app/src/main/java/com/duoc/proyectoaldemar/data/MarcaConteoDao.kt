package com.duoc.proyectoaldemar.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.duoc.proyectoaldemar.model.MarcaConteo
import kotlinx.coroutines.flow.Flow

@Dao
interface MarcaConteoDao {
    @Query("SELECT * FROM marcas_conteo WHERE muestraUuid = :muestraUuid ORDER BY orden")
    fun observarPorMuestra(muestraUuid: String): Flow<List<MarcaConteo>>

    @Query("SELECT * FROM marcas_conteo WHERE muestraUuid = :muestraUuid ORDER BY orden")
    suspend fun obtenerPorMuestra(muestraUuid: String): List<MarcaConteo>

    @Query("DELETE FROM marcas_conteo WHERE muestraUuid = :muestraUuid")
    suspend fun eliminarPorMuestra(muestraUuid: String)

    @Insert
    suspend fun insertar(marcas: List<MarcaConteo>)

    @Transaction
    suspend fun reemplazarMarcasPorMuestra(muestraUuid: String, marcas: List<MarcaConteo>) {
        eliminarPorMuestra(muestraUuid)
        if (marcas.isNotEmpty()) {
            insertar(marcas.mapIndexed { index, marca ->
                marca.copy(id = 0, muestraUuid = muestraUuid, orden = index + 1)
            })
        }
    }
}
