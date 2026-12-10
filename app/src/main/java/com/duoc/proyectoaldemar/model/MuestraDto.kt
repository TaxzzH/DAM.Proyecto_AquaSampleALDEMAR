package com.duoc.proyectoaldemar.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class MuestraDto(
    @SerialName("id") val id: String,
    @SerialName("fecha_hora") val fechaHora: Long,
    @SerialName("centro") val centro: String,
    @SerialName("tren") val tren: String,
    @SerialName("linea") val linea: String,
    @SerialName("tramo_cm") val tramoCm: Int,
    @SerialName("operador") val operador: String,
    @SerialName("conteo") val conteo: Int,
    @SerialName("calibre_mm") val calibreMm: Double? = null,
    @SerialName("foto_url") val fotoUrl: String? = null,
    @SerialName("observaciones") val observaciones: String = "",
    @SerialName("estado") val estado: String,
    @SerialName("comentario_supervisor") val comentarioSupervisor: String = "",
    @SerialName("propietario_supabase_id") val propietarioSupabaseId: String? = null,
    @SerialName("revision_version") val revisionVersion: Long = 0,
    @SerialName("ultima_revision_por") val ultimaRevisionPor: String? = null,
    @SerialName("ultima_revision_en") val ultimaRevisionEn: String? = null,
    @SerialName("numero_muestra") val numeroMuestra: String? = null
) {
    fun toJsonObject(): JsonObject = buildJsonObject {
        put("id", id)
        put("fecha_hora", fechaHora)
        put("centro", centro)
        put("tren", tren)
        put("linea", linea)
        put("tramo_cm", tramoCm)
        put("operador", operador)
        put("conteo", conteo)
        calibreMm?.let { put("calibre_mm", it) }
        fotoUrl?.let { put("foto_url", it) }
        put("observaciones", observaciones)
        put("estado", estado)
        put("comentario_supervisor", comentarioSupervisor)
        propietarioSupabaseId?.let { put("propietario_supabase_id", it) }
    }

    fun aMuestraLocal(existente: Muestra?): Muestra {
        val estadoLocal = Estado.entries.firstOrNull { it.name == estado }
            ?: throw IllegalArgumentException("Estado remoto no reconocido: $estado")
        val fotoRemota = fotoUrl?.takeIf {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        }

        val asistidoLocal = existente?.takeUnless {
            it.fotoUrlRemota != null && fotoRemota != null && it.fotoUrlRemota != fotoRemota
        }?.conteoAsistido
            ?.coerceIn(0, conteo.coerceAtLeast(0)) ?: 0
        return Muestra(
            id = existente?.id ?: 0,
            uuid = id,
            numeroMuestra = numeroMuestra,
            fechaHora = fechaHora,
            centro = centro,
            tren = tren,
            linea = linea,
            tramoCm = tramoCm,
            operador = operador,
            conteo = conteo,
            conteoManual = conteo - asistidoLocal,
            conteoAsistido = asistidoLocal,
            calibreMm = calibreMm,
            fotoPath = existente?.fotoPath ?: fotoRemota,
            fotoLocalPath = existente?.fotoLocalPath,
            fotoUrlRemota = fotoRemota,
            observaciones = observaciones,
            estado = estadoLocal,
            comentarioSupervisor = comentarioSupervisor,
            sincronizada = true,
            estadoSincronizacion = EstadoSincronizacion.SINCRONIZADA,
            propietarioSupabaseId = propietarioSupabaseId,
            revisionVersion = revisionVersion,
            ultimaRevisionPor = ultimaRevisionPor,
            ultimaRevisionEn = ultimaRevisionEn
        )
    }
}

private fun String?.urlRemotaValida(): String? =
    this?.trim()?.takeIf {
        it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
    }

fun Muestra.aDto(fotoUrlRemota: String? = null): MuestraDto {
    val remoteUrl = fotoUrlRemota.urlRemotaValida()
        ?: this.fotoUrlRemota.urlRemotaValida()
        ?: this.fotoPath.urlRemotaValida()

    return MuestraDto(
        id = uuid,
        numeroMuestra = numeroMuestra,
        fechaHora = fechaHora,
        centro = centro,
        tren = tren,
        linea = linea,
        tramoCm = tramoCm,
        operador = operador,
        conteo = conteo,
        calibreMm = calibreMm,
        fotoUrl = remoteUrl,
        observaciones = observaciones,
        estado = estado.name,
        comentarioSupervisor = comentarioSupervisor,
        propietarioSupabaseId = propietarioSupabaseId,
        revisionVersion = revisionVersion
    )
}
