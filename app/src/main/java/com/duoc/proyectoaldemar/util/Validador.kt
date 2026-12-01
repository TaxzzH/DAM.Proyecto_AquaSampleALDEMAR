package com.duoc.proyectoaldemar.util

import com.duoc.proyectoaldemar.model.Formulario
import java.io.File

object Validador {

    fun esUrlRemota(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val lower = path.lowercase().trim()
        return lower.startsWith("http://") || lower.startsWith("https://")
    }

    fun esFotoValida(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val p = path.trim()
        if (esUrlRemota(p)) {
            return p.startsWith("http://", ignoreCase = true) || p.startsWith("https://", ignoreCase = true)
        }
        val file = File(p)
        return file.exists() && file.isFile && file.length() > 0L
    }

    /**
     * Devuelve un mapa campo -> mensaje de error. Mapa vacío = formulario válido.
     * Al enviar a revisión (enviar = true) exige conteo > 0 y foto válida.
     */
    fun validar(f: Formulario, enviar: Boolean): Map<String, String> = buildMap {
        if (f.centro.isBlank()) put("centro", "Selecciona el centro")
        if (f.tren.isBlank()) put("tren", "Selecciona el tren")
        if (f.linea.isBlank()) put("linea", "Selecciona la línea")

        val tramoNum = f.tramo.toIntOrNull()
        if (tramoNum == null || tramoNum !in 1..200) put("tramo", "El tramo debe estar entre 1 y 200 cm")

        val manual = f.conteoManual.toLongOrNull()
        val asistido = f.conteoAsistido.toLongOrNull()

        if (manual == null || manual !in 0L..5000L) {
            put("conteo", "El conteo manual debe estar entre 0 y 5000")
        } else if (asistido == null || asistido !in 0L..5000L) {
            put("conteo", "El conteo asistido debe estar entre 0 y 5000")
        } else {
            val totalLong = manual + asistido
            if (totalLong > 5000L) {
                put("conteo", "El conteo total no puede superar 5000")
            } else if (enviar && totalLong == 0L) {
                put("conteo", "El conteo debe ser mayor a 0 para enviar")
            }
        }

        if (f.calibre.isNotBlank()) {
            val cal = f.calibre.replace(',', '.').toDoubleOrNull()
            if (cal == null || cal <= 0 || cal > 150) put("calibre", "El calibre debe estar entre 0 y 150 mm")
        }

        if (f.observaciones.length > 300) put("observaciones", "Máximo 300 caracteres")

        if (enviar) {
            val foto = Fotos.resolverFuenteFoto(f.fotoLocalPath, f.fotoUrlRemota, f.fotoPath)
            if (foto.isNullOrBlank()) {
                put("foto", "Debes adjuntar una fotografía")
            } else if (!esFotoValida(foto)) {
                put("foto", "La fotografía adjunta no es válida o el archivo no existe")
            }
        }
    }

    fun comentarioValido(texto: String) = texto.trim().length >= 5
}
