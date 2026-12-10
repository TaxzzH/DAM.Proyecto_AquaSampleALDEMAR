package com.duoc.proyectoaldemar.data

import android.content.Context
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.Usuario

/** Los códigos locales pertenecen al dispositivo. Nunca se convierten en IDs Supabase. */
object PerfilesOffline {
    const val PREFIJO = "LOCAL-"

    val perfiles = listOf(
        Usuario("LOCAL-OP-01", "Operador Uno", "", Rol.OPERADOR),
        Usuario("LOCAL-OP-02", "Operador Dos", "", Rol.OPERADOR),
        Usuario("LOCAL-SUP-01", "Supervisor local", "", Rol.SUPERVISOR),
        Usuario("LOCAL-AN-01", "Analista local", "", Rol.ANALISTA),
        Usuario("LOCAL-ADM-01", "Administrador local", "", Rol.ADMINISTRADOR_ACADEMICO),
        Usuario("LOCAL-ESP-01", "Usuario en espera", "", Rol.EN_ESPERA)
    )

    fun enDispositivo(context: Context): List<Usuario> {
        val preferencias = context.getSharedPreferences("aquatraz_perfiles_locales", Context.MODE_PRIVATE)
        return perfiles.map { perfil ->
            val rol = preferencias.getString(perfil.codigo, null)?.let(Rol::desdeString)
            perfil.copy(rol = rol ?: perfil.rol)
        }
    }

    fun guardarRol(context: Context, codigo: String, rol: Rol) {
        if (!esOperativo(codigo)) return
        context.getSharedPreferences("aquatraz_perfiles_locales", Context.MODE_PRIVATE)
            .edit().putString(codigo, rol.name).apply()
    }

    fun esOperativo(codigo: String?): Boolean = perfiles.any { it.codigo == codigo }
}

/** Guarda únicamente el perfil seleccionado. El SDK administra sus propias credenciales de sesión. */
class PerfilEnDispositivo(context: Context) {
    private val preferencias = context.getSharedPreferences("aquatraz_perfil_activo", Context.MODE_PRIVATE)

    fun leer(): Usuario? {
        val codigo = preferencias.getString("codigo", null) ?: return null
        val nombre = preferencias.getString("nombre", null) ?: return null
        val rol = Rol.desdeString(preferencias.getString("rol", null))
        return Usuario(codigo, nombre, "", rol)
    }

    fun guardar(usuario: Usuario?) {
        val edit = preferencias.edit().clear()
        if (usuario != null) {
            edit.putString("codigo", usuario.codigo)
                .putString("nombre", usuario.nombre)
                .putString("rol", usuario.rol.name)
        }
        // El cambio de identidad tiene que sobrevivir incluso si el proceso termina inmediatamente.
        check(edit.commit()) { "No se pudo guardar el perfil activo." }
    }

    fun cuentaRemota(): String? = leer()?.let { usuario ->
        SyncOwnership.idAutenticado(usuario.codigo)
    }
}
