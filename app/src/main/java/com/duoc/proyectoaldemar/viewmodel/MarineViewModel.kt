package com.duoc.proyectoaldemar.viewmodel

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.duoc.proyectoaldemar.AquaSampleApp
import com.duoc.proyectoaldemar.data.remote.CentrosMarinosReferencia
import com.duoc.proyectoaldemar.data.remote.OpenMeteoMarineClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit

@Serializable
data class CondicionMarinaUi(
    val centro: String,
    val zonaReferencia: String,
    val latitud: Double,
    val longitud: Double,
    val fechaHoraConsulta: String,
    val alturaOlaM: Double?,
    val periodoOlaSeg: Double?,
    val temperaturaMarC: Double?,
    val horaDescarga: Long
)

class MarineViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AquaSampleApp
    private val cache = app.getSharedPreferences("aquatraz_marino", Context.MODE_PRIVATE)
    private val service = OpenMeteoMarineClient.service
    private var solicitud: Job? = null

    val centros = CentrosMarinosReferencia.lista
    val conexion get() = app.red.conexion
    var centroSeleccionado by mutableStateOf(centros.first())
        private set
    var cargando by mutableStateOf(false)
        private set
    var condicion by mutableStateOf<CondicionMarinaUi?>(null)
        private set
    var guardada by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch {
            conexion.map { it.validada }.distinctUntilChanged().collect { cargarCondicionActual() }
        }
    }

    fun seleccionarCentro(nombreCentro: String) {
        val encontrado = centros.firstOrNull { it.nombre == nombreCentro } ?: return
        if (encontrado == centroSeleccionado) return
        centroSeleccionado = encontrado
        cargarCondicionActual()
    }

    fun cargarCondicionActual() {
        solicitud?.cancel()
        val centro = centroSeleccionado
        val clave = "${centro.nombre}:${centro.latitud}:${centro.longitud}"
        condicion = cache.getString(clave, null)?.let { texto ->
            runCatching { Json.decodeFromString<CondicionMarinaUi>(texto) }.getOrNull()?.takeIf {
                System.currentTimeMillis() - it.horaDescarga in 0..TimeUnit.HOURS.toMillis(6)
            }
        }
        guardada = condicion != null
        error = null
        cargando = app.red.internetValidado()
        if (!cargando) return
        solicitud = viewModelScope.launch {
            try {
                val res = service.obtenerCondicionActual(centro.latitud, centro.longitud)
                val current = res.current
                if (current == null) {
                    error = "El servicio no entregó una estimación para esta ubicación."
                    return@launch
                }
                val datos = CondicionMarinaUi(
                    centro = centro.nombre,
                    zonaReferencia = centro.zonaReferencia,
                    latitud = res.latitude ?: centro.latitud,
                    longitud = res.longitude ?: centro.longitud,
                    fechaHoraConsulta = current.time ?: "Sin fecha reportada",
                    alturaOlaM = current.wave_height,
                    periodoOlaSeg = current.wave_period,
                    temperaturaMarC = current.sea_surface_temperature,
                    horaDescarga = System.currentTimeMillis()
                )
                cache.edit().putString(clave, Json.encodeToString(CondicionMarinaUi.serializer(), datos)).apply()
                condicion = datos
                guardada = false
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (_: Exception) {
                error = if (app.red.internetValidado()) "El servicio marino no respondió. Intenta nuevamente." else null
            } finally {
                if (currentCoroutineContext().isActive) cargando = false
            }
        }
    }
}
