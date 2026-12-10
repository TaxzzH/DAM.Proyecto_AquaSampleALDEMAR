package com.duoc.proyectoaldemar.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.TextButton
import com.duoc.proyectoaldemar.data.worker.EstadoSync
import com.duoc.proyectoaldemar.data.worker.FaseSync
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.duoc.proyectoaldemar.R
import kotlinx.coroutines.delay

@Composable
internal fun AvisosConexion(
    internetValidado: Boolean, sesionLocal: Boolean, cuentaEmpresa: Boolean,
    sync: EstadoSync?, pendientes: Int, reintentar: () -> Unit
) {
    var anterior by remember { mutableStateOf(internetValidado) }
    var aviso by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(internetValidado) {
        if (anterior == internetValidado) {
            aviso = null
            return@LaunchedEffect
        }
        if (internetValidado) delay(650)
        anterior = internetValidado
        aviso = internetValidado
        delay(4_000)
        aviso = null
    }

    AnimatedVisibility(aviso != null) {
        val recuperada = aviso == true
        val colores = MaterialTheme.colorScheme
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            color = if (recuperada) colores.secondaryContainer else Color(0xFFFFE6B3),
            contentColor = if (recuperada) colores.onSecondaryContainer else Color(0xFF513800),
            shape = MaterialTheme.shapes.medium
        ) {
            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(if (recuperada) Icons.Default.Wifi else Icons.Default.WifiOff, null)
                Column {
                    Text(stringResource(if (recuperada) R.string.conexion_restaurada else R.string.sin_internet),
                        style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(when {
                        !recuperada -> R.string.trabajo_local_aviso
                        cuentaEmpresa -> R.string.conexion_restaurada_sync
                        sesionLocal -> R.string.conexion_restaurada_local
                        else -> R.string.conexion_restaurada_login
                    }), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    if (internetValidado && aviso == null) AvisoSincronizacion(sync, pendientes, reintentar)
}

@Composable
private fun AvisoSincronizacion(estado: EstadoSync?, pendientes: Int, reintentar: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(estado) {
        visible = when (estado?.fase) {
            FaseSync.EN_CURSO, FaseSync.PARCIAL, FaseSync.ERROR -> true
            FaseSync.COMPLETA -> (estado.resultado?.exitosas ?: 0) > 0
            else -> false
        }
        if (estado?.fase != FaseSync.EN_CURSO) {
            delay(4_500)
            visible = false
        }
    }
    AnimatedVisibility(visible && estado != null) {
        val fase = estado?.fase
        val enCurso = fase == FaseSync.EN_CURSO
        val completa = fase == FaseSync.COMPLETA && pendientes == 0
        val icono = when {
            enCurso -> Icons.Default.Sync
            completa -> Icons.Default.CheckCircle
            else -> Icons.Default.Warning
        }
        val titulo = when {
            enCurso -> "Sincronizando muestras"
            completa -> "Sincronización completada"
            fase == FaseSync.ERROR -> "No se pudo completar la sincronización"
            else -> "Sincronización parcial"
        }
        val detalle = when {
            enCurso -> "Actualizando información con Supabase."
            completa -> "Tus cambios se han guardado en la nube."
            else -> "Tus muestras siguen guardadas en este dispositivo."
        }
        val colores = MaterialTheme.colorScheme
        Surface(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            color = if (enCurso || completa) colores.secondaryContainer else colores.errorContainer,
            contentColor = if (enCurso || completa) colores.onSecondaryContainer else colores.onErrorContainer,
            shape = MaterialTheme.shapes.medium
        ) {
            Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(icono, null)
                Column(Modifier.weight(1f)) {
                    Text(titulo, style = MaterialTheme.typography.titleSmall)
                    Text(detalle, style = MaterialTheme.typography.bodySmall)
                }
                if (fase == FaseSync.ERROR || fase == FaseSync.PARCIAL) {
                    TextButton(reintentar) { Text("Reintentar") }
                }
            }
        }
    }
}
