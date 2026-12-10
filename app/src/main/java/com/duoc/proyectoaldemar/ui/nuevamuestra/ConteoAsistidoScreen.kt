package com.duoc.proyectoaldemar.ui.nuevamuestra

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.duoc.proyectoaldemar.model.ConteoAsistidoBorrador
import com.duoc.proyectoaldemar.model.MarcaConteo
import com.duoc.proyectoaldemar.model.MAX_CONTEO_MUESTRA
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazButton
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazHeader
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazScreen
import com.duoc.proyectoaldemar.ui.componentes.VisorFotoConteo

@Composable
fun ConteoAsistidoScreen(
    fotoPath: String,
    muestraUuid: String,
    marcasIniciales: List<MarcaConteo>,
    conteoInicial: Int,
    onGuardarConteo: (List<MarcaConteo>, Int) -> Unit,
    onCancelar: () -> Unit
) {
    var borrador by remember(fotoPath, muestraUuid, marcasIniciales, conteoInicial) {
        mutableStateOf(ConteoAsistidoBorrador(marcasIniciales, conteoInicial))
    }
    val marcas = borrador.marcas
    val total = borrador.conteo
    var confirmarBorrado by remember(fotoPath, muestraUuid) { mutableStateOf(false) }
    val permiteGuardar = total in 0..MAX_CONTEO_MUESTRA
    BackHandler(enabled = !confirmarBorrado, onBack = onCancelar)

    if (confirmarBorrado) {
        AlertDialog(
            onDismissRequest = { confirmarBorrado = false },
            title = { Text("¿Borrar todas las marcas?") },
            text = { Text("Se reiniciará el conteo asistido de la foto.") },
            confirmButton = {
                TextButton(onClick = {
                    borrador = borrador.borrar()
                    confirmarBorrado = false
                }) { Text("Borrar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmarBorrado = false }) { Text("Cancelar") }
            }
        )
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
                text = "Toca para marcar. Pellizca la foto para ampliar.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            VisorFotoConteo(
                fotoPath = fotoPath,
                marcas = marcas,
                descripcion = "Fotografía para conteo asistido",
                modifier = Modifier.fillMaxWidth().height(360.dp),
                tamanoMarca = 30.dp,
                onAgregar = { x, y ->
                    if (borrador.marcas.size < MAX_CONTEO_MUESTRA) {
                        borrador = borrador.agregar(muestraUuid, x, y)
                    }
                }
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { borrador = borrador.deshacer() },
                    enabled = marcas.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Deshacer")
                }
                OutlinedButton(
                    onClick = { confirmarBorrado = true },
                    enabled = marcas.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Borrar marcas")
                }
            }

            if (marcasIniciales.size != conteoInicial && marcasIniciales.isNotEmpty()) {
                Text(
                    "Las marcas previas y el asistido guardado difieren. Si editas las marcas, revisa el manual para evitar duplicados.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (!permiteGuardar) {
                Text(
                    "El conteo debe estar entre 0 y 5000.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            AquaTrazButton(
                text = "Confirmar conteo asistido ($total)",
                enabled = permiteGuardar,
                onClick = { onGuardarConteo(marcas, total) }
            )

            OutlinedButton(onClick = onCancelar, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Spacer(modifier = Modifier.size(6.dp))
                Text("Volver sin guardar")
            }
        }
    }
}
