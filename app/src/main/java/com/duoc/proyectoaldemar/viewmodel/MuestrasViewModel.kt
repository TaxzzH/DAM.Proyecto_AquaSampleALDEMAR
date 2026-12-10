package com.duoc.proyectoaldemar.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.duoc.proyectoaldemar.AquaSampleApp
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Muestra
import com.duoc.proyectoaldemar.model.Sesion
import com.duoc.proyectoaldemar.util.Reglas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

internal data class OperacionInicio(
    val actividad: List<Muestra> = emptyList(),
    val estados: Map<Estado, Int> = emptyMap(),
    val individuos: Long = 0,
    val centros: Int = 0,
    val densidad: Double = 0.0,
    val porEnviar: Int = 0
)

class MuestrasViewModel(app: Application) : AndroidViewModel(app) {
    private val cuenta = Sesion.usuario

    internal var operacion by mutableStateOf(OperacionInicio())
        private set
    var cargando by mutableStateOf(true)
        private set
    var error by mutableStateOf(false)
        private set
    var texto by mutableStateOf("")
    var estado by mutableStateOf<Estado?>(null)

    val muestras: List<Muestra>
        get() = if (cuenta == Sesion.usuario) Reglas.filtrar(operacion.actividad, texto, estado) else emptyList()

    init {
        viewModelScope.launch {
            observarAmbitoConsulta(app as AquaSampleApp, cuenta).map { visibles ->
                OperacionInicio(
                    actividad = cuenta?.let { Reglas.paraInicio(it, visibles) }.orEmpty(),
                    estados = visibles.groupingBy { it.estado }.eachCount(),
                    individuos = visibles.sumOf { it.conteo.toLong() },
                    centros = visibles.map { it.centro }.filter { it.isNotBlank() }.toSet().size,
                    densidad = if (visibles.isEmpty()) 0.0 else visibles.sumOf { Reglas.densidad(it.conteo, it.tramoCm) } / visibles.size,
                    porEnviar = visibles.count { it.estado in listOf(Estado.PENDIENTE, Estado.CORREGIDO) && !it.sincronizada && it.propietarioSupabaseId != null }
                )
            }.flowOn(Dispatchers.Default).catch {
                error = true
                cargando = false
            }.collect {
                if (cuenta == Sesion.usuario) operacion = it else operacion = OperacionInicio()
                cargando = false
            }
        }
    }
}
