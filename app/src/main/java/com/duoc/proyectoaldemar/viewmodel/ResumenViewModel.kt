package com.duoc.proyectoaldemar.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.duoc.proyectoaldemar.AquaSampleApp
import com.duoc.proyectoaldemar.data.PerfilesOffline
import com.duoc.proyectoaldemar.data.SyncOwnership
import com.duoc.proyectoaldemar.data.worker.FaseSync
import com.duoc.proyectoaldemar.data.worker.SyncWorker
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.EstadoSincronizacion
import com.duoc.proyectoaldemar.model.Muestra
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
    private val seleccion = MutableStateFlow(FiltrosConsulta())
    private var datos by mutableStateOf(Analisis())
    private var visibles by mutableStateOf(emptyList<Muestra>())
    private var filtroActivo by mutableStateOf(FiltrosConsulta())

    internal val analisis get() = if (cuenta == Sesion.usuario) datos else Analisis()
    internal val filtros get() = filtroActivo
    internal val modoDemo = esCuentaDemo(cuenta)
    internal val archivoHistorico = modoDemo && !PerfilesOffline.esOperativo(cuenta?.codigo)
    internal val rol = cuenta?.rol
    internal val cuentaRemota = SyncOwnership.idAutenticado(cuenta?.codigo)
    val puedeSincronizar get() = cuentaRemota != null && rol != Rol.EN_ESPERA && cuenta == Sesion.usuario
    internal val total get() = visibles.size
    internal val sincronizadas get() = visibles.count { it.sincronizada }
    internal val sinVincular get() = visibles.count { PerfilesOffline.esOperativo(it.operador) && it.propietarioSupabaseId == null }
    internal val errores get() = visibles.count { it.estadoSincronizacion == EstadoSincronizacion.ERROR }
    internal val pendientes get() = visibles.count {
        cuentaRemota != null && it.propietarioSupabaseId == cuentaRemota &&
            it.estado in listOf(Estado.PENDIENTE, Estado.CORREGIDO) && !it.sincronizada
    }

    internal var estadoSync by mutableStateOf<com.duoc.proyectoaldemar.data.worker.EstadoSync?>(null)
        private set
    val sincronizando get() = estadoSync?.fase == FaseSync.EN_CURSO
    val mensaje get() = when (estadoSync?.fase) {
        FaseSync.EN_CURSO -> "Sincronizando muestras."
        FaseSync.COMPLETA -> estadoSync?.resultado?.let {
            when {
                pendientes > 0 -> "Actualización confirmada. Quedan $pendientes muestras pendientes."
                it.exitosas + it.descargadas == 0 -> "Muestras al día."
                else -> "Enviadas: ${it.exitosas} · Actualizadas: ${it.descargadas}"
            }
        }.orEmpty()
        FaseSync.PARCIAL, FaseSync.ERROR -> when {
            (estadoSync?.resultado?.conflictos ?: 0) > 0 ->
                "Conflicto de revisión. Las correcciones siguen en este dispositivo."
            estadoSync?.fase == FaseSync.PARCIAL -> "Sincronización parcial. Hay cambios pendientes en este dispositivo."
            else -> "No se pudo completar la sincronización. Tus muestras siguen guardadas."
        }
        FaseSync.REINTENTO -> "Sincronización pendiente de reintento."
        FaseSync.SESION_REQUERIDA -> "Vuelve a iniciar sesión con la cuenta autorizada para sincronizar."
        null -> ""
    }

    var cargando by mutableStateOf(true)
        private set
    var errorCarga by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            SyncWorker.estadoSync.collect { estadoSync = it?.takeIf { estado -> estado.cuenta == cuentaRemota } }
        }
        viewModelScope.launch {
            observarAmbitoConsulta(appMuestras, cuenta).combine(seleccion) { muestras, filtro ->
                muestras to analizarMuestras(muestras, filtro)
            }.flowOn(Dispatchers.Default).catch { error ->
                if (error is CancellationException) throw error
                errorCarga = true
                cargando = false
            }.collect { (muestras, resultado) ->
                if (cuenta == Sesion.usuario) {
                    visibles = muestras
                    datos = resultado
                }
                cargando = false
            }
        }
    }

    internal fun previsualizar(filtro: FiltrosConsulta): Analisis = analizarMuestras(visibles, filtro)

    internal fun aplicar(filtro: FiltrosConsulta) {
        if (filtro == filtroActivo || cuenta != Sesion.usuario) return
        filtroActivo = filtro
        cargando = true
        seleccion.value = filtro
    }

    fun sincronizar() {
        if (puedeSincronizar && appMuestras.red.internetValidado() && !sincronizando) {
            SyncWorker.programarSincronizacion(appMuestras, manual = true)
        }
    }
}
