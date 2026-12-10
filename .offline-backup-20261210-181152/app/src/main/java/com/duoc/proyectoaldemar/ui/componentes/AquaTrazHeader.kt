package com.duoc.proyectoaldemar.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun AquaTrazHeader(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(color = colors.primaryContainer, shape = RoundedCornerShape(8.dp)) {
            Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.WaterDrop, contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(19.dp))
            }
        }
        Text("AquaTraz", style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
        Spacer(Modifier.weight(1f))
        Text("ALDEMAR SpA", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
    }
    HorizontalDivider(color = colors.outlineVariant)
}
