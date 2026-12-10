package com.duoc.proyectoaldemar.viewmodel

import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Muestra
import com.duoc.proyectoaldemar.util.Reglas
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

internal enum class Periodo(val etiqueta: String) {
    TODO("Todo el período"), HOY("Hoy"), SEMANA("Últimos 7 días"),
    MES_RODANTE("Últimos 30 días"), MES("Este mes"), PERSONALIZADO("Personalizado")
}

internal data class Fechas(val desde: LocalDate, val hasta: LocalDate) {
    fun contiene(fecha: LocalDate) = fecha >= desde && fecha <= hasta
}

internal data class IntervaloDensidad(val desde: Double, val hasta: Double, val incluyeHasta: Boolean) {
    fun contiene(valor: Double) = valor >= desde && (valor < hasta || incluyeHasta && valor == hasta)
}

internal data class FiltrosConsulta(
    val periodo: Periodo = Periodo.TODO,
    val fechas: Fechas? = null,
    val centro: String? = null,
    val tren: String? = null,
    val linea: String? = null,
    val estado: Estado? = null,
    val buscar: String = "",
    val densidad: IntervaloDensidad? = null
) {
    fun ventana(hoy: LocalDate): Fechas? = when (periodo) {
        Periodo.TODO -> null
        Periodo.HOY -> Fechas(hoy, hoy)
        Periodo.SEMANA -> Fechas(hoy.minusDays(6), hoy)
        Periodo.MES_RODANTE -> Fechas(hoy.minusDays(29), hoy)
        Periodo.MES -> Fechas(hoy.withDayOfMonth(1), hoy)
        Periodo.PERSONALIZADO -> fechas
    }

    fun etiquetaPeriodo(): String =
        if (periodo == Periodo.PERSONALIZADO && fechas != null) "${fechas.desde} a ${fechas.hasta}" else periodo.etiqueta
}

internal enum class Metrica(val etiqueta: String, val unidad: String) {
    MUESTRAS("Muestras", "muestras"), INDIVIDUOS("Individuos", "ind."), DENSIDAD("Densidad", "ind/m")
}

internal data class Totales(val muestras: Int = 0, val individuos: Long = 0, val densidad: Double = 0.0) {
    fun valor(metrica: Metrica): Double = when (metrica) {
        Metrica.MUESTRAS -> muestras.toDouble()
        Metrica.INDIVIDUOS -> individuos.toDouble()
        Metrica.DENSIDAD -> densidad
    }
}

internal data class Grupo(
    val etiqueta: String, val totales: Totales, val fechas: Fechas? = null, val tramo: IntervaloDensidad? = null,
    val centro: String? = null, val tren: String? = null, val linea: String? = null
)

internal data class Analisis(
    val registros: List<Muestra> = emptyList(),
    val totales: Totales = Totales(),
    val estados: Map<Estado, Int> = emptyMap(),
    val tiempo: List<Grupo> = emptyList(),
    val centros: List<Grupo> = emptyList(),
    val trenes: List<Grupo> = emptyList(),
    val lineas: List<Grupo> = emptyList(),
    val densidades: List<Grupo> = emptyList(),
    val opcionesCentro: List<String> = emptyList(),
    val opcionesTren: List<String> = emptyList(),
    val opcionesLinea: List<String> = emptyList(),
    val pendientesEnvio: Int = 0,
    val erroresEnvio: Int = 0
)

internal fun analizarMuestras(
    autorizadas: List<Muestra>,
    filtros: FiltrosConsulta,
    hoy: LocalDate = LocalDate.now(),
    zona: ZoneId = ZoneId.systemDefault()
): Analisis {
    val fechas = filtros.ventana(hoy)
    val busqueda = filtros.buscar.trim()
    fun dia(m: Muestra) = Instant.ofEpochMilli(m.fechaHora).atZone(zona).toLocalDate()
    fun densidad(m: Muestra) = Reglas.densidad(m.conteo, m.tramoCm)
    val registros = autorizadas.filter {
        (filtros.centro == null || filtros.centro == it.centro) &&
            (filtros.tren == null || filtros.tren == it.tren) &&
            (filtros.linea == null || filtros.linea == it.linea) &&
            (filtros.estado == null || filtros.estado == it.estado) &&
            (fechas == null || fechas.contiene(dia(it))) &&
            (filtros.densidad == null || filtros.densidad.contiene(densidad(it))) &&
            (busqueda.isEmpty() || it.id.toString() == busqueda || it.numeroMuestra?.contains(busqueda, true) == true ||
                it.centro.contains(busqueda, true) || it.tren.contains(busqueda, true) || it.linea.contains(busqueda, true))
    }
    fun totales(datos: List<Muestra>) = Totales(
        datos.size, datos.sumOf { it.conteo.toLong() },
        if (datos.isEmpty()) 0.0 else datos.sumOf(::densidad) / datos.size
    )
    fun grupos(llave: (Muestra) -> String) = registros.filter { llave(it).isNotBlank() }.groupBy(llave)
        .toSortedMap().map { (nombre, datos) -> Grupo(nombre, totales(datos)) }
    fun opciones(registros: List<Muestra>, llave: (Muestra) -> String) =
        registros.map(llave).filter(String::isNotBlank).distinct().sorted()
    val delCentro = autorizadas.filter { filtros.centro == null || it.centro == filtros.centro }
    val delTren = delCentro.filter { filtros.tren == null || it.tren == filtros.tren }
    val porTren = registros.filter { it.tren.isNotBlank() }.groupBy { it.centro to it.tren }.map { (clave, datos) ->
        Grupo(listOf(clave.first, clave.second).filter(String::isNotBlank).joinToString(" · "),
            totales(datos), centro = clave.first, tren = clave.second)
    }
    val porLinea = registros.filter { it.linea.isNotBlank() }.groupBy { Triple(it.centro, it.tren, it.linea) }
        .map { (clave, datos) ->
            Grupo(listOf(clave.first, clave.second, clave.third).filter(String::isNotBlank).joinToString(" · "),
                totales(datos), centro = clave.first, tren = clave.second, linea = clave.third)
        }

    val dias = registros.map(::dia)
    val lapso = when {
        fechas != null -> ChronoUnit.DAYS.between(fechas.desde, fechas.hasta)
        dias.isNotEmpty() -> ChronoUnit.DAYS.between(dias.min(), dias.max())
        else -> 0L
    }
    val formato = DateTimeFormatter.ofPattern(if (lapso > 180) "MM/yy" else "dd/MM/yy")
    val tiempo = registros.groupBy {
        val actual = dia(it)
        when {
            lapso > 180 -> actual.withDayOfMonth(1)
            lapso > 31 -> actual.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            else -> actual
        }
    }.toSortedMap().map { (inicio, datos) ->
        val fin = when {
            lapso > 180 -> inicio.plusMonths(1).minusDays(1)
            lapso > 31 -> inicio.plusDays(6)
            else -> inicio
        }
        val intervalo = Fechas(maxOf(inicio, fechas?.desde ?: inicio), minOf(fin, fechas?.hasta ?: fin))
        Grupo(formato.format(inicio), totales(datos), fechas = intervalo)
    }

    val valores = registros.map(::densidad)
    val menor = valores.minOrNull() ?: 0.0
    val mayor = valores.maxOrNull() ?: 0.0
    val histograma = if (mayor <= menor) emptyList() else (0..4).map { i ->
        val inicio = menor + (mayor - menor) * i / 5
        val fin = if (i == 4) mayor else menor + (mayor - menor) * (i + 1) / 5
        val intervalo = IntervaloDensidad(inicio, fin, i == 4)
        Grupo("%.1f–%.1f".format(inicio, fin), Totales(muestras = valores.count(intervalo::contiene)), tramo = intervalo)
    }
    val noEnviadas = registros.filter {
        it.propietarioSupabaseId != null && it.estado in listOf(Estado.PENDIENTE, Estado.CORREGIDO) && !it.sincronizada
    }
    return Analisis(
        registros, totales(registros), registros.groupingBy { it.estado }.eachCount(), tiempo,
        grupos { it.centro }, porTren, porLinea, histograma,
        opciones(autorizadas) { it.centro }, opciones(delCentro) { it.tren }, opciones(delTren) { it.linea },
        noEnviadas.size, noEnviadas.count { it.estadoSincronizacion == com.duoc.proyectoaldemar.model.EstadoSincronizacion.ERROR }
    )
}
