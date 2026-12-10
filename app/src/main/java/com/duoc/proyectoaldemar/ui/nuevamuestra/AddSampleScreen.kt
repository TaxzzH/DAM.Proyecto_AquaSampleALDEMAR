package com.duoc.proyectoaldemar.ui.nuevamuestra

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.duoc.proyectoaldemar.model.DatosDemo
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazButton
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazHeader
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazScreen
import com.duoc.proyectoaldemar.ui.componentes.Campo
import com.duoc.proyectoaldemar.ui.componentes.Selector
import com.duoc.proyectoaldemar.ui.componentes.fecha
import com.duoc.proyectoaldemar.ui.theme.EP2_ProyectoALDEMARTheme
import com.duoc.proyectoaldemar.util.Fotos
import com.duoc.proyectoaldemar.viewmodel.MuestraFormViewModel
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddSampleScreen(
    onVolver: () -> Unit = {},
    onSampleAdded: (() -> Unit)? = null,
    vm: MuestraFormViewModel = viewModel()
) {
    val handleVolver = onSampleAdded ?: onVolver
    val f = vm.f
    val e = vm.errores
    val context = LocalContext.current

    val conexion by vm.conexion.collectAsStateWithLifecycle()
    LaunchedEffect(vm.guardado) {
        if (vm.guardado) handleVolver()
    }

    var mostrarCameraX by rememberSaveable { mutableStateOf(false) }
    var denegoPermisoCamara by rememberSaveable { mutableStateOf(false) }
    var mostrarConteoAsistido by rememberSaveable { mutableStateOf(false) }

    val launcherPermisoCamara = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido ->
        if (concedido) {
            mostrarCameraX = true
            denegoPermisoCamara = false
        } else {
            denegoPermisoCamara = true
        }
    }

    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.importarFotoDeGaleria(uri)
    }

    // Las fotos de formularios descartados se conservan hasta definir un ciclo seguro de temporales.
    val fotoParaConteo = Fotos.resolverFuenteFoto(f.fotoLocalPath, f.fotoUrlRemota, f.fotoPath)

    if (mostrarCameraX) {
        CameraCaptureScreen(
            onFotoCapturada = { fotoPath ->
                vm.confirmarFotoLocal(fotoPath)
                mostrarCameraX = false
            },
            onCancelar = { mostrarCameraX = false }
        )
    } else if (mostrarConteoAsistido && fotoParaConteo != null) {
        ConteoAsistidoScreen(
            fotoPath = fotoParaConteo,
            muestraUuid = f.uuid,
            marcasIniciales = vm.marcas,
            conteoInicial = f.conteoAsistido.toIntOrNull() ?: 0,
            conteoManual = f.conteoManual.toIntOrNull(),
            onGuardarConteo = { marcas, nuevoConteo ->
                vm.actualizarMarcas(marcas, nuevoConteo)
                mostrarConteoAsistido = false
            },
            onCancelar = { mostrarConteoAsistido = false }
        )
    } else AquaTrazScreen {
        AquaTrazHeader()

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (f.id == 0L) "Nueva muestra" else {
                    f.numeroMuestra?.let { "Editar muestra #$it" } ?: "Editar muestra"
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            if (f.estado == Estado.OBSERVADO) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Observación del supervisor",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = f.comentarioSupervisor,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Seccion 1: Ubicacion en Centro
            Column(Modifier.fillMaxWidth()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Identificación y ubicación", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        f.numeroMuestra?.let { Text("Muestra #$it", style = MaterialTheme.typography.labelMedium) }
                    }

                    Selector("Centro de Cultivo", f.centro, DatosDemo.centros, e["centro"]) { vm.editar(f.copy(centro = it)) }
                    Selector("Tren", f.tren, DatosDemo.trenes, e["tren"]) { vm.editar(f.copy(tren = it)) }
                    Selector("Línea de Cultivo", f.linea, DatosDemo.lineas, e["linea"]) { vm.editar(f.copy(linea = it)) }
                    Text("Fecha de registro · ${f.fechaHora.fecha()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Seccion 2: Conteo y Medida
            Column(Modifier.fillMaxWidth()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Numbers, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Datos de muestreo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    Campo("Tramo Medido (cm)", f.tramo, e["tramo"], teclado = KeyboardType.Number, icono = Icons.Default.Straighten) { vm.editar(f.copy(tramo = it)) }
                    Campo("Conteo manual", f.conteoManual, e["conteo"], teclado = KeyboardType.Number, icono = Icons.Default.Numbers) { vm.editar(f.copy(conteoManual = it)) }

                    Text(
                        "En el conteo manual, incluye solo individuos que no estén marcados en la foto.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Total calculado", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(
                                f.totalCalculado?.let { "$it individuos" } ?: "Revisa el conteo (máximo 5000)",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text("Asistido: ${f.conteoAsistido} · Marcas: ${vm.marcas.size}", color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { vm.sumarConteo(-1) }, shape = RoundedCornerShape(10.dp)) { Text("-1") }
                        OutlinedButton(onClick = { vm.sumarConteo(1) }, shape = RoundedCornerShape(10.dp)) { Text("+1") }
                        OutlinedButton(onClick = { vm.sumarConteo(5) }, shape = RoundedCornerShape(10.dp)) { Text("+5") }
                        OutlinedButton(onClick = { vm.sumarConteo(10) }, shape = RoundedCornerShape(10.dp)) { Text("+10") }
                    }

                    Campo("Calibre Promedio mm (opcional)", f.calibre, e["calibre"], teclado = KeyboardType.Decimal) { vm.editar(f.copy(calibre = it)) }
                    Campo("Observaciones de Terreno", f.observaciones, e["observaciones"]) { vm.editar(f.copy(observaciones = it)) }
                }
            }

            // Seccion 3: Evidencia Fotografica
            Column(Modifier.fillMaxWidth()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Evidencia fotográfica", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val tienePermiso = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED

                                if (tienePermiso) {
                                    mostrarCameraX = true
                                    denegoPermisoCamara = false
                                } else {
                                    launcherPermisoCamara.launch(Manifest.permission.CAMERA)
                                }
                            },
                            enabled = !vm.copiandoFoto,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (fotoParaConteo == null) "Cámara" else "Volver a capturar")
                        }

                        OutlinedButton(
                            onClick = {
                                galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            enabled = !vm.copiandoFoto,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (fotoParaConteo == null) "Galería" else "Elegir otra foto")
                        }
                    }

                    if (vm.copiandoFoto) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "Cargando fotografía...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    vm.errorFotoCarga?.let { mensajeError ->
                        Text(
                            text = mensajeError,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (denegoPermisoCamara) {
                        Text(
                            text = "Permiso de cámara denegado. Habilítalo en Ajustes o elige una foto de la galería.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (fotoParaConteo != null) {
                        OutlinedButton(
                            onClick = { mostrarConteoAsistido = true },
                            enabled = !vm.copiandoFoto,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Numbers, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Contar individuos en la foto")
                        }
                    }

                    fotoParaConteo?.let { fotoPath ->
                        Box(modifier = Modifier.fillMaxWidth()) {
                            AsyncImage(
                                model = Fotos.cargarModeloFoto(fotoPath),
                                contentDescription = "Foto de la muestra",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                            IconButton(
                                onClick = { vm.eliminarFoto() },
                                enabled = !vm.copiandoFoto,
                                modifier = Modifier.align(Alignment.TopEnd)
                            ) {
                                Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f), shape = RoundedCornerShape(20.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Eliminar Foto", tint = MaterialTheme.colorScheme.error, modifier = Modifier.padding(6.dp))
                                }
                            }
                        }
                    }

                    e["foto"]?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            e["general"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            AquaTrazButton(
                text = when {
                    vm.sesionLocal -> "Guardar para revisión local"
                    !conexion.validada -> "Dejar pendiente de envío"
                    else -> "Enviar a revisión"
                },
                icono = Icons.AutoMirrored.Filled.Send,
                onClick = { vm.guardar(enviar = true) },
                enabled = !vm.cargando && !vm.guardando && !vm.copiandoFoto
            )

            OutlinedButton(
                onClick = { vm.guardar(enviar = false) },
                enabled = !vm.cargando && !vm.guardando && !vm.copiandoFoto,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Guardar borrador", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = {
                    vm.cancelarImportacionFoto()
                    handleVolver()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Cancelar")
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun AddSampleScreenPreview() {
    EP2_ProyectoALDEMARTheme {
        AddSampleScreen()
    }
}
