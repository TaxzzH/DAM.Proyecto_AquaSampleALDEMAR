package com.duoc.proyectoaldemar.ui.inicio

import androidx.compose.foundation.layout.Arrangement
import com.duoc.proyectoaldemar.viewmodel.esCuentaDemo
import com.duoc.proyectoaldemar.ui.resumen.IndicadoresCompactos
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.Sesion
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazButton
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazHeader
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazScreen
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazTextField
import com.duoc.proyectoaldemar.ui.componentes.TarjetaMuestra
import com.duoc.proyectoaldemar.ui.theme.ModoTema
import com.duoc.proyectoaldemar.ui.theme.ThemePreferences
import com.duoc.proyectoaldemar.viewmodel.MuestrasViewModel

@Composable
fun HomeScreen(
    onNueva: () -> Unit = {},
    onDetalle: (Long) -> Unit = {},
    onResumen: () -> Unit = {},
    onGestionUsuarios: () -> Unit = {},
    onSalir: () -> Unit = {},
    onNavigateToAddSample: (() -> Unit)? = null,
    onNavigateToHistory: (() -> Unit)? = null,
    vm: MuestrasViewModel = viewModel(),
    usarCabeceraGeneral: Boolean = false,
    actualizando: Boolean = false,
    gestionDisponible: Boolean = true
) {
    val u = Sesion.usuario
    val context = LocalContext.current
    val colores = MaterialTheme.colorScheme
    var mostrarSelectorTema by rememberSaveable { mutableStateOf(false) }
    var mostrarMenuOpciones by rememberSaveable { mutableStateOf(false) }
    var mostrarFiltros by rememberSaveable { mutableStateOf(false) }
    val muestras = vm.muestras
    val rol = u?.rol
    val titulo = when (rol) {
        Rol.OPERADOR -> "Registro en terreno"
        Rol.SUPERVISOR -> "Revisión de muestras"
        Rol.ANALISTA -> "Muestras validadas"
        Rol.ADMINISTRADOR_ACADEMICO -> "Panel de administración"
        Rol.EN_ESPERA -> "Cuenta en espera"
        null -> "Inicio"
    }

    if (mostrarSelectorTema) {
        AlertDialog(
            onDismissRequest = { mostrarSelectorTema = false },
            title = { Text("Tema de la aplicación") },
            text = {
                Column(Modifier.selectableGroup()) {
                    ModoTema.entries.forEach { modo ->
                        val seleccionado = ThemePreferences.modoTemaActual == modo
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = seleccionado,
                                    role = Role.RadioButton,
                                    onClick = { ThemePreferences.guardarModoTema(context, modo) }
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = seleccionado, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(modo.etiqueta)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mostrarSelectorTema = false }) { Text("Listo") }
            }
        )
    }

    AquaTrazScreen {
        if (!usarCabeceraGeneral) AquaTrazHeader()
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(color = colores.background) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (u == null) "Inicio" else "Hola, ${u.nombre}", style = MaterialTheme.typography.headlineMedium)
                            Text(titulo, style = MaterialTheme.typography.bodyMedium, color = colores.onSurfaceVariant)
                            if (u != null) Text("${u.rol.etiqueta} · " +
                                if (esCuentaDemo(u)) "Sesión local" else "Cuenta de empresa",
                                style = MaterialTheme.typography.labelMedium, color = colores.onSurfaceVariant)
                        }
                        if (u != null && !usarCabeceraGeneral) {
                            Box {
                                IconButton(onClick = { mostrarMenuOpciones = true }) {
                                    Icon(Icons.Default.MoreVert, "Más opciones", tint = colores.onPrimaryContainer)
                                }
                                DropdownMenu(
                                    expanded = mostrarMenuOpciones,
                                    onDismissRequest = { mostrarMenuOpciones = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Tema") },
                                        onClick = {
                                            mostrarMenuOpciones = false
                                            mostrarSelectorTema = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Cerrar sesión", color = colores.error) },
                                        onClick = {
                                            mostrarMenuOpciones = false
                                            onSalir()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (rol == Rol.EN_ESPERA) {
                item { Text("Cuando se asigne un rol operativo, podrás acceder a las muestras de acuerdo con tus permisos.") }
            } else {
                when (rol) {
                    Rol.OPERADOR -> item {
                        AquaTrazButton("Registrar muestra", onNavigateToAddSample ?: onNueva, icono = Icons.Default.Add)
                    }
                    Rol.ADMINISTRADOR_ACADEMICO -> item {
                        AquaTrazButton("Gestionar usuarios", onGestionUsuarios, enabled = gestionDisponible)
                    }
                    Rol.ANALISTA -> item { AquaTrazButton("Consultar historial y métricas", onNavigateToHistory ?: onResumen) }
                    else -> Unit
                }
                val op = vm.operacion
                fun cantidad(estado: Estado) = (op.estados[estado] ?: 0).toString()
                val indicadores = when (rol) {
                    Rol.OPERADOR -> listOf("Muestras propias" to op.estados.values.sum().toString(),
                        "Borradores" to cantidad(Estado.BORRADOR), "Por revisar" to cantidad(Estado.PENDIENTE),
                        "Observadas" to cantidad(Estado.OBSERVADO))
                    Rol.SUPERVISOR -> listOf("Pendientes" to cantidad(Estado.PENDIENTE),
                        "Corregidas" to cantidad(Estado.CORREGIDO), "Observadas" to cantidad(Estado.OBSERVADO),
                        "Validadas" to cantidad(Estado.VALIDADO))
                    Rol.ANALISTA -> listOf("Validadas" to cantidad(Estado.VALIDADO),
                        "Individuos" to op.individuos.toString(), "Densidad media" to "%.1f ind/m".format(op.densidad),
                        "Centros" to op.centros.toString())
                    else -> emptyList()
                }
                if (indicadores.isNotEmpty()) item {
                    Text("Mi actividad", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp))
                    IndicadoresCompactos(indicadores)
                    if (rol == Rol.OPERADOR && op.porEnviar > 0) Text("Pendientes de envío: ${op.porEnviar}",
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            when (rol) {
                                Rol.OPERADOR -> "Borradores y observadas"
                                Rol.SUPERVISOR -> "Pendientes de revisión"
                                Rol.ANALISTA -> "Últimas validadas"
                                else -> "Actividad reciente"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { mostrarFiltros = !mostrarFiltros }) {
                            Text(if (mostrarFiltros) "Ocultar filtros" else "Filtrar")
                        }
                    }
                }
                if (mostrarFiltros) {
                    item {
                        AquaTrazTextField(vm.texto, { vm.texto = it }, "Buscar muestra", "Centro, tren, línea u operador")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item { FilterChip(vm.estado == null, { vm.estado = null }, { Text("Todos") }) }
                            items(Estado.entries) { estado ->
                                FilterChip(vm.estado == estado, { vm.estado = if (vm.estado == estado) null else estado }, { Text(estado.etiqueta) })
                            }
                        }
                    }
                }
                if (muestras.isEmpty()) {
                    item {
                        Surface(color = colores.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
                            Text(
                                if (vm.cargando || actualizando) "Consultando muestras…"
                                else if (vm.error) "No se pudieron leer las muestras guardadas."
                                else if (vm.texto.isNotBlank() || vm.estado != null) "No hay muestras para estos filtros."
                                else "No hay muestras en esta lista.",
                                Modifier.fillMaxWidth().padding(16.dp),
                                color = colores.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(muestras, key = { it.id }) { m -> TarjetaMuestra(m, onClick = { onDetalle(m.id) }) }
                }
            }
        }
    }
}
