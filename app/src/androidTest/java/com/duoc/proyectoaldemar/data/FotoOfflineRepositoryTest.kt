package com.duoc.proyectoaldemar.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.duoc.proyectoaldemar.data.remote.ApiResult
import com.duoc.proyectoaldemar.data.remote.UploadResult
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.EstadoSincronizacion
import com.duoc.proyectoaldemar.model.MarcaConteo
import com.duoc.proyectoaldemar.model.Muestra
import com.duoc.proyectoaldemar.model.MuestraDto
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FotoOfflineRepositoryTest {

    @Test
    fun combinacion1_localExistenteYUrlRemotaValida_reutilizaUrlSinSubir() = runBlocking {
        val db = nuevaBase()
        val local = foto("combo1")
        val urlExistente = "https://ejemplo.test/storage/foto_combo1.jpg"
        val enviados = mutableListOf<MuestraDto>()
        var subidas = 0
        try {
            db.muestraDao().guardar(
                muestra(1, local.absolutePath, Estado.PENDIENTE, "user-1", fotoUrlRemota = urlExistente)
            )
            val resultado = repositorio(db, enviados, MuestraPhotoUploader { _, _ ->
                subidas++
                UploadResult.Success("https://ejemplo.test/storage/no_debe_usarse.jpg")
            }).sincronizarManual()

            assertEquals(1, resultado.exitosas)
            assertEquals(0, subidas)
            assertEquals(urlExistente, enviados.single().fotoUrl)
            assertEquals(EstadoSincronizacion.SINCRONIZADA, db.muestraDao().obtener(1)?.estadoSincronizacion)
        } finally {
            local.delete()
            db.close()
        }
    }

    @Test
    fun combinacion2_localInexistenteYUrlRemotaValida_reutilizaUrlYSincroniza() = runBlocking {
        val db = nuevaBase()
        val urlExistente = "https://ejemplo.test/storage/foto_combo2.jpg"
        val enviados = mutableListOf<MuestraDto>()
        var subidas = 0
        try {
            db.muestraDao().guardar(
                muestra(2, "/ruta/inexistente/combo2.jpg", Estado.PENDIENTE, "user-1", fotoUrlRemota = urlExistente)
            )
            val resultado = repositorio(db, enviados, MuestraPhotoUploader { _, _ ->
                subidas++
                UploadResult.PermanentError("No debe intentar subir si ya existe URL remota válida")
            }).sincronizarWorker()

            assertEquals(1, resultado.exitosas)
            assertEquals(0, resultado.fallidasPermanentes)
            assertEquals(0, subidas)
            assertEquals(urlExistente, enviados.single().fotoUrl)
            assertEquals(EstadoSincronizacion.SINCRONIZADA, db.muestraDao().obtener(2)?.estadoSincronizacion)
        } finally {
            db.close()
        }
    }

    @Test
    fun combinacion3_subirConservaArchivoLocalYPersisteUrlRemota() = runBlocking {
        val db = nuevaBase()
        val local = foto("subida")
        val url = "https://ejemplo.test/storage/foto.jpg"
        val enviados = mutableListOf<MuestraDto>()
        var subidas = 0
        try {
            val muestra = muestra(1, local.absolutePath, Estado.PENDIENTE, "user-1")
            db.muestraDao().guardar(muestra)
            val resultado = repositorio(db, enviados, MuestraPhotoUploader { path, _ ->
                subidas++
                assertEquals(local.absolutePath, path)
                UploadResult.Success(url)
            }).sincronizarManual()

            val guardada = db.muestraDao().obtener(1)!!
            assertEquals(1, resultado.exitosas)
            assertEquals(1, subidas)
            assertEquals(local.absolutePath, guardada.fotoLocalPath)
            assertEquals(url, guardada.fotoUrlRemota)
            assertTrue(local.exists())
            assertEquals(url, enviados.single().fotoUrl)
        } finally {
            local.delete()
            db.close()
        }
    }

    @Test
    fun combinacion4_localInexistenteYUrlRemotaNula_marcaErrorPermanenteYNoEnvia() = runBlocking {
        val db = nuevaBase()
        val enviados = mutableListOf<MuestraDto>()
        var subidas = 0
        try {
            db.muestraDao().guardar(
                muestra(4, "/ruta/inexistente/combo4.jpg", Estado.PENDIENTE, "user-1", fotoUrlRemota = null)
            )
            val resultado = repositorio(db, enviados, MuestraPhotoUploader { _, _ ->
                subidas++
                UploadResult.PermanentError("No existe")
            }).sincronizarWorker()

            assertEquals(0, resultado.exitosas)
            assertEquals(1, resultado.fallidasPermanentes)
            assertEquals(0, subidas)
            assertTrue(enviados.isEmpty())
            assertEquals(EstadoSincronizacion.ERROR, db.muestraDao().obtener(4)?.estadoSincronizacion)
        } finally {
            db.close()
        }
    }

    @Test
    fun urlRemotaInvalidaNoHttpNoSeReutilizaComoValida() = runBlocking {
        val db = nuevaBase()
        val local = foto("url-invalida")
        val urlValida = "https://ejemplo.test/storage/foto_ok.jpg"
        val enviados = mutableListOf<MuestraDto>()
        var subidas = 0
        try {
            db.muestraDao().guardar(
                muestra(5, local.absolutePath, Estado.PENDIENTE, "user-1", fotoUrlRemota = "ftp://invalido/foto.jpg")
            )
            val resultado = repositorio(db, enviados, MuestraPhotoUploader { _, _ ->
                subidas++
                UploadResult.Success(urlValida)
            }).sincronizarWorker()

            assertEquals(1, resultado.exitosas)
            assertEquals(1, subidas)
            assertEquals(urlValida, enviados.single().fotoUrl)
            assertEquals(urlValida, db.muestraDao().obtener(5)?.fotoUrlRemota)
        } finally {
            local.delete()
            db.close()
        }
    }

    @Test
    fun reintentoDespuesDeSubidaExitosaYFalloDeSender_llamaUploaderUnaSolaVez() = runBlocking {
        val db = nuevaBase()
        val local = foto("reintento")
        val urlSubida = "https://ejemplo.test/storage/reintento.jpg"
        val enviados = mutableListOf<MuestraDto>()
        var subidas = 0
        var intentoSender = 0
        try {
            db.muestraDao().guardar(muestra(6, local.absolutePath, Estado.PENDIENTE, "user-1"))
            val repo = MuestraRepository(
                dao = db.muestraDao(),
                api = object : SyncApi { override suspend fun enviar(muestra: Muestra): Any = Unit },
                marcaDao = db.marcaConteoDao(),
                db = db,
                listarRemotas = { emptyList() },
                deletedSampleIdsProvider = { emptyList() },
                authenticatedUserId = { "user-1" },
                sender = MuestraSyncSender { dto ->
                    intentoSender++
                    if (intentoSender == 1) {
                        ApiResult.TransientError(java.net.SocketTimeoutException("Timeout en envío"))
                    } else {
                        enviados += dto
                        ApiResult.Success
                    }
                },
                photoUploader = MuestraPhotoUploader { _, _ ->
                    subidas++
                    UploadResult.Success(urlSubida)
                }
            )

            val primerIntento = repo.sincronizarWorker()
            assertEquals(0, primerIntento.exitosas)
            assertEquals(1, primerIntento.fallidasTransitorias)
            assertEquals(1, subidas)
            assertEquals(urlSubida, db.muestraDao().obtener(6)?.fotoUrlRemota)
            assertEquals(EstadoSincronizacion.PENDIENTE, db.muestraDao().obtener(6)?.estadoSincronizacion)

            val segundoIntento = repo.sincronizarWorker()
            assertEquals(1, segundoIntento.exitosas)
            assertEquals(0, segundoIntento.fallidasTransitorias)
            assertEquals(1, subidas)
            assertEquals(urlSubida, enviados.single().fotoUrl)
            assertEquals(EstadoSincronizacion.SINCRONIZADA, db.muestraDao().obtener(6)?.estadoSincronizacion)
        } finally {
            local.delete()
            db.close()
        }
    }

    @Test
    fun edicionDeEstadoSinCambioDeFoto_noVuelveASubirFotografia() = runBlocking {
        val db = nuevaBase()
        val local = foto("cambio-estado")
        val urlExistente = "https://ejemplo.test/storage/validada.jpg"
        val enviados = mutableListOf<MuestraDto>()
        var subidas = 0
        try {
            val sincronizada = muestra(
                7, local.absolutePath, Estado.PENDIENTE, "user-1", fotoUrlRemota = urlExistente
            ).copy(estadoSincronizacion = EstadoSincronizacion.SINCRONIZADA, sincronizada = true)
            db.muestraDao().guardar(sincronizada)

            val repo = repositorio(db, enviados, MuestraPhotoUploader { _, _ ->
                subidas++
                UploadResult.Success("https://ejemplo.test/storage/no_debe_subir.jpg")
            })
            repo.guardar(sincronizada.copy(estado = Estado.CORREGIDO))
            val resultado = repo.sincronizarWorker()

            assertEquals(1, resultado.exitosas)
            assertEquals(0, subidas)
            assertEquals("CORREGIDO", enviados.single().estado)
            assertEquals(urlExistente, enviados.single().fotoUrl)
        } finally {
            local.delete()
            db.close()
        }
    }

    @Test
    fun reemplazoDeFotoEnGuardarConMarcas_invalidaUrlRemotaYPermiteNuevaSubida() = runBlocking {
        val db = nuevaBase()
        val local1 = foto("orig")
        val local2 = foto("nueva")
        val url1 = "https://ejemplo.test/storage/orig.jpg"
        val url2 = "https://ejemplo.test/storage/nueva.jpg"
        val enviados = mutableListOf<MuestraDto>()
        val rutasSubidas = mutableListOf<String>()
        try {
            val original = muestra(8, local1.absolutePath, Estado.OBSERVADO, "user-1", fotoUrlRemota = url1)
                .copy(estadoSincronizacion = EstadoSincronizacion.SINCRONIZADA, sincronizada = true)
            db.muestraDao().guardar(original)
            db.marcaConteoDao().reemplazarMarcasPorMuestra(
                original.uuid,
                listOf(MarcaConteo(muestraUuid = original.uuid, xNorm = 0.3, yNorm = 0.4, orden = 1))
            )

            val repo = repositorio(db, enviados, MuestraPhotoUploader { path, _ ->
                rutasSubidas += path
                UploadResult.Success(url2)
            })
            repo.guardarConMarcas(
                original.copy(fotoLocalPath = local2.absolutePath, estado = Estado.CORREGIDO),
                emptyList()
            )
            val trasGuardar = db.muestraDao().obtener(8)!!
            assertNull(trasGuardar.fotoUrlRemota)
            assertTrue(db.marcaConteoDao().obtenerPorMuestra(original.uuid).isEmpty())

            val resultado = repo.sincronizarWorker()
            assertEquals(1, resultado.exitosas)
            assertEquals(listOf(local2.absolutePath), rutasSubidas)
            assertEquals(url2, enviados.single().fotoUrl)
        } finally {
            local1.delete()
            local2.delete()
            db.close()
        }
    }

    @Test
    fun reemplazoYBorradoNoEliminanArchivoAunReferenciado() = runBlocking {
        val db = nuevaBase()
        val compartida = foto("compartida")
        val reemplazo = foto("reemplazo")
        try {
            val original = muestra(1, compartida.absolutePath, Estado.BORRADOR)
            val otraReferencia = muestra(2, compartida.absolutePath, Estado.BORRADOR)
            val referenciaRestante = muestra(3, compartida.absolutePath, Estado.BORRADOR)
            db.muestraDao().guardar(original)
            db.muestraDao().guardar(otraReferencia)
            db.muestraDao().guardar(referenciaRestante)

            repositorio(db, mutableListOf()).guardarConMarcas(
                original.copy(fotoLocalPath = reemplazo.absolutePath), emptyList()
            )
            assertTrue("reemplazo no debe borrar un archivo todavía referenciado", compartida.exists())

            repositorio(db, mutableListOf()).eliminar(otraReferencia)
            assertTrue("borrado no debe borrar un archivo todavía referenciado", compartida.exists())

            repositorio(db, mutableListOf()).guardarConMarcas(
                db.muestraDao().obtener(3)!!.copy(fotoLocalPath = null), emptyList()
            )
            assertFalse("al quitar la última referencia, la limpieza segura puede borrar la foto", compartida.exists())
        } finally {
            compartida.delete()
            reemplazo.delete()
            db.close()
        }
    }

    @Test
    fun guardaYRecuperaConteoCombinadoConSusMarcas() = runBlocking {
        val db = nuevaBase()
        val foto = foto("conteo")
        try {
            val original = muestra(9, foto.absolutePath, Estado.BORRADOR)
                .copy(conteo = 27, conteoManual = 20, conteoAsistido = 7)
            val marcas = (1..7).map {
                MarcaConteo(muestraUuid = original.uuid, xNorm = it / 10.0, yNorm = 0.5, orden = it)
            }
            val repo = repositorio(db, mutableListOf())
            repo.guardarConMarcas(original, marcas)

            val guardada = requireNotNull(repo.obtener(original.id))
            assertEquals(27, guardada.conteo)
            assertEquals(20, guardada.conteoManual)
            assertEquals(7, guardada.conteoAsistido)
            assertEquals(foto.absolutePath, guardada.fotoLocalPath)
            assertEquals(marcas, repo.obtenerMarcas(guardada.uuid).map { it.copy(id = 0) })
        } finally {
            foto.delete()
            db.close()
        }
    }

    private fun nuevaBase() = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java
    ).allowMainThreadQueries().build()

    private fun foto(prefix: String) = File.createTempFile("$prefix-", ".jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }

    private fun muestra(
        id: Long,
        path: String,
        estado: Estado,
        owner: String? = null,
        fotoUrlRemota: String? = null
    ) = Muestra(
        id = id,
        uuid = "offline-$id",
        fechaHora = 1700000000000L,
        centro = "Centro",
        tren = "Tren 1",
        linea = "Línea 1",
        tramoCm = 20,
        operador = "OP-01",
        conteo = 5,
        fotoLocalPath = path,
        fotoUrlRemota = fotoUrlRemota,
        estado = estado,
        propietarioSupabaseId = owner
    )

    private fun repositorio(
        db: AppDatabase,
        enviados: MutableList<MuestraDto>,
        uploader: MuestraPhotoUploader = MuestraPhotoUploader { _, _ -> error("No se esperaba subida") }
    ) = MuestraRepository(
        dao = db.muestraDao(),
        api = object : SyncApi { override suspend fun enviar(muestra: Muestra): Any = Unit },
        marcaDao = db.marcaConteoDao(),
        db = db,
        listarRemotas = { emptyList() },
        deletedSampleIdsProvider = { emptyList() },
        authenticatedUserId = { "user-1" },
        sender = MuestraSyncSender { dto -> enviados += dto; ApiResult.Success },
        photoUploader = uploader
    )
}
