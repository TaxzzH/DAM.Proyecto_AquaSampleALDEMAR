package com.duoc.proyectoaldemar.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.duoc.proyectoaldemar.AquaSampleApp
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
            codigo = "OP-UI-TEST",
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

        composeRule.onNodeWithText("Enviar a Revisión").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertFalse(volvio)
        composeRule.onNodeWithText("Selecciona el centro").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Selecciona el tren").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Selecciona la línea").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("El conteo debe ser mayor a 0 para enviar").performScrollTo().assertIsDisplayed()
    }
}
