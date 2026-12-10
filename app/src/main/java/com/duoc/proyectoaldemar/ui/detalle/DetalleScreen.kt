package com.duoc.proyectoaldemar.ui.detalle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.duoc.proyectoaldemar.model.Sesion
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazButton
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazHeader
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazScreen
import com.duoc.proyectoaldemar.ui.componentes.Campo
import com.duoc.proyectoaldemar.ui.componentes.EstadoBadge
import com.duoc.proyectoaldemar.ui.componentes.VisorFotoConteo
import com.duoc.proyectoaldemar.ui.componentes.fecha
import com.duoc.proyectoaldemar.util.Fotos
import com.duoc.proyectoaldemar.util.Reglas
import com.duoc.proyectoaldemar.viewmodel.DetalleViewModel
import com.duoc.proyectoaldemar.model.etiquetaSync
import com.duoc.proyectoaldemar.model.operadorLegible
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale

@Composable
fun DetalleScreen(
    onVolver: () -> Unit = {},
    onEditar: (Long) -> Unit = {},
    vm: DetalleViewModel = viewModel()
) {
    val m = vm.muestra
    val usuario = Sesion.usuario
    var comentario by remember { mutableStateOf("") }
    var confirmar by remember(m?.uuid) { mutableStateOf<AccionDetalle?>(null) }
    val conexion by vm.conexion.collectAsStateWithLifecycle()
    val puedeRevisarAhora = vm.sesionLocal || conexion.validada

    confirmar?.let { accion ->
        AlertDialog(
            onDismissRequest = { confirmar = null },
            title = { Text(if (accion == AccionDetalle.VALIDAR) "¿Validar esta muestra?" else "¿Eliminar el borrador?") },
            text = {
                Text(when {
                    accion == AccionDetalle.ELIMINAR -> "El borrador se eliminará de este dispositivo."
                    vm.sesionLocal -> "La validación se registrará como revisión local."
                    else -> "La revisión oficial se enviará a Supabase."
                })
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmar = null
                    if (accion == AccionDetalle.VALIDAR) vm.validar() else vm.eliminar(onVolver)
                }, enabled = accion == AccionDetalle.ELIMINAR || puedeRevisarAhora) {
                    Text(if (accion == AccionDetalle.VALIDAR) "Confirmar validación" else "Eliminar borrador")
                }
            },
            dismissButton = { TextButton({ confirmar = null }) { Text("Cancelar") } }
        )
    }

    AquaTrazScreen {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onVolver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
            Text("Detalle de muestra", style = MaterialTheme.typography.titleLarge)
        }

        Spacer(modifier = Modifier.height(10.dp))
        vm.mensajeRevision?.let { mensaje ->
            Text(mensaje, modifier = Modifier.padding(bottom = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (m == null) {
            if (vm.cargandoMuestra) CircularProgressIndicator()
            Text(
                if (vm.cargandoMuestra) "Cargando muestra…" else "La muestra no está disponible para esta cuenta.",
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(onClick = onVolver) { Text("Volver") }
            return@AquaTrazScreen
        }

        val densidad = Reglas.densidad(m.conteo, m.tramoCm)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Tarjeta Hero
            OutlinedCard(
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = m.numeroMuestra?.let { "#$it" } ?: "Muestra sin número",
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        EstadoBadge(estado = m.estado)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${m.centro} · ${m.tren} · ${m.linea}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = m.fechaHora.fecha(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Op: ${m.operadorLegible()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Fotografía
            Fotos.resolverFuenteFoto(m.fotoLocalPath, m.fotoUrlRemota, m.fotoPath)?.let { fotoPath ->
                OutlinedCard(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Evidencia fotográfica", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        VisorFotoConteo(
                            fotoPath = fotoPath,
                            marcas = vm.marcas,
                            descripcion = "Foto de la muestra con marcas de conteo",
                            modifier = Modifier.fillMaxWidth().height(220.dp)
                        )
                        if (m.conteoAsistido > 0 || vm.marcas.isNotEmpty()) {
                            Text(
                                text = "Marcas en la foto: ${vm.marcas.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
            } ?: Text("Esta muestra no tiene evidencia fotográfica disponible.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            // Tarjeta de Datos de Terreno
            OutlinedCard(
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Conteo y medición",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Tramo Medido", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${m.tramoCm} cm", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("Conteo total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${m.conteo} ind", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Column {
                            Text("Densidad", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${"%.1f".format(Locale.US, densidad)} ind/m", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                        }
                    }

                    Text(m.etiquetaSync(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val manualMostrar = if (m.conteoManual == 0 && m.conteoAsistido == 0) m.conteo else m.conteoManual
                    Text(
                        text = "Desglose: Manual $manualMostrar ind | Asistido ${m.conteoAsistido} ind",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    m.calibreMm?.let {
                        Text(text = "• Calibre Promedio: $it mm", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    }

                    if (m.observaciones.isNotBlank()) {
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(text = "Observaciones: ${m.observaciones}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                        }
                    }

                    if (m.comentarioSupervisor.isNotBlank()) {
                        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ReportProblem, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = "Supervisor: ${m.comentarioSupervisor}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }
            }

            // Acciones Operador
            if (usuario != null && Reglas.puedeEditar(usuario, m)) {
                AquaTrazButton(
                    text = "Editar Muestra",
                    icono = Icons.Default.Edit,
                    onClick = { onEditar(m.id) }
                )
            }

            if (usuario != null && Reglas.puedeEliminar(usuario, m)) {
                OutlinedButton(
                    onClick = { confirmar = AccionDetalle.ELIMINAR },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Eliminar Muestra", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            }

            // Acciones Supervisor
            if (usuario != null && Reglas.puedeRevisar(usuario, m)) {
                OutlinedCard(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!puedeRevisarAhora) Text("Conéctate a internet para registrar una revisión oficial.",
                            style = MaterialTheme.typography.bodySmall)
                        Text("Revisión de Supervisor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                        Campo(
                            etiqueta = "Comentario de revisión (obligatorio al observar)",
                            valor = comentario,
                            error = if (vm.errorComentario) "Mínimo 5 caracteres para observar" else null
                        ) { comentario = it }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { confirmar = AccionDetalle.VALIDAR }, enabled = !vm.cargandoRevision && puedeRevisarAhora,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Validar")
                            }

                            Button(
                                onClick = { vm.observar(comentario) }, enabled = !vm.cargandoRevision && puedeRevisarAhora,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Observar")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            OutlinedButton(
                onClick = onVolver,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Volver")
            }
        }
    }
}

private enum class AccionDetalle { VALIDAR, ELIMINAR }
