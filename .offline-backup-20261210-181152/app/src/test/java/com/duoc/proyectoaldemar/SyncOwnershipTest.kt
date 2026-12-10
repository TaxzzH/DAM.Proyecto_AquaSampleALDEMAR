package com.duoc.proyectoaldemar

import com.duoc.proyectoaldemar.data.SyncOwnership
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Muestra
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.Usuario
import com.duoc.proyectoaldemar.util.Reglas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncOwnershipTest {
    @Test
    fun codigoSinteticoDeOperadorSeMantieneSeparadoDelPropietario() {
        val operador = SyncOwnership.operadorAutenticado("auth-user-123")

        assertEquals("IF-auth-user-123", operador)
        assertTrue(SyncOwnership.perteneceAUsuarioAutenticado("auth-user-123", "auth-user-123"))
        assertFalse(SyncOwnership.perteneceAUsuarioAutenticado("auth-user-456", "auth-user-123"))
    }

    @Test
    fun cuentasDemoYPropietariosAmbiguosQuedanSoloLocales() {
        assertNull(SyncOwnership.propietarioAlGuardar(esNueva = true, propietarioExistente = null, userId = null))
        assertEquals("auth-user-123", SyncOwnership.propietarioAlGuardar(esNueva = true, propietarioExistente = null, userId = "auth-user-123"))
        assertNull(SyncOwnership.propietarioAlGuardar(esNueva = false, propietarioExistente = null, userId = "auth-user-456"))
        assertFalse(SyncOwnership.perteneceAUsuarioAutenticado(null, "auth-user-123"))
        assertFalse(SyncOwnership.perteneceAUsuarioAutenticado("auth-user-123", null))
        assertFalse(SyncOwnership.perteneceAUsuarioAutenticado("auth-user-123", ""))
        assertFalse(SyncOwnership.perteneceAUsuarioAutenticado("auth-user-123", "   "))
        assertFalse(SyncOwnership.perteneceAUsuarioAutenticado("OP-01", "auth-user-123"))
    }

    @Test
    fun operadorSupabaseSoloVeYEditaSusMuestrasDevueltaParaCorreccion() {
        val operador = Usuario("IF-auth-user-123", "Operador", "", Rol.OPERADOR)
        val propiaObservada = muestra(
            estado = Estado.OBSERVADO,
            propietario = "auth-user-123",
            operadorCodigo = operador.codigo
        )
        val propiaPendiente = propiaObservada.copy(estado = Estado.PENDIENTE)
        val ajenaObservada = propiaObservada.copy(propietarioSupabaseId = "auth-user-456")

        assertTrue(Reglas.esVisible(operador, propiaObservada))
        assertTrue(Reglas.puedeEditar(operador, propiaObservada))
        assertFalse(Reglas.puedeEditar(operador, propiaPendiente))
        assertFalse(Reglas.esVisible(operador, ajenaObservada))
        assertFalse(Reglas.puedeEditar(operador, ajenaObservada))
    }

    private fun muestra(
        estado: Estado,
        propietario: String,
        operadorCodigo: String
    ) = Muestra(
        uuid = "sample-uuid",
        fechaHora = 1L,
        centro = "Centro",
        tren = "Tren 1",
        linea = "Línea 1",
        tramoCm = 20,
        operador = operadorCodigo,
        conteo = 10,
        estado = estado,
        propietarioSupabaseId = propietario
    )
}
