package com.duoc.proyectoaldemar.ui

import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.duoc.proyectoaldemar.AquaSampleApp
import com.duoc.proyectoaldemar.model.MarcaConteo
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.Sesion
import com.duoc.proyectoaldemar.model.Usuario
import com.duoc.proyectoaldemar.ui.nuevamuestra.AddSampleScreen
import com.duoc.proyectoaldemar.ui.theme.EP2_ProyectoALDEMARTheme
import com.duoc.proyectoaldemar.viewmodel.MuestraFormViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class FormularioComposeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun crearViewModel(): MuestraFormViewModel {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as AquaSampleApp
        return MuestraFormViewModel(app, SavedStateHandle())
    }

    @Before
    fun configurarSesion() {
        Sesion.usuario = Usuario(
            codigo = "LOCAL-OP-01",
            nombre = "Operador Prueba UI",
            clave = "",
            rol = Rol.OPERADOR
        )
    }

    @After
    fun limpiarSesion() {
        Sesion.usuario = null
    }

    @Test
    fun botonesRapidosConteoManual_actualizanCampoEnPantalla() {
        val vm = crearViewModel()

        composeRule.setContent {
            EP2_ProyectoALDEMARTheme {
                AddSampleScreen(
                    onVolver = {},
                    vm = vm
                )
            }
        }

        composeRule.onNodeWithText("+5").performScrollTo().performClick()
        composeRule.onNodeWithText("+10").performScrollTo().performClick()

        composeRule.waitForIdle()
        assertEquals("15", vm.f.conteoManual)
        composeRule.onNodeWithText("15").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun confirmaDeshaceYDescartaMarcasSinModificarElManual() {
        val vm = crearViewModel()
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val foto = File.createTempFile("form-conteo", ".jpg", cache)
        val bitmap = Bitmap.createBitmap(48, 32, Bitmap.Config.ARGB_8888)
        try {
            foto.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            composeRule.runOnUiThread {
                vm.editar(vm.f.copy(conteoManual = "20"))
                vm.confirmarFotoLocal(foto.absolutePath)
                vm.actualizarMarcas((1..7).map {
                    MarcaConteo(muestraUuid = vm.f.uuid, xNorm = it / 10.0, yNorm = 0.5, orden = it)
                })
            }
            composeRule.setContent { EP2_ProyectoALDEMARTheme { AddSampleScreen(vm = vm) } }

            fun tocar(texto: String) {
                composeRule.onNodeWithText(texto).performScrollTo().performClick()
            }

            tocar("Contar individuos en la foto")
            tocar("Confirmar conteo asistido (7)")
            composeRule.runOnIdle { assertEquals(27, vm.f.totalCalculado) }

            tocar("Contar individuos en la foto")
            tocar("Deshacer")
            tocar("Volver sin guardar")
            composeRule.runOnIdle {
                assertEquals(7, vm.marcas.size)
                assertEquals(27, vm.f.totalCalculado)
            }

            tocar("Contar individuos en la foto")
            tocar("Deshacer")
            tocar("Confirmar conteo asistido (6)")
            composeRule.runOnIdle {
                assertEquals("20", vm.f.conteoManual)
                assertEquals(26, vm.f.totalCalculado)
            }

            tocar("Contar individuos en la foto")
            tocar("Borrar marcas")
            composeRule.onNodeWithText("Borrar", substring = false).performClick()
            tocar("Confirmar conteo asistido (0)")
            composeRule.runOnIdle {
                assertEquals(20, vm.f.totalCalculado)
                assertEquals(0, vm.marcas.size)
            }
        } finally {
            bitmap.recycle()
            foto.delete()
        }
    }

    @Test
    fun enviarFormularioVacio_muestraErroresDeValidacionEnPantalla() {
        val vm = crearViewModel()
        var volvio = false

        composeRule.setContent {
            EP2_ProyectoALDEMARTheme {
                AddSampleScreen(
                    onVolver = { volvio = true },
                    vm = vm
                )
            }
        }

        composeRule.onNodeWithText("Guardar para revisión local").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertFalse(volvio)
        composeRule.onNodeWithText("Selecciona el centro").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Selecciona el tren").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Selecciona la línea").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("El conteo debe ser mayor a 0 para enviar").performScrollTo().assertIsDisplayed()
    }
}
