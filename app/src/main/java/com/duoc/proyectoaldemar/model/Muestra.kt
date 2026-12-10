package com.duoc.proyectoaldemar.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class Estado(val etiqueta: String) {
    BORRADOR("Borrador"),
    PENDIENTE("Pendiente"),
    OBSERVADO("Observado"),
    CORREGIDO("Corregido"),
    VALIDADO("Validado")
}

enum class EstadoSincronizacion(val etiqueta: String) {
    PENDIENTE("Pendiente de envío"),
    EN_PROCESO("Pendiente de envío"),
    SINCRONIZADA("Sincronizada"),
    ERROR("Error de sincronización")
}

/** Una muestra de choritos: tramo de cuerda contado por un operador en terreno. */
@Entity(
    tableName = "muestras",
    indices = [Index(value = ["uuid"], unique = true)]
)
data class Muestra(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = UUID.randomUUID().toString(),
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
    val fotoLocalPath: String? = null,
    val fotoUrlRemota: String? = null,
    val observaciones: String = "",
    val estado: Estado = Estado.BORRADOR,
    val comentarioSupervisor: String = "",
    val sincronizada: Boolean = false,
    val estadoSincronizacion: EstadoSincronizacion = EstadoSincronizacion.PENDIENTE,
    val propietarioSupabaseId: String? = null,
    @androidx.room.ColumnInfo(defaultValue = "0") val revisionVersion: Long = 0,
    val ultimaRevisionPor: String? = null,
    val ultimaRevisionEn: String? = null,
    val numeroMuestra: String? = null
)

// La propiedad nula se conserva en el archivo histórico y en los perfiles que esperan vinculación.
fun Muestra.etiquetaSync(): String = when {
    sincronizada -> EstadoSincronizacion.SINCRONIZADA.etiqueta
    operador.startsWith("LOCAL-") && propietarioSupabaseId == null -> "Pendiente de vinculación"
    propietarioSupabaseId == null || estado !in listOf(Estado.PENDIENTE, Estado.CORREGIDO) -> "Solo local"
    else -> estadoSincronizacion.etiqueta
}

fun Muestra.operadorLegible(): String = when {
    operador.startsWith("IF-") -> "Operador ${operador.removePrefix("IF-").take(8)}"
    operador.startsWith("LOCAL-") -> "Operador local ${operador.substringAfterLast('-')}"
    else -> operador
}
