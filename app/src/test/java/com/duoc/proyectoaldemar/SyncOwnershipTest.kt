package com.duoc.proyectoaldemar

import com.duoc.proyectoaldemar.data.SyncOwnership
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
}
