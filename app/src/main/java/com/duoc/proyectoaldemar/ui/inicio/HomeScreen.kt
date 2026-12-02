package com.duoc.proyectoaldemar.ui.inicio

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.Sesion
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazButton
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazHeader
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazScreen
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazTextField
import com.duoc.proyectoaldemar.ui.componentes.TarjetaMuestra
import com.duoc.proyectoaldemar.ui.componentes.color
import com.duoc.proyectoaldemar.ui.componentes.icono
import com.duoc.proyectoaldemar.ui.theme.EP2_ProyectoALDEMARTheme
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
    vm: MuestrasViewModel = viewModel()
) {
    val handleNueva = onNavigateToAddSample ?: onNueva
    val handleResumen = onNavigateToHistory ?: onResumen
    val usuario = Sesion.usuario

    AquaTrazScreen {
        AquaTrazHeader()

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card de Información del Usuario Logueado
            usuario?.let { u ->
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = CircleShape,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.AccountCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = u.nombre,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = u.rol.etiqueta.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            var menuExpandido by remember { mutableStateOf(false) }
                            Box {
                                IconButton(onClick = { menuExpandido = true }) {
                                    Icon(
                                        imageVector = Icons.Default.Menu,
                                        contentDescription = "Opciones de perfil",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpandido,
                                    onDismissRequest = { menuExpandido = false }
                                ) {
                                    if (u.rol != Rol.EN_ESPERA) {
                                        DropdownMenuItem(
                                            text = { Text("Métricas") },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Analytics,
                                                    contentDescription = null
                                                )
                                            },
                                            onClick = {
                                                menuExpandido = false
                                                handleResumen()
                                            }
                                        )
                                    }
                                    if (u.rol == Rol.ADMINISTRADOR_ACADEMICO) {
                                        DropdownMenuItem(
                                            text = { Text("Gestión de Usuarios") },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.People,
                                                    contentDescription = null
                                                )
                                            },
                                            onClick = {
                                                menuExpandido = false
                                                onGestionUsuarios()
                                            }
                                        )
                                    }
                                    if (u.rol != Rol.EN_ESPERA) {
                                        HorizontalDivider()
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Cerrar Sesión",
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            menuExpandido = false
                                            onSalir()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (usuario?.rol == Rol.EN_ESPERA) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Cuenta en espera de activación",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Tu cuenta está registrada, pero aún no tiene un rol operativo asignado. Contacta a un Administrador Académico para solicitar la activación.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            } else {
                if (usuario?.rol == Rol.ADMINISTRADOR_ACADEMICO) {
                    item {
                        AquaTrazButton(
                            text = "Gestión de Roles de Usuarios",
                            onClick = onGestionUsuarios
                        )
                    }
                }

                item {
                    // Búsqueda interactiva
                    AquaTrazTextField(
                        value = vm.texto,
                        onValueChange = { vm.texto = it },
                        label = "Buscar Muestra",
                        placeholder = "Filtrar por centro, tren, línea u operador...",
                        icono = Icons.Default.Search,
                        onClear = { vm.texto = "" }
                    )
                }

                item {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Estado:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = vm.estado == null,
                                    onClick = { vm.estado = null },
                                    label = { Text("Todos") }
                                )
                            }
                            items(Estado.entries) { e ->
                                FilterChip(
                                    selected = vm.estado == e,
                                    onClick = { vm.estado = if (vm.estado == e) null else e },
                                    label = { Text(e.etiqueta) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = e.icono(),
                                            contentDescription = null,
                                            tint = e.color(),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = e.color().copy(alpha = 0.2f),
                                        selectedLabelColor = e.color()
                                    )
                                )
                            }
                        }
                    }
                }

                // Botón Nueva Muestra si el rol es Operador
                if (usuario?.rol == Rol.OPERADOR) {
                    item {
                        AquaTrazButton(
                            text = "Registrar Nueva Muestra",
                            icono = Icons.Default.Add,
                            onClick = handleNueva
                        )
                    }
                }

                item {
                    val tituloSeccion = when (usuario?.rol) {
                        Rol.OPERADOR, Rol.SUPERVISOR -> "Requieren tu Acción"
                        Rol.ANALISTA -> "Últimas Validadas (Top 5)"
                        Rol.ADMINISTRADOR_ACADEMICO -> "Actividad Reciente (Top 5)"
                        else -> "Muestras Registradas"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tituloSeccion,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "${vm.muestras.size}",
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (vm.muestras.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Inbox,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                val mensajeVacio = when (usuario?.rol) {
                                    Rol.OPERADOR, Rol.SUPERVISOR -> "No tienes muestras pendientes de acción."
                                    else -> "No hay muestras recientes que coincidan con los criterios."
                                }
                                Text(
                                    text = mensajeVacio,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                } else {
                    items(vm.muestras, key = { it.id }) { m ->
                        TarjetaMuestra(m = m, onClick = { onDetalle(m.id) })
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun HomeScreenPreview() {
    EP2_ProyectoALDEMARTheme {
        HomeScreen()
    }
}
