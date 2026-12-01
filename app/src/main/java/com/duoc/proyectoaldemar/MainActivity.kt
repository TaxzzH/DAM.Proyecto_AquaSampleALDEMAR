package com.duoc.proyectoaldemar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.duoc.proyectoaldemar.navigation.AppNavigation
import com.duoc.proyectoaldemar.ui.theme.EP2_ProyectoALDEMARTheme
import com.duoc.proyectoaldemar.ui.theme.ThemePreferences

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemePreferences.inicializar(this)
        enableEdgeToEdge()
        setContent {
            EP2_ProyectoALDEMARTheme {
                AppNavigation()
            }
        }
    }
}
