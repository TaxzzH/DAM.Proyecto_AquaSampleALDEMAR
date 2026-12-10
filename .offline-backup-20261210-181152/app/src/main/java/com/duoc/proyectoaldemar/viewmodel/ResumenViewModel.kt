package com.duoc.proyectoaldemar.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.duoc.proyectoaldemar.AquaSampleApp
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.EstadoSincronizacion
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.Sesion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

class ResumenViewModel(app: Application) : AndroidViewModel(app) {
    private val cuenta = Sesion.usuario
    private val appMuestras = app as AquaSampleApp
    private val repo = appMuestras.repo
    private val seleccion = MutableStateFlow(FiltrosConsulta())
    private var datos by mutableStateOf(Analisis())
    private var filtroActivo by mutableStateOf(FiltrosConsulta())

    internal val analisis get() = if (cuenta == Sesion.usuario) datos else Analisis()
    internal val filtros get() = filtroActivo
    internal val modoDemo = esCuentaDemo(cuenta)
    internal val rol = cuenta?.rol
    private val cuentaRemota = cuenta?.codigo?.takeIf { !modoDemo && it.startsWith("IF-") }?.removePrefix("IF-")
    val puedeSincronizar get() = cuentaRemota != null && rol != Rol.EN_ESPERA && cuenta == Sesion.usuario

    var cargando by mutableStateOf(true)
        private set
    var sincronizando by mutableStateOf(false)
        private set
    var mensaje by mutableStateOf("")
        private set
    var errorCarga by mutableStateOf(false)
        private set
    var pendientes by mutableStateOf(0)
        private set

    init {
        viewModelScope.launch {
            observarAmbitoConsulta(appMuestras, cuenta).combine(seleccion) { visibles, filtro ->
                val cola = visibles.count {
                    cuentaRemota != null && it.propietarioSupabaseId == cuentaRemota &&
                        !it.sincronizada && it.estado != Estado.BORRADOR &&
                        it.estadoSincronizacion != EstadoSincronizacion.SINCRONIZADA
                }
                analizarMuestras(visibles, filtro) to cola
            }.flowOn(Dispatchers.Default).catch { error ->
                if (error is CancellationException) throw error
                errorCarga = true
                cargando = false
            }.collect { (resultado, cola) ->
                if (cuenta == Sesion.usuario) {
                    datos = resultado
                    pendientes = cola
                }
                cargando = false
            }
        }
    }

    internal fun aplicar(filtro: FiltrosConsulta) {
        if (filtro == filtroActivo || cuenta != Sesion.usuario) return
        filtroActivo = filtro
        cargando = true
        seleccion.value = filtro
    }

    fun actualizarDesdeServidor() = lanzarSincronizacion {
        val cambios = repo.descargarDesdeSupabase(cuentaRemota).getOrThrow()
        if (cambios == 0) "Muestras al día." else "Muestras actualizadas: $cambios."
    }

    fun sincronizar() {
        if (pendientes == 0) {
            actualizarDesdeServidor()
            return
        }
        lanzarSincronizacion {
            val resultado = repo.sincronizarManual(cuentaRemota)
            val fallos = resultado.fallidasPermanentes + resultado.fallidasTransitorias
            val resumen = "Enviadas: ${resultado.exitosas} · Actualizadas: ${resultado.descargadas}"
            when {
                resultado.conflictos > 0 -> "$resumen · Hay correcciones en conflicto que siguen guardadas en este dispositivo."
                fallos > 0 -> "$resumen · Fallos: $fallos. Revisa la conexión o los datos de las muestras."
                else -> resumen
            }
        }
    }

    private fun lanzarSincronizacion(accion: suspend () -> String) {
        if (!puedeSincronizar || sincronizando) return
        sincronizando = true
        mensaje = ""
        viewModelScope.launch {
            try {
                val resultado = accion()
                if (cuenta == Sesion.usuario) mensaje = resultado
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                if (cuenta == Sesion.usuario) {
                    mensaje = "No se pudo actualizar desde Supabase. Se muestran las muestras disponibles en este dispositivo."
                }
            } finally {
                sincronizando = false
            }
        }
    }
}
