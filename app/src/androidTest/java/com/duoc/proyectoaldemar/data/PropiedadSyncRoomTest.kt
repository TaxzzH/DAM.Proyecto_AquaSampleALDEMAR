package com.duoc.proyectoaldemar.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.duoc.proyectoaldemar.demo.DemoUsuarios
import com.duoc.proyectoaldemar.data.remote.ApiResult
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.EstadoSincronizacion
import com.duoc.proyectoaldemar.model.MarcaConteo
import com.duoc.proyectoaldemar.model.Muestra
import com.duoc.proyectoaldemar.model.Sesion
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class PropiedadSyncRoomTest {

    @Test
    fun roomActualizaBaseV4ConCadenaRegistradaYConservaDatosRestriccionesEIndices() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-${UUID.randomUUID()}.db"
        val legacy = Room.databaseBuilder(context, RoomSchemaV4::class.java, name)
            .allowMainThreadQueries()
            .build()
        try {
            legacy.muestraDao().insertar(muestraV4())
            legacy.marcaDao().insertar(MarcaConteoV4(71, "muestra-v4", 0.25, 0.75, 3))
        } finally {
            legacy.close()
        }

        val migrated = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(*AppDatabase.migraciones())
            .allowMainThreadQueries()
            .build()
        try {
            val sqlite = migrated.openHelper.writableDatabase
            assertEquals(10, sqlite.version)

            val sample = migrated.muestraDao().obtener(41)
            assertNotNull(sample)
            assertEquals("muestra-v4", sample?.uuid)
            assertEquals(1700000000123L, sample?.fechaHora)
            assertEquals("Centro legado", sample?.centro)
            assertEquals("Tren 3", sample?.tren)
            assertEquals("Línea 8", sample?.linea)
            assertEquals(45, sample?.tramoCm)
            assertEquals("OP-09", sample?.operador)
            assertEquals(85, sample?.conteo)
            assertEquals(21, sample?.conteoManual)
            assertEquals(64, sample?.conteoAsistido)
            assertEquals(4.35, sample?.calibreMm ?: 0.0, 0.0001)
            assertEquals("/local/evidencia.jpg", sample?.fotoPath)
            assertEquals("observación histórica", sample?.observaciones)
            assertEquals(Estado.OBSERVADO, sample?.estado)
            assertEquals("Revisar evidencia", sample?.comentarioSupervisor)
            assertFalse(sample?.sincronizada ?: true)
            assertEquals(EstadoSincronizacion.ERROR, sample?.estadoSincronizacion)
            assertNull(sample?.propietarioSupabaseId)

            val marks = migrated.marcaConteoDao().obtenerPorMuestra("muestra-v4")
            assertEquals(1, marks.size)
            assertEquals(71L, marks.single().id)
            assertEquals(0.25, marks.single().xNorm, 0.0001)
            assertEquals(0.75, marks.single().yNorm, 0.0001)
            assertEquals(3, marks.single().orden)

            val sampleIndexes = queryRows(sqlite, "PRAGMA index_list('muestras')")
            val uuidIndex = sampleIndexes.single { it["name"] == "index_muestras_uuid" }
            assertEquals(1L, uuidIndex["unique"])
            val marksIndexes = queryRows(sqlite, "PRAGMA index_list('marcas_conteo')")
            assertTrue(marksIndexes.any { it["name"] == "index_marcas_conteo_muestraUuid" })

            val ownerColumn = queryRows(sqlite, "PRAGMA table_info('muestras')")
                .single { it["name"] == "propietarioSupabaseId" }
            assertEquals(0L, ownerColumn["notnull"])
            val sampleNumberColumn = queryRows(sqlite, "PRAGMA table_info('muestras')")
                .single { it["name"] == "numeroMuestra" }
            assertEquals(0L, sampleNumberColumn["notnull"])

            val foreignKey = queryRows(sqlite, "PRAGMA foreign_key_list('marcas_conteo')")
                .single { it["from"] == "muestraUuid" }
            assertEquals("muestras", foreignKey["table"])
            assertEquals("uuid", foreignKey["to"])
            assertEquals("CASCADE", foreignKey["on_delete"])

            try {
                sqlite.execSQL(
                    """INSERT INTO muestras (
                        uuid, fechaHora, centro, tren, linea, tramoCm, operador, conteo,
                        conteoManual, conteoAsistido, calibreMm, fotoPath, observaciones,
                        estado, comentarioSupervisor, sincronizada, estadoSincronizacion,
                        propietarioSupabaseId
                    ) VALUES (
                        'muestra-v4', 1, 'Centro duplicado', 'Tren 1', 'Línea 1', 20,
                        'OP-01', 1, 1, 0, NULL, NULL, '', 'BORRADOR', '', 0,
                        'PENDIENTE', NULL
                    )"""
                )
                throw AssertionError("El índice único permitió duplicar uuid")
            } catch (_: SQLiteConstraintException) {
                // El índice único de uuid sigue activo tras la migración.
            }

            migrated.muestraDao().eliminar(sample!!)
            assertTrue(migrated.marcaConteoDao().obtenerPorMuestra("muestra-v4").isEmpty())
        } finally {
            migrated.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun repositorioEnviaSoloMuestrasDelPropietarioAutenticado() = runBlocking {
        val db = nuevaBaseEnMemoria()
        val sender = SenderEspia()
        try {
            insertar(db, muestra(1, "user-1", EstadoSincronizacion.PENDIENTE))
            insertar(db, muestra(2, "user-2", EstadoSincronizacion.PENDIENTE))
            insertar(db, muestra(3, null, EstadoSincronizacion.PENDIENTE))
            insertar(db, muestra(4, null, EstadoSincronizacion.PENDIENTE).copy(operador = "LOCAL-OP-01"))
            insertar(db, muestra(5, "user-1", EstadoSincronizacion.PENDIENTE).copy(estado = Estado.BORRADOR))
            insertar(db, muestra(6, "user-1", EstadoSincronizacion.PENDIENTE).copy(estado = Estado.OBSERVADO))

            val repo = repositorio(db, "user-1", sender)
            repo.sincronizarWorker()

            assertEquals(listOf("uuid-1"), sender.idsEnviados())
        } finally {
            db.close()
        }
    }

    @Test
    fun borradoRemotoEliminaSoloMuestrasSincronizadasYConservaBorradoresOPendientes() = runBlocking {
        val db = nuevaBaseEnMemoria()
        try {
            insertar(db, muestra(1, "user-1", EstadoSincronizacion.SINCRONIZADA))
            insertar(db, muestra(2, "user-1", EstadoSincronizacion.SINCRONIZADA).copy(estado = Estado.BORRADOR))
            insertar(db, muestra(3, "user-1", EstadoSincronizacion.PENDIENTE))
            db.marcaConteoDao().insertar(
                listOf(
                    MarcaConteo(muestraUuid = "uuid-1", xNorm = 0.2, yNorm = 0.3, orden = 1),
                    MarcaConteo(muestraUuid = "uuid-2", xNorm = 0.4, yNorm = 0.5, orden = 1)
                )
            )

            val eliminadas = repositorio(db, "user-1", SenderEspia())
                .aplicarEliminacionesRemotas(setOf("uuid-1", "uuid-2", "uuid-3", "no-local"))

            assertEquals(1, eliminadas)
            assertNull(db.muestraDao().obtener(1))
            assertNotNull(db.muestraDao().obtener(2))
            assertNotNull(db.muestraDao().obtener(3))
            assertTrue(db.marcaConteoDao().obtenerPorMuestra("uuid-1").isEmpty())
            assertEquals(1, db.marcaConteoDao().obtenerPorMuestra("uuid-2").size)
        } finally {
            db.close()
        }
    }

    @Test
    fun repositorioNoEnviaSinSesionAutenticadaNiEnSesionDemo() = runBlocking {
        val db = nuevaBaseEnMemoria()
        val sender = SenderEspia()
        val sesionAnterior = Sesion.usuario
        try {
            insertar(db, muestra(1, "user-1", EstadoSincronizacion.PENDIENTE))
            Sesion.usuario = null
            repositorio(db, null, sender).sincronizarWorker()
            assertTrue(sender.enviados.isEmpty())

            Sesion.usuario = DemoUsuarios.usuarios.first { it.codigo == "OP-01" }
            repositorio(db, null, sender).sincronizarManual()
            assertTrue(sender.enviados.isEmpty())
        } finally {
            Sesion.usuario = sesionAnterior
            db.close()
        }
    }

    @Test
    fun reintentoManualDelRepositorioProcesaSoloErroresDelPropietarioAutenticado() = runBlocking {
        val db = nuevaBaseEnMemoria()
        val sender = SenderEspia()
        try {
            insertar(db, muestra(1, "user-1", EstadoSincronizacion.ERROR))
            insertar(db, muestra(2, "user-2", EstadoSincronizacion.ERROR))
            insertar(db, muestra(3, null, EstadoSincronizacion.ERROR))

            repositorio(db, "user-1", sender).sincronizarManual()

            assertEquals(listOf("uuid-1"), sender.idsEnviados())
            assertEquals(EstadoSincronizacion.SINCRONIZADA, db.muestraDao().obtener(1)?.estadoSincronizacion)
            assertEquals(EstadoSincronizacion.ERROR, db.muestraDao().obtener(2)?.estadoSincronizacion)
            assertEquals(EstadoSincronizacion.ERROR, db.muestraDao().obtener(3)?.estadoSincronizacion)
        } finally {
            db.close()
        }
    }

    @Test
    fun confirmacionDeVersionAnteriorNoSobrescribeEdicionConcurrente() = runBlocking {
        val db = nuevaBaseEnMemoria()
        try {
            val original = muestra(1, "user-1", EstadoSincronizacion.PENDIENTE)
            insertar(db, original)
            val repo = MuestraRepository(
                dao = db.muestraDao(),
                api = object : SyncApi {
                    override suspend fun enviar(muestra: Muestra): Any = Unit
                },
                db = db,
                authenticatedUserId = { "user-1" },
                sender = MuestraSyncSender {
                    insertar(db, original.copy(conteo = 27, observaciones = "Versión posterior"))
                    ApiResult.SuccessWithVersion(1, null)
                },
                deletedSampleIdsProvider = { emptyList() },
                listarRemotas = { emptyList() }
            )
            val resultado = repo.sincronizarWorker()
            val guardada = db.muestraDao().obtener(1)
            assertEquals(0, resultado.exitosas)
            assertEquals(27, guardada?.conteo)
            assertEquals("Versión posterior", guardada?.observaciones)
            assertEquals(EstadoSincronizacion.PENDIENTE, guardada?.estadoSincronizacion)
        } finally {
            db.close()
        }
    }

    @Test
    fun sincronizarManualmenteDescargaAunqueNoExistanEnvios() = runBlocking {
        val db = nuevaBaseEnMemoria()
        try {
            var descargas = 0
            val repo = MuestraRepository(
                dao = db.muestraDao(),
                api = object : SyncApi {
                    override suspend fun enviar(muestra: Muestra): Any = Unit
                },
                db = db,
                authenticatedUserId = { "user-1" },
                sender = MuestraSyncSender { error("No hay muestras para enviar.") },
                deletedSampleIdsProvider = { emptyList() },
                listarRemotas = { descargas++; emptyList() }
            )
            val resultado = repo.sincronizarManual("user-1")
            assertEquals(1, descargas)
            assertEquals(0, resultado.fallidasPermanentes + resultado.fallidasTransitorias)
        } finally {
            db.close()
        }
    }

    private fun nuevaBaseEnMemoria() = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext,
        AppDatabase::class.java
    ).allowMainThreadQueries().build()

    private suspend fun insertar(db: AppDatabase, sample: Muestra) {
        db.muestraDao().guardar(sample)
    }

    private fun repositorio(db: AppDatabase, userId: String?, sender: SenderEspia) = MuestraRepository(
        dao = db.muestraDao(),
        api = object : SyncApi {
            override suspend fun enviar(muestra: Muestra): Any = Unit
        },
        marcaDao = db.marcaConteoDao(),
        db = db,
        authenticatedUserId = { userId },
        sender = sender,
        deletedSampleIdsProvider = { emptyList() },
        listarRemotas = { emptyList() }
    )

    private fun muestra(id: Long, owner: String?, estadoSinc: EstadoSincronizacion) = Muestra(
        id = id,
        uuid = "uuid-$id",
        fechaHora = 1700000000000L,
        centro = "Centro",
        tren = "Tren 1",
        linea = "Línea 1",
        tramoCm = 20,
        operador = "OP-01",
        conteo = 8,
        estado = Estado.PENDIENTE,
        estadoSincronizacion = estadoSinc,
        propietarioSupabaseId = owner
    )

    private fun muestraV4() = MuestraV4(
        id = 41,
        uuid = "muestra-v4",
        fechaHora = 1700000000123L,
        centro = "Centro legado",
        tren = "Tren 3",
        linea = "Línea 8",
        tramoCm = 45,
        operador = "OP-09",
        conteo = 85,
        conteoManual = 21,
        conteoAsistido = 64,
        calibreMm = 4.35,
        fotoPath = "/local/evidencia.jpg",
        observaciones = "observación histórica",
        estado = "OBSERVADO",
        comentarioSupervisor = "Revisar evidencia",
        sincronizada = false,
        estadoSincronizacion = "ERROR"
    )

    private fun queryRows(db: androidx.sqlite.db.SupportSQLiteDatabase, sql: String): List<Map<String, Any?>> =
        db.query(sql).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add((0 until cursor.columnCount).associate { index ->
                        val value: Any? = when (cursor.getType(index)) {
                            android.database.Cursor.FIELD_TYPE_NULL -> null
                            android.database.Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(index)
                            android.database.Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(index)
                            android.database.Cursor.FIELD_TYPE_STRING -> cursor.getString(index)
                            else -> cursor.getBlob(index)
                        }
                        cursor.getColumnName(index) to value
                    })
                }
            }
        }

    private class SenderEspia : MuestraSyncSender {
        val enviados = mutableListOf<com.duoc.proyectoaldemar.model.MuestraDto>()

        override suspend fun enviar(dto: com.duoc.proyectoaldemar.model.MuestraDto): ApiResult {
            enviados += dto
            return ApiResult.Success
        }

        fun idsEnviados() = enviados.map { it.id }
    }
}
