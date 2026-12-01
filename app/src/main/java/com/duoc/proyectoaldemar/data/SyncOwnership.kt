package com.duoc.proyectoaldemar.data

/**
 * La propiedad de sincronización es independiente de `muestras.operador`.
 * Solo una coincidencia exacta del propietario con el user.id autenticado sincroniza.
 */
object SyncOwnership {
    fun operadorAutenticado(userId: String): String = "IF-$userId"

    fun propietarioAlGuardar(esNueva: Boolean, propietarioExistente: String?, userId: String?): String? =
        if (esNueva) userId?.takeIf { it.isNotBlank() } else propietarioExistente

    fun perteneceAUsuarioAutenticado(propietarioInsforgeId: String?, userId: String?): Boolean =
        !userId.isNullOrBlank() && propietarioInsforgeId == userId
}
