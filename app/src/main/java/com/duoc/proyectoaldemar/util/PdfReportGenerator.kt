package com.duoc.proyectoaldemar.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Muestra
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {
    fun generarReporteMuestras(
        context: Context,
        muestras: List<Muestra>,
        filtroCentro: String,
        filtroPeriodo: String,
        filtroEstado: String,
        densidadPromedio: Double,
        esDemo: Boolean = false
    ): File {
        val emitido = Date()
        val carpeta = File(context.filesDir, "reportes")
        if (!carpeta.isDirectory && !carpeta.mkdirs() && !carpeta.isDirectory) {
            throw java.io.IOException("No se pudo preparar la carpeta de reportes.")
        }
        val sello = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(emitido)
        val archivo = File.createTempFile("Reporte_AquaTraz_${sello}_", ".pdf", carpeta)
        val pdf = PdfDocument()
        try {
            val reporte = Reporte(pdf, emitido, esDemo)
            try {
                reporte.dibujar(muestras, filtroCentro, filtroPeriodo, filtroEstado, densidadPromedio)
                archivo.outputStream().buffered().use(pdf::writeTo)
            } finally {
                reporte.terminar()
                pdf.close()
            }
            return archivo
        } catch (e: Exception) {
            archivo.delete()
            throw e
        }
    }

    private class Reporte(
        private val pdf: PdfDocument,
        private val emitido: Date,
        private val esDemo: Boolean
    ) {
        private val fecha = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("es-CL"))
        private val azul = Color.rgb(0, 119, 182)
        private val marino = Color.rgb(11, 48, 68)
        private val papel = Color.rgb(245, 249, 252)
        private val tinta = Color.rgb(27, 27, 27)
        private val gris = Color.rgb(67, 85, 98)
        private val linea = Color.rgb(209, 223, 231)
        private val pincel = Paint(Paint.ANTI_ALIAS_FLAG)
        private val cuerpo = tipo(10.5f, tinta)
        private val etiqueta = tipo(9.5f, gris, true)
        private val seccion = tipo(13f, marino, true)
        private val titulo = tipo(24f, Color.WHITE, true)
        private val blanco = tipo(10.5f, Color.WHITE)
        private val valor = tipo(20f, azul, true)
        private var numero = 0
        private var y = TOP
        private var detalle = false
        private var paginaAbierta = false
        private var muestraActual: String? = null
        private lateinit var pagina: PdfDocument.Page
        private val canvas: Canvas get() = pagina.canvas

        fun dibujar(muestras: List<Muestra>, centro: String, periodo: String, estado: String, densidad: Double) {
            abrirPagina()
            encabezado("Resumen del reporte")
            indicadores(muestras.size, muestras.sumOf { it.conteo.toLong() }, densidad)
            encabezado("Filtros aplicados")
            parrafo("Centro: $centro", cuerpo)
            parrafo("Período: $periodo", cuerpo)
            parrafo("Estado de revisión: $estado", cuerpo)
            if (esDemo) parrafo("Archivo histórico local. Puede contener datos sintéticos.", etiqueta)
            if (esDemo || muestras.any { !it.sincronizada }) {
                parrafo("Reporte generado en el dispositivo. Incluye registros sin confirmación en Supabase.", etiqueta)
            }
            y += 12f

            if (muestras.isNotEmpty()) {
                encabezado("Estados de revisión")
                val estados = muestras.groupingBy { it.estado }.eachCount()
                parrafo(Estado.entries.joinToString("  /  ") { "${it.etiqueta}: ${estados[it] ?: 0}" }, cuerpo)
                y += 12f
                reserva(23f + altoNecesario(campos(muestras.first())))
                detalle = true
                encabezado("Detalle de muestras")
                muestras.forEach(::registro)
            } else {
                encabezado("Detalle de muestras")
                parrafo("No hay muestras que coincidan con los filtros seleccionados.", cuerpo)
            }
            cerrarPagina()
        }

        private fun indicadores(cantidad: Int, individuos: Long, densidad: Double) {
            reserva(64f)
            val kpis = listOf(
                "Muestras" to cantidad.toString(),
                "Individuos" to individuos.toString(),
                "Densidad media (ind/m)" to String.format(Locale.US, "%.1f", densidad)
            )
            val ancho = (ANCHO - 16f) / 3f
            kpis.forEachIndexed { i, (nombre, cifra) ->
                val x = MARGEN + i * (ancho + 8f)
                caja(x, y, x + ancho, y + 54f, papel)
                caja(x, y, x + ancho, y + 2f, azul)
                canvas.drawText(nombre, x + 10f, y + 17f, etiqueta)
                canvas.drawText(cifra, x + 10f, y + 42f, valor)
            }
            y += 65f
        }

        private fun campos(m: Muestra): List<String> = buildList {
            add("Fecha y hora: ${fecha.format(Date(m.fechaHora))}")
            add("Centro: ${m.centro}")
            add("Tren: ${m.tren}  /  Línea: ${m.linea}")
            add("Tramo: ${m.tramoCm} cm  /  Conteo total: ${m.conteo} ind.")
            add("Operador: ${m.operador}")
            if (m.uuid.isNotBlank()) add("UUID: ${m.uuid}")
            add("Observaciones: ${m.observaciones.ifBlank { "Sin observaciones" }}")
            if (m.comentarioSupervisor.isNotBlank()) add("Revisión del supervisor: ${m.comentarioSupervisor}")
        }

        private fun altoNecesario(datos: List<String>): Float {
            val alto = 42f + datos.sumOf { lineas(it, cuerpo, ANCHO - 20).size + 0.2 } * INTERLINEA
            return if (alto <= 590) alto.toFloat() else 54f
        }

        private fun registro(m: Muestra) {
            val datos = campos(m)
            reserva(altoNecesario(datos))
            muestraActual = m.numeroMuestra ?: "Sin número"
            caja(MARGEN, y, DERECHA, y + 30f, papel)
            caja(MARGEN, y, MARGEN + 3f, y + 30f, azul)
            canvas.drawText("Muestra #${muestraActual}", MARGEN + 10f, y + 19f, seccion)
            derecha("Revisión: ${m.estado.etiqueta}", DERECHA - 10f, y + 19f, etiqueta)
            y += 34f
            datos.forEach { parrafo(it, cuerpo, sangria = 10f) }
            muestraActual = null
            y += 8f
        }

        private fun encabezado(texto: String) {
            reserva(35f)
            canvas.drawText(texto, MARGEN, y + 13f, seccion)
            y += 23f
        }

        private fun parrafo(texto: String, tipo: TextPaint, sangria: Float = 0f) {
            val ancho = ANCHO - sangria * 2
            lineas(texto, tipo, ancho).forEach { parte ->
                reserva(INTERLINEA)
                canvas.drawText(parte, MARGEN + sangria, y + 11f, tipo)
                y += INTERLINEA
            }
            y += 3f
        }

        private fun reserva(alto: Float) {
            if (y + alto <= LIMITE) return
            cerrarPagina()
            abrirPagina()
        }

        private fun abrirPagina() {
            numero++
            pagina = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, numero).create())
            paginaAbierta = true
            canvas.drawColor(Color.WHITE)
            val primera = numero == 1
            val alto = if (primera) 106f else 68f
            caja(MARGEN, TOP, DERECHA, TOP + alto, marino)
            caja(MARGEN, TOP + alto - 4f, DERECHA, TOP + alto, azul)
            canvas.drawText("AquaTraz  /  ALDEMAR SpA", MARGEN + 16f, TOP + 24f, blanco)
            canvas.drawText("Reporte de muestras", MARGEN + 16f, TOP + (if (primera) 57f else 51f), titulo)
            if (primera) canvas.drawText("Emitido el ${fecha.format(emitido)}", MARGEN + 16f, TOP + 83f, blanco)
            y = TOP + alto + 15f
            if (detalle) {
                encabezado("Detalle de muestras")
                muestraActual?.let { parrafo("Muestra #$it (continuación)", etiqueta) }
            }
        }

        private fun cerrarPagina() {
            caja(MARGEN, 793f, DERECHA, 794f, linea)
            val pie = if (esDemo) "AquaTraz · ALDEMAR SpA · Exportación local" else "AquaTraz · ALDEMAR SpA"
            canvas.drawText(pie, MARGEN, 810f, etiqueta)
            derecha("Página $numero", DERECHA, 810f, etiqueta)
            pdf.finishPage(pagina)
            paginaAbierta = false
        }

        fun terminar() {
            if (paginaAbierta) pdf.finishPage(pagina)
        }

        private fun derecha(texto: String, x: Float, base: Float, tipo: TextPaint) {
            canvas.drawText(texto, x - tipo.measureText(texto), base, tipo)
        }

        private fun caja(x: Float, arriba: Float, derecha: Float, abajo: Float, color: Int) {
            pincel.color = color
            canvas.drawRect(x, arriba, derecha, abajo, pincel)
        }

        private fun tipo(tamano: Float, color: Int, negrita: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = tamano
            this.color = color
            typeface = if (negrita) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

        private fun lineas(texto: String, paint: TextPaint, ancho: Float): List<String> {
            val layout = StaticLayout.Builder.obtain(texto, 0, texto.length, paint, ancho.toInt())
                .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
                .build()
            return List(layout.lineCount) {
                texto.substring(layout.getLineStart(it), layout.getLineEnd(it)).trimEnd()
            }
        }

        companion object {
            private const val MARGEN = 36f
            private const val TOP = 34f
            private const val DERECHA = 559f
            private const val ANCHO = DERECHA - MARGEN
            private const val LIMITE = 778f
            private const val INTERLINEA = 15f
        }
    }
}
