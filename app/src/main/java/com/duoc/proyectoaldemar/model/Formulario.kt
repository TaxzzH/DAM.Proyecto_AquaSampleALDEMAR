package com.duoc.proyectoaldemar.model

import java.util.UUID

internal const val MAX_CONTEO_MUESTRA = 5000

/** Lo que el usuario escribe en la pantalla. Todo es texto para poder validarlo antes de convertirlo. */
data class Formulario(
    val id: Long = 0,
    val uuid: String = "",
    val fechaHora: Long = System.currentTimeMillis(),
    val operador: String = "",
    val centro: String = "",
    val tren: String = "",
    val linea: String = "",
    val tramo: String = "20",
    val conteoManual: String = "0",
    val conteoAsistido: String = "0",
    val calibre: String = "",
    val observaciones: String = "",
    val fotoPath: String? = null,
    val fotoLocalPath: String? = null,
    val fotoUrlRemota: String? = null,
    val estado: Estado = Estado.BORRADOR,
    val comentarioSupervisor: String = "",
    val estadoSincronizacion: EstadoSincronizacion = EstadoSincronizacion.PENDIENTE,
    val propietarioSupabaseId: String? = null,
    val revisionVersion: Long = 0,
    val ultimaRevisionPor: String? = null,
    val ultimaRevisionEn: String? = null,
    val numeroMuestra: String? = null
) {
    val totalCalculado: Int?
        get() {
            val manual = conteoManual.toIntOrNull() ?: return null
            val asistido = conteoAsistido.toIntOrNull() ?: return null
            if (manual !in 0..MAX_CONTEO_MUESTRA || asistido !in 0..MAX_CONTEO_MUESTRA) return null
            return (manual + asistido).takeIf { it <= MAX_CONTEO_MUESTRA }
        }

    val conteo: String get() = totalCalculado?.toString().orEmpty()

    fun aMuestra(estado: Estado): Result<Muestra> {
        val manual = conteoManual.toIntOrNull()
        val asistido = conteoAsistido.toIntOrNull()

        if (manual == null) {
            return Result.failure(IllegalArgumentException("Conteo manual no numérico: '$conteoManual'"))
        }
        if (asistido == null) {
            return Result.failure(IllegalArgumentException("Conteo asistido no numérico: '$conteoAsistido'"))
        }
        if (manual !in 0..5000) {
            return Result.failure(IllegalArgumentException("Conteo manual fuera de rango (0-5000): $manual"))
        }
        if (asistido !in 0..5000) {
            return Result.failure(IllegalArgumentException("Conteo asistido fuera de rango (0-5000): $asistido"))
        }

        val total = totalCalculado
            ?: return Result.failure(IllegalArgumentException("El conteo total no puede superar 5000"))

        val muestra = Muestra(
            id = id,
            uuid = uuid.ifBlank { UUID.randomUUID().toString() },
            numeroMuestra = numeroMuestra,
            fechaHora = fechaHora,
            centro = centro,
            tren = tren,
            linea = linea,
            tramoCm = tramo.toIntOrNull() ?: 20,
            operador = operador,
            conteo = total,
            conteoManual = manual,
            conteoAsistido = asistido,
            calibreMm = calibre.replace(',', '.').toDoubleOrNull(),
            fotoPath = fotoPath,
            fotoLocalPath = fotoLocalPath ?: fotoPath?.takeUnless { it.startsWith("http://", true) || it.startsWith("https://", true) },
            fotoUrlRemota = fotoUrlRemota ?: fotoPath?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) },
            observaciones = observaciones.trim(),
            estado = estado,
            comentarioSupervisor = comentarioSupervisor,
            propietarioSupabaseId = propietarioSupabaseId,
            revisionVersion = revisionVersion,
            ultimaRevisionPor = ultimaRevisionPor,
            ultimaRevisionEn = ultimaRevisionEn,
            sincronizada = false,
            estadoSincronizacion = EstadoSincronizacion.PENDIENTE
        )
        return Result.success(muestra)
    }

    companion object {
        fun desde(m: Muestra): Formulario {
            val asistido = m.conteoAsistido.coerceIn(0, m.conteo.coerceAtLeast(0))
            val manual = m.conteo - asistido
            return Formulario(
                id = m.id,
                uuid = m.uuid,
                numeroMuestra = m.numeroMuestra,
                fechaHora = m.fechaHora,
                operador = m.operador,
                centro = m.centro,
                tren = m.tren,
                linea = m.linea,
                tramo = m.tramoCm.toString(),
                conteoManual = manual.toString(),
                conteoAsistido = asistido.toString(),
                calibre = m.calibreMm?.toString() ?: "",
                observaciones = m.observaciones,
                fotoPath = m.fotoPath,
                fotoLocalPath = m.fotoLocalPath ?: m.fotoPath?.takeUnless { it.startsWith("http://", true) || it.startsWith("https://", true) },
                fotoUrlRemota = m.fotoUrlRemota ?: m.fotoPath?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) },
                estado = m.estado,
                comentarioSupervisor = m.comentarioSupervisor,
                estadoSincronizacion = m.estadoSincronizacion,
                propietarioSupabaseId = m.propietarioSupabaseId,
                revisionVersion = m.revisionVersion,
                ultimaRevisionPor = m.ultimaRevisionPor,
                ultimaRevisionEn = m.ultimaRevisionEn
            )
        }
    }
}
