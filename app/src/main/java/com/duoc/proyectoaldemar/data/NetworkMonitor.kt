package com.duoc.proyectoaldemar.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class EstadoInternet { SIN_RED, SIN_VALIDAR, VALIDADO }

enum class TipoConexion(val etiqueta: String) {
    WIFI("Wi-Fi"), MOVIL("Datos móviles"), OTRA("Otra conexión")
}

data class Conexion(
    val estado: EstadoInternet,
    val tipo: TipoConexion? = null
) {
    val validada: Boolean get() = estado == EstadoInternet.VALIDADO
}

internal fun clasificarInternet(hayRed: Boolean, tieneInternet: Boolean, validada: Boolean): EstadoInternet =
    when {
        !hayRed -> EstadoInternet.SIN_RED
        tieneInternet && validada -> EstadoInternet.VALIDADO
        else -> EstadoInternet.SIN_VALIDAR
    }

/** Un callback para la red predeterminada durante la vida del proceso. */
class NetworkMonitor(context: Context) {
    private val manager = context.getSystemService(ConnectivityManager::class.java)
    private val inicial = manager.activeNetwork
    private var redNotificada = inicial
    private val mutable = MutableStateFlow(clasificar(inicial, inicial?.let(manager::getNetworkCapabilities)))
    val conexion = mutable.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            redNotificada = network
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            if (redNotificada == network) mutable.value = clasificar(network, capabilities)
        }

        override fun onLost(network: Network) {
            if (redNotificada == network) {
                redNotificada = null
                mutable.value = Conexion(EstadoInternet.SIN_RED)
            }
        }
    }

    init {
        manager.registerDefaultNetworkCallback(callback)
    }

    /** Para decisiones remotas, consulta el estado actual aunque aún no se haya emitido el callback. */
    fun internetValidado(): Boolean = leerConexion().validada

    private fun leerConexion(): Conexion {
        val red = manager.activeNetwork
        return clasificar(red, red?.let(manager::getNetworkCapabilities))
    }

    private fun clasificar(red: Network?, capacidades: NetworkCapabilities?): Conexion = Conexion(
        estado = clasificarInternet(
            red != null,
            capacidades?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true,
            capacidades?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        ),
        tipo = when {
            capacidades == null -> null
            capacidades.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> TipoConexion.WIFI
            capacidades.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> TipoConexion.MOVIL
            else -> TipoConexion.OTRA
        }
    )
}
