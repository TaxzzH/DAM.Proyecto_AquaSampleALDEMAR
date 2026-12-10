package com.duoc.proyectoaldemar.ui.admin

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.duoc.proyectoaldemar.AquaSampleApp
import com.duoc.proyectoaldemar.data.PerfilesOffline
import com.duoc.proyectoaldemar.data.SupabaseProvider
import com.duoc.proyectoaldemar.data.SyncOwnership
import com.duoc.proyectoaldemar.demo.DemoUsuarios
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.Sesion
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class UsuarioAdminItem(val id: String, val email: String, val nombre: String, val rol: Rol)

class AdminUsersViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AquaSampleApp
    private val cuenta = Sesion.usuario
    private val idRemoto = SyncOwnership.idAutenticado(cuenta?.codigo)
    val conexion get() = app.red.conexion
    val local get() = idRemoto == null
    private val autorizada get() = cuenta?.rol == Rol.ADMINISTRADOR_ACADEMICO && cuenta == Sesion.usuario
    var usuarios by mutableStateOf<List<UsuarioAdminItem>>(emptyList())
        private set
    var cargando by mutableStateOf(false)
        private set
    var mensaje by mutableStateOf<String?>(null)
        private set
    var filtroTexto by mutableStateOf("")
    var filtroRol by mutableStateOf<Rol?>(null)
    var soloPendientes by mutableStateOf(false)

    val usuariosFiltrados: List<UsuarioAdminItem>
        get() {
            if (!autorizada) return emptyList()
            val query = filtroTexto.trim()
            return usuarios.filter {
                (filtroRol == null || filtroRol == it.rol) && (!soloPendientes || it.rol == Rol.EN_ESPERA) &&
                    listOf(it.nombre, it.email, it.rol.etiqueta, it.id).any { valor -> valor.contains(query, ignoreCase = true) }
            }
        }

    fun cargarUsuarios() {
        if (!autorizada || cargando) return
        if (local) {
            val perfiles = if (PerfilesOffline.esOperativo(cuenta?.codigo)) PerfilesOffline.enDispositivo(app)
                else DemoUsuarios.usuarios
            usuarios = perfiles.map { UsuarioAdminItem(it.codigo, "", it.nombre, it.rol) }
            return
        }

        ejecutarRemoto("No se pudo cargar la lista de usuarios.") {
            usuarios = SupabaseProvider.client.postgrest["usuarios"]
                .select { order("fecha_creacion", Order.DESCENDING) }
                .decodeList<JsonObject>().map(::aItem).filter { it.id.isNotBlank() }
        }
    }

    fun cambiarRol(usuario: UsuarioAdminItem, nuevoRol: Rol) {
        if (!autorizada || cargando || usuarios.none { it == usuario }) return
        if (local) {
            if (usuario.id == cuenta?.codigo) {
                mensaje = "El perfil de administración activo conserva su rol durante esta sesión."
                return
            }
            if (PerfilesOffline.esOperativo(cuenta?.codigo)) {
                PerfilesOffline.guardarRol(app, usuario.id, nuevoRol)
            } else {
                DemoUsuarios.actualizarRol(usuario.id, nuevoRol)
            }
            cargarUsuarios()
            mensaje = "Rol local actualizado."
            return
        }

        ejecutarRemoto("No se pudo confirmar el cambio de rol.") {
            val fila = SupabaseProvider.client.postgrest["usuarios"]
                .update(buildJsonObject { put("rol", nuevoRol.name) }) {
                    select()
                    filter { eq("id", usuario.id) }
                }.decodeSingleOrNull<JsonObject>()
            val confirmado = fila?.let(::aItem)
            if (confirmado?.id != usuario.id || confirmado.rol != nuevoRol) {
                mensaje = "El servidor no confirmó el cambio de rol."
                return@ejecutarRemoto
            }
            usuarios = usuarios.map { if (it.id == confirmado.id) confirmado else it }
            mensaje = "Rol actualizado a ${confirmado.rol.etiqueta}."
        }
    }

    private fun ejecutarRemoto(error: String, accion: suspend () -> Unit) {
        val id = idRemoto ?: return
        if (!app.red.internetValidado()) return
        cargando = true
        mensaje = null
        viewModelScope.launch {
            try {
                SupabaseProvider.authStateMutex.withLock {
                    if (!autorizada || app.rolRemotoActual(id) != Rol.ADMINISTRADOR_ACADEMICO) {
                        usuarios = emptyList()
                        mensaje = "La cuenta ya no tiene permiso para administrar usuarios."
                        return@withLock
                    }
                    app.exigirInternet()
                    accion()
                }
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (_: Exception) {
                mensaje = if (app.red.internetValidado()) error else "La gestión de cuentas requiere conexión."
            } finally {
                cargando = false
            }
        }
    }

    private fun aItem(obj: JsonObject): UsuarioAdminItem {
        fun texto(campo: String) = obj[campo]?.jsonPrimitive?.contentOrNull.orEmpty()
        return UsuarioAdminItem(texto("id"), texto("email"), texto("nombre").ifBlank { texto("email").substringBefore("@") },
            Rol.desdeString(texto("rol")))
    }
}
