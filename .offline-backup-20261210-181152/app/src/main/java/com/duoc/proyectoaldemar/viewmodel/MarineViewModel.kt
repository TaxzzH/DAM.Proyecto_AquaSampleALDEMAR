package com.duoc.proyectoaldemar.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.duoc.proyectoaldemar.data.remote.CentroCoordenada
import com.duoc.proyectoaldemar.data.remote.CentrosMarinosReferencia
import com.duoc.proyectoaldemar.data.remote.OpenMeteoMarineClient
import com.duoc.proyectoaldemar.data.remote.OpenMeteoMarineService
import kotlinx.coroutines.launch

data class CondicionMarinaUi(
    val centro: String,
    val zonaReferencia: String,
    val latitud: Double,
    val longitud: Double,
    val fechaHoraConsulta: String,
    val alturaOlaM: Double?,
    val periodoOlaSeg: Double?,
    val temperaturaMarC: Double?
)

class MarineViewModel(
    private val service: OpenMeteoMarineService = OpenMeteoMarineClient.service
) : ViewModel() {

    val centros: List<CentroCoordenada> = CentrosMarinosReferencia.lista

    var centroSeleccionado by mutableStateOf(centros.first())
        private set

    var cargando by mutableStateOf(false)
        private set

    var condicion by mutableStateOf<CondicionMarinaUi?>(null)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    init {
        cargarCondicionActual()
    }

    fun seleccionarCentro(nombreCentro: String) {
        val encontrado = centros.firstOrNull { it.nombre == nombreCentro } ?: return
        centroSeleccionado = encontrado
        cargarCondicionActual()
    }

    fun cargarCondicionActual() {
        val centro = centroSeleccionado
        viewModelScope.launch {
            cargando = true
            error = null
            try {
                val res = service.obtenerCondicionActual(
                    latitude = centro.latitud,
                    longitude = centro.longitud
                )
                val current = res.current
                if (current == null) {
                    error = "La API no entregó datos marinos actuales para esta ubicación."
                    condicion = null
                } else {
                    condicion = CondicionMarinaUi(
                        centro = centro.nombre,
                        zonaReferencia = centro.zonaReferencia,
                        latitud = res.latitude ?: centro.latitud,
                        longitud = res.longitude ?: centro.longitud,
                        fechaHoraConsulta = current.time ?: "Sin fecha reportada",
                        alturaOlaM = current.wave_height,
                        periodoOlaSeg = current.wave_period,
                        temperaturaMarC = current.sea_surface_temperature
                    )
                }
            } catch (_: Exception) {
                error = "No se pudo consultar Open-Meteo Marine. Verifica tu conexión a internet e intenta nuevamente."
            } finally {
                cargando = false
            }
        }
    }
}
