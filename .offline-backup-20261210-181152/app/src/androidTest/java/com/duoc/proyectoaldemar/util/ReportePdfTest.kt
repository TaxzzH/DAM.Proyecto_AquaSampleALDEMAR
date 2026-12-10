package com.duoc.proyectoaldemar.util

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Muestra
import java.io.File
import java.text.Normalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@SdkSuppress(minSdkVersion = 35)
class ReportePdfTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun unaMuestraConAcentosFiltrosYReferenciaCompleta() {
        val archivo = generar(listOf(muestra(1)), "Bahía Ñandú", "Últimos 7 días", "Validado", esDemo = true)
        val paginas = revisar(archivo, "pdf-una")
        assertEquals(1, paginas.size)
        val texto = paginas.single()
        listOf("AquaTraz", "ALDEMAR SpA", "Bahía Ñandú", "Últimos 7 días", "UUID: evidencia-1",
            "ñ á é í ó ú", "Conteo total: 27", "Revisión del supervisor", "Página 1").forEach {
            assertTrue("Falta $it en $texto", contiene(texto, it))
        }
        val sinModoDemo = generar(listOf(muestra(1)), "Todos", "Todo el período", "Todos")
        assertTrue(!contiene(textoPrimeraPagina(sinModoDemo), "datos sintéticos"))
    }

    @Test
    fun variasMuestrasConEstadosYExportacionesDistintas() {
        val muestras = listOf(muestra(2, Estado.PENDIENTE), muestra(3, Estado.OBSERVADO), muestra(4))
        val uno = generar(muestras, "Todos", "Todo el período", "Todos", esDemo = true)
        val dos = generar(muestras, "Bahía Ñandú", "Últimos 30 días", "Observado", esDemo = true)
        assertNotEquals(uno.name, dos.name)
        val texto = revisar(dos, "pdf-varias").joinToString(" ")
        listOf("Pendiente", "Observado", "Validado", "datos sintéticos", "Últimos 30 días").forEach {
            assertTrue("Falta $it", texto.contains(it))
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dos)
        assertEquals("content", uri.scheme)
        assertEquals("application/pdf", context.contentResolver.getType(uri))
        val cabecera = ByteArray(5)
        context.contentResolver.openInputStream(uri)!!.use { assertEquals(5, it.read(cabecera)) }
        assertEquals("%PDF-", String(cabecera, Charsets.US_ASCII))
    }

    @Test
    fun muchasMuestrasRepitenCabeceraYPieYNoPierdenRegistros() {
        val muestras = (100L..121L).map { muestra(it) }
        val paginas = revisar(generar(muestras, "Todos", "Todo el período", "Todos"), "pdf-paginado")
        assertTrue(paginas.size > 2)
        paginas.forEachIndexed { i, pagina ->
            assertTrue(pagina.contains("Detalle de muestras"))
            assertTrue(pagina.contains("Página ${i + 1}"))
            assertTrue(pagina.contains("UUID: evidencia-"))
        }
        val texto = paginas.joinToString(" ")
        muestras.forEach { assertTrue(texto.contains("UUID: ${it.uuid}")) }
    }

    @Test
    fun centroYObservacionesExtensasPuedenContinuarEnOtraPagina() {
        val muestra = muestra(50).copy(
            centro = "Centro experimental de observación costera Bahía Ñandú ".repeat(5).trim(),
            observaciones = "Revisión con tildes: ñ á é í ó ú, observación de la línea interior. ".repeat(105) + "Última nota."
        )
        val paginas = revisar(generar(listOf(muestra), "Zona norte", "Últimos 30 días", "Todos"), "pdf-extenso")
        assertTrue(paginas.size > 1)
        assertTrue(contiene(paginas.first(), "Centro experimental de observación"))
        assertTrue(contiene(paginas.last(), "Última nota."))
        assertTrue(paginas.drop(1).all { contiene(it, "Muestra #50 (continuación)") })
    }

    // El extractor puede intercalar espacios tipográficos en los límites de los fragmentos.
    private fun contiene(texto: String, esperado: String): Boolean {
        fun compactar(valor: String) = Normalizer.normalize(valor, Normalizer.Form.NFC)
            .filterNot { it.isWhitespace() || Character.isSpaceChar(it) }
        return compactar(esperado) in compactar(texto)
    }

    private fun textoPrimeraPagina(archivo: File): String =
        PdfRenderer(ParcelFileDescriptor.open(archivo, ParcelFileDescriptor.MODE_READ_ONLY)).use { pdf ->
            pdf.openPage(0).use { it.textContents.joinToString(" ") { parte -> parte.text } }
        }

    private fun generar(muestras: List<Muestra>, centro: String, periodo: String, estado: String, esDemo: Boolean = false) =
        PdfReportGenerator.generarReporteMuestras(context, muestras, centro, periodo, estado, 135.0, esDemo)

    private fun revisar(archivo: File, prefijo: String): List<String> {
        val carpeta = File(context.cacheDir, "aquatraz-evidence").apply { mkdirs() }
        archivo.copyTo(File(carpeta, "$prefijo.pdf"), overwrite = true)
        return PdfRenderer(ParcelFileDescriptor.open(archivo, ParcelFileDescriptor.MODE_READ_ONLY)).use { pdf ->
            (0 until pdf.pageCount).map { indice ->
                pdf.openPage(indice).use { pagina ->
                    val bmp = Bitmap.createBitmap(pagina.width, pagina.height, Bitmap.Config.ARGB_8888)
                    try {
                        bmp.eraseColor(Color.WHITE)
                        pagina.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                        assertEquals(Color.rgb(11, 48, 68), bmp.getPixel(40, 40))
                        File(carpeta, "$prefijo-${indice + 1}.png").outputStream().use {
                            assertTrue(bmp.compress(Bitmap.CompressFormat.PNG, 100, it))
                        }
                        pagina.textContents.joinToString(" ") { it.text }.replace(Regex("\\s+"), " ")
                    } finally {
                        bmp.recycle()
                    }
                }
            }
        }
    }

    private fun muestra(id: Long, estado: Estado = Estado.VALIDADO) = Muestra(
        id = id,
        uuid = "evidencia-$id",
        fechaHora = 1775000000000L,
        centro = "Bahía Ñandú",
        tren = "Tren 2",
        linea = "Línea 3",
        tramoCm = 20,
        operador = "Operación Demo",
        conteo = 27,
        conteoManual = 20,
        conteoAsistido = 7,
        estado = estado,
        observaciones = "Caracteres: ñ á é í ó ú, ubicación verificada.",
        comentarioSupervisor = "Verificación fotográfica."
    )
}
