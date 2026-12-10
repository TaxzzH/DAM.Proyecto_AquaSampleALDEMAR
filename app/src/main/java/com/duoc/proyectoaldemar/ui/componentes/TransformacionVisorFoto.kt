package com.duoc.proyectoaldemar.ui.componentes

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center

/** Transformación del recorte existente. Las coordenadas persistidas siguen siendo del visor base. */
internal data class TransformacionVisorFoto(
    val escala: Float = 1f,
    val desplazamiento: Offset = Offset.Zero
) {
    fun transformar(centroGesto: Offset, zoom: Float, pan: Offset, visor: Size): TransformacionVisorFoto {
        val escalaNueva = (escala * zoom).coerceIn(1f, 5f)
        if (escalaNueva == 1f) return TransformacionVisorFoto()
        val ancla = centroGesto - visor.center
        val nuevo = ancla - (ancla - desplazamiento) * (escalaNueva / escala) + pan
        val limiteX = visor.width * (escalaNueva - 1f) / 2f
        val limiteY = visor.height * (escalaNueva - 1f) / 2f
        return TransformacionVisorFoto(
            escalaNueva,
            Offset(nuevo.x.coerceIn(-limiteX, limiteX), nuevo.y.coerceIn(-limiteY, limiteY))
        )
    }

    fun aPantalla(punto: Offset, visor: Size): Offset =
        (punto - visor.center) * escala + visor.center + desplazamiento

    fun aRecorte(punto: Offset, visor: Size): Offset? {
        if (visor.width <= 0f || visor.height <= 0f || punto.x !in 0f..visor.width || punto.y !in 0f..visor.height) return null
        val original = (punto - visor.center - desplazamiento) / escala + visor.center
        return original.takeIf { it.x in 0f..visor.width && it.y in 0f..visor.height }
    }
}
