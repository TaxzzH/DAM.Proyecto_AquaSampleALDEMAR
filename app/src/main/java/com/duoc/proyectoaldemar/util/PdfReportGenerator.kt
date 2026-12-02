package com.duoc.proyectoaldemar.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.duoc.proyectoaldemar.model.Muestra
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val FOOTER_Y = 812f

    fun generarReporteMuestras(
        context: Context,
        muestras: List<Muestra>,
        filtroCentro: String,
        filtroPeriodo: String,
        filtroEstado: String,
        densidadPromedio: Double
    ): File {
        val dirReportes = File(context.filesDir, "reportes").apply {
            if (!exists()) mkdirs()
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val archivoPdf = File(dirReportes, "Reporte_AquaTraz_$stamp.pdf")

        val sdfFecha = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val pdf = PdfDocument()

        val titlePaint = Paint().apply {
            color = Color.rgb(0, 119, 182)
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 10.5f
        }
        val sectionPaint = Paint().apply {
            color = Color.BLACK
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 9.5f
        }
        val mutedPaint = Paint().apply {
            color = Color.GRAY
            textSize = 8.5f
        }
        val dividerPaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = 44f

        fun dibujarPieDePagina() {
            canvas.drawLine(MARGIN, FOOTER_Y - 14f, PAGE_WIDTH - MARGIN, FOOTER_Y - 14f, dividerPaint)
            canvas.drawText(
                "AquaTraz · Reporte académico con datos sintéticos",
                MARGIN,
                FOOTER_Y,
                mutedPaint
            )
            canvas.drawText(
                "Página $pageNumber",
                PAGE_WIDTH - MARGIN - 48f,
                FOOTER_Y,
                mutedPaint
            )
        }

        fun nuevaPagina() {
            dibujarPieDePagina()
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = 44f
        }

        // Cabecera
        canvas.drawText("AquaTraz - Reporte de Muestras", MARGIN, y, titlePaint)
        y += 18f
        canvas.drawText("ALDEMAR SpA · Emitido: ${sdfFecha.format(Date())}", MARGIN, y, subtitlePaint)
        y += 14f
        canvas.drawText(
            "Filtros: Centro=$filtroCentro | Período=$filtroPeriodo | Estado=$filtroEstado",
            MARGIN,
            y,
            subtitlePaint
        )
        y += 14f
        canvas.drawText(
            "Resumen: ${muestras.size} muestra(s) | ${muestras.sumOf { it.conteo }} individuos | Densidad prom.: ${"%.1f".format(Locale.US, densidadPromedio)} ind/m",
            MARGIN,
            y,
            sectionPaint
        )
        y += 12f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, dividerPaint)
        y += 18f

        if (muestras.isEmpty()) {
            canvas.drawText("No hay muestras que coincidan con los filtros seleccionados.", MARGIN, y, bodyPaint)
        } else {
            muestras.forEachIndexed { index, m ->
                val obsTexto = m.observaciones.ifBlank { "Sin observaciones" }
                val obsLineas = dividirEnLineas("Obs.: $obsTexto", 88)
                val bloqueAlto = 44f + (obsLineas.size * 12f) + 10f

                if (y + bloqueAlto > FOOTER_Y - 20f) {
                    nuevaPagina()
                }

                val idCorto = m.uuid.take(8).uppercase(Locale.US)
                val fechaTxt = sdfFecha.format(Date(m.fechaHora))
                canvas.drawText(
                    "${index + 1}. ID: #${m.id} ($idCorto) · Estado: ${m.estado.etiqueta} · Fecha: $fechaTxt",
                    MARGIN,
                    y,
                    sectionPaint
                )
                y += 14f
                canvas.drawText(
                    "Centro: ${m.centro} | ${m.tren} | ${m.linea} | Longitud/Tramo: ${m.tramoCm} cm | Conteo: ${m.conteo} ind.",
                    MARGIN + 6f,
                    y,
                    bodyPaint
                )
                y += 13f
                obsLineas.forEach { linea ->
                    canvas.drawText(linea, MARGIN + 6f, y, mutedPaint)
                    y += 12f
                }
                y += 4f
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, dividerPaint)
                y += 12f
            }
        }

        dibujarPieDePagina()
        pdf.finishPage(page)

        FileOutputStream(archivoPdf).use { out ->
            pdf.writeTo(out)
        }
        pdf.close()

        return archivoPdf
    }

    private fun dividirEnLineas(texto: String, maxChars: Int): List<String> {
        val limpio = texto.replace("\n", " ").trim()
        if (limpio.length <= maxChars) return listOf(limpio)
        val resultado = mutableListOf<String>()
        var inicio = 0
        while (inicio < limpio.length) {
            val fin = (inicio + maxChars).coerceAtMost(limpio.length)
            resultado.add(limpio.substring(inicio, fin))
            inicio = fin
        }
        return resultado
    }
}
