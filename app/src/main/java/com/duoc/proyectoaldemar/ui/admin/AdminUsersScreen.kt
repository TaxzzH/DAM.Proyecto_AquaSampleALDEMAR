package com.duoc.proyectoaldemar.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.OutlinedCard
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazButton
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazHeader
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazScreen
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazTextField

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminUsersScreen(
    onVolver: () -> Unit = {},
    vm: AdminUsersViewModel = viewModel()
) {
    var usuarioSeleccionado by remember { mutableStateOf<UsuarioAdminItem?>(null) }
    var rolElegido by remember { mutableStateOf<Rol?>(null) }
    var menuRol by remember { mutableStateOf(false) }
    val conexion by vm.conexion.collectAsStateWithLifecycle()
    val puedeGestionar = vm.local || conexion.validada
    LaunchedEffect(puedeGestionar) {
        if (puedeGestionar) vm.cargarUsuarios() else usuarioSeleccionado = null
    }

    AquaTrazScreen {
        AquaTrazHeader()

        Spacer(modifier = Modifier.height(12.dp))

        // Cabecera de la pantalla con botón de regreso
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Usuarios y roles",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (vm.local) "Perfiles de este dispositivo" else "Cuentas de empresa",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                )
            }
            TextButton(onClick = onVolver) {
                Text("Volver")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Mensaje de feedback si existe
        vm.mensaje?.let { msg ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (!puedeGestionar) {
            Text("La gestión de cuentas de empresa requiere conexión a internet.")
            return@AquaTrazScreen
        }
        Text("${vm.usuarios.size} cuentas · ${vm.usuarios.count { it.rol == Rol.EN_ESPERA }} pendientes",
            style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box {
                FilterChip(vm.filtroRol != null, { menuRol = true },
                    { Text(vm.filtroRol?.etiqueta ?: "Todos los roles") })
                DropdownMenu(menuRol, { menuRol = false }) {
                    DropdownMenuItem({ Text("Todos los roles") }, { vm.filtroRol = null; menuRol = false })
                    Rol.entries.forEach { rol ->
                        DropdownMenuItem({ Text(rol.etiqueta) }, { vm.filtroRol = rol; menuRol = false })
                    }
                }
            }
            FilterChip(vm.soloPendientes, { vm.soloPendientes = !vm.soloPendientes }, { Text("Pendientes") })
        }

        // Buscador de usuarios
        AquaTrazTextField(
            value = vm.filtroTexto,
            onValueChange = { vm.filtroTexto = it },
            label = "Buscar usuario",
            placeholder = "Nombre, correo, código o rol"
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Resultados (${vm.usuariosFiltrados.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = { vm.cargarUsuarios() }, enabled = !vm.cargando) {
                Text("Actualizar")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (vm.cargando) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (vm.usuariosFiltrados.isEmpty()) {
            Text(
                text = if (vm.filtroTexto.isBlank()) "No hay usuarios para mostrar." else "No hay coincidencias para esta búsqueda.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                modifier = Modifier.padding(vertical = 16.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(vm.usuariosFiltrados, key = { it.id }) { u ->
                    TarjetaUsuarioAdmin(
                        usuario = u,
                        onCambiarRol = {
                            usuarioSeleccionado = u
                            rolElegido = u.rol
                        }
                    )
                }
            }
        }
    }

    // Diálogo para seleccionar y cambiar el rol
    if (usuarioSeleccionado != null && puedeGestionar) {
        val targetUser = usuarioSeleccionado!!
        AlertDialog(
            onDismissRequest = { usuarioSeleccionado = null },
            title = {
                Text("Asignar Rol a ${targetUser.nombre}")
            },
            text = {
                Column {
                    Text(
                        text = targetUser.email.ifBlank { "Código ${targetUser.id}" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Selecciona el nuevo rol:", fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))

                    Rol.entries.forEach { r ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { rolElegido = r }
                                .padding(vertical = 4.dp)
                        ) {
                            RadioButton(
                                selected = (rolElegido == r),
                                onClick = { rolElegido = r }
                            )
                            Text(
                                text = r.etiqueta,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                AquaTrazButton(
                    text = "Guardar Rol",
                    onClick = {
                        rolElegido?.let { nuevoRol ->
                            vm.cambiarRol(targetUser, nuevoRol)
                        }
                        usuarioSeleccionado = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { usuarioSeleccionado = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun TarjetaUsuarioAdmin(
    usuario: UsuarioAdminItem,
    onCambiarRol: () -> Unit
) {
    val colores = MaterialTheme.colorScheme
    val enEspera = usuario.rol == Rol.EN_ESPERA
    val (fondoBadge, colorBadge) = when (usuario.rol) {
        Rol.EN_ESPERA -> colores.errorContainer to colores.onErrorContainer
        Rol.SUPERVISOR -> colores.secondaryContainer to colores.onSecondaryContainer
        Rol.ANALISTA -> colores.tertiaryContainer to colores.onTertiaryContainer
        Rol.ADMINISTRADOR_ACADEMICO -> colores.inverseSurface to colores.inverseOnSurface
        Rol.OPERADOR -> colores.primaryContainer to colores.onPrimaryContainer
    }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, colores.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = usuario.nombre,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = usuario.email.ifBlank { "Código · ${usuario.id}" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .background(fondoBadge, shape = RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (enEspera) "Pendiente de activación" else usuario.rol.etiqueta,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorBadge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            TextButton(onClick = onCambiarRol) {
                Text("Cambiar rol")
            }
        }
    }
}
