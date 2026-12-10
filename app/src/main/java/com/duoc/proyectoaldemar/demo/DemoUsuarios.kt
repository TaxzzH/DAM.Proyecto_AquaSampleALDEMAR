package com.duoc.proyectoaldemar.demo

import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.Usuario

/**
 * Modo Demo: Usuarios y autenticación local para pruebas sin conexión.
 * Separado del flujo de autenticación principal (Supabase).
 */
object DemoUsuarios {
    val usuarios = mutableListOf(
        Usuario("ADM-01", "Administrador de archivo", "", Rol.ADMINISTRADOR_ACADEMICO),
        Usuario("OP-01", "Operador Uno", "", Rol.OPERADOR),
        Usuario("OP-02", "Operador Dos", "", Rol.OPERADOR),
        Usuario("SUP-01", "Supervisor Uno", "", Rol.SUPERVISOR),
        Usuario("AN-01", "Analista Uno", "", Rol.ANALISTA),
        Usuario("ESP-01", "Usuario En Espera", "", Rol.EN_ESPERA)
    )

    fun actualizarRol(codigo: String, nuevoRol: Rol) {
        val index = usuarios.indexOfFirst { it.codigo == codigo }
        if (index != -1) {
            usuarios[index] = usuarios[index].copy(rol = nuevoRol)
        }
    }
}
