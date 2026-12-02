package com.duoc.proyectoaldemar.data.remote

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

data class CentroCoordenada(
    val nombre: String,
    val zonaReferencia: String,
    val latitud: Double,
    val longitud: Double
)

object CentrosMarinosReferencia {
    val lista = listOf(
        CentroCoordenada(
            nombre = "Centro Bahía Norte",
            zonaReferencia = "Seno de Reloncaví Norte (aprox.)",
            latitud = -41.58,
            longitud = -72.95
        ),
        CentroCoordenada(
            nombre = "Centro Isla Sur",
            zonaReferencia = "Archipiélago de Chiloé (aprox.)",
            latitud = -42.48,
            longitud = -73.76
        ),
        CentroCoordenada(
            nombre = "Centro Estero Azul",
            zonaReferencia = "Estero Reloncaví (aprox.)",
            latitud = -41.68,
            longitud = -72.42
        )
    )
}

data class MarineForecastResponse(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val timezone: String? = null,
    val current: CurrentMarineDto? = null
)

data class CurrentMarineDto(
    val time: String? = null,
    val wave_height: Double? = null,
    val wave_period: Double? = null,
    val sea_surface_temperature: Double? = null
)

interface OpenMeteoMarineService {
    @GET("v1/marine")
    suspend fun obtenerCondicionActual(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "wave_height,wave_period,sea_surface_temperature",
        @Query("timezone") timezone: String = "America/Santiago"
    ): MarineForecastResponse
}

object OpenMeteoMarineClient {
    private const val BASE_URL = "https://marine-api.open-meteo.com/"

    val service: OpenMeteoMarineService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OpenMeteoMarineService::class.java)
    }
}
