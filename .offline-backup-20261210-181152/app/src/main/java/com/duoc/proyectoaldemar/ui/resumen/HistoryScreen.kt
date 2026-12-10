package com.duoc.proyectoaldemar.ui.resumen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazButton
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazScreen
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazTextField
import com.duoc.proyectoaldemar.ui.componentes.TarjetaMuestra
import com.duoc.proyectoaldemar.util.PdfReportGenerator
import com.duoc.proyectoaldemar.viewmodel.Analisis
import com.duoc.proyectoaldemar.viewmodel.Fechas
import com.duoc.proyectoaldemar.viewmodel.FiltrosConsulta
import com.duoc.proyectoaldemar.viewmodel.Periodo
import com.duoc.proyectoaldemar.viewmodel.ResumenViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    onVolver: () -> Unit = {},
    onDetalle: (Long) -> Unit = {},
    vm: ResumenViewModel = viewModel()
) {
    val datos = vm.analisis
    val rol = vm.rol
    var registros by rememberSaveable { mutableStateOf(false) }
    var editarFiltros by rememberSaveable { mutableStateOf(false) }
    var pdf by remember { mutableStateOf<File?>(null) }
    var generando by remember { mutableStateOf(false) }
    val scroll = rememberLazyListState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val aviso = remember { SnackbarHostState() }

    fun verRegistros(filtro: FiltrosConsulta) {
        vm.aplicar(filtro)
        registros = true
        scope.launch { scroll.scrollToItem(0) }
    }

    fun exportar() {
        val filtro = vm.filtros
        generando = true
        scope.launch {
            try {
                pdf = withContext(Dispatchers.IO) {
                    PdfReportGenerator.generarReporteMuestras(
                        context, datos.registros,
                        listOfNotNull(filtro.centro, filtro.tren, filtro.linea).joinToString(" · ").ifBlank { "Todos" },
                        filtro.etiquetaPeriodo(), filtro.estado?.etiqueta ?: "Todos",
                        datos.totales.densidad, vm.modoDemo
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                aviso.showSnackbar("No se pudo generar el reporte PDF.")
            } finally {
                generando = false
            }
        }
    }

    pdf?.let { archivo ->
        fun usarPdf(compartir: Boolean) {
            try {
                abrirReporte(context, archivo, compartir)
            } catch (_: Exception) {
                scope.launch { aviso.showSnackbar("No se pudo abrir el reporte en este dispositivo.") }
            }
            pdf = null
        }
        AlertDialog(
            onDismissRequest = { pdf = null },
            title = { Text("Reporte generado") },
            text = { Text("Abre el PDF o compártelo desde tu dispositivo.") },
            dismissButton = { TextButton({ usarPdf(false) }) { Text("Abrir") } },
            confirmButton = { TextButton({ usarPdf(true) }) { Text("Compartir") } }
        )
    }

    AquaTrazScreen {
        LazyColumn(
            state = scroll,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Historial de muestras", style = MaterialTheme.typography.headlineSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!registros, { registros = false }, { Text("Dashboard") })
                    FilterChip(registros, { registros = true }, { Text("Registros") })
                    OutlinedButton({ editarFiltros = !editarFiltros }) { Text("Filtros") }
                }
                val filtro = vm.filtros
                Text(
                    listOfNotNull(
                        filtro.etiquetaPeriodo(), filtro.centro, filtro.tren, filtro.linea,
                        filtro.estado?.etiqueta, filtro.buscar.takeIf { it.isNotBlank() },
                        "Intervalo de densidad".takeIf { filtro.densidad != null }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (filtro != FiltrosConsulta()) {
                    TextButton({ vm.aplicar(FiltrosConsulta()); editarFiltros = false }) { Text("Restablecer filtros") }
                }
            }
            if (editarFiltros) {
                item {
                    FiltrosHistorial(vm.filtros, datos, rol) {
                        vm.aplicar(it)
                        editarFiltros = false
                    }
                }
            }
            if (vm.puedeSincronizar) {
                item {
                    AquaTrazButton(
                        text = when {
                            vm.sincronizando -> "Sincronizando…"
                            vm.pendientes > 0 -> "Sincronizar con servidor (${vm.pendientes})"
                            else -> "Actualizar desde servidor"
                        },
                        onClick = vm::sincronizar,
                        icono = Icons.Default.Sync,
                        enabled = !vm.sincronizando
                    )
                }
            }
            if (vm.mensaje.isNotBlank()) {
                item { Text(vm.mensaje, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            when {
                vm.errorCarga -> item { Text("No se pudieron cargar las muestras guardadas.") }
                vm.cargando -> item { CircularProgressIndicator() }
                registros -> {
                    item {
                        Text("Resultados · ${datos.totales.muestras}", style = MaterialTheme.typography.titleMedium)
                        if (datos.registros.isNotEmpty()) {
                            TextButton({
                                val portapapeles = context.getSystemService(ClipboardManager::class.java)
                                val total = datos.totales
                                val densidad = "%.1f".format(Locale.getDefault(), total.densidad)
                                portapapeles?.setPrimaryClip(ClipData.newPlainText(
                                    "Resumen AquaTraz",
                                    "ALDEMAR SpA · ${vm.filtros.etiquetaPeriodo()}\nMuestras: ${total.muestras}\nIndividuos: ${total.individuos}\nDensidad: $densidad ind/m"
                                ))
                                scope.launch { aviso.showSnackbar("Resumen copiado al portapapeles.") }
                            }) { Text("Copiar resumen") }
                        }
                        if (rol == Rol.ANALISTA) {
                            OutlinedButton(onClick = ::exportar, enabled = !generando && datos.registros.isNotEmpty()) {
                                Text(if (generando) "Generando PDF…" else "Exportar PDF")
                            }
                        }
                        if (datos.registros.isEmpty()) Text("No hay muestras para esta consulta.")
                    }
                    items(datos.registros, key = { it.uuid }) { muestra ->
                        TarjetaMuestra(muestra, onClick = { onDetalle(muestra.id) })
                    }
                }
                rol != null -> {
                    item { IndicadoresDashboard(datos, rol) }
                    if (datos.registros.isEmpty()) {
                        item { Text("No hay muestras para esta consulta.") }
                    } else {
                        item { DistribucionEstados(datos) { verRegistros(vm.filtros.copy(estado = it)) } }
                        item {
                            SerieInteractiva("Evolución temporal", datos.tiempo, { grupo ->
                                verRegistros(vm.filtros.copy(periodo = Periodo.PERSONALIZADO, fechas = grupo.fechas))
                            }, eje = "Período")
                        }
                        item { SerieInteractiva("Centros", datos.centros, { verRegistros(vm.filtros.copy(centro = it.etiqueta)) }) }
                        item { SerieInteractiva("Trenes", datos.trenes, { verRegistros(vm.filtros.copy(tren = it.etiqueta)) }) }
                        item { SerieInteractiva("Líneas", datos.lineas, { verRegistros(vm.filtros.copy(linea = it.etiqueta)) }) }
                        item {
                            SerieInteractiva("Distribución de densidad", datos.densidades, {
                                verRegistros(vm.filtros.copy(densidad = it.tramo))
                            }, elegirMetrica = false, eje = "ind/m", sinDatos = "Se necesitan densidades distintas para mostrar la distribución.")
                        }
                    }
                    if (rol == Rol.ANALISTA && datos.registros.isNotEmpty()) {
                        item {
                            OutlinedButton(onClick = ::exportar, enabled = !generando) {
                                Text(if (generando) "Generando PDF…" else "Exportar PDF")
                            }
                        }
                    }
                }
            }
            item { TextButton(onVolver) { Text("Volver a Inicio") } }
        }
        SnackbarHost(aviso)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FiltrosHistorial(
    inicial: FiltrosConsulta, datos: Analisis, rol: Rol?, onAplicar: (FiltrosConsulta) -> Unit
) {
    var filtro by remember(inicial) { mutableStateOf(inicial) }
    var desde by rememberSaveable(inicial.fechas) { mutableStateOf(inicial.fechas?.desde?.toString().orEmpty()) }
    var hasta by rememberSaveable(inicial.fechas) { mutableStateOf(inicial.fechas?.hasta?.toString().orEmpty()) }
    val primera = remember(desde) { runCatching { LocalDate.parse(desde) }.getOrNull() }
    val ultima = remember(hasta) { runCatching { LocalDate.parse(hasta) }.getOrNull() }
    val fechas = if (primera != null && ultima != null && primera <= ultima) Fechas(primera, ultima) else null

    PanelGrafico("Filtros de análisis") {
        AquaTrazTextField(filtro.buscar, { filtro = filtro.copy(buscar = it) }, "Buscar", "Número, centro, tren o línea")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Periodo.entries.forEach { opcion ->
                FilterChip(filtro.periodo == opcion, { filtro = filtro.copy(periodo = opcion) }, { Text(opcion.etiqueta) })
            }
        }
        if (filtro.periodo == Periodo.PERSONALIZADO) {
            AquaTrazTextField(desde, { desde = it }, "Desde", "AAAA-MM-DD")
            AquaTrazTextField(hasta, { hasta = it }, "Hasta", "AAAA-MM-DD")
            if (fechas == null) Text("Indica un rango válido.", color = MaterialTheme.colorScheme.error)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OpcionFiltro("Centro", filtro.centro, datos.opcionesCentro) { filtro = filtro.copy(centro = it, tren = null, linea = null) }
            OpcionFiltro("Tren", filtro.tren, datos.opcionesTren) { filtro = filtro.copy(tren = it, linea = null) }
            OpcionFiltro("Línea", filtro.linea, datos.opcionesLinea) { filtro = filtro.copy(linea = it) }
            if (rol != Rol.ANALISTA) {
                val estados = Estado.entries.filter { rol != Rol.SUPERVISOR || it != Estado.BORRADOR }
                OpcionFiltro("Estado", filtro.estado?.etiqueta, estados.map { it.etiqueta }) { valor ->
                    filtro = filtro.copy(estado = estados.firstOrNull { it.etiqueta == valor })
                }
            }
        }
        AquaTrazButton(
            "Aplicar filtros",
            onClick = { onAplicar(filtro.copy(fechas = fechas.takeIf { filtro.periodo == Periodo.PERSONALIZADO })) },
            enabled = filtro.periodo != Periodo.PERSONALIZADO || fechas != null
        )
    }
}

@Composable
private fun OpcionFiltro(etiqueta: String, actual: String?, valores: List<String>, elegir: (String?) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ abierto = true }) { Text(actual ?: etiqueta) }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            DropdownMenuItem(text = { Text("Todos") }, onClick = { elegir(null); abierto = false })
            valores.forEach { opcion ->
                DropdownMenuItem(text = { Text(opcion) }, onClick = { elegir(opcion); abierto = false })
            }
        }
    }
}

private fun abrirReporte(context: Context, archivo: File, compartir: Boolean) {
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
}
