package com.duoc.proyectoaldemar.ui.resumen

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Water
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.duoc.proyectoaldemar.demo.DemoUsuarios
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.Sesion
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazButton
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazHeader
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazScreen
import com.duoc.proyectoaldemar.ui.componentes.EstadoBadge
import com.duoc.proyectoaldemar.ui.componentes.Selector
import com.duoc.proyectoaldemar.ui.componentes.TarjetaMuestra
import com.duoc.proyectoaldemar.ui.theme.EP2_ProyectoALDEMARTheme
import com.duoc.proyectoaldemar.util.PdfReportGenerator
import com.duoc.proyectoaldemar.viewmodel.ResumenViewModel
import com.duoc.proyectoaldemar.viewmodel.RangoFecha
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    onVolver: () -> Unit = {},
    onDetalle: (Long) -> Unit = {},
    vm: ResumenViewModel = viewModel()
) {
    val lista = vm.lista
    val porSincronizar = vm.porSincronizarCount
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var mostrarFiltros by rememberSaveable { mutableStateOf(false) }
    var mostrarGraficos by rememberSaveable { mutableStateOf(false) }
    var pdfGenerado by remember { mutableStateOf<File?>(null) }
    var generandoPdf by remember { mutableStateOf(false) }
    val esAnalista = Sesion.usuario?.rol == Rol.ANALISTA

    fun abrirOCompartirPdf(archivo: File, compartir: Boolean) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archivo)
            val intent = if (compartir) {
                Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = ClipData.newUri(context.contentResolver, "Reporte PDF", uri)
                }
            } else {
                Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf")
            }
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(if (compartir) Intent.createChooser(intent, "Compartir reporte") else intent)
        } catch (_: ActivityNotFoundException) {
            pdfGenerado = null
            scope.launch { snackbarHostState.showSnackbar("No hay una aplicación disponible para esta acción.") }
        } catch (_: SecurityException) {
            pdfGenerado = null
            scope.launch { snackbarHostState.showSnackbar("No se pudo dar acceso al reporte.") }
        } catch (_: IllegalArgumentException) {
            pdfGenerado = null
            scope.launch { snackbarHostState.showSnackbar("No se pudo acceder al reporte.") }
        }
    }

    pdfGenerado?.let { archivo ->
        AlertDialog(
            onDismissRequest = { pdfGenerado = null },
            title = { Text("Reporte generado") },
            text = { Text("Elige cómo usar el reporte PDF.") },
            dismissButton = {
                TextButton(onClick = { abrirOCompartirPdf(archivo, compartir = false) }) { Text("Abrir") }
            },
            confirmButton = {
                TextButton(onClick = { abrirOCompartirPdf(archivo, compartir = true) }) { Text("Compartir") }
            }
        )
    }

    AquaTrazScreen {
        AquaTrazHeader()

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Analytics, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Historial de muestras",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        "${vm.centroSeleccionado} · ${vm.rangoFechaSeleccionado.etiqueta} · ${vm.estadoSeleccionado?.etiqueta ?: "Todos los estados"}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { mostrarFiltros = !mostrarFiltros },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (mostrarFiltros) "Ocultar filtros" else "Filtros", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                val resumenTexto = StringBuilder().apply {
                                    append("📊 *REPORTE ALDEMAR SpA - AquaTraz*\n")
                                    append("Total Muestras: ${lista.size}\n")
                                    append("Total Individuos: ${lista.sumOf { it.conteo }}\n")
                                    append("Densidad Promedio: ${"%.1f".format(Locale.US, vm.densidadPromedio)} ind/m\n")
                                    append("Pendientes de Sincronización: $porSincronizar\n")
                                }.toString()

                                clipboardManager.setText(AnnotatedString(resumenTexto))
                                scope.launch {
                                    snackbarHostState.showSnackbar("Reporte copiado al portapapeles")
                                }
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copiar", style = MaterialTheme.typography.labelMedium)
                        }
                        if (esAnalista) {
                            OutlinedButton(
                                onClick = {
                                    if (generandoPdf) return@OutlinedButton
                                    val muestras = lista.toList()
                                    val centro = vm.centroSeleccionado
                                    val periodo = vm.rangoFechaSeleccionado.etiqueta
                                    val estado = vm.estadoSeleccionado?.etiqueta ?: "Todos"
                                    val densidad = vm.densidadPromedio
                                    val codigo = Sesion.usuario?.codigo
                                    val esDemo = DemoUsuarios.usuarios.any { it.codigo == codigo }
                                    generandoPdf = true
                                    scope.launch {
                                        try {
                                            pdfGenerado = withContext(Dispatchers.IO) {
                                                PdfReportGenerator.generarReporteMuestras(
                                                    context = context,
                                                    muestras = muestras,
                                                    filtroCentro = centro,
                                                    filtroPeriodo = periodo,
                                                    filtroEstado = estado,
                                                    densidadPromedio = densidad,
                                                    esDemo = esDemo
                                                )
                                            }
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (_: Exception) {
                                            snackbarHostState.showSnackbar("No se pudo generar el reporte PDF.")
                                        } finally {
                                            generandoPdf = false
                                        }
                                    }
                                },
                                enabled = !generandoPdf,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    if (generandoPdf) "Generando PDF…" else "Exportar PDF",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }

            if (mostrarFiltros) {
                item {
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.FilterList, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Filtros de análisis", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                if (vm.hayFiltrosActivos) {
                                    OutlinedButton(onClick = { vm.limpiarFiltros() }) {
                                        Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Limpiar")
                                    }
                                }
                            }

                            Selector(
                                etiqueta = "Centro de cultivo",
                                valor = if (vm.centroSeleccionado == "Todos") "Todos los centros" else vm.centroSeleccionado,
                                opciones = vm.centrosDisponibles,
                                error = null,
                                onElegir = { vm.cambiarCentro(it) }
                            )

                            Text("Período", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RangoFecha.entries.forEach { rango ->
                                    FilterChip(
                                        selected = vm.rangoFechaSeleccionado == rango,
                                        onClick = { vm.cambiarRangoFecha(rango) },
                                        label = { Text(rango.etiqueta) }
                                    )
                                }
                            }

                            Text("Estado de revisión", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = vm.estadoSeleccionado == null,
                                    onClick = { vm.cambiarEstado(null) },
                                    label = { Text("Todos") }
                                )
                                Estado.entries.forEach { estado ->
                                    FilterChip(
                                        selected = vm.estadoSeleccionado == estado,
                                        onClick = { vm.cambiarEstado(estado) },
                                        label = { Text(estado.etiqueta) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Grid de KPIs
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        KpiCard(
                            titulo = "Total Muestras",
                            valor = "${lista.size}",
                            icono = Icons.Default.Numbers,
                            modifier = Modifier.weight(1f)
                        )
                        KpiCard(
                            titulo = "Individuos",
                            valor = "${lista.sumOf { it.conteo }}",
                            icono = Icons.Default.Water,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        KpiCard(
                            titulo = "Densidad Promedio",
                            valor = "${"%.1f".format(Locale.US, vm.densidadPromedio)} ind/m",
                            icono = Icons.Default.Functions,
                            modifier = Modifier.weight(1f)
                        )
                        KpiCard(
                            titulo = "En cola de sincronización",
                            valor = "$porSincronizar",
                            icono = if (porSincronizar == 0) Icons.Default.CloudDone else Icons.Default.Sync,
                            destacado = porSincronizar > 0,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Desglose por estado
            item {
                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Estados de revisión",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Estado.entries.forEach { e ->
                                val count = lista.count { it.estado == e }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    EstadoBadge(estado = e)
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { mostrarGraficos = !mostrarGraficos },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (mostrarGraficos) "Ocultar gráficos" else "Ver gráficos de análisis")
                }
            }

            if (mostrarGraficos) {
                item {
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Evolución de muestras", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            val evolucion = vm.evolucionTemporal.takeLast(7)
                            val maxMuestras = evolucion.maxOfOrNull { it.cantidad }?.coerceAtLeast(1) ?: 1
                            if (evolucion.isEmpty()) {
                                Text("Aún no hay datos para este período.", style = MaterialTheme.typography.bodySmall)
                            } else {
                                evolucion.forEach { punto ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(punto.fechaTexto, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
                                        LinearProgressIndicator(
                                            progress = { punto.cantidad.toFloat() / maxMuestras },
                                            modifier = Modifier.weight(1f).height(6.dp),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text("${punto.cantidad}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 8.dp))
                                    }
                                }
                            }

                            Text("Individuos por centro", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            val centros = vm.individuosPorCentro.take(5)
                            val maxCentro = centros.maxOfOrNull { it.totalIndividuos }?.coerceAtLeast(1) ?: 1
                            if (centros.isEmpty()) {
                                Text("Aún no hay datos por centro.", style = MaterialTheme.typography.bodySmall)
                            } else {
                                centros.forEach { item ->
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(item.centro, style = MaterialTheme.typography.labelSmall)
                                            Text("${item.totalIndividuos}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                        LinearProgressIndicator(
                                            progress = { item.totalIndividuos.toFloat() / maxCentro },
                                            modifier = Modifier.fillMaxWidth().height(6.dp),
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Botón para sincronizar
            item {
                AquaTrazButton(
                    text = if (vm.cargando) "Sincronizando..." else "Sincronizar con Servidor ($porSincronizar)",
                    icono = Icons.Default.Sync,
                    onClick = { vm.sincronizar() },
                    enabled = !vm.cargando && porSincronizar > 0
                )
            }

            if (vm.soloLocalesCount > 0 || vm.otraCuentaCount > 0) {
                item {
                    Text(
                        text = "Sincronización · Solo locales: ${vm.soloLocalesCount} · De otra cuenta: ${vm.otraCuentaCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (vm.cargando) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                }
            }

            if (vm.mensaje.isNotEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = vm.mensaje,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Resultados · ${lista.size}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (lista.isEmpty()) {
                item {
                    Text(
                        text = if (vm.todasLasMuestrasVisibles.isEmpty()) "No hay muestras disponibles para tu rol." else "Ninguna muestra coincide con estos filtros.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }
            } else {
                items(lista, key = { it.id }) { m ->
                    TarjetaMuestra(m = m, onClick = { onDetalle(m.id) })
                }
            }

            item {
                OutlinedButton(
                    onClick = onVolver,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Volver")
                }
            }
        }

        SnackbarHost(hostState = snackbarHostState)
    }
}

@Composable
fun KpiCard(
    titulo: String,
    valor: String,
    icono: ImageVector,
    destacado: Boolean = false,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (destacado) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = if (destacado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = titulo,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = valor,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (destacado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun HistoryScreenPreview() {
    EP2_ProyectoALDEMARTheme {
        HistoryScreen()
    }
}
