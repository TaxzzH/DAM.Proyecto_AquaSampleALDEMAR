package com.duoc.proyectoaldemar.ui.resumen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.ui.componentes.EstadoBadge
import com.duoc.proyectoaldemar.ui.componentes.color
import com.duoc.proyectoaldemar.viewmodel.*
import kotlin.math.ceil

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IndicadoresDashboard(analisis: Analisis, rol: Rol) {
    val totales = analisis.totales
    fun estado(e: Estado) = (analisis.estados[e] ?: 0).toString()
    val kpis = when (rol) {
        Rol.SUPERVISOR -> listOf("Pendientes" to estado(Estado.PENDIENTE), "Corregidas" to estado(Estado.CORREGIDO),
            "Observadas" to estado(Estado.OBSERVADO), "Validadas" to estado(Estado.VALIDADO))
        Rol.OPERADOR -> listOf("Muestras propias" to totales.muestras.toString(), "Individuos" to totales.individuos.toString(),
            "Densidad media" to "${numero(totales.densidad, Metrica.DENSIDAD)} ind/m", "Envíos pendientes" to analisis.pendientesEnvio.toString())
        else -> listOf("Muestras" to totales.muestras.toString(), "Individuos" to totales.individuos.toString(),
            "Densidad media" to "${numero(totales.densidad, Metrica.DENSIDAD)} ind/m", "Centros" to analisis.centros.size.toString())
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        kpis.chunked(2).forEach { fila ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                fila.forEach { (titulo, valor) ->
                    Surface(
                        Modifier.weight(1f), shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(valor, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                            Text(titulo, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DistribucionEstados(analisis: Analisis, onRegistros: (Estado) -> Unit) {
    val estados = Estado.entries.filter { (analisis.estados[it] ?: 0) > 0 }
    val total = analisis.totales.muestras
    if (total == 0) return
    var seleccion by remember(estados, analisis.estados) { mutableStateOf<Estado?>(null) }
    val colores = estados.map { it.color() }
    val seleccionarEstado by rememberUpdatedState<(Float) -> Unit> { proporcion ->
        var acumulado = 0f
        estados.firstOrNull {
            acumulado += (analisis.estados[it] ?: 0).toFloat() / total
            proporcion <= acumulado
        }?.let { seleccion = it }
    }
    PanelGrafico("Distribución por estado") {
        Canvas(
            Modifier.fillMaxWidth().height(36.dp).pointerInput(estados, analisis.estados) {
                detectTapGestures { seleccionarEstado(it.x / size.width.coerceAtLeast(1)) }
            }
        ) {
            var inicio = 0f
            estados.forEachIndexed { i, estado ->
                val ancho = size.width * (analisis.estados[estado] ?: 0) / total
                val destacado = seleccion == null || seleccion == estado
                drawRect(colores[i].copy(alpha = if (destacado) 1f else 0.3f), Offset(inicio, 4.dp.toPx()), Size(ancho, size.height - 8.dp.toPx()))
                inicio += ancho
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            estados.forEach { estado ->
                val n = analisis.estados[estado] ?: 0
                FilterChip(
                    selected = seleccion == estado,
                    onClick = { seleccion = if (seleccion == estado) null else estado },
                    label = { Text("${estado.etiqueta} · $n · ${"%.1f".format(n * 100.0 / total)} %") }
                )
            }
        }
        seleccion?.let { estado ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton({ onRegistros(estado) }) { Text("Ver registros") }
                TextButton({ seleccion = null }) { Text("Quitar selección") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SerieInteractiva(
    titulo: String,
    datos: List<Grupo>,
    onRegistros: (Grupo) -> Unit,
    elegirMetrica: Boolean = true,
    eje: String? = null,
    sinDatos: String = "No hay categorías disponibles con estos filtros."
) {
    var metrica by rememberSaveable(titulo) { mutableStateOf(Metrica.MUESTRAS) }
    val ordenados = remember(datos, metrica, eje) {
        if (eje == "Período" || !elegirMetrica) datos else datos.sortedByDescending { it.totales.valor(metrica) }
    }
    var pagina by remember(ordenados) { mutableStateOf(0) }
    val porPagina = 24
    val serie = remember(ordenados, pagina) { ordenados.drop(pagina * porPagina).take(porPagina) }
    var indiceSeleccionado by remember(serie, metrica) { mutableStateOf<Int?>(null) }
    val colores = MaterialTheme.colorScheme
    val seleccionar by rememberUpdatedState<(Int) -> Unit> { indiceSeleccionado = it }
    val maximo = remember(ordenados, metrica) { ceil(ordenados.maxOfOrNull { it.totales.valor(metrica) } ?: 0.0).coerceAtLeast(1.0) }
    val alto = 132.dp
    PanelGrafico(titulo) {
        if (elegirMetrica) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Metrica.entries.forEach { opcion -> FilterChip(metrica == opcion, { metrica = opcion }, { Text(opcion.etiqueta) }) }
            }
        }
        if (ordenados.size > porPagina) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { pagina-- }, enabled = pagina > 0) { Text("Anterior") }
                TextButton(onClick = { pagina++ }, enabled = (pagina + 1) * porPagina < ordenados.size) { Text("Siguiente") }
            }
        }
        if (serie.isEmpty()) {
            Text(sinDatos, style = MaterialTheme.typography.bodySmall, color = colores.onSurfaceVariant)
        } else {
            Text(metrica.unidad, style = MaterialTheme.typography.labelSmall, color = colores.onSurfaceVariant)
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.widthIn(min = 34.dp).height(alto).padding(end = 4.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Text(numero(maximo, metrica), style = MaterialTheme.typography.labelSmall)
                    Text("0", style = MaterialTheme.typography.labelSmall)
                }
                BoxWithConstraints(Modifier.weight(1f)) {
                    val paso = (maxWidth / serie.size).coerceAtLeast(68.dp)
                    val ancho = paso * serie.size
                    Column(Modifier.horizontalScroll(rememberScrollState())) {
                        Canvas(
                            Modifier.width(ancho).height(alto).pointerInput(serie, paso) {
                                detectTapGestures { tocar ->
                                    val i = (tocar.x / paso.toPx()).toInt()
                                    if (i in serie.indices) seleccionar(i)
                                }
                            }
                        ) {
                            val baseY = size.height - 1.dp.toPx()
                            for (i in 0..4) {
                                val y = 2.dp.toPx() + (baseY - 2.dp.toPx()) * i / 4
                                drawLine(colores.outlineVariant, Offset(0f, y), Offset(size.width, y))
                            }
                            serie.forEachIndexed { i, grupo ->
                                val frac = (grupo.totales.valor(metrica) / maximo).toFloat().coerceIn(0f, 1f)
                                val h = frac * (baseY - 4.dp.toPx())
                                val anchoBarra = 28.dp.toPx()
                                val centro = (i + 0.5f) * paso.toPx()
                                val activo = indiceSeleccionado == null || indiceSeleccionado == i
                                drawRect(colores.primary.copy(alpha = if (activo) 1f else 0.38f),
                                    Offset(centro - anchoBarra / 2, baseY - h), Size(anchoBarra, h))
                                if (indiceSeleccionado == i) drawCircle(colores.onSurface, 4.dp.toPx(), Offset(centro, baseY - h))
                            }
                        }
                        Row {
                            serie.forEachIndexed { i, grupo ->
                                TextButton(
                                    onClick = { indiceSeleccionado = i },
                                    modifier = Modifier.width(paso).heightIn(min = 48.dp),
                                    contentPadding = PaddingValues(horizontal = 2.dp)
                                ) {
                                    Text(
                                        if (eje == "Período") "${grupo.etiqueta}" else "${i + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (eje != null) Text(eje, style = MaterialTheme.typography.labelSmall, color = colores.onSurfaceVariant)
            Text("Valores del gráfico", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                serie.forEachIndexed { i, grupo ->
                    FilterChip(
                        selected = indiceSeleccionado == i,
                        onClick = { indiceSeleccionado = if (indiceSeleccionado == i) null else i },
                        label = { Text("${if (eje == "Período") "" else "${i + 1}. "}${grupo.etiqueta} · ${numero(grupo.totales.valor(metrica), metrica)}") }
                    )
                }
            }
            indiceSeleccionado?.let { i ->
                val grupo = serie[i]
                val valor = grupo.totales.valor(metrica)
                val unidad = if (metrica == Metrica.MUESTRAS && valor == 1.0) "muestra" else metrica.unidad
                Text("${grupo.etiqueta} · ${numero(valor, metrica)} $unidad", style = MaterialTheme.typography.titleMedium)
                FlowRow {
                    TextButton({ onRegistros(grupo) }) { Text("Ver registros") }
                    TextButton({ indiceSeleccionado = null }) { Text("Quitar selección") }
                }
            }
        }
    }
}

@Composable
internal fun PanelGrafico(titulo: String, contenido: @Composable ColumnScope.() -> Unit) {
    Surface(
        Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            contenido()
        }
    }
}

private fun numero(valor: Double, metrica: Metrica): String =
    if (metrica == Metrica.DENSIDAD) "%.1f".format(valor) else "%.0f".format(valor)
