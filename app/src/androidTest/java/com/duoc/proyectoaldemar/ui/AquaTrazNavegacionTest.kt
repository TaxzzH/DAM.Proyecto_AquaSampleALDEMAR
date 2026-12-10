package com.duoc.proyectoaldemar.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso
import com.duoc.proyectoaldemar.navigation.AppNavigation
import com.duoc.proyectoaldemar.ui.resumen.SerieInteractiva
import com.duoc.proyectoaldemar.ui.theme.EP2_ProyectoALDEMARTheme
import com.duoc.proyectoaldemar.ui.theme.ThemePreferences
import com.duoc.proyectoaldemar.viewmodel.Grupo
import com.duoc.proyectoaldemar.viewmodel.Metrica
import com.duoc.proyectoaldemar.viewmodel.Totales
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AquaTrazNavegacionTest {
    @get:Rule val dispositivo = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun abreDrawerCambiaAparienciaNavegaYConfirmaSalida() {
        val modoInicial = ThemePreferences.modoTemaActual
        try {
            dispositivo.setContent { EP2_ProyectoALDEMARTheme { AppNavigation() } }
            tocar("Trabajar sin conexión")
            tocar("Operador Uno · Operador")
            dispositivo.waitUntil(15_000) {
                dispositivo.onAllNodesWithContentDescription("Abrir menú").fetchSemanticsNodes().isNotEmpty()
            }
            menu()
            dispositivo.onNodeWithText("Gestión de usuarios").assertDoesNotExist()
            tocar("Mi perfil")
            dispositivo.onNodeWithText("Sesión local · almacenamiento en este dispositivo").assertExists()
            tocar("Listo")
            menu()
            Espresso.pressBack()
            dispositivo.onNodeWithText("Mi perfil").assertIsNotDisplayed()
            menu()
            tocar("Apariencia")
            tocar("Oscuro")
            tocar("Listo")
            dispositivo.runOnIdle {
                ThemePreferences.inicializar(dispositivo.activity)
                assertEquals("Oscuro", ThemePreferences.modoTemaActual.etiqueta)
            }
            tocar("Registrar muestra")
            dispositivo.onNodeWithText("Identificación y ubicación").assertIsDisplayed()
            dispositivo.onNodeWithContentDescription("Close navigation menu").assertDoesNotExist()
            Espresso.pressBack()
            tocar("Historial")
            dispositivo.onNodeWithText("Dashboard").assertExists()
            tocar("Filtros")
            tocar("Últimos 7 días")
            dispositivo.onNodeWithText("Aplicar filtros", substring = true).performScrollTo().performClick()
            dispositivo.waitUntil(5_000) {
                dispositivo.onAllNodesWithContentDescription("Quitar filtro Últimos 7 días").fetchSemanticsNodes().isNotEmpty()
            }
            tocar("Registros")
            dispositivo.onNodeWithText("Últimos 7 días").assertExists()
            dispositivo.onNodeWithContentDescription("Quitar filtro Últimos 7 días").performClick()
            dispositivo.onNodeWithText("Últimos 7 días").assertDoesNotExist()
            menu()
            tocar("Cerrar sesión")
            dispositivo.onNodeWithText("Las muestras y fotografías guardadas se conservan en este dispositivo.").assertExists()
            dispositivo.onNodeWithTag("confirmar-cierre-sesion").performClick()
            dispositivo.waitUntil(15_000) {
                dispositivo.onAllNodesWithText("Trabajar sin conexión").fetchSemanticsNodes().isNotEmpty()
            }
        } finally {
            dispositivo.runOnIdle { ThemePreferences.guardarModoTema(dispositivo.activity, modoInicial) }
        }
    }

    @Test
    fun seleccionDeGraficoTieneValorAccesibleYAbreLaCategoria() {
        val norte = Grupo("Norte", Totales(2, 17, 85.0))
        val sur = Grupo("Sur", Totales(1, 9, 45.0))
        var abierto: Grupo? = null
        dispositivo.setContent {
            EP2_ProyectoALDEMARTheme {
                SerieInteractiva("Comparación", listOf(norte, sur), { abierto = it }, Metrica.INDIVIDUOS)
            }
        }
        tocar("Norte")
        dispositivo.onNodeWithText("Norte · 17 ind.").assertExists()
        tocar("Ver registros")
        dispositivo.runOnIdle { assertEquals(norte, abierto) }
        tocar("Quitar selección")
        dispositivo.onNodeWithText("Norte · 17 ind.").assertDoesNotExist()
    }

    private fun menu() = dispositivo.onNodeWithContentDescription("Abrir menú").performClick()

    private fun tocar(texto: String) = dispositivo.onNodeWithText(texto).performClick()
}
