package com.duoc.proyectoaldemar

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import com.duoc.proyectoaldemar.ui.componentes.TransformacionVisorFoto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TransformacionVisorFotoTest {
    @Test
    fun toqueSobreLaMismaMarcaRecuperaSuPosicionEnElRecorteTrasZoomYDesplazamiento() {
        listOf(Size(300f, 360f), Size(620f, 220f)).forEach { visor ->
            val original = Offset(visor.width * 0.4f, visor.height * 0.6f)
            val transformacion = TransformacionVisorFoto()
                .transformar(visor.center, 2f, Offset(15f, -10f), visor)
            val visible = (original - visor.center) * transformacion.escala +
                visor.center + transformacion.desplazamiento
            val recuperado = requireNotNull(transformacion.aRecorte(visible, visor))
            assertEquals(0.4f, recuperado.x / visor.width, 0.0001f)
            assertEquals(0.6f, recuperado.y / visor.height, 0.0001f)
        }
    }

    @Test
    fun desplazamientoNoDejaZonasVaciasYSeReiniciaAlVolverAEscalaUno() {
        val visor = Size(300f, 360f)
        val ampliada = TransformacionVisorFoto()
            .transformar(visor.center, 2f, Offset(999f, -999f), visor)
        assertEquals(Offset(150f, -180f), ampliada.desplazamiento)
        assertEquals(TransformacionVisorFoto(), ampliada.transformar(visor.center, 0.5f, Offset.Zero, visor))
        assertNull(ampliada.aRecorte(Offset(-1f, 50f), visor))
    }
}
