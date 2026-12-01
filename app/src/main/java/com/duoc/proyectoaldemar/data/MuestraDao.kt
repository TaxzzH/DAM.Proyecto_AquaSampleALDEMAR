package com.duoc.proyectoaldemar.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.duoc.proyectoaldemar.model.EstadoSincronizacion
import com.duoc.proyectoaldemar.model.Muestra
import kotlinx.coroutines.flow.Flow

@Dao
interface MuestraDao {
    @Query("SELECT * FROM muestras ORDER BY fechaHora DESC")
    fun observarTodas(): Flow<List<Muestra>>

    @Query("SELECT * FROM muestras WHERE id = :id")
    fun observar(id: Long): Flow<Muestra?>

    @Query("SELECT * FROM muestras WHERE id = :id")
    suspend fun obtener(id: Long): Muestra?

    @Query("SELECT EXISTS(SELECT 1 FROM muestras WHERE fotoLocalPath = :path OR fotoPath = :path)")
    suspend fun fotoLocalReferenciada(path: String): Boolean

    /** Devuelve las muestras para reintentos automáticos del Worker (excluye ERROR y SINCRONIZADA). */
    @Query("SELECT * FROM muestras WHERE estado != 'BORRADOR' AND estadoSincronizacion IN ('PENDIENTE', 'EN_PROCESO') AND propietarioInsforgeId = :propietarioInsforgeId")
    suspend fun porSincronizarParaWorker(propietarioInsforgeId: String): List<Muestra>

    /** Devuelve las muestras para sincronización manual (incluye PENDIENTE, EN_PROCESO y ERROR). */
    @Query("SELECT * FROM muestras WHERE estado != 'BORRADOR' AND estadoSincronizacion != 'SINCRONIZADA' AND propietarioInsforgeId = :propietarioInsforgeId")
    suspend fun porSincronizarTodo(propietarioInsforgeId: String): List<Muestra>

    @Query("UPDATE muestras SET estadoSincronizacion = 'PENDIENTE', sincronizada = 0 WHERE estadoSincronizacion = 'ERROR' AND estado != 'BORRADOR' AND propietarioInsforgeId = :propietarioInsforgeId")
    suspend fun rearmarErroresParaReintentoManual(propietarioInsforgeId: String)

    @Query("UPDATE muestras SET estadoSincronizacion = :estadoSinc, sincronizada = :sincronizada WHERE uuid = :uuid")
    suspend fun actualizarEstadoSincronizacion(uuid: String, estadoSinc: EstadoSincronizacion, sincronizada: Boolean)

    /** Inserta si id = 0, actualiza si ya existe. */
    @Upsert
    suspend fun guardar(muestra: Muestra)

    @Delete
    suspend fun eliminar(muestra: Muestra)
}
