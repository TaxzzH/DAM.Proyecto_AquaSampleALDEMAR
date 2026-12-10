package com.duoc.proyectoaldemar

import com.duoc.proyectoaldemar.data.EstadoInternet
import com.duoc.proyectoaldemar.data.PerfilesOffline
import com.duoc.proyectoaldemar.data.SyncOwnership
import com.duoc.proyectoaldemar.data.clasificarInternet
import com.duoc.proyectoaldemar.data.worker.SyncWorker
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Muestra
import com.duoc.proyectoaldemar.viewmodel.FiltrosConsulta
import com.duoc.proyectoaldemar.viewmodel.analizarMuestras
import com.duoc.proyectoaldemar.viewmodel.filtrarAmbitoConsulta
import java.net.SocketTimeoutException
import org.junit.Assert.*
import org.junit.Test

class ConectividadOfflineTest {
    @Test
    fun redSinValidarNoHabilitaOperacionesRemotas() {
        assertEquals(EstadoInternet.SIN_RED, clasificarInternet(false, false, false))
        assertEquals(EstadoInternet.SIN_VALIDAR, clasificarInternet(true, true, false))
        assertEquals(EstadoInternet.SIN_VALIDAR, clasificarInternet(true, false, true))
        assertEquals(EstadoInternet.VALIDADO, clasificarInternet(true, true, true))
        assertEquals(EstadoInternet.SIN_RED, clasificarInternet(false, false, false))
    }

    @Test
    fun rolesLocalesPuedenRevisarSoloElEspacioLocalOperativo() {
        val operador = PerfilesOffline.perfiles.first { it.codigo == "LOCAL-OP-01" }
        val supervisor = PerfilesOffline.perfiles.first { it.codigo == "LOCAL-SUP-01" }
        val propia = muestra(operador.codigo)
        val otra = muestra("LOCAL-OP-02")
        val historica = muestra("OP-01")
        val remota = muestra("IF-a").copy(propietarioSupabaseId = "a")
        val todas = listOf(propia, otra, historica, remota)
        assertEquals(listOf(propia), filtrarAmbitoConsulta(todas, operador, true, null))
        assertEquals(listOf(propia, otra), filtrarAmbitoConsulta(todas, supervisor, true, null))
        assertNull(SyncOwnership.idAutenticado(operador.codigo))
        assertFalse(SyncOwnership.perteneceAUsuarioAutenticado(propia.propietarioSupabaseId, "a"))
    }

    @Test
    fun soloErroresTransitoriosAdmitenReintentoAutomatico() {
        assertTrue(SyncWorker.esTransitorio(IllegalStateException("red", SocketTimeoutException())))
        assertFalse(SyncWorker.esTransitorio(IllegalStateException("autorización denegada")))
    }

    @Test
    fun gruposDeTrenYLíneaMantienenLaIdentidadDelCentro() {
        val norte = muestra("LOCAL-OP-01").copy(centro = "Norte")
        val sur = muestra("LOCAL-OP-01").copy(centro = "Sur")
        val resultado = analizarMuestras(listOf(norte, sur), FiltrosConsulta())
        assertEquals(setOf("Norte", "Sur"), resultado.trenes.map { it.centro }.toSet())
        assertEquals(2, resultado.lineas.size)
        assertEquals(1, analizarMuestras(listOf(norte, sur),
            FiltrosConsulta(centro = "Norte", tren = "Tren 1", linea = "Línea 1")).totales.muestras)
    }

    private fun muestra(operador: String) = Muestra(
        fechaHora = 1L, centro = "Centro", tren = "Tren 1", linea = "Línea 1",
        tramoCm = 20, operador = operador, conteo = 27, estado = Estado.PENDIENTE
    )
}
