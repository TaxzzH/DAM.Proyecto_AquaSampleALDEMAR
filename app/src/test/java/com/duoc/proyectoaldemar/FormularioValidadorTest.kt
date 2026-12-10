package com.duoc.proyectoaldemar

import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.EstadoSincronizacion
import com.duoc.proyectoaldemar.model.Formulario
import com.duoc.proyectoaldemar.model.Muestra
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.Usuario
import com.duoc.proyectoaldemar.model.aDto
import com.duoc.proyectoaldemar.util.Reglas
import com.duoc.proyectoaldemar.util.Fotos
import com.duoc.proyectoaldemar.util.Validador
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import java.io.File
import org.junit.Test

class FormularioValidadorTest {

    @Test
    fun identidadYPropietarioSeConservanAlCrearEditarEInspeccionarRegistroAntiguo() {
        val muestraNueva = Formulario(
            operador = "IF-temporal",
            propietarioSupabaseId = "auth-123"
        ).aMuestra(Estado.BORRADOR).getOrThrow()
        assertEquals("IF-temporal", muestraNueva.operador)
        assertEquals("auth-123", muestraNueva.propietarioSupabaseId)

        val formularioEditado = Formulario.desde(muestraNueva).copy(observaciones = "edición local")
        val muestraEditada = formularioEditado.aMuestra(Estado.BORRADOR).getOrThrow()
        assertEquals("IF-temporal", muestraEditada.operador)
        assertEquals("auth-123", muestraEditada.propietarioSupabaseId)

        val muestraAntigua = muestraEditada.copy(propietarioSupabaseId = null)
        val formularioAntiguo = Formulario.desde(muestraAntigua)
        assertNull(formularioAntiguo.propietarioSupabaseId)
        assertEquals("IF-temporal", formularioAntiguo.aMuestra(Estado.BORRADOR).getOrThrow().operador)
        assertFalse(Reglas.puedeEditar(Usuario("IF-temporal", "Trabajador", "", Rol.OPERADOR), muestraAntigua))
        assertFalse(Reglas.esVisible(Usuario("IF-temporal", "Trabajador", "", Rol.OPERADOR), muestraAntigua))
    }

    @Test
    fun numeroMuestraSeConservaAlEditarYNoSeAsignaAntesDeSincronizar() {
        val local = Formulario(conteoManual = "10").aMuestra(Estado.BORRADOR).getOrThrow()
        assertNull(local.numeroMuestra)

        val sincronizada = local.copy(numeroMuestra = "M-20261210-063255-123-000001")
        val editada = Formulario.desde(sincronizada)
            .copy(observaciones = "Corrección")
            .aMuestra(Estado.OBSERVADO)
            .getOrThrow()

        assertEquals("M-20261210-063255-123-000001", editada.numeroMuestra)
    }

    @Test
    fun fase1_formularioDesdeMuestra_sinDuplicacionEnAsistido() {
        val muestraAsistida = Muestra(
            fechaHora = System.currentTimeMillis(),
            centro = "Centro Bahía",
            tren = "Tren 1",
            linea = "Línea 1",
            tramoCm = 20,
            operador = "OP-01",
            conteo = 8,
            conteoManual = 0,
            conteoAsistido = 8
        )

        val formulario = Formulario.desde(muestraAsistida)

        assertEquals("8", formulario.conteoManual)
        assertEquals("8", formulario.conteoAsistido)
        assertEquals("8", formulario.conteo)

        val recompuesta = formulario.aMuestra(Estado.PENDIENTE).getOrThrow()
        assertEquals(8, recompuesta.conteoManual)
        assertEquals(8, recompuesta.conteoAsistido)
        assertEquals(8, recompuesta.conteo)
    }

    @Test
    fun fase1_formularioDesdeMuestra_muestraHistoricaSoloManual() {
        val muestraHistorica = Muestra(
            fechaHora = System.currentTimeMillis(),
            centro = "Centro Bahía",
            tren = "Tren 1",
            linea = "Línea 1",
            tramoCm = 20,
            operador = "OP-01",
            conteo = 25,
            conteoManual = 0,
            conteoAsistido = 0
        )

        val formulario = Formulario.desde(muestraHistorica)

        assertEquals("25", formulario.conteoManual)
        assertEquals("0", formulario.conteoAsistido)
        assertEquals("25", formulario.conteo)
    }

    @Test
    fun validarConteoUnico_limitesYNoSumaMetadatoAsistido() {
        val fValido = Formulario(
            centro = "Centro 1",
            tren = "Tren 1",
            linea = "Línea 1",
            tramo = "20",
            conteoManual = "100",
            conteoAsistido = "200",
            fotoPath = "https://kgkzid4k.us-east.insforge.app/storage/v1/object/public/muestras/foto_123.jpg"
        )
        val errValido = Validador.validar(fValido, enviar = true)
        assertTrue(errValido.isEmpty())

        val fExcesoManual = fValido.copy(conteoManual = "5001")
        val errExcesoManual = Validador.validar(fExcesoManual, enviar = false)
        assertTrue(errExcesoManual.containsKey("conteo"))

        val fConteoValidoConMetadatoAsistido = fValido.copy(conteoManual = "3000", conteoAsistido = "3000")
        val errConteoValido = Validador.validar(fConteoValidoConMetadatoAsistido, enviar = false)
        assertFalse(errConteoValido.containsKey("conteo"))

        val fTextoInvalido = fValido.copy(conteoManual = "abc")
        val errTextoInvalido = Validador.validar(fTextoInvalido, enviar = false)
        assertTrue(errTextoInvalido.containsKey("conteo"))
    }

    @Test
    fun aMuestra_valoresExtremosYNoNumericos_retornanFalla() {
        val fMax = Formulario(conteoManual = Long.MAX_VALUE.toString())
        assertTrue(fMax.aMuestra(Estado.PENDIENTE).isFailure)

        val fMin = Formulario(conteoManual = Long.MIN_VALUE.toString())
        assertTrue(fMin.aMuestra(Estado.PENDIENTE).isFailure)

        val fTexto = Formulario(conteoManual = "no-numero")
        assertTrue(fTexto.aMuestra(Estado.PENDIENTE).isFailure)

        val fNegativo = Formulario(conteoManual = "-10")
        assertTrue(fNegativo.aMuestra(Estado.PENDIENTE).isFailure)

        val fMayor5000 = Formulario(conteoManual = "5001")
        assertTrue(fMayor5000.aMuestra(Estado.PENDIENTE).isFailure)
    }

    @Test
    fun fotos_clasificacionRutasLocalesYRemotas_noCreaFileEnUrls() {
        val urlRemota = "https://kgkzid4k.us-east.insforge.app/storage/v1/object/public/muestras/foto_123.jpg"
        val modeloUrl = Fotos.cargarModeloFoto(urlRemota)

        assertTrue(modeloUrl is String)
        assertFalse(modeloUrl is File)
        assertEquals(urlRemota, modeloUrl)

        val rutaLocal = "/data/user/0/com.duoc.proyectoaldemar/cache/foto.jpg"
        val modeloLocal = Fotos.cargarModeloFoto(rutaLocal)

        assertTrue(modeloLocal is File)
        assertEquals(modeloLocal, File(rutaLocal))
    }

    @Test
    fun resolucionFoto_priorizaLocalExistenteYUsaUrlComoFallback() {
        val remoto = "https://ejemplo.test/foto.jpg"
        val local = File.createTempFile("foto-offline", ".jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        try {
            assertEquals(local.absolutePath, Fotos.resolverFuenteFoto(local.absolutePath, remoto))
            assertEquals(remoto, Fotos.resolverFuenteFoto("${local.absolutePath}.faltante", remoto))
            assertEquals(remoto, Fotos.resolverFuenteFoto(null, remoto))
        } finally {
            local.delete()
        }
    }

    @Test
    fun validador_fotografiaNullVaciaInexistenteOValida() {
        val baseForm = Formulario(
            centro = "Centro 1",
            tren = "Tren 1",
            linea = "Línea 1",
            tramo = "20",
            conteoManual = "10",
            conteoAsistido = "0"
        )

        val errNull = Validador.validar(baseForm.copy(fotoPath = null), enviar = true)
        assertTrue(errNull.containsKey("foto"))

        val errVacia = Validador.validar(baseForm.copy(fotoPath = "   "), enviar = true)
        assertTrue(errVacia.containsKey("foto"))

        val errInexistente = Validador.validar(baseForm.copy(fotoPath = "/ruta/local/inexistente.jpg"), enviar = true)
        assertTrue(errInexistente.containsKey("foto"))

        val errUrlRemota = Validador.validar(baseForm.copy(fotoPath = "https://valid-url.com/foto.jpg"), enviar = true)
        assertFalse(errUrlRemota.containsKey("foto"))
    }

    @Test
    fun conteos_limitesBotonesIncrementoYDecremento() {
        var manual = 4995L
        val deltaSuma = 10
        val sumRes = manual + deltaSuma
        if (sumRes in 0L..5000L) manual = sumRes else {
            // Limite respetado
        }
        assertEquals(4995L, manual) // 4995 + 10 = 5005 fuera de rango, no se aplica

        var manualValido = 4990L
        val sumValida = manualValido + 10
        if (sumValida in 0L..5000L) manualValido = sumValida
        assertEquals(5000L, manualValido)

        var manualResta = 2L
        val restaRes = manualResta - 5
        if (restaRes in 0L..5000L) manualResta = restaRes
        assertEquals(2L, manualResta) // 2 - 5 = -3 fuera de rango, no se aplica

        var manualRestaValida = 5L
        val restaValida = manualRestaValida - 5
        if (restaValida in 0L..5000L) manualRestaValida = restaValida
        assertEquals(0L, manualRestaValida)
    }

    @Test
    fun fase2_aDto_nuncaEnviaRutaLocalComoFotoUrl() {
        val muestraLocal = Muestra(
            fechaHora = System.currentTimeMillis(),
            centro = "Centro Bahía",
            tren = "Tren 1",
            linea = "Línea 1",
            tramoCm = 20,
            operador = "OP-01",
            conteo = 10,
            fotoPath = "/data/user/0/com.duoc.proyectoaldemar/cache/foto_123.jpg"
        )

        val dtoSinUrlRemota = muestraLocal.aDto(fotoUrlRemota = null)
        assertNull(dtoSinUrlRemota.fotoUrl)

        val urlRemotaValida = "https://kgkzid4k.us-east.insforge.app/storage/v1/object/public/muestras/foto_123.jpg"
        val dtoConUrlRemota = muestraLocal.aDto(fotoUrlRemota = urlRemotaValida)
        assertEquals(urlRemotaValida, dtoConUrlRemota.fotoUrl)
    }

    @Test
    fun fase4_resincronizacionYEstados_reseteaEstadoSincronizacionAlEditar() {
        val muestraSincronizada = Muestra(
            id = 1,
            fechaHora = System.currentTimeMillis(),
            centro = "Centro Bahía",
            tren = "Tren 1",
            linea = "Línea 1",
            tramoCm = 20,
            operador = "OP-01",
            conteo = 10,
            estado = Estado.OBSERVADO,
            estadoSincronizacion = EstadoSincronizacion.SINCRONIZADA,
            sincronizada = true
        )

        val formularioEditado = Formulario.desde(muestraSincronizada).copy(observaciones = "Corregido por operador")
        val muestraParaGuardar = formularioEditado.aMuestra(Estado.CORREGIDO).getOrThrow()

        assertEquals(Estado.CORREGIDO, muestraParaGuardar.estado)
        assertEquals(EstadoSincronizacion.PENDIENTE, muestraParaGuardar.estadoSincronizacion)
        assertFalse(muestraParaGuardar.sincronizada)
    }

    @Test
    fun aDto_usaFallbackDeFotoUrlRemotaEnEntidadYFiltraRutasLocales() {
        val urlRemotaEntidad = "https://kgkzid4k.us-east.insforge.app/storage/v1/object/public/muestras/foto_entidad.jpg"
        val muestraConRemota = Muestra(
            fechaHora = System.currentTimeMillis(),
            centro = "Centro Bahía",
            tren = "Tren 1",
            linea = "Línea 1",
            tramoCm = 20,
            operador = "OP-01",
            conteo = 10,
            fotoPath = null,
            fotoLocalPath = "/data/user/0/com.duoc.proyectoaldemar/files/fotos/local.jpg",
            fotoUrlRemota = urlRemotaEntidad
        )

        val dtoFallback = muestraConRemota.aDto()
        assertEquals(urlRemotaEntidad, dtoFallback.fotoUrl)

        val muestraConRutaLocalEnRemota = muestraConRemota.copy(
            fotoUrlRemota = "/storage/emulated/0/DCIM/no_remota.jpg"
        )
        assertNull(muestraConRutaLocalEnRemota.aDto().fotoUrl)
    }
}
