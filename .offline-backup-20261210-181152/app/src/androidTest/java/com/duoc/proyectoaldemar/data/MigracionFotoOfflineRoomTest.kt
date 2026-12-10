package com.duoc.proyectoaldemar.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.EstadoSincronizacion
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.flow.first
import java.util.UUID

class MigracionFotoOfflineRoomTest {
    @Test
    fun migracion5a6ClasificaFotosYConservaDatosMarcasEIndices() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "foto-migration-${UUID.randomUUID()}.db"
        val legacy = Room.databaseBuilder(context, RoomSchemaV5::class.java, name).build()
        val paths = listOf("/local/foto.jpg", "http://ejemplo/foto.jpg", "https://ejemplo/foto.jpg", null, "")
        try {
            paths.forEachIndexed { index, path ->
                legacy.muestraDao().insertar(MuestraV5(
                    id = (index + 1).toLong(), uuid = "foto-$index", fechaHora = 1700000000000L + index,
                    centro = "Centro $index", tren = "Tren 1", linea = "Línea 1", tramoCm = 20,
                    operador = "OP-01", conteo = 80 + index, conteoManual = 30 + index,
                    conteoAsistido = 50, fotoPath = path, estado = "OBSERVADO",
                    comentarioSupervisor = "Marca $index", estadoSincronizacion = "ERROR"
                ))
                legacy.marcaDao().insertar(MarcaConteoV5(muestraUuid = "foto-$index", xNorm = .2, yNorm = .7, orden = index))
            }
        } finally { legacy.close() }

        val migrated = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(*AppDatabase.migraciones()).build()
        try {
            val sqlite = migrated.openHelper.writableDatabase
            assertEquals(10, sqlite.version)
            val numeroMuestraColumn = sqlite.query("PRAGMA table_info('muestras')").use { c ->
                buildList {
                    while (c.moveToNext()) {
                        if (c.getString(c.getColumnIndexOrThrow("name")) == "numeroMuestra") {
                            add(c.getInt(c.getColumnIndexOrThrow("notnull")))
                        }
                    }
                }.single()
            }
            assertEquals(0, numeroMuestraColumn)
            assertEquals(5, migrated.muestraDao().observarTodas().first().size)
            val expectedLocal = listOf("/local/foto.jpg", null, null, null, null)
            val expectedRemote = listOf(null, "http://ejemplo/foto.jpg", "https://ejemplo/foto.jpg", null, null)
            paths.indices.forEach { index ->
                val row = migrated.muestraDao().obtener((index + 1).toLong())!!
                assertEquals(paths[index], row.fotoPath)
                assertEquals(expectedLocal[index], row.fotoLocalPath)
                assertEquals(expectedRemote[index], row.fotoUrlRemota)
                assertEquals(80 + index, row.conteo)
                assertEquals(30 + index, row.conteoManual)
                assertEquals(50, row.conteoAsistido)
                assertEquals(Estado.OBSERVADO, row.estado)
                assertEquals("Marca $index", row.comentarioSupervisor)
                assertEquals(EstadoSincronizacion.ERROR, row.estadoSincronizacion)
                assertEquals(1, migrated.marcaConteoDao().obtenerPorMuestra("foto-$index").size)
            }
            val indicesMuestras = sqlite.query("PRAGMA index_list('muestras')").use { c ->
                buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
            }
            val indicesMarcas = sqlite.query("PRAGMA index_list('marcas_conteo')").use { c ->
                buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
            }
            assertTrue(indicesMuestras.contains("index_muestras_uuid"))
            assertTrue(indicesMarcas.contains("index_marcas_conteo_muestraUuid"))
        } finally {
            migrated.close()
            context.deleteDatabase(name)
        }
    }
}
