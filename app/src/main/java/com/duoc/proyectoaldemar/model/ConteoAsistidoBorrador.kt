package com.duoc.proyectoaldemar.model

/** Las marcas se editan en una copia hasta que el formulario recibe la confirmación. */
internal class ConteoAsistidoBorrador private constructor(
    private val originales: List<MarcaConteo>,
    private val conteoGuardado: Int,
    val marcas: List<MarcaConteo>
) {
    constructor(marcas: List<MarcaConteo>, conteoGuardado: Int) : this(
        marcas.sortedBy { it.orden },
        conteoGuardado,
        marcas.sortedBy { it.orden }
    )

    // Hay muestras históricas cuyo conteo asistido no coincide con las marcas.
    val conteo: Int get() = if (marcas == originales) conteoGuardado else marcas.size

    fun agregar(muestraUuid: String, x: Double, y: Double): ConteoAsistidoBorrador {
        if (marcas.size >= MAX_CONTEO_MUESTRA || x !in 0.0..1.0 || y !in 0.0..1.0) return this
        val orden = (marcas.maxOfOrNull { it.orden } ?: 0) + 1
        return conMarcas(marcas + MarcaConteo(muestraUuid = muestraUuid, xNorm = x, yNorm = y, orden = orden))
    }

    fun deshacer(): ConteoAsistidoBorrador = conMarcas(marcas.dropLast(1))

    fun eliminar(marca: MarcaConteo): ConteoAsistidoBorrador = conMarcas(marcas - marca)

    fun borrar(): ConteoAsistidoBorrador = conMarcas(emptyList())

    private fun conMarcas(nuevas: List<MarcaConteo>): ConteoAsistidoBorrador =
        ConteoAsistidoBorrador(originales, conteoGuardado, nuevas)
}
