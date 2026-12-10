package com.duoc.proyectoaldemar

import com.duoc.proyectoaldemar.model.ConteoAsistidoBorrador
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Formulario
import com.duoc.proyectoaldemar.model.MarcaConteo
import com.duoc.proyectoaldemar.util.Validador
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConteoCombinadoTest {
    private val formulario = Formulario(conteoManual = "20", conteoAsistido = "7")
    private val marcas = (1..7).map { MarcaConteo(muestraUuid = "muestra", xNorm = 0.1 * it, yNorm = 0.5, orden = it) }

    @Test
    fun conteoAsistidoNoSeSumaDosVecesAlTotal() {
        val muestra = formulario.aMuestra(Estado.BORRADOR).getOrThrow()
        assertEquals(20, muestra.conteoManual)
        assertEquals(7, muestra.conteoAsistido)
        assertEquals(20, muestra.conteo)
        assertEquals(20, Formulario.desde(muestra).totalCalculado)
    }

    @Test
    fun conteoAsistidoSeTransfiereAlCampoUnicoDeConteo() {
        val formularioAsistido = formulario.copy(conteoManual = "7", conteoAsistido = "7")
        val muestra = formularioAsistido.aMuestra(Estado.BORRADOR).getOrThrow()
        assertEquals(7, muestra.conteo)
        assertEquals(7, muestra.conteoManual)
        assertEquals(7, muestra.conteoAsistido)
    }

    @Test
    fun reabrirMantieneMarcasYUsaAsistidoComoConteoUnico() {
        val borrador = ConteoAsistidoBorrador(marcas.reversed(), 7)
        val reabierto = ConteoAsistidoBorrador(borrador.marcas, borrador.conteo)
        assertEquals(marcas, reabierto.marcas)
        assertEquals(7, formulario.copy(conteoManual = reabierto.conteo.toString(), conteoAsistido = reabierto.conteo.toString()).totalCalculado)
        val historico = ConteoAsistidoBorrador(marcas, 0)
        assertEquals(0, historico.conteo)
        assertEquals(0, historico.agregar("muestra", 0.8, 0.7).deshacer().conteo)
    }

    @Test
    fun deshacerYBorrarActualizanElConteoAsistidoSinSumarloAlTotal() {
        val editado = ConteoAsistidoBorrador(marcas, 7).deshacer()
        assertEquals(6, editado.conteo)
        assertEquals(6, formulario.copy(conteoManual = editado.conteo.toString(), conteoAsistido = editado.conteo.toString()).totalCalculado)
        assertEquals(0, editado.borrar().conteo)
        assertEquals(0, formulario.copy(conteoManual = editado.borrar().conteo.toString(), conteoAsistido = editado.borrar().conteo.toString()).totalCalculado)
    }

    @Test
    fun descartarBorradorConservaValoresYMarcasConfirmados() {
        val confirmado = ConteoAsistidoBorrador(marcas, 7)
        val descartado = confirmado.borrar()
        assertTrue(descartado.marcas.isEmpty())
        assertEquals(marcas, confirmado.marcas)
        assertEquals(7, confirmado.conteo)
        assertEquals(20, formulario.totalCalculado)
    }

    @Test
    fun rechazaNegativosDesbordamientoYTotalSuperiorACincoMil() {
        val casos = listOf(
            formulario.copy(conteoManual = "-1"),
            formulario.copy(conteoManual = Long.MAX_VALUE.toString()),
            formulario.copy(conteoManual = "5001")
        )
        casos.forEach {
            assertNull(it.totalCalculado)
            assertTrue(it.aMuestra(Estado.BORRADOR).isFailure)
            assertTrue("conteo" in Validador.validar(it, enviar = false))
        }
        assertEquals(4993, formulario.copy(conteoManual = "4993", conteoAsistido = "7").totalCalculado)
    }
}
