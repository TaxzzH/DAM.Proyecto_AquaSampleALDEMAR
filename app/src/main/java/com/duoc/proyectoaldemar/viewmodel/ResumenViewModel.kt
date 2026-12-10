package com.duoc.proyectoaldemar.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.duoc.proyectoaldemar.AquaSampleApp
import com.duoc.proyectoaldemar.data.SupabaseProvider
import com.duoc.proyectoaldemar.data.SyncOwnership
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Muestra
import com.duoc.proyectoaldemar.model.Sesion
import com.duoc.proyectoaldemar.util.Reglas
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class RangoFecha(val etiqueta: String) {
    TODO("Todo"),
    ULTIMOS_7_DIAS("Últimos 7 días"),
    ULTIMOS_30_DIAS("Últimos 30 días")
}

data class EstadoDistribucionItem(
    val estado: Estado,
    val cantidad: Int,
    val porcentaje: Float
)

data class PuntoEvolucionTemporal(
    val fechaTexto: String,
    val timestamp: Long,
    val cantidad: Int
)

data class ConteoPorCentroItem(
    val centro: String,
    val totalIndividuos: Int
)

/** Indicadores de resumen, filtros dinámicos, gráficos y sincronización con la API remota. */
class ResumenViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as AquaSampleApp).repo

    var todasLasMuestrasVisibles by mutableStateOf<List<Muestra>>(emptyList())
        private set

    var centroSeleccionado by mutableStateOf("Todos")
        private set

    var estadoSeleccionado by mutableStateOf<Estado?>(null)
        private set

    var rangoFechaSeleccionado by mutableStateOf(RangoFecha.TODO)
        private set

    var cargando by mutableStateOf(false)
        private set

    var mensaje by mutableStateOf("")
        private set

    var usuarioSupabaseId by mutableStateOf(SupabaseProvider.client.auth.currentUserOrNull()?.id)
        private set

    val lista: List<Muestra>
        get() {
            val ahora = System.currentTimeMillis()
            val umbralMs = when (rangoFechaSeleccionado) {
                RangoFecha.ULTIMOS_7_DIAS -> ahora - (7L * 24 * 3600 * 1000)
                RangoFecha.ULTIMOS_30_DIAS -> ahora - (30L * 24 * 3600 * 1000)
                RangoFecha.TODO -> 0L
            }

            return todasLasMuestrasVisibles.filter { m ->
                val cumpleCentro = centroSeleccionado == "Todos" || m.centro.equals(centroSeleccionado, ignoreCase = true)
                val cumpleEstado = estadoSeleccionado == null || m.estado == estadoSeleccionado
                val cumpleFecha = m.fechaHora >= umbralMs
                cumpleCentro && cumpleEstado && cumpleFecha
            }
        }

    val centrosDisponibles: List<String>
        get() {
            val deMuestras = todasLasMuestrasVisibles.map { it.centro }.filter { it.isNotBlank() }.distinct().sorted()
            return listOf("Todos") + deMuestras
        }

    val totalMuestras get() = lista.size
    val totalIndividuos get() = lista.sumOf { it.conteo }
    val densidadPromedio get() = lista.map { Reglas.densidad(it.conteo, it.tramoCm) }.average().takeIf { !it.isNaN() } ?: 0.0
    val porSincronizarCount
        get() = todasLasMuestrasVisibles.count {
            it.estado != Estado.BORRADOR && !it.sincronizada &&
                SyncOwnership.perteneceAUsuarioAutenticado(it.propietarioSupabaseId, usuarioSupabaseId)
        }
    val soloLocalesCount
        get() = todasLasMuestrasVisibles.count {
            it.estado != Estado.BORRADOR && !it.sincronizada && it.propietarioSupabaseId == null
        }
    val otraCuentaCount
        get() = todasLasMuestrasVisibles.count {
            it.estado != Estado.BORRADOR && !it.sincronizada &&
                it.propietarioSupabaseId != null &&
                !SyncOwnership.perteneceAUsuarioAutenticado(it.propietarioSupabaseId, usuarioSupabaseId)
        }

    val hayFiltrosActivos: Boolean
        get() = centroSeleccionado != "Todos" || estadoSeleccionado != null || rangoFechaSeleccionado != RangoFecha.TODO

    // Visualización Gráfica A: Distribución por Estado
    val distribucionPorEstado: List<EstadoDistribucionItem>
        get() {
            val total = lista.size
            return Estado.entries.map { e ->
                val cant = lista.count { it.estado == e }
                val pct = if (total > 0) cant.toFloat() / total else 0f
                EstadoDistribucionItem(e, cant, pct)
            }
        }

    // Visualización Gráfica B: Evolución Temporal de Muestras
    val evolucionTemporal: List<PuntoEvolucionTemporal>
        get() {
            if (lista.isEmpty()) return emptyList()
            val sdf = SimpleDateFormat("dd/MM", Locale.getDefault())
            return lista
                .groupBy { m ->
                    val cal = Calendar.getInstance().apply { timeInMillis = m.fechaHora }
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    cal.timeInMillis
                }
                .toSortedMap()
                .map { (startOfDayMs, muestrasDelDia) ->
                    PuntoEvolucionTemporal(
                        fechaTexto = sdf.format(Date(startOfDayMs)),
                        timestamp = startOfDayMs,
                        cantidad = muestrasDelDia.size
                    )
                }
        }

    // Visualización Gráfica C: Individuos Registrados por Centro
    val individuosPorCentro: List<ConteoPorCentroItem>
        get() {
            if (lista.isEmpty()) return emptyList()
            return lista
                .groupBy { if (it.centro.isBlank()) "Sin Centro" else it.centro }
                .map { (centro, muestras) ->
                    ConteoPorCentroItem(
                        centro = centro,
                        totalIndividuos = muestras.sumOf { it.conteo }
                    )
                }
                .sortedByDescending { it.totalIndividuos }
        }

    init {
        viewModelScope.launch {
            SupabaseProvider.client.auth.sessionStatus.collect { status ->
                usuarioSupabaseId = (status as? SessionStatus.Authenticated)?.session?.user?.id
            }
        }
        viewModelScope.launch {
            repo.todas().collect { todas ->
                val u = Sesion.usuario
                todasLasMuestrasVisibles = if (u != null) {
                    todas.filter { Reglas.esVisible(u, it) }
                } else {
                    emptyList()
                }
            }
        }
        if (Sesion.usuario?.codigo?.startsWith("IF-") == true) {
            viewModelScope.launch {
                cargando = true
                repo.descargarDesdeSupabase()
                    .onSuccess { mensaje = "Muestras actualizadas: $it descargadas." }
                    .onFailure { mensaje = "No se pudieron actualizar las muestras desde Supabase." }
                cargando = false
            }
        }
    }

    fun cambiarCentro(centro: String) {
        centroSeleccionado = centro
    }

    fun cambiarEstado(estado: Estado?) {
        estadoSeleccionado = estado
    }

    fun cambiarRangoFecha(rango: RangoFecha) {
        rangoFechaSeleccionado = rango
    }

    fun limpiarFiltros() {
        centroSeleccionado = "Todos"
        estadoSeleccionado = null
        estadoSeleccionado = null
        rangoFechaSeleccionado = RangoFecha.TODO
    }

    /** Maneja la sincronización de muestras validadas hacia la API. */
    fun sincronizar() {
        if (Sesion.usuario == null) {
            mensaje = "Sesión no válida. Inicia sesión nuevamente."
            return
        }
        viewModelScope.launch {
            cargando = true
            try {
                val res = repo.sincronizarDetallado()
                val fallos = res.fallidasPermanentes + res.fallidasTransitorias
                mensaje = if (fallos > 0) {
                    "Subidas: ${res.exitosas}, descargadas: ${res.descargadas}, fallos: ${res.fallidasPermanentes + res.fallidasTransitorias}"
                } else if (res.exitosas == 0) {
                    "Sincronización completa. Descargadas: ${res.descargadas}."
                } else {
                    "Sincronización completa. Subidas: ${res.exitosas}, descargadas: ${res.descargadas}."
                }
                if (fallos > 0 && res.mensajesError.isNotEmpty()) {
                    val detalles = res.mensajesError.take(3).joinToString("\n")
                    val adicionales = res.mensajesError.size - 3
                    mensaje += if (adicionales > 0) "\n$detalles\nY $adicionales error(es) más." else "\n$detalles"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mensaje = "No se pudo sincronizar: ${e.localizedMessage ?: "revisa la conexión e inténtalo nuevamente."}"
            }
            cargando = false
        }
    }
}
