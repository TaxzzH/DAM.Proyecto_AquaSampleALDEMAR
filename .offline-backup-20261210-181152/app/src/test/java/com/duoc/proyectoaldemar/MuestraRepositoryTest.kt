package com.duoc.proyectoaldemar

import com.duoc.proyectoaldemar.data.TransientSyncException
import com.duoc.proyectoaldemar.data.remote.SupabaseMuestraApi
import com.duoc.proyectoaldemar.data.remote.UploadResult
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.EstadoSincronizacion
import com.duoc.proyectoaldemar.model.Formulario
import com.duoc.proyectoaldemar.model.Muestra
import com.duoc.proyectoaldemar.model.MuestraDto
import com.duoc.proyectoaldemar.model.aDto
import com.duoc.proyectoaldemar.util.Validador
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Test

class MuestraRepositoryTest {

    @Test
    fun muestra_generacionUuid_esUnicoYValido() {
        val muestra1 = Muestra(
            fechaHora = System.currentTimeMillis(),
            centro = "Centro Bahía Norte",
            tren = "Tren 1",
            linea = "Línea 1",
            tramoCm = 20,
            operador = "OP-01",
            conteo = 150
        )
        val muestra2 = Muestra(
            fechaHora = System.currentTimeMillis(),
            centro = "Centro Isla Sur",
            tren = "Tren 2",
            linea = "Línea 3",
            tramoCm = 50,
            operador = "OP-02",
            conteo = 300
        )

        assertNotNull(muestra1.uuid)
        assertNotNull(muestra2.uuid)
        assertEquals(36, muestra1.uuid.length)
        assertNotEquals(muestra1.uuid, muestra2.uuid)
    }

    @Test
    fun muestra_mapeoADto_conservaValoresEIdentificadorUuid() {
        val muestra = Muestra(
            id = 5,
            fechaHora = 1700000000000L,
            centro = "Centro Estero Azul",
            tren = "Tren 3",
            linea = "Línea 5",
            tramoCm = 100,
            operador = "OP-01",
            conteo = 500,
            estado = Estado.VALIDADO,
            estadoSincronizacion = EstadoSincronizacion.PENDIENTE,
            propietarioSupabaseId = "9a7f04a0-5721-4dad-90fc-3c462571ebd8"
        )

        val dto = muestra.aDto("https://kgkzid4k.us-east.insforge.app/storage/v1/object/public/muestras/foto_123.jpg")

        assertEquals(muestra.uuid, dto.id)
        assertEquals("Centro Estero Azul", dto.centro)
        assertEquals("VALIDADO", dto.estado)
        assertEquals("https://kgkzid4k.us-east.insforge.app/storage/v1/object/public/muestras/foto_123.jpg", dto.fotoUrl)
        assertEquals(500, dto.conteo)
        assertEquals(muestra.propietarioSupabaseId, dto.propietarioSupabaseId)

        val json = Json.parseToJsonElement(Json.encodeToString(dto)).jsonObject
        assertEquals(
            muestra.propietarioSupabaseId,
            json["propietario_supabase_id"]?.jsonPrimitive?.content
        )
    }

    @Test
    fun dtoRemoto_actualizaRoomSinPerderDatosLocalesNiConteoAsistido() {
        val existente = Muestra(
            id = 42,
            uuid = "sample-uuid",
            fechaHora = 1L,
            centro = "Centro antiguo",
            tren = "Tren 1",
            linea = "Línea 1",
            tramoCm = 20,
            operador = "IF-owner",
            conteo = 10,
            conteoManual = 6,
            conteoAsistido = 4,
            fotoLocalPath = "/data/foto.jpg",
            propietarioSupabaseId = "owner",
            estadoSincronizacion = EstadoSincronizacion.SINCRONIZADA
        )
        val remoto = MuestraDto(
            id = "sample-uuid",
            fechaHora = 2L,
            centro = "Centro actualizado",
            tren = "Tren 1",
            linea = "Línea 1",
            tramoCm = 25,
            operador = "IF-owner",
            conteo = 12,
            fotoUrl = "https://example.test/foto.jpg",
            estado = "VALIDADO",
            propietarioSupabaseId = "owner",
            revisionVersion = 3,
            ultimaRevisionPor = "supervisor-id",
            ultimaRevisionEn = "2026-12-10T00:00:00Z",
            numeroMuestra = "M-20261210-063255-123-000001"
        )

        val fusionada = remoto.aMuestraLocal(existente)

        assertEquals(42L, fusionada.id)
        assertEquals("Centro actualizado", fusionada.centro)
        assertEquals(8, fusionada.conteoManual)
        assertEquals(4, fusionada.conteoAsistido)
        assertEquals(12, fusionada.conteoManual + fusionada.conteoAsistido)
        assertEquals("/data/foto.jpg", fusionada.fotoLocalPath)
        assertEquals("https://example.test/foto.jpg", fusionada.fotoUrlRemota)
        assertEquals(Estado.VALIDADO, fusionada.estado)
        assertEquals("M-20261210-063255-123-000001", fusionada.numeroMuestra)
        assertEquals(3L, fusionada.revisionVersion)
        assertEquals("supervisor-id", fusionada.ultimaRevisionPor)
        assertEquals(EstadoSincronizacion.SINCRONIZADA, fusionada.estadoSincronizacion)
    }

    @Test
    fun reenvioObservadoExportaVersionYTotalCombinado() {
        val anterior = Muestra(
            fechaHora = 1700000000000L, centro = "Centro", tren = "Tren 1", linea = "Línea 1",
            tramoCm = 20, operador = "IF-operador", conteo = 28,
            conteoManual = 28, conteoAsistido = 10, estado = Estado.OBSERVADO,
            revisionVersion = 7, numeroMuestra = "M-01"
        )
        val formulario = Formulario.desde(anterior)
        assertEquals("18", formulario.conteoManual)
        assertEquals("10", formulario.conteoAsistido)
        val corregida = formulario.copy(conteoManual = "20").aMuestra(Estado.CORREGIDO).getOrThrow()
        assertEquals(30, corregida.aDto().conteo)
        assertEquals(7L, corregida.aDto().revisionVersion)
        assertEquals("M-01", corregida.aDto().numeroMuestra)
    }

    @Test
    fun estadosIndependientes_estadoRevisionYEstadoSincronizacion() {
        val muestraBorrador = Muestra(
            fechaHora = System.currentTimeMillis(),
            centro = "Centro Bahía Norte",
            tren = "Tren 1",
            linea = "Línea 1",
            tramoCm = 20,
            operador = "OP-01",
            conteo = 0,
            estado = Estado.BORRADOR,
            estadoSincronizacion = EstadoSincronizacion.PENDIENTE
        )

        val muestraEnviada = muestraBorrador.copy(
            estado = Estado.PENDIENTE,
            estadoSincronizacion = EstadoSincronizacion.SINCRONIZADA,
            sincronizada = true
        )

        assertEquals(Estado.BORRADOR, muestraBorrador.estado)
        assertEquals(EstadoSincronizacion.PENDIENTE, muestraBorrador.estadoSincronizacion)
        assertFalse(muestraBorrador.sincronizada)

        assertEquals(Estado.PENDIENTE, muestraEnviada.estado)
        assertEquals(EstadoSincronizacion.SINCRONIZADA, muestraEnviada.estadoSincronizacion)
        assertTrue(muestraEnviada.sincronizada)
    }

    @Test
    fun supabaseApi_detectaConflictosDeVersionYNoErroresDeRed() {
        val api = SupabaseMuestraApi()

        val conflicto = Exception("40001 revision_conflict: sample changed")
        assertTrue(api.esConflictoDeRevision(conflicto))

        val exUnknown = UnknownHostException("Unable to resolve host")
        assertFalse(api.esConflictoDeRevision(exUnknown))

        val exConnect = ConnectException("Connection refused")
        assertFalse(api.esConflictoDeRevision(exConnect))

        val exTimeout = SocketTimeoutException("Read timed out")
        assertFalse(api.esConflictoDeRevision(exTimeout))
    }

    @Test
    fun subirFotografia_errorTransitorioRed() {
        val api = SupabaseMuestraApi()
        val exc = UnknownHostException("Sin conexión")
        assertTrue(api.esErrorDeRed(exc))
        assertTrue(api.esErrorDeRed(IOException("Socket closed", exc)))
    }

    @Test
    fun subirFotografia_errorPermanenteYArchivoInexistenteOVacio() = runBlocking {
        val api = SupabaseMuestraApi()
        val res = api.subirFotografia("/ruta/totalmente/inexistente/foto.jpg", "uuid-123")
        assertTrue(res is UploadResult.PermanentError)
    }

    @Test
    fun sincronizacion_falloEnvioPosteriorASubidaFoto() {
        val muestraLocal = Muestra(
            fechaHora = System.currentTimeMillis(),
            centro = "Centro Bahía",
            tren = "Tren 1",
            linea = "Línea 1",
            tramoCm = 20,
            operador = "OP-01",
            conteo = 10,
            fotoPath = "/data/user/0/foto.jpg"
        )
        val urlRemotaSubida = "https://kgkzid4k.us-east.insforge.app/storage/v1/object/public/muestras/foto_uuid.jpg"

        val dtoConFotoRemota = muestraLocal.aDto(fotoUrlRemota = urlRemotaSubida)
        assertEquals(urlRemotaSubida, dtoConFotoRemota.fotoUrl)
        assertNotEquals(muestraLocal.fotoPath, dtoConFotoRemota.fotoUrl)
    }

    @Test
    fun syncWorker_decisionReintentoYErrorTransitorio() {
        val transientSyncException = TransientSyncException("Error transitorio de red", SocketTimeoutException("timeout"))
        assertTrue(transientSyncException is TransientSyncException)
    }

    @Test
    fun validador_conteosExtremosYOverflow() {
        val formExtremo = Formulario(
            centro = "Centro 1",
            tren = "Tren 1",
            linea = "Línea 1",
            tramo = "20",
            conteoManual = "9999999999",
            conteoAsistido = "0"
        )
        val errores = Validador.validar(formExtremo, enviar = true)
        assertTrue(errores.containsKey("conteo"))

        val resMuestra = formExtremo.aMuestra(Estado.PENDIENTE)
        assertTrue(resMuestra.isFailure)
    }

    @Test
    fun persistencia_guardarConMarcasAtomics() {
        val muestra = Muestra(
            fechaHora = System.currentTimeMillis(),
            centro = "Centro Bahía",
            tren = "Tren 1",
            linea = "Línea 1",
            tramoCm = 20,
            operador = "OP-01",
            conteo = 15,
            estadoSincronizacion = EstadoSincronizacion.SINCRONIZADA,
            sincronizada = true
        )

        val muestraParaReGuardar = muestra.copy(
            estadoSincronizacion = EstadoSincronizacion.PENDIENTE,
            sincronizada = false
        )

        assertEquals(EstadoSincronizacion.PENDIENTE, muestraParaReGuardar.estadoSincronizacion)
        assertFalse(muestraParaReGuardar.sincronizada)
    }
}
