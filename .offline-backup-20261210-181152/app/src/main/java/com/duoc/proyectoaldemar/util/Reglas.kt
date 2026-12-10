package com.duoc.proyectoaldemar.util

import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Muestra
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.Usuario

object Reglas {

    private fun esPropietario(u: Usuario, m: Muestra): Boolean {
        val userId = u.codigo.removePrefix("IF-").takeIf { u.codigo.startsWith("IF-") }
        return if (userId != null) {
            m.propietarioSupabaseId == userId ||
                (m.propietarioSupabaseId == null && m.operador == u.codigo)
        } else {
            m.operador == u.codigo
        }
    }

    fun puedeEditar(u: Usuario, m: Muestra) =
        u.rol == Rol.OPERADOR && esPropietario(u, m) &&
                m.estado in listOf(Estado.BORRADOR, Estado.OBSERVADO)

    fun puedeEliminar(u: Usuario, m: Muestra) =
        u.rol == Rol.OPERADOR && esPropietario(u, m) && m.estado == Estado.BORRADOR

    fun puedeRevisar(u: Usuario, m: Muestra) =
        u.rol == Rol.SUPERVISOR && m.estado in listOf(Estado.PENDIENTE, Estado.CORREGIDO)

    /** Una muestra observada que se reenvía pasa a CORREGIDO; cualquier otra a PENDIENTE. */
    fun estadoAlEnviar(actual: Estado) =
        if (actual == Estado.OBSERVADO) Estado.CORREGIDO else Estado.PENDIENTE

    /** Filtra qué registros ve cada rol según las especificaciones del caso. */
    fun esVisible(u: Usuario, m: Muestra) = when (u.rol) {
        Rol.OPERADOR -> esPropietario(u, m)
        Rol.SUPERVISOR -> m.estado != Estado.BORRADOR
        Rol.ANALISTA -> m.estado == Estado.VALIDADO
        Rol.ADMINISTRADOR_ACADEMICO -> true // El administrador académico puede auditar todas las muestras
        Rol.EN_ESPERA -> false // Usuarios en espera no tienen acceso a ver muestras
    }

    /** Filtra las muestras relevantes para la pantalla Inicio según el rol del usuario. */
    fun paraInicio(u: Usuario, visibles: List<Muestra>): List<Muestra> = when (u.rol) {
        Rol.OPERADOR -> visibles.filter { puedeEditar(u, it) }
        Rol.SUPERVISOR -> visibles.filter { puedeRevisar(u, it) }
        Rol.ANALISTA -> visibles.take(5)
        Rol.ADMINISTRADOR_ACADEMICO -> visibles.take(5)
        Rol.EN_ESPERA -> emptyList()
    }

    /** Individuos de choritos por metro de cuerda */
    fun densidad(conteo: Int, tramoCm: Int) = if (tramoCm <= 0) 0.0 else conteo * 100.0 / tramoCm

    fun filtrar(lista: List<Muestra>, texto: String, estado: Estado?): List<Muestra> {
        val t = texto.trim().lowercase()
        return lista.filter { m ->
            (estado == null || m.estado == estado) &&
                    (t.isEmpty() || listOf(m.centro, m.tren, m.linea, m.operador).any { it.lowercase().contains(t) })
        }
    }
}