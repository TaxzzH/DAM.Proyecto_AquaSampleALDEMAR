package com.duoc.proyectoaldemar.data

/**
 * La propiedad de sincronización es independiente de `muestras.operador`.
 * Solo una coincidencia exacta del propietario con el user.id autenticado sincroniza.
 */
object SyncOwnership {
    fun operadorAutenticado(userId: String): String = "IF-$userId"

    fun idAutenticado(codigo: String?): String? =
        codigo?.takeIf { it.startsWith("IF-") }?.removePrefix("IF-")?.takeIf { it.isNotBlank() }

    fun propietarioAlGuardar(esNueva: Boolean, propietarioExistente: String?, userId: String?): String? =
        if (esNueva) userId?.takeIf { it.isNotBlank() } else propietarioExistente

    fun perteneceAUsuarioAutenticado(propietarioSupabaseId: String?, userId: String?): Boolean =
        !userId.isNullOrBlank() && propietarioSupabaseId == userId
}
