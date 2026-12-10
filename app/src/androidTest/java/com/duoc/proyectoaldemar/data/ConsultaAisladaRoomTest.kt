package com.duoc.proyectoaldemar.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Muestra
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ConsultaAisladaRoomTest {
    @Test
    fun roomExcluyeFilasAjenasAntesDeEntregarRegistros() = runBlocking {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java).build()
        try {
            val dao = db.muestraDao()
            val base = Muestra(fechaHora = 1000L, centro = "QA", tren = "1", linea = "1", tramoCm = 20, operador = "IF-a", conteo = 2)
            dao.guardar(base.copy(id = 1, uuid = "propia", propietarioSupabaseId = "a", estado = Estado.VALIDADO))
            dao.guardar(base.copy(id = 2, uuid = "ajena", propietarioSupabaseId = "b", estado = Estado.VALIDADO))
            dao.guardar(base.copy(id = 3, uuid = "demo", operador = "OP-01"))
            dao.guardar(base.copy(id = 4, uuid = "otro-demo", operador = "OP-02"))
            dao.guardar(base.copy(id = 5, uuid = "borrador", propietarioSupabaseId = "a"))
            assertEquals(listOf("propia"), dao.observarConsulta("IF-a", "a", true, Estado.VALIDADO, null).first().map { it.uuid })
            assertEquals(listOf("demo"), dao.observarConsulta("OP-01", null, true, null, null).first().map { it.uuid })
            dao.guardar(base.copy(id = 2, uuid = "ajena", propietarioSupabaseId = "b", estado = Estado.VALIDADO, sincronizada = true))
            dao.guardarAccesos(listOf(AccesoMuestra("supervisor", "ajena")))
            assertEquals(listOf("ajena"), dao.observarConsulta("IF-supervisor", "supervisor", false, null, Estado.BORRADOR).first().map { it.uuid })
            assertEquals(emptyList<Muestra>(), dao.observarConsulta("IF-supervisor", "supervisor", true, null, null).first())
            assertEquals(emptyList<Muestra>(), dao.observarConsulta("IF-a", "a", false, null, null, 2L).first())
            dao.retirarAccesos("supervisor")
            assertEquals(emptyList<Muestra>(), dao.observarConsulta("IF-supervisor", "supervisor", false, null, Estado.BORRADOR).first())
            assertEquals(listOf("propia"), dao.observarConsulta("IF-a", "a", false, null, Estado.BORRADOR).first().map { it.uuid })
        } finally {
            db.close()
        }
    }
}
