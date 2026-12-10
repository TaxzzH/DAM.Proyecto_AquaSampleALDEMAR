package com.duoc.proyectoaldemar.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.duoc.proyectoaldemar.AquaSampleApp
import com.duoc.proyectoaldemar.data.PerfilesOffline
import com.duoc.proyectoaldemar.data.SupabaseProvider
import com.duoc.proyectoaldemar.data.SyncOwnership
import com.duoc.proyectoaldemar.data.leerPerfilSupabase
import com.duoc.proyectoaldemar.data.worker.SyncWorker
import com.duoc.proyectoaldemar.demo.DemoUsuarios
import com.duoc.proyectoaldemar.model.Sesion
import com.duoc.proyectoaldemar.model.Usuario
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AquaSampleApp
    val conexion get() = app.red.conexion
    val perfilesLocales get() = PerfilesOffline.enDispositivo(app)
    val perfilesArchivo get() = DemoUsuarios.usuarios.toList()
    var correo by mutableStateOf("")
    var clave by mutableStateOf("")
    var cargando by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var cerrandoSesion by mutableStateOf(false)
        private set

    fun ingresar(onSuccess: () -> Unit) {
        if (cargando || Sesion.usuario != null || !app.red.internetValidado()) return
        val emailIngresado = correo.trim()
        val claveIngresada = clave
        if (emailIngresado.isBlank() || claveIngresada.isBlank()) return

        cambiarSesion(onSuccess, remoto = true) {
            val auth = SupabaseProvider.client.auth
            auth.clearSession()
            app.exigirInternet()
            auth.signInWith(Email) {
                email = emailIngresado
                password = claveIngresada
            }
            val usuario = auth.currentUserOrNull() ?: error("Sesión sin identidad")
            try {
                leerPerfilSupabase(usuario.id, emailIngresado.substringBefore("@"))
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (fallo: Exception) {
                auth.clearSession()
                throw fallo
            }
        }
    }

    fun entrarOffline(codigo: String, onSuccess: () -> Unit) {
        val perfil = perfilesLocales.firstOrNull { it.codigo == codigo } ?: return
        cambiarSesion(onSuccess) { perfil }
    }

    fun abrirArchivoVerificado(codigo: String, onSuccess: () -> Unit) {
        val usuario = perfilesArchivo.firstOrNull { it.codigo == codigo } ?: return
        cambiarSesion(onSuccess) { usuario }
    }

    fun limpiarError() {
        error = null
    }

    private fun cambiarSesion(onSuccess: () -> Unit, remoto: Boolean = false, obtener: suspend () -> Usuario) {
        if (cargando || Sesion.usuario != null) return
        cargando = true
        error = null
        viewModelScope.launch {
            try {
                val usuario = SupabaseProvider.authStateMutex.withLock {
                    SyncWorker.cancelarSincronizacion(app)
                    val elegido = obtener()
                    withContext(Dispatchers.IO) { app.perfil.guardar(elegido) }
                    Sesion.usuario = elegido
                    elegido
                }
                clave = ""
                if (SyncOwnership.idAutenticado(usuario.codigo) != null) SyncWorker.programarSincronizacion(app)
                onSuccess()
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (fallo: Exception) {
                error = when {
                    !remoto -> "No se pudo abrir la sesión local. Inténtalo nuevamente."
                    !app.red.internetValidado() -> "Se perdió la conexión. Puedes reintentar al recuperarla o trabajar sin conexión."
                    fallo is AuthRestException && fallo.errorCode?.value == "invalid_credentials" ->
                        "El correo electrónico o la contraseña son incorrectos."
                    else -> "No pudimos completar el acceso al servidor. Puedes reintentar o continuar sin conexión."
                }
            } finally {
                cargando = false
            }
        }
    }

    fun cerrarSesion(onSuccess: () -> Unit) {
        if (cerrandoSesion) return
        val usuario = Sesion.usuario
        cerrandoSesion = true
        error = null
        viewModelScope.launch {
            try {
                SyncWorker.cancelarSincronizacion(app)
                SupabaseProvider.authStateMutex.withLock {
                    withContext(Dispatchers.IO) { app.perfil.guardar(null) }
                    Sesion.usuario = null
                    // El SDK elimina su sesión almacenada sin depender de una petición a Supabase.
                    if (SyncOwnership.idAutenticado(usuario?.codigo) != null) {
                        SupabaseProvider.client.auth.clearSession()
                    }
                }
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (_: Exception) {
                error = "No se pudo cerrar la sesión. Vuelve a intentarlo."
            } finally {
                correo = ""
                clave = ""
                cerrandoSesion = false
                if (Sesion.usuario == null) onSuccess()
            }
        }
    }
}
