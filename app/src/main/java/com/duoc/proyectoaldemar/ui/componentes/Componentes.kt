package com.duoc.proyectoaldemar.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Water
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Muestra
import com.duoc.proyectoaldemar.model.etiquetaSync
import com.duoc.proyectoaldemar.model.operadorLegible
import com.duoc.proyectoaldemar.ui.theme.EstadoBorrador
import com.duoc.proyectoaldemar.ui.theme.EstadoCorregido
import com.duoc.proyectoaldemar.ui.theme.EstadoObservado
import com.duoc.proyectoaldemar.ui.theme.EstadoPendiente
import com.duoc.proyectoaldemar.ui.theme.EstadoValidado
import com.duoc.proyectoaldemar.util.Reglas
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun Long.fecha(): String = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(this))

/** Color e ícono correspondiente a cada Estado */
fun Estado.color(): Color = when (this) {
    Estado.BORRADOR -> EstadoBorrador
    Estado.PENDIENTE -> EstadoPendiente
    Estado.OBSERVADO -> EstadoObservado
    Estado.CORREGIDO -> EstadoCorregido
    Estado.VALIDADO -> EstadoValidado
}

fun Estado.icono(): ImageVector = when (this) {
    Estado.BORRADOR -> Icons.Default.EditNote
    Estado.PENDIENTE -> Icons.Default.HourglassTop
    Estado.OBSERVADO -> Icons.Default.ReportProblem
    Estado.CORREGIDO -> Icons.Default.Autorenew
    Estado.VALIDADO -> Icons.Default.CheckCircle
}

/** Badge estético para mostrar el Estado de una muestra */
@Composable
fun EstadoBadge(
    estado: Estado,
    modifier: Modifier = Modifier,
    soloIcono: Boolean = false
) {
    val colores = MaterialTheme.colorScheme
    val (fondo, texto) = when (estado) {
        Estado.OBSERVADO -> colores.errorContainer to colores.onErrorContainer
        Estado.PENDIENTE -> colores.secondaryContainer to colores.onSecondaryContainer
        Estado.VALIDADO, Estado.CORREGIDO -> colores.primaryContainer to colores.onPrimaryContainer
        Estado.BORRADOR -> colores.surfaceVariant to colores.onSurfaceVariant
    }
    Surface(color = fondo, contentColor = texto, shape = RoundedCornerShape(6.dp), modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(estado.icono(), if (soloIcono) estado.etiqueta else null, modifier = Modifier.size(14.dp))
            if (!soloIcono) Text(estado.etiqueta, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Campo de texto con diseño redondeado y soporte para errores e íconos. */
@Composable
fun Campo(
    etiqueta: String,
    valor: String,
    error: String?,
    modifier: Modifier = Modifier.fillMaxWidth(),
    teclado: KeyboardType = KeyboardType.Text,
    icono: ImageVector? = null,
    onChange: (String) -> Unit
) {
    Column(modifier = modifier) {
        OutlinedTextField(
            value = valor,
            onValueChange = onChange,
            label = { Text(etiqueta) },
            isError = error != null,
            leadingIcon = icono?.let {
                { Icon(it, contentDescription = etiqueta, tint = MaterialTheme.colorScheme.primary) }
            },
            supportingText = error?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
            keyboardOptions = KeyboardOptions(keyboardType = teclado),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Lista desplegable elegante para elegir Centro, Tren, Línea. */
@Composable
fun Selector(
    etiqueta: String,
    valor: String,
    opciones: List<String>,
    error: String?,
    icono: ImageVector? = null,
    onElegir: (String) -> Unit
) {
    var abierto by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = etiqueta,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
            modifier = Modifier.padding(bottom = 4.dp, start = 2.dp)
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { abierto = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        icono?.let {
                            Icon(
                                imageVector = it,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = valor.ifEmpty { "Seleccionar $etiqueta..." },
                            color = if (valor.isEmpty()) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Desplegar",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            DropdownMenu(
                expanded = abierto,
                onDismissRequest = { abierto = false },
                modifier = Modifier.fillMaxWidth(0.9f)
            ) {
                opciones.forEach { opcion ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = opcion,
                                fontWeight = if (opcion == valor) FontWeight.Bold else FontWeight.Normal,
                                color = if (opcion == valor) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        onClick = {
                            onElegir(opcion)
                            abierto = false
                        }
                    )
                }
            }
        }
        AnimatedVisibility(visible = error != null) {
            error?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                )
            }
        }
    }
}

/** Fila de catálogo con estado de revisión y sincronización separados. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TarjetaMuestra(
    m: Muestra,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val densidad = Reglas.densidad(m.conteo, m.tramoCm)
    val colores = MaterialTheme.colorScheme

    OutlinedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = colores.surface),
        border = BorderStroke(1.dp, colores.outlineVariant)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        m.centro,
                        style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${m.numeroMuestra?.let { "#$it" } ?: "Muestra sin número"} · ${m.tren} · ${m.linea}",
                        color = colores.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Icon(Icons.Default.ChevronRight, "Ver detalle", tint = colores.primary)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                EstadoBadge(m.estado)
                Text(m.etiquetaSync(), style = MaterialTheme.typography.labelSmall, color = colores.onSurfaceVariant, modifier = Modifier.padding(vertical = 4.dp))
            }
            androidx.compose.material3.HorizontalDivider(color = colores.outlineVariant)
            Text("${m.conteo} ind · ${m.tramoCm} cm · ${"%.1f".format(Locale.US, densidad)} ind/m", style = MaterialTheme.typography.labelLarge, color = colores.primary)
            Text("${m.fechaHora.fecha()} · ${m.operadorLegible()}", style = MaterialTheme.typography.bodySmall, color = colores.onSurfaceVariant)
        }
    }
}
