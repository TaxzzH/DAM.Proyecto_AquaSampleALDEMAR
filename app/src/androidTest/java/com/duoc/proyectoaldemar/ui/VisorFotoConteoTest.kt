package com.duoc.proyectoaldemar.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.duoc.proyectoaldemar.ui.componentes.VisorFotoConteo
import com.duoc.proyectoaldemar.model.MarcaConteo
import com.duoc.proyectoaldemar.ui.theme.EP2_ProyectoALDEMARTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.File

class VisorFotoConteoTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun pellizcarYArrastrarNoColocanMarcas() {
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val foto = File.createTempFile("visor-conteo", ".jpg", cache)
        val bitmap = Bitmap.createBitmap(48, 32, Bitmap.Config.ARGB_8888)
        try {
            foto.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            var marcas = 0
            compose.setContent {
                EP2_ProyectoALDEMARTheme {
                    VisorFotoConteo(
                        fotoPath = foto.absolutePath,
                        marcas = listOf(MarcaConteo(muestraUuid = "prueba", xNorm = 0.5, yNorm = 0.5, orden = 1)),
                        descripcion = "Imagen de prueba",
                        modifier = Modifier.size(240.dp).testTag("visor"),
                        onAgregar = { _, _ -> marcas++ }
                    )
                }
            }
            compose.waitUntil(5_000) {
                compose.onAllNodesWithContentDescription("Imagen de prueba").fetchSemanticsNodes().isNotEmpty()
            }
            val anchoInicial = compose.onNodeWithText("1").fetchSemanticsNode().boundsInRoot.width
            compose.onNodeWithTag("visor").performTouchInput {
                val cerca = Offset(width * 0.12f, 0f)
                val lejos = Offset(width * 0.30f, 0f)
                pinch(center - cerca, center - lejos, center + cerca, center + lejos)
            }
            compose.onNodeWithText("Restablecer zoom").assertExists()
            assertEquals(anchoInicial, compose.onNodeWithText("1").fetchSemanticsNode().boundsInRoot.width, 0.5f)
            compose.onNodeWithTag("visor").performTouchInput {
                swipe(center, center + Offset(width * 0.15f, 0f))
            }
            compose.runOnIdle { assertEquals(0, marcas) }
            compose.onNodeWithTag("visor").performTouchInput { click(center) }
            compose.runOnIdle { assertEquals(1, marcas) }
        } finally {
            bitmap.recycle()
            foto.delete()
        }
    }
}
