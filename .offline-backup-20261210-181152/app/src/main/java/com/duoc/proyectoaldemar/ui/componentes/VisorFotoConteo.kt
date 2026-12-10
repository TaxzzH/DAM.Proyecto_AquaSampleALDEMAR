package com.duoc.proyectoaldemar.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.duoc.proyectoaldemar.model.MarcaConteo
import com.duoc.proyectoaldemar.util.Fotos
import kotlin.math.roundToInt

@Composable
internal fun VisorFotoConteo(
    fotoPath: String,
    marcas: List<MarcaConteo>,
    descripcion: String,
    modifier: Modifier,
    tamanoMarca: Dp = 24.dp,
    onAgregar: ((Double, Double) -> Unit)? = null,
    onEliminar: ((MarcaConteo) -> Unit)? = null
) {
    var transformacion by remember(fotoPath) { mutableStateOf(TransformacionVisorFoto()) }
    var cargada by remember(fotoPath) { mutableStateOf(false) }
    var tamanoVisor by remember { mutableStateOf(IntSize.Zero) }
    var error by remember(fotoPath) { mutableStateOf(false) }
    val marcasActuales by rememberUpdatedState(marcas)
    val agregar by rememberUpdatedState(onAgregar)
    val eliminar by rememberUpdatedState(onEliminar)
    val radio = with(LocalDensity.current) { tamanoMarca.toPx() / 2f }
    val alcanceTactil = with(LocalDensity.current) { 24.dp.toPx() }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .onSizeChanged { tamanoVisor = it }
                .pointerInput(fotoPath, cargada, radio, alcanceTactil) {
                    if (!cargada) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val visor = Size(size.width.toFloat(), size.height.toFloat())
                        var variosDedos = false
                        var seMovio = false
                        do {
                            val evento = awaitPointerEvent()
                            if (evento.changes.any { it.isConsumed }) return@awaitEachGesture
                            variosDedos = variosDedos || evento.changes.count { it.pressed || it.previousPressed } > 1
                            val dedo = evento.changes.singleOrNull()
                            val distancia = dedo?.let { (it.position - down.position).getDistance() } ?: 0f
                            seMovio = seMovio || distancia > viewConfiguration.touchSlop
                            val centro = evento.calculateCentroid(useCurrent = false)

                            if (variosDedos || (seMovio && transformacion.escala > 1f)) {
                                if (centro.isSpecified) {
                                    transformacion = transformacion.transformar(
                                        centro, evento.calculateZoom(), evento.calculatePan(), visor
                                    )
                                }
                                evento.changes.forEach { it.consume() }
                            } else if (!seMovio && dedo?.changedToUp() == true) {
                                val punto = transformacion.aRecorte(dedo.position, visor) ?: return@awaitEachGesture
                                if (eliminar != null) {
                                    val marca = marcasActuales.minByOrNull {
                                        (centroMarca(it, visor, radio) - punto).getDistance()
                                    }
                                    if (marca != null) {
                                        val distanciaPantalla = (centroMarca(marca, visor, radio) - punto).getDistance() *
                                            transformacion.escala
                                        if (distanciaPantalla <= maxOf(alcanceTactil, radio * transformacion.escala)) {
                                            eliminar?.invoke(marca)
                                        }
                                    }
                                } else {
                                    agregar?.invoke((punto.x / visor.width).toDouble(), (punto.y / visor.height).toDouble())
                                }
                            }
                        } while (evento.changes.any { it.pressed })
                    }
                }
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = transformacion.escala
                        scaleY = transformacion.escala
                        translationX = transformacion.desplazamiento.x
                        translationY = transformacion.desplazamiento.y
                    }
            ) {
                AsyncImage(
                    model = Fotos.cargarModeloFoto(fotoPath),
                    contentDescription = descripcion.takeIf { cargada },
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    onLoading = {
                        cargada = false
                        error = false
                    },
                    onSuccess = {
                        cargada = true
                        error = false
                    },
                    onError = {
                        cargada = false
                        error = true
                    }
                )
                if (cargada) {
                    marcas.forEach { marca ->
                        Box(
                            modifier = Modifier
                                .offset {
                                    val visor = Size(tamanoVisor.width.toFloat(), tamanoVisor.height.toFloat())
                                    val centro = centroMarca(marca, visor, radio)
                                    IntOffset((centro.x - radio).roundToInt(), (centro.y - radio).roundToInt())
                                }
                                .size(tamanoMarca)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                marca.orden.toString(),
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            if (!cargada) {
                if (error) {
                    Text(
                        "No se pudo cargar la imagen",
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
            }
        }
        if (transformacion.escala > 1f) {
            TextButton(onClick = { transformacion = TransformacionVisorFoto() }) {
                Text("Restablecer zoom")
            }
        }
    }
}

private fun centroMarca(marca: MarcaConteo, visor: Size, radio: Float): Offset = Offset(
    ((marca.xNorm * visor.width).toFloat() - radio).coerceIn(0f, (visor.width - radio * 2).coerceAtLeast(0f)) + radio,
    ((marca.yNorm * visor.height).toFloat() - radio).coerceIn(0f, (visor.height - radio * 2).coerceAtLeast(0f)) + radio
)
