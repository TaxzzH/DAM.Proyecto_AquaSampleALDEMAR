package com.duoc.proyectoaldemar.viewmodel

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.test.platform.app.InstrumentationRegistry
import com.duoc.proyectoaldemar.AquaSampleApp
import com.duoc.proyectoaldemar.model.MarcaConteo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

class MuestraFormViewModelTest {

    private fun crearViewModel(): MuestraFormViewModel {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as AquaSampleApp
        return MuestraFormViewModel(app, SavedStateHandle())
    }

    @Test
    fun reemplazoDeFoto_invalidaUrlYMarcasReiniciaAsistidoYPreservaManual() = runBlocking(Dispatchers.Main) {
        val vm = crearViewModel()
        val foto1 = File.createTempFile("vm-foto1-", ".jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val foto2 = File.createTempFile("vm-foto2-", ".jpg").apply { writeBytes(byteArrayOf(4, 5, 6)) }
        try {
            vm.editar(
                vm.f.copy(
                    conteoManual = "14",
                    fotoLocalPath = foto1.absolutePath,
                    fotoUrlRemota = "https://ejemplo.test/storage/foto1.jpg"
                )
            )
            vm.actualizarMarcas(
                listOf(
                    MarcaConteo(muestraUuid = vm.f.uuid, xNorm = 0.2, yNorm = 0.3, orden = 1),
                    MarcaConteo(muestraUuid = vm.f.uuid, xNorm = 0.6, yNorm = 0.7, orden = 2)
                ),
                nuevoConteoAsistido = 5
            )
            assertEquals(2, vm.marcas.size)
            assertEquals("5", vm.f.conteoAsistido)

            vm.confirmarFotoLocal(foto2.absolutePath)

            assertEquals(foto2.absolutePath, vm.f.fotoLocalPath)
            assertNull(vm.f.fotoUrlRemota)
            assertNull(vm.f.fotoPath)
            assertTrue(vm.marcas.isEmpty())
            assertEquals("0", vm.f.conteoAsistido)
            assertEquals("14", vm.f.conteoManual)
        } finally {
            foto1.delete()
            foto2.delete()
        }
    }

    @Test
    fun eliminacionDeFoto_limpiaMarcasYAsistidoYPreservaManual() = runBlocking(Dispatchers.Main) {
        val vm = crearViewModel()
        val foto = File.createTempFile("vm-del-", ".jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        try {
            vm.editar(
                vm.f.copy(
                    conteoManual = "22",
                    fotoPath = foto.absolutePath,
                    fotoLocalPath = foto.absolutePath,
                    fotoUrlRemota = "https://ejemplo.test/storage/foto.jpg"
                )
            )
            vm.actualizarMarcas(
                listOf(MarcaConteo(muestraUuid = vm.f.uuid, xNorm = 0.5, yNorm = 0.5, orden = 1)),
                nuevoConteoAsistido = 3
            )

            vm.eliminarFoto()

            assertNull(vm.f.fotoPath)
            assertNull(vm.f.fotoLocalPath)
            assertNull(vm.f.fotoUrlRemota)
            assertTrue(vm.marcas.isEmpty())
            assertEquals("0", vm.f.conteoAsistido)
            assertEquals("22", vm.f.conteoManual)
        } finally {
            foto.delete()
        }
    }

    @Test
    fun edicionDeOtrosCampos_conservaMarcasYConteosManualYAsistido() = runBlocking(Dispatchers.Main) {
        val vm = crearViewModel()
        val foto = File.createTempFile("vm-edit-", ".jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        try {
            val url = "https://ejemplo.test/storage/foto_conservada.jpg"
            vm.editar(
                vm.f.copy(
                    conteoManual = "18",
                    fotoLocalPath = foto.absolutePath,
                    fotoUrlRemota = url
                )
            )
            vm.actualizarMarcas(
                listOf(
                    MarcaConteo(muestraUuid = vm.f.uuid, xNorm = 0.1, yNorm = 0.2, orden = 1),
                    MarcaConteo(muestraUuid = vm.f.uuid, xNorm = 0.4, yNorm = 0.5, orden = 2)
                ),
                nuevoConteoAsistido = 7
            )

            vm.editar(vm.f.copy(observaciones = "Observación actualizada", centro = "Centro Bahía"))

            assertEquals(2, vm.marcas.size)
            assertEquals("18", vm.f.conteoManual)
            assertEquals("7", vm.f.conteoAsistido)
            assertEquals(foto.absolutePath, vm.f.fotoLocalPath)
            assertEquals(url, vm.f.fotoUrlRemota)
        } finally {
            foto.delete()
        }
    }

    @Test
    fun falloOCancelacionAlCargarFotoDeGaleria_conservaEstadoAnterior() = runBlocking(Dispatchers.Main) {
        val vm = crearViewModel()
        val fotoOriginal = File.createTempFile("vm-orig-", ".jpg").apply { writeBytes(byteArrayOf(7, 8, 9)) }
        val urlOriginal = "https://ejemplo.test/storage/orig.jpg"
        try {
            vm.editar(
                vm.f.copy(
                    conteoManual = "9",
                    fotoLocalPath = fotoOriginal.absolutePath,
                    fotoUrlRemota = urlOriginal
                )
            )
            vm.actualizarMarcas(
                listOf(MarcaConteo(muestraUuid = vm.f.uuid, xNorm = 0.3, yNorm = 0.3, orden = 1)),
                nuevoConteoAsistido = 4
            )

            // 1. Fallo al importar desde galería conserva estado previo
            val falloListo = CompletableDeferred<Unit>()
            vm.importarFotoDeGaleria(Uri.parse("content://galeria/fallida")) {
                try {
                    Result.failure(IOException("Error de lectura"))
                } finally {
                    falloListo.complete(Unit)
                }
            }
            falloListo.await()
            kotlinx.coroutines.yield()

            assertFalse(vm.copiandoFoto)
            assertNotNull(vm.errorFotoCarga)
            assertEquals(fotoOriginal.absolutePath, vm.f.fotoLocalPath)
            assertEquals(urlOriginal, vm.f.fotoUrlRemota)
            assertEquals(1, vm.marcas.size)
            assertEquals("4", vm.f.conteoAsistido)
            assertEquals("9", vm.f.conteoManual)

            // 2. Cancelación de la operación conserva estado previo
            val iniciada = CompletableDeferred<Unit>()
            val bloqueo = CompletableDeferred<Result<File>>()
            vm.importarFotoDeGaleria(Uri.parse("content://galeria/lenta")) {
                iniciada.complete(Unit)
                bloqueo.await()
            }
            iniciada.await()
            assertTrue(vm.copiandoFoto)

            vm.cancelarImportacionFoto()
            kotlinx.coroutines.yield()

            assertFalse(vm.copiandoFoto)
            assertEquals(fotoOriginal.absolutePath, vm.f.fotoLocalPath)
            assertEquals(urlOriginal, vm.f.fotoUrlRemota)
            assertEquals(1, vm.marcas.size)
            assertEquals("4", vm.f.conteoAsistido)
            assertEquals("9", vm.f.conteoManual)
        } finally {
            fotoOriginal.delete()
        }
    }
}
