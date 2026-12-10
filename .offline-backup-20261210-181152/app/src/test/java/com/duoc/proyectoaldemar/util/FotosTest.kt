package com.duoc.proyectoaldemar.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class FotosTest {

    @Test
    fun copiarStreamAArchivo_streamNulo_retornaFallaSinArchivosResiduales() = runBlocking {
        val dir = Files.createTempDirectory("fotos-nulo").toFile()
        try {
            val resultado = Fotos.copiarStreamAArchivo(dir, { null }, Dispatchers.IO)
            assertTrue(resultado.isFailure)
            assertTrue(dir.listFiles().orEmpty().isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun copiarStreamAArchivo_ioExceptionYSecurityException_retornanFallaSinResiduales() = runBlocking {
        val dir = Files.createTempDirectory("fotos-excepciones").toFile()
        try {
            val resIo = Fotos.copiarStreamAArchivo(dir, { throw IOException("Fallo IO") }, Dispatchers.IO)
            assertTrue(resIo.isFailure)
            assertTrue(resIo.exceptionOrNull() is IOException)
            assertTrue(dir.listFiles().orEmpty().isEmpty())

            val resSec = Fotos.copiarStreamAArchivo(dir, { throw SecurityException("Permiso revocado") }, Dispatchers.IO)
            assertTrue(resSec.isFailure)
            assertTrue(resSec.exceptionOrNull() is SecurityException)
            assertTrue(dir.listFiles().orEmpty().isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun copiarStreamAArchivo_copiaParcialYArchivoVacio_eliminanTemporales() = runBlocking {
        val dir = Files.createTempDirectory("fotos-parcial-vacio").toFile()
        try {
            val streamParcial = object : InputStream() {
                private var reads = 0
                override fun read(): Int = if (reads++ < 5) 0x41 else throw IOException("Corte mid-stream")
                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    if (reads == 0) {
                        reads = 5
                        repeat(5) { idx -> b[off + idx] = 0x41 }
                        return 5
                    }
                    throw IOException("Corte mid-stream")
                }
            }
            val resParcial = Fotos.copiarStreamAArchivo(dir, { streamParcial }, Dispatchers.IO)
            assertTrue(resParcial.isFailure)
            assertTrue("No deben quedar temporales ni archivos tras copia parcial", dir.listFiles().orEmpty().isEmpty())

            val resVacio = Fotos.copiarStreamAArchivo(dir, { ByteArrayInputStream(ByteArray(0)) }, Dispatchers.IO)
            assertTrue(resVacio.isFailure)
            assertTrue("No deben quedar archivos tras stream vacío", dir.listFiles().orEmpty().isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun copiarStreamAArchivo_cancelacionPreservaCancellationExceptionYDejaDirectorioLimpio() = runBlocking {
        val dir = Files.createTempDirectory("fotos-cancelacion").toFile()
        val primerBloqueLeido = CountDownLatch(1)
        val streamLento = object : InputStream() {
            private var llamadas = 0
            override fun read(): Int = -1
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                llamadas++
                if (llamadas == 1) {
                    b[off] = 0x2A
                    primerBloqueLeido.countDown()
                    return 1
                }
                Thread.sleep(50)
                b[off] = 0x2B
                return 1
            }
        }
        try {
            val deferred = async(Dispatchers.IO) {
                Fotos.copiarStreamAArchivo(dir, { streamLento }, Dispatchers.IO)
            }
            assertTrue(primerBloqueLeido.await(2, TimeUnit.SECONDS))
            delay(20)
            deferred.cancel(CancellationException("Cancelado por prueba"))
            var capturadaCancelacion = false
            try {
                deferred.await()
            } catch (_: CancellationException) {
                capturadaCancelacion = true
            }
            assertTrue("Debe propagarse CancellationException", capturadaCancelacion)
            assertTrue("La cancelación debe eliminar archivos temporales", dir.listFiles().orEmpty().isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun copiarStreamAArchivo_streamValido_escribeArchivoCompletoYUnico() = runBlocking {
        val dir = Files.createTempDirectory("fotos-exito").toFile()
        val contenido = byteArrayOf(10, 20, 30, 40, 50)
        try {
            val resultado = Fotos.copiarStreamAArchivo(dir, { ByteArrayInputStream(contenido) }, Dispatchers.IO)
            assertTrue(resultado.isSuccess)
            val archivo = resultado.getOrThrow()
            assertTrue(archivo.exists())
            assertTrue(archivo.isFile)
            assertEquals(contenido.size.toLong(), archivo.length())
            assertArrayEquals(contenido, archivo.readBytes())
            assertEquals(listOf(archivo.name), dir.listFiles()?.map(File::getName))
        } finally {
            dir.deleteRecursively()
        }
    }
}
