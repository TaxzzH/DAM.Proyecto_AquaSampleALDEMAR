package com.duoc.proyectoaldemar.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.duoc.proyectoaldemar.data.SupabaseProvider
import com.duoc.proyectoaldemar.data.SyncOwnership
import com.duoc.proyectoaldemar.data.worker.SyncWorker
import com.duoc.proyectoaldemar.demo.DemoUsuarios
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.Sesion
import com.duoc.proyectoaldemar.model.Usuario
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    var correo by mutableStateOf("")
    var clave by mutableStateOf("")
    var cargando by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var cerrandoSesion by mutableStateOf(false)
        private set

    // Permite alternar a modo demo si no hay conexión o para pruebas locales
    var esModoDemo by mutableStateOf(false)

    private fun extraerRolDeMetadatos(userMetadata: JsonObject?): Rol {
        val rolString = userMetadata?.get("rol")?.jsonPrimitive?.contentOrNull
            ?: userMetadata?.get("role")?.jsonPrimitive?.contentOrNull

        return Rol.desdeString(rolString)
    }

    /**
     * Inicia sesión usando Supabase (por defecto) o Modo Demo según 'esModoDemo'.
     */
    fun ingresar(onSuccess: () -> Unit) {
        val entrada = correo.trim()
        if (entrada.isBlank() || clave.isBlank()) {
            error = "Por favor ingresa ${if (esModoDemo) "código" else "correo"} y clave"
            return
        }

        if (esModoDemo) {
            val usuarioDemo = DemoUsuarios.autenticar(entrada, clave)
            if (usuarioDemo != null) {
                viewModelScope.launch {
                    try {
                        SupabaseProvider.authStateMutex.withLock {
                            SupabaseProvider.client.auth.signOut()
                            SyncWorker.cancelarSincronizacion(getApplication())
                            Sesion.usuario = usuarioDemo
                        }
                        error = null
                        onSuccess()
                    } catch (e: Exception) {
                        error = e.localizedMessage ?: "No se pudo cerrar la sesión anterior."
                    }
                }
            } else {
                error = "Usuario o clave demo incorrectos (ej. ADM-01, OP-01, SUP-01, ESP-01 / 1234)"
            }
            return
        }

        cargando = true
        error = null

        viewModelScope.launch {
            try {
                val userInfo = SupabaseProvider.authStateMutex.withLock {
                    SyncWorker.cancelarSincronizacion(getApplication())
                    Sesion.usuario = null
                    SupabaseProvider.client.auth.signOut()
                    SupabaseProvider.client.auth.signInWith(Email) {
                        email = entrada
                        password = clave
                    }
                    SupabaseProvider.client.auth.currentUserOrNull()
                        ?: throw IllegalStateException("No se pudo obtener el usuario autenticado.")
                }

                // 1. Intentamos leer el rol y nombre desde la tabla 'public.usuarios'
                var rolAsignado: Rol? = null
                var nombreTabla: String? = null
                try {
                    val registro = SupabaseProvider.client.postgrest["usuarios"]
                        .select {
                            filter {
                                eq("id", userInfo.id)
                            }
                        }
                        .decodeSingleOrNull<JsonObject>()

                    val rolTexto = registro?.get("rol")?.jsonPrimitive?.contentOrNull
                    if (!rolTexto.isNullOrBlank()) {
                        rolAsignado = Rol.desdeString(rolTexto)
                    }
                    nombreTabla = registro?.get("nombre")?.jsonPrimitive?.contentOrNull
                } catch (_: Exception) {
                    // Si falla la lectura de tabla, usaremos los metadatos de autenticación
                }

                // 2. Si no se obtuvo de la tabla, extraerlo de userMetadata
                if (rolAsignado == null) {
                    rolAsignado = extraerRolDeMetadatos(userInfo.userMetadata)
                }

                val nombreMetadata = userInfo.userMetadata?.get("name")?.jsonPrimitive?.contentOrNull
                val nombreMostrar = nombreTabla?.takeIf { it.isNotBlank() }
                    ?: nombreMetadata?.takeIf { it.isNotBlank() }
                    ?: entrada.substringBefore("@").replaceFirstChar { it.uppercase() }

                Sesion.usuario = Usuario(
                    codigo = SyncOwnership.operadorAutenticado(userInfo.id),
                    nombre = nombreMostrar,
                    clave = "",
                    rol = rolAsignado
                )
                SyncWorker.programarSincronizacion(getApplication())
                onSuccess()
            } catch (e: Exception) {
                error = e.localizedMessage ?: "No se pudo iniciar sesión."
            } finally {
                cargando = false
            }
        }
    }

    /** Cierra la sesión local persistida antes de volver al login. */
    fun cerrarSesion(onSuccess: () -> Unit) {
        if (cerrandoSesion) return
        cerrandoSesion = true
        viewModelScope.launch {
            try {
                SupabaseProvider.authStateMutex.withLock {
                    try {
                        SupabaseProvider.client.auth.signOut()
                    } finally {
                        Sesion.usuario = null
                        SyncWorker.cancelarSincronizacion(getApplication())
                    }
                }
                error = null
                onSuccess()
            } catch (e: Exception) {
                error = e.localizedMessage ?: "No se pudo cerrar completamente la sesión."
            } finally {
                cerrandoSesion = false
            }
        }
    }
}