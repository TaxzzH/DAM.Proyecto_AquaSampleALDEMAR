package com.duoc.proyectoaldemar.ui.nuevamuestra

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.duoc.proyectoaldemar.model.MarcaConteo
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazButton
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazHeader
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazScreen
import com.duoc.proyectoaldemar.util.Fotos
import com.duoc.proyectoaldemar.util.Validador
import java.io.File

@Composable
fun ConteoAsistidoScreen(
    fotoPath: String,
    muestraUuid: String,
    marcasIniciales: List<MarcaConteo>,
    conteoInicial: Int,
    onGuardarConteo: (List<MarcaConteo>, Int) -> Unit,
    onCancelar: () -> Unit
) {
    var marcas by remember(fotoPath, muestraUuid) {
        mutableStateOf(marcasIniciales.sortedBy { it.orden })
    }
    var hasInteracted by remember(fotoPath, muestraUuid) { mutableStateOf(false) }
    var imageSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val markerSize = 30.dp
    val markerSizePx = with(density) { markerSize.roundToPx() }
    val total = if (marcas.isNotEmpty() || hasInteracted) marcas.size else conteoInicial.coerceAtLeast(0)

    LaunchedEffect(marcasIniciales) {
        if (!hasInteracted) marcas = marcasIniciales.sortedBy { it.orden }
    }

    AquaTrazScreen {
        AquaTrazHeader()
        Spacer(modifier = Modifier.height(8.dp))

        Column(
            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Conteo asistido",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Toca cada individuo en la foto para agregar una marca. El total marcado se guardará con la muestra.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    var isImageLoaded by remember(fotoPath) { mutableStateOf(false) }

                    SubcomposeAsyncImage(
                        model = Fotos.cargarModeloFoto(fotoPath),
                        contentDescription = "Fotografía para conteo asistido",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    ) {
                        val state = painter.state
                        isImageLoaded = state is AsyncImagePainter.State.Success

                        when (state) {
                            is AsyncImagePainter.State.Loading -> {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            is AsyncImagePainter.State.Error -> {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Default.ReportProblem, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        Text("No se pudo cargar la imagen", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                            else -> {
                                SubcomposeAsyncImageContent()
                            }
                        }
                    }

                    if (isImageLoaded) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .onSizeChanged { imageSize = it }
                                .pointerInput(imageSize, marcas, muestraUuid) {
                                    detectTapGestures { tap ->
                                        if (imageSize.width > 0 && imageSize.height > 0) {
                                            val x = (tap.x / imageSize.width).coerceIn(0f, 1f).toDouble()
                                            val y = (tap.y / imageSize.height).coerceIn(0f, 1f).toDouble()
                                            hasInteracted = true
                                            marcas = marcas + MarcaConteo(
                                                muestraUuid = muestraUuid,
                                                xNorm = x,
                                                yNorm = y,
                                                orden = (marcas.maxOfOrNull { it.orden } ?: 0) + 1
                                            )
                                        }
                                    }
                                }
                        )
                    }

                    marcas.forEach { marca ->
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset {
                                    val maxX = (imageSize.width - markerSizePx).coerceAtLeast(0)
                                    val maxY = (imageSize.height - markerSizePx).coerceAtLeast(0)
                                    IntOffset(
                                        ((marca.xNorm * imageSize.width).toInt() - markerSizePx / 2).coerceIn(0, maxX),
                                        ((marca.yNorm * imageSize.height).toInt() - markerSizePx / 2).coerceIn(0, maxY)
                                    )
                                }
                                .size(markerSize)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = marca.orden.toString(),
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Text(
                text = "Individuos contados: $total",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        hasInteracted = true
                        if (marcas.isNotEmpty()) marcas = marcas.dropLast(1)
                    },
                    enabled = marcas.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Deshacer")
                }
                OutlinedButton(
                    onClick = {
                        hasInteracted = true
                        marcas = emptyList()
                    },
                    enabled = marcas.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Borrar marcas")
                }
            }

            AquaTrazButton(
                text = "Guardar conteo ($total)",
                onClick = { onGuardarConteo(marcas, total) }
            )

            OutlinedButton(onClick = onCancelar, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Spacer(modifier = Modifier.size(6.dp))
                Text("Volver al formulario")
            }
        }
    }
}
