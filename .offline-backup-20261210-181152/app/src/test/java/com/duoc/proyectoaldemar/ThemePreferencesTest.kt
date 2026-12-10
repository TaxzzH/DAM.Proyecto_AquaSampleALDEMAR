package com.duoc.proyectoaldemar

import com.duoc.proyectoaldemar.ui.theme.ModoTema
import com.duoc.proyectoaldemar.ui.theme.ThemePreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemePreferencesTest {

    @Test
    fun modoTema_contieneEtiquetasCorrectas() {
        assertEquals("Claro", ModoTema.CLARO.etiqueta)
        assertEquals("Oscuro", ModoTema.OSCURO.etiqueta)
        assertEquals("Sistema", ModoTema.SISTEMA.etiqueta)
    }

    @Test
    fun themePreferences_modoInicialEsSistema() {
        assertEquals(ModoTema.SISTEMA, ThemePreferences.modoTemaActual)
    }
}
