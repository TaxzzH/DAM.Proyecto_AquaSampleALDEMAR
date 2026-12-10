package com.duoc.proyectoaldemar

import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Muestra
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.Usuario
import com.duoc.proyectoaldemar.viewmodel.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class AnalisisMuestrasTest {
    private val hoy = LocalDate.of(2026, 12, 10)

    @Test
    fun filtraAntesDeSumarYConservaPromedioDeDensidades() {
        val datos = listOf(
            muestra(1, "Norte", 10, 20, Estado.PENDIENTE),
            muestra(2, "Norte", 20, 100, Estado.VALIDADO),
            muestra(3, "Sur", 300, 50, Estado.OBSERVADO)
        )
        val salida = analizarMuestras(datos, FiltrosConsulta(centro = "Norte"), hoy, ZoneOffset.UTC)
        assertEquals(2, salida.totales.muestras)
        assertEquals(30L, salida.totales.individuos)
        assertEquals(35.0, salida.totales.densidad, 0.001)
        assertEquals(listOf("Norte", "Sur"), salida.opcionesCentro)
        assertEquals(mapOf(Estado.PENDIENTE to 1, Estado.VALIDADO to 1), salida.estados)
        assertEquals(3, analizarMuestras(datos, FiltrosConsulta(), hoy, ZoneOffset.UTC).totales.muestras)
    }

    @Test
    fun seleccionDePeriodoOGrupoDevuelveSusRegistros() {
        val datos = listOf(muestra(4, "Norte", 10, 20), muestra(20, "Sur", 20, 20))
        val base = analizarMuestras(datos, FiltrosConsulta(), hoy, ZoneOffset.UTC)
        assertEquals(2, base.tiempo.size)
        assertEquals(2, base.centros.size)
        val dia = base.tiempo.first().fechas!!
        val filtrado = analizarMuestras(datos, FiltrosConsulta(periodo = Periodo.PERSONALIZADO, fechas = dia), hoy, ZoneOffset.UTC)
        assertEquals(1, filtrado.registros.size)
        assertEquals(datos.last(), filtrado.registros.single())
        assertEquals(2, base.densidades.sumOf { it.totales.muestras })
    }

    @Test
    fun vacioTramoCeroYUnaMuestraNoProducenValoresInvalidos() {
        val vacio = analizarMuestras(emptyList(), FiltrosConsulta(), hoy, ZoneOffset.UTC)
        assertEquals(0.0, vacio.totales.densidad, 0.0)
        assertTrue(vacio.tiempo.isEmpty())
        val unica = analizarMuestras(listOf(muestra(1, "", 10, 0)), FiltrosConsulta(), hoy, ZoneOffset.UTC)
        assertEquals(0.0, unica.totales.densidad, 0.0)
        assertTrue(unica.densidades.isEmpty())
    }

    @Test
    fun agregaGrandesCantidadesSinDesbordarElTotal() {
        val datos = (1..10_000).map { muestra(it.toLong(), "Norte", Int.MAX_VALUE, 20) }
        val salida = analizarMuestras(datos, FiltrosConsulta(), hoy, ZoneOffset.UTC)
        assertEquals(10_000, salida.totales.muestras)
        assertEquals(Int.MAX_VALUE.toLong() * 10_000, salida.totales.individuos)
    }

    @Test
    fun operadorAutenticadoVePropiasYLocalesLegadasConSuCodigo() {
        val local = muestra(1, "Norte", 10, 20, operador = "IF-a")
        val propia = local.copy(id = 2, propietarioSupabaseId = "a")
        val ajena = local.copy(id = 3, propietarioSupabaseId = "b")
        val cuenta = Usuario("IF-a", "Ana", "", Rol.OPERADOR)
        val localAjena = local.copy(id = 4, operador = "IF-b")
        assertEquals(listOf(local, propia), filtrarAmbitoConsulta(listOf(local, propia, ajena, localAjena), cuenta, false, "a"))
        assertTrue(filtrarAmbitoConsulta(listOf(propia, ajena), cuenta, false, "b").isEmpty())
        assertTrue(filtrarAmbitoConsulta(listOf(propia), null, false, "a").isEmpty())
    }

    @Test
    fun cuentasDemoNoMezclanPropiedadRemotaNiOtrosOperadores() {
        val propia = muestra(1, "Norte", 10, 20, operador = "OP-01")
        val ajena = propia.copy(id = 2, operador = "OP-02")
        val remota = propia.copy(id = 3, propietarioSupabaseId = "id")
        val demo = Usuario("OP-01", "Demo", "", Rol.OPERADOR)
        assertEquals(listOf(propia), filtrarAmbitoConsulta(listOf(propia, ajena, remota), demo, true, null))
        assertTrue(filtrarAmbitoConsulta(listOf(propia), demo.copy(rol = Rol.EN_ESPERA), true, null).isEmpty())
    }

    @Test
    fun analistaYAdministradorAplicanRestriccionesYNoInfierenAccesoAjeno() {
        val propia = muestra(1, "Norte", 10, 20, Estado.VALIDADO).copy(propietarioSupabaseId = "a")
        val pendiente = propia.copy(id = 2, estado = Estado.PENDIENTE)
        val ajena = propia.copy(id = 3, propietarioSupabaseId = "b")
        val datos = listOf(propia, pendiente, ajena)
        val analista = Usuario("IF-a", "Analista", "", Rol.ANALISTA)
        assertEquals(listOf(propia), filtrarAmbitoConsulta(datos, analista, false, "a"))
        assertEquals(listOf(propia, pendiente), filtrarAmbitoConsulta(datos, analista.copy(rol = Rol.ADMINISTRADOR_ACADEMICO), false, "a"))
    }

    private fun muestra(id: Long, centro: String, conteo: Int, tramo: Int, estado: Estado = Estado.PENDIENTE, operador: String = "IF-a") =
        Muestra(id = id, fechaHora = hoy.minusDays(id % 7).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            centro = centro, tren = "Tren 1", linea = "Línea 1", tramoCm = tramo, operador = operador, conteo = conteo, estado = estado)
}
