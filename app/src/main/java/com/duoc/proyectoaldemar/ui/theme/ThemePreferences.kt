package com.duoc.proyectoaldemar.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class ModoTema(val etiqueta: String) {
    CLARO("Claro"),
    OSCURO("Oscuro"),
    SISTEMA("Sistema")
}

object ThemePreferences {
    private const val PREFS_NAME = "aquatraz_theme_prefs"
    private const val KEY_THEME_MODE = "modo_tema"

    var modoTemaActual by mutableStateOf(ModoTema.SISTEMA)
        private set

    fun inicializar(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val guardado = prefs.getString(KEY_THEME_MODE, ModoTema.SISTEMA.name)
        modoTemaActual = try {
            ModoTema.valueOf(guardado ?: ModoTema.SISTEMA.name)
        } catch (_: Exception) {
            ModoTema.SISTEMA
        }
    }

    fun guardarModoTema(context: Context, nuevoModo: ModoTema) {
        modoTemaActual = nuevoModo
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_THEME_MODE, nuevoModo.name).apply()
    }

    @Composable
    fun esModoOscuroActivo(): Boolean {
        return when (modoTemaActual) {
            ModoTema.CLARO -> false
            ModoTema.OSCURO -> true
            ModoTema.SISTEMA -> isSystemInDarkTheme()
        }
    }
}
