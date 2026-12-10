package com.duoc.proyectoaldemar.ui.resumen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.ui.componentes.color
import com.duoc.proyectoaldemar.viewmodel.*
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
internal fun IndicadoresDashboard(analisis: Analisis, rol: Rol, local: Boolean = false) {
    val totales = analisis.totales
    fun estado(e: Estado) = (analisis.estados[e] ?: 0).toString()
    val kpis = when (rol) {
        Rol.SUPERVISOR -> listOf("Pendientes" to estado(Estado.PENDIENTE), "Corregidas" to estado(Estado.CORREGIDO),
            "Observadas" to estado(Estado.OBSERVADO), "Validadas" to estado(Estado.VALIDADO))
        Rol.OPERADOR -> listOf("Muestras propias" to totales.muestras.toString(), "Individuos" to totales.individuos.toString(),
            "Densidad media" to "${numero(totales.densidad, Metrica.DENSIDAD)} ind/m",
            if (local) "Centros" to analisis.centros.size.toString() else "Envíos pendientes" to analisis.pendientesEnvio.toString())
        else -> listOf("Muestras" to totales.muestras.toString(), "Individuos" to totales.individuos.toString(),
            "Densidad media" to "${numero(totales.densidad, Metrica.DENSIDAD)} ind/m", "Centros" to analisis.centros.size.toString())
    }
    IndicadoresCompactos(kpis)
}

@Composable
internal fun IndicadoresCompactos(indicadores: List<Pair<String, String>>) {
    BoxWithConstraints {
        val columnas = if (maxWidth < 280.dp || LocalDensity.current.fontScale > 1.4f) 1 else 2
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            indicadores.chunked(columnas).forEach { fila ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fila.forEach { (titulo, valor) ->
                        Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(valor, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                                Text(titulo, style = MaterialTheme.typography.labelMedium)
                            }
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
    val total = analisis.totales.muestras
    val estados = Estado.entries
    var seleccion by remember(analisis.estados) { mutableStateOf<Estado?>(null) }
    val fondo = MaterialTheme.colorScheme.surfaceVariant
    val seleccionar by rememberUpdatedState<(Float) -> Unit> { angulo ->
        var hasta = 0f
        estados.firstOrNull { estado ->
            val n = analisis.estados[estado] ?: 0
            hasta += n * 360f / total
            n > 0 && angulo < hasta
        }?.let { seleccion = if (seleccion == it) null else it }
    }
    PanelGrafico("Distribución por estado") {
        if (total == 0) {
            Text("Sin muestras en este conjunto.", style = MaterialTheme.typography.bodySmall)
            return@PanelGrafico
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(152.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().padding(10.dp).pointerInput(analisis.estados) {
                    detectTapGestures { punto ->
                        val vector = punto - Offset(size.width / 2f, size.height / 2f)
                        if (vector.getDistance() >= minOf(size.width, size.height) * 0.37f) {
                            val angulo = (Math.toDegrees(atan2(vector.y, vector.x).toDouble()) + 450) % 360
                            seleccionar(angulo.toFloat())
                        }
                    }
                }) {
                    val trazo = Stroke(18.dp.toPx())
                    drawArc(fondo, -90f, 360f, false, style = trazo)
                    var inicio = -90f
                    estados.forEach { estado ->
                        val arco = (analisis.estados[estado] ?: 0) * 360f / total
                        if (arco > 0) {
                            drawArc(estado.color().copy(alpha = if (seleccion == null || seleccion == estado) 1f else 0.30f),
                                inicio, arco, false, style = trazo)
                            inicio += arco
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(total.toString(), style = MaterialTheme.typography.headlineMedium)
                    Text("Muestras", style = MaterialTheme.typography.labelMedium)
                }
            }
            Column(Modifier.widthIn(min = 138.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                estados.forEach { estado ->
                    val n = analisis.estados[estado] ?: 0
                    FilterChip(seleccion == estado, { seleccion = if (seleccion == estado) null else estado },
                        enabled = n > 0, label = { Text("${estado.etiqueta} · $n · ${"%.0f".format(n * 100.0 / total)} %") },
                        leadingIcon = { Canvas(Modifier.size(8.dp)) { drawCircle(estado.color()) } })
                }
            }
        }
        seleccion?.let { estado -> AccionesGrafico({ onRegistros(estado) }) { seleccion = null } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SelectorMetrica(metrica: Metrica, seleccionar: (Metrica) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Metrica.entries.forEach { opcion ->
            FilterChip(metrica == opcion, { seleccionar(opcion) }, { Text(opcion.etiqueta) })
        }
    }
}

@Composable
internal fun SerieInteractiva(
    titulo: String,
    datos: List<Grupo>,
    onRegistros: (Grupo) -> Unit,
    metrica: Metrica,
    temporal: Boolean = false,
    sinDatos: String = "No hay categorías disponibles con estos filtros."
) {
    val ordenados = remember(datos, metrica, temporal) {
        if (temporal || datos.any { it.tramo != null }) datos else datos.sortedByDescending { it.totales.valor(metrica) }
    }
    var pagina by remember(ordenados) { mutableIntStateOf(0) }
    val porPagina = if (temporal) 12 else 8
    val serie = remember(ordenados, pagina) { ordenados.drop(pagina * porPagina).take(porPagina) }
    var seleccion by remember(serie, metrica) { mutableStateOf<Grupo?>(null) }
    val maximo = ceil(ordenados.maxOfOrNull { it.totales.valor(metrica) } ?: 0.0).coerceAtLeast(1.0)
    val colores = MaterialTheme.colorScheme
    fun texto(grupo: Grupo) = "${numero(grupo.totales.valor(metrica), metrica)} ${metrica.unidad}"

    PanelGrafico(titulo) {
        when {
            serie.isEmpty() -> Text(sinDatos, style = MaterialTheme.typography.bodySmall)
            serie.size == 1 -> {
                val grupo = serie.single()
                Text(grupo.etiqueta, style = MaterialTheme.typography.labelMedium, color = colores.onSurfaceVariant)
                Text(texto(grupo), style = MaterialTheme.typography.titleLarge, color = colores.primary)
                TextButton({ onRegistros(grupo) }) { Text("Ver registros") }
            }
            temporal -> SerieTemporal(serie, metrica, maximo, seleccion) { seleccion = it }
            else -> serie.forEach { grupo ->
                val activa = seleccion == grupo
                Surface(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                        .selectable(activa, role = Role.RadioButton, onClick = { seleccion = if (activa) null else grupo }),
                    color = if (activa) colores.secondaryContainer else colores.surfaceContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(grupo.etiqueta, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text(texto(grupo), style = MaterialTheme.typography.labelMedium)
                        }
                        LinearProgressIndicator(
                            { (grupo.totales.valor(metrica) / maximo).toFloat().coerceIn(0f, 1f) },
                            Modifier.fillMaxWidth().height(8.dp).clip(MaterialTheme.shapes.small),
                            color = if (activa || seleccion == null) colores.primary else colores.primary.copy(alpha = 0.55f),
                            trackColor = colores.surfaceVariant
                        )
                    }
                }
            }
        }
        if (ordenados.size > porPagina) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton({ pagina-- }, enabled = pagina > 0) { Text("Anterior") }
                Text("${pagina + 1} / ${(ordenados.size + porPagina - 1) / porPagina}")
                TextButton({ pagina++ }, enabled = (pagina + 1) * porPagina < ordenados.size) { Text("Siguiente") }
            }
        }
        seleccion?.let { grupo ->
            Text("${grupo.etiqueta} · ${texto(grupo)}", style = MaterialTheme.typography.titleSmall)
            AccionesGrafico({ onRegistros(grupo) }) { seleccion = null }
        }
    }
}

@Composable
private fun SerieTemporal(
    serie: List<Grupo>, metrica: Metrica, maximo: Double, seleccion: Grupo?, seleccionar: (Grupo) -> Unit
) {
    val colores = MaterialTheme.colorScheme
    val seleccionarActual by rememberUpdatedState(seleccionar)
    val alto = 120.dp
    Row {
        Column(Modifier.height(alto).padding(end = 4.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(numero(maximo, metrica), style = MaterialTheme.typography.labelSmall)
            Text("0", style = MaterialTheme.typography.labelSmall)
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val paso = (maxWidth / serie.size).coerceAtLeast(76.dp)
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                Canvas(Modifier.width(paso * serie.size).height(alto).pointerInput(serie, paso) {
                    detectTapGestures { punto ->
                        val indice = (punto.x / paso.toPx() - 0.5f).roundToInt().coerceIn(0, serie.lastIndex)
                        seleccionarActual(serie[indice])
                    }
                }) {
                    val margen = 5.dp.toPx()
                    repeat(4) { i ->
                        val y = margen + (size.height - margen * 2) * i / 3
                        drawLine(colores.outlineVariant, Offset(0f, y), Offset(size.width, y))
                    }
                    val puntos = serie.mapIndexed { i, grupo ->
                        val fraccion = (grupo.totales.valor(metrica) / maximo).toFloat()
                        Offset((i + 0.5f) * paso.toPx(), size.height - margen - fraccion * (size.height - margen * 2))
                    }
                    puntos.zipWithNext().forEach { (a, b) -> drawLine(colores.primary, a, b, 2.dp.toPx()) }
                    puntos.forEachIndexed { i, punto ->
                        drawCircle(if (seleccion == serie[i]) colores.onSurface else colores.primary,
                            if (seleccion == serie[i]) 5.dp.toPx() else 3.dp.toPx(), punto)
                    }
                }
                Row {
                    serie.forEach { grupo ->
                        TextButton({ seleccionar(grupo) }, Modifier.width(paso),
                            contentPadding = PaddingValues(horizontal = 2.dp)) {
                            Text(grupo.etiqueta, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
    Text(metrica.unidad, style = MaterialTheme.typography.labelSmall)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccionesGrafico(ver: () -> Unit, quitar: () -> Unit) {
    FlowRow {
        TextButton(ver) { Text("Ver registros") }
        TextButton(quitar) { Text("Quitar selección") }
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
