package com.duoc.proyectoaldemar.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.EstadoSincronizacion
import com.duoc.proyectoaldemar.model.Muestra
import kotlinx.coroutines.flow.Flow

@Dao
interface MuestraDao {
    @Query("SELECT * FROM muestras ORDER BY fechaHora DESC")
    fun observarTodas(): Flow<List<Muestra>>

    @Query("""
        SELECT * FROM muestras AS m
        WHERE (
            (:propietario IS NULL AND m.propietarioSupabaseId IS NULL AND (
                m.operador = :codigo OR (:soloOperador = 0 AND :codigo LIKE 'LOCAL-%' AND m.operador LIKE 'LOCAL-%')
            ))
            OR (:propietario IS NOT NULL AND (
                m.propietarioSupabaseId = :propietario
                OR (m.propietarioSupabaseId IS NULL AND m.operador = :codigo)
                OR (:soloOperador = 0 AND m.sincronizada = 1 AND EXISTS (
                    SELECT 1 FROM accesos_muestras AS a
                    WHERE a.cuenta = :propietario AND a.muestraUuid = m.uuid
                ))
            ))
        )
        AND (:incluir IS NULL OR m.estado = :incluir)
        AND (:excluir IS NULL OR m.estado != :excluir)
        AND (:muestraId IS NULL OR m.id = :muestraId)
        ORDER BY m.fechaHora DESC, m.id DESC
    """)
    fun observarConsulta(
        codigo: String, propietario: String?, soloOperador: Boolean, incluir: Estado?, excluir: Estado?,
        muestraId: Long? = null
    ): Flow<List<Muestra>>

    @Query("DELETE FROM accesos_muestras WHERE cuenta = :cuenta")
    suspend fun retirarAccesos(cuenta: String)

    @Upsert
    suspend fun guardarAccesos(accesos: List<AccesoMuestra>)

    @Query("SELECT * FROM muestras WHERE id = :id")
    fun observar(id: Long): Flow<Muestra?>

    @Query("SELECT * FROM muestras WHERE id = :id")
    suspend fun obtener(id: Long): Muestra?

    @Query("SELECT * FROM muestras WHERE uuid = :uuid LIMIT 1")
    suspend fun obtenerPorUuid(uuid: String): Muestra?

    @Query("SELECT * FROM muestras WHERE uuid IN (:uuids) AND estado != 'BORRADOR' AND estadoSincronizacion = 'SINCRONIZADA'")
    suspend fun sincronizadasPorUuid(uuids: List<String>): List<Muestra>

    @Query("SELECT EXISTS(SELECT 1 FROM muestras WHERE fotoLocalPath = :path OR fotoPath = :path)")
    suspend fun fotoLocalReferenciada(path: String): Boolean

    /** Devuelve las muestras para reintentos automáticos del Worker (excluye ERROR y SINCRONIZADA). */
    @Query("SELECT * FROM muestras WHERE estado IN ('PENDIENTE', 'CORREGIDO') AND estadoSincronizacion IN ('PENDIENTE', 'EN_PROCESO') AND propietarioSupabaseId = :propietarioSupabaseId")
    suspend fun porSincronizarParaWorker(propietarioSupabaseId: String): List<Muestra>

    /** Devuelve las muestras para sincronización manual (incluye PENDIENTE, EN_PROCESO y ERROR). */
    @Query("SELECT * FROM muestras WHERE estado IN ('PENDIENTE', 'CORREGIDO') AND estadoSincronizacion != 'SINCRONIZADA' AND propietarioSupabaseId = :propietarioSupabaseId")
    suspend fun porSincronizarTodo(propietarioSupabaseId: String): List<Muestra>

    @Query("UPDATE muestras SET estadoSincronizacion = 'PENDIENTE', sincronizada = 0 WHERE estadoSincronizacion = 'ERROR' AND estado IN ('PENDIENTE', 'CORREGIDO') AND propietarioSupabaseId = :propietarioSupabaseId")
    suspend fun rearmarErroresParaReintentoManual(propietarioSupabaseId: String)

    @Query("UPDATE muestras SET estadoSincronizacion = :estadoSinc, sincronizada = :sincronizada WHERE uuid = :uuid")
    suspend fun actualizarEstadoSincronizacion(uuid: String, estadoSinc: EstadoSincronizacion, sincronizada: Boolean)

    /** Inserta si id = 0, actualiza si ya existe. */
    @Upsert
    suspend fun guardar(muestra: Muestra)

    @Delete
    suspend fun eliminar(muestra: Muestra)
}
