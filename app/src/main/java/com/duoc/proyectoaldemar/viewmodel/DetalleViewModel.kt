package com.duoc.proyectoaldemar.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.duoc.proyectoaldemar.AquaSampleApp
import com.duoc.proyectoaldemar.data.remote.ReviewResult
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.MarcaConteo
import com.duoc.proyectoaldemar.model.Muestra
import com.duoc.proyectoaldemar.model.Sesion
import com.duoc.proyectoaldemar.util.Validador
import com.duoc.proyectoaldemar.util.Reglas
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/** Detalle de muestra y acciones de revisión del supervisor. */
class DetalleViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {
    private val appMuestras = app as AquaSampleApp
    private val repo = appMuestras.repo
    private val cuenta = Sesion.usuario
    val conexion get() = appMuestras.red.conexion
    val sesionLocal get() = esCuentaDemo(cuenta)
    var cargandoMuestra by mutableStateOf(true)
        private set

    var muestra by mutableStateOf<Muestra?>(null)
        private set
    var marcas by mutableStateOf<List<MarcaConteo>>(emptyList())
        private set
    var errorComentario by mutableStateOf(false)
        private set
    var cargandoRevision by mutableStateOf(false)
        private set
    var mensajeRevision by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch {
            val id = handle.get<Long>("id")
            if (id == null) {
                cargandoMuestra = false
                return@launch
            }
            observarAmbitoConsulta(appMuestras, cuenta, id).catch { error ->
                if (error is CancellationException) throw error
                emit(emptyList())
            }.collect { permitidas ->
                val actual = permitidas.singleOrNull().takeIf { cuenta == Sesion.usuario }
                marcas = actual?.let { repo.obtenerMarcas(it.uuid) }.orEmpty()
                muestra = actual
                cargandoMuestra = false
            }
        }
    }

    fun validar() = cambiarEstado(Estado.VALIDADO, "")

    /** Devuelve false si el comentario del supervisor no cumple con el mínimo de caracteres. */
    fun observar(comentario: String): Boolean {
        errorComentario = !Validador.comentarioValido(comentario)
        if (!errorComentario) cambiarEstado(Estado.OBSERVADO, comentario.trim())
        return !errorComentario
    }

    private fun cambiarEstado(estado: Estado, comentario: String) {
        val m = muestra ?: return
        val usuario = cuenta?.takeIf { it == Sesion.usuario && Reglas.puedeRevisar(it, m) } ?: return
        if (cargandoRevision) return
        if (!esCuentaDemo(usuario) && !appMuestras.red.internetValidado()) {
            mensajeRevision = "La revisión oficial requiere conexión a internet."
            return
        }
        cargandoRevision = true
        mensajeRevision = null
        viewModelScope.launch {
            try {
                if (esCuentaDemo(usuario)) {
                    repo.guardar(m.copy(estado = estado, comentarioSupervisor = comentario,
                        ultimaRevisionPor = usuario.codigo, ultimaRevisionEn = java.time.Instant.now().toString(),
                        revisionVersion = m.revisionVersion + 1))
                    mensajeRevision = "Revisión local guardada."
                    return@launch
                }
                when (val resultado = repo.revisarMuestra(m, estado, comentario, usuario.codigo.removePrefix("IF-"))) {
                    is ReviewResult.Success -> {
                        mensajeRevision = "Revisión guardada."
                    }
                    ReviewResult.Conflict -> {
                        mensajeRevision = "Otro supervisor ya revisó esta muestra. Se cargó la versión más reciente; tu revisión no se aplicó."
                    }
                    is ReviewResult.Failure -> mensajeRevision = resultado.message
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mensajeRevision = "No se pudo completar la revisión. Vuelve a consultar la muestra."
            } finally {
                cargandoRevision = false
            }
        }
    }

    fun eliminar(alTerminar: () -> Unit) {
        val m = muestra ?: return
        if (cuenta?.let { it == Sesion.usuario && Reglas.puedeEliminar(it, m) } != true) return
        viewModelScope.launch {
            repo.eliminar(m)
            alTerminar()
        }
    }
}
